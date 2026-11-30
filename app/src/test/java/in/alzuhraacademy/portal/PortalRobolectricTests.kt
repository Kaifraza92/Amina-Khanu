package `in`.alzuhraacademy.portal

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import `in`.alzuhraacademy.portal.core.config.RouteDecision
import `in`.alzuhraacademy.portal.core.config.RoutePolicy
import `in`.alzuhraacademy.portal.data.local.AlZuhraDatabase
import `in`.alzuhraacademy.portal.data.local.MediaDiskCache
import `in`.alzuhraacademy.portal.data.local.entity.MessageEntity
import `in`.alzuhraacademy.portal.data.local.entity.PendingMessageEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PortalRobolectricTests {

    private lateinit var context: Context
    private lateinit var db: AlZuhraDatabase
    private lateinit var tempCacheDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AlZuhraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tempCacheDir = File(context.cacheDir, "test_media_cache_${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun tearDown() {
        db.close()
        tempCacheDir.deleteRecursively()
    }

    @Test
    fun routePolicy_parsesBundledAllowedRoutesJsonCorrectly() {
        val policy = RoutePolicy.fromAssets(context)

        // Student payments dashboard -> In-App WebView
        val payments = policy.evaluate("https://alzuhraacademy.in/dashboard/student/payments.php")
        assertTrue(payments is RouteDecision.InAppWebView)

        // Chat subdomain with dars_1 slug -> Intercept to Native Chat Thread (batchId = 1)
        val chatSlug = policy.evaluate("https://chat.alzuhraacademy.in/dars_1")
        assertEquals(RouteDecision.NativeChat(1), chatSlug)

        // External hosts & public website prefixes -> External Browser / App
        assertTrue(policy.evaluate("https://meet.google.com/abc-defg-hij") is RouteDecision.ExternalAppOrBrowser)
        assertTrue(policy.evaluate("https://wa.me/919217790789") is RouteDecision.ExternalAppOrBrowser)
        assertTrue(policy.evaluate("https://alzuhraacademy.in/courses/fiqh-101") is RouteDecision.ExternalAppOrBrowser)

        // UPI & payment schemes -> External Payment Intent
        assertTrue(policy.evaluate("upi://pay?pa=alzuhra@icici&pn=AlZuhra") is RouteDecision.UpiOrPaymentIntent)
        assertTrue(policy.evaluate("gpay://upi/pay?pa=alzuhra@icici") is RouteDecision.UpiOrPaymentIntent)

        // Cashfree checkout & bank 3DS redirect while payment is active -> In-App WebView
        assertTrue(policy.evaluate("https://sdk.cashfree.com/js/v3/checkout") is RouteDecision.InAppWebView)
        assertTrue(
            policy.evaluate("https://acs.hdfcbank.com/3ds/challenge", isPaymentActive = true) is RouteDecision.InAppWebView
        )
    }

    @Test
    fun roomDatabase_preserves30DayArchiveAndRemovesDeletedRecentMessages() = runTest {
        val nowMs = 1_776_000_000_000L
        val dayMs = 24L * 60L * 60L * 1000L

        val archived45DaysOld = sampleMsg(id = 10L, batchId = 1, createdAtMs = nowMs - 45L * dayMs, text = "Archived 45d")
        val recentDeletedOnServer = sampleMsg(id = 20L, batchId = 1, createdAtMs = nowMs - 2L * dayMs, text = "Deleted")
        val recentKept = sampleMsg(id = 21L, batchId = 1, createdAtMs = nowMs - 1L * dayMs, text = "Kept")

        db.messageDao().upsertMessages(listOf(archived45DaysOld, recentDeletedOnServer, recentKept))

        // Server returns only active 30-day window (omits 45d archived AND omits deleted id=20, adds id=22)
        val serverNew = sampleMsg(id = 22L, batchId = 1, createdAtMs = nowMs - 60_000L, text = "Fresh")
        db.messageDao().syncBatchMessages(
            batchId = 1,
            serverMessages = listOf(recentKept, serverNew),
            serverAttachments = emptyList(),
            nowMs = nowMs
        )

        val remainingIds = db.messageDao().getBatchMessagesSnapshot(1).map { it.message.id }
        assertEquals(listOf(10L, 21L, 22L), remainingIds)
    }

    @Test
    fun roomDatabase_enforcesBatchCeilingAndPendingQueueCleanup() = runTest {
        val nowMs = 1_776_000_000_000L
        val msgs = (1L..2_050L).map { idx ->
            sampleMsg(id = idx, batchId = 2, createdAtMs = nowMs - (2_100L - idx) * 1000L, text = "Msg $idx")
        }
        db.messageDao().syncBatchMessages(
            batchId = 2,
            serverMessages = msgs,
            serverAttachments = emptyList(),
            nowMs = nowMs,
            maxPerBatch = 2_000
        )

        val snapshot = db.messageDao().getBatchMessagesSnapshot(2)
        assertEquals(2_000, snapshot.size)
        assertEquals(51L, snapshot.first().message.id)
        assertEquals(2_050L, snapshot.last().message.id)

        // PendingMessageEntity optimistic queue + cleanup by idempotencyKey
        val pending = PendingMessageEntity(
            localId = "local_1",
            batchId = 2,
            messageText = "Offline queued",
            idempotencyKey = "idem_xyz_1",
            status = PendingMessageEntity.STATUS_QUEUED
        )
        db.pendingMessageDao().upsert(pending)
        assertEquals(1, db.pendingMessageDao().getRetryablePending().size)
        db.pendingMessageDao().deleteByIdempotencyKey("idem_xyz_1")
        assertTrue(db.pendingMessageDao().getRetryablePending().isEmpty())
    }

    @Test
    fun mediaDiskCache_skipsVideosAndOversized_andEnforcesFifoEviction() = runTest {
        val cache = MediaDiskCache(
            cacheRootDir = tempCacheDir,
            mediaCacheDao = db.mediaCacheDao(),
            messageDao = db.messageDao(),
            maxSingleFileBytes = 1024L, // 1 KB cap for fast deterministic test
            maxTotalBytes = 2500L,
            maxItems = 3
        )

        // Rejects video regardless of small size
        val videoFile = cache.putBytes(
            cacheKey = "vid_1",
            batchId = 1,
            fileName = "clip.mp4",
            mimeType = "video/mp4",
            category = "videos",
            bytes = ByteArray(100)
        )
        assertNull(videoFile)

        // Rejects single file exceeding limit
        val hugeFile = cache.putBytes(
            cacheKey = "huge_1",
            batchId = 1,
            fileName = "huge.pdf",
            mimeType = "application/pdf",
            category = "documents",
            bytes = ByteArray(1025)
        )
        assertNull(hugeFile)

        // Insert 4 valid 700-byte files -> item count limit (3) & byte limit (2500) evict oldest FIFO
        for (i in 1..4) {
            val saved = cache.putBytes(
                cacheKey = "img_$i",
                batchId = 1,
                fileName = "photo_$i.jpg",
                mimeType = "image/jpeg",
                category = "images",
                bytes = ByteArray(700) { i.toByte() },
                cachedAtMs = 1_000L * i
            )
            assertNotNull(saved)
        }

        val stats = cache.getCacheStats()
        assertEquals(3, stats.mediaCount)
        assertEquals(2100L, stats.mediaBytes)
        assertNull(cache.getCachedFile("img_1")) // Oldest evicted FIFO
        assertNotNull(cache.getCachedFile("img_2"))
        assertNotNull(cache.getCachedFile("img_4"))
    }

    private fun sampleMsg(id: Long, batchId: Int, createdAtMs: Long, text: String) = MessageEntity(
        id = id,
        batchId = batchId,
        groupId = batchId,
        senderId = 1,
        senderRole = "teacher",
        senderName = "Ustadh",
        messageType = "text",
        messageText = text,
        statusReplyText = null,
        parentId = null,
        replySenderName = null,
        replyText = null,
        replyType = null,
        isPinned = false,
        isEdited = false,
        reactionsSummary = null,
        createdAt = "2026-04-12 10:00:00",
        createdAtMs = createdAtMs
    )
}
