package `in`.alzuhraacademy.portal

import `in`.alzuhraacademy.portal.core.config.AppConfig
import `in`.alzuhraacademy.portal.core.network.AuthInterceptor
import `in`.alzuhraacademy.portal.core.network.NetworkModule
import `in`.alzuhraacademy.portal.core.network.SessionEvent
import `in`.alzuhraacademy.portal.core.network.SessionEventBus
import `in`.alzuhraacademy.portal.core.network.UnauthorizedInterceptor
import `in`.alzuhraacademy.portal.core.security.TokenProvider
import `in`.alzuhraacademy.portal.core.util.ArabicTypography
import `in`.alzuhraacademy.portal.core.util.DateFormatters
import `in`.alzuhraacademy.portal.core.util.UploadCandidate
import `in`.alzuhraacademy.portal.core.util.UploadValidationResult
import `in`.alzuhraacademy.portal.core.util.UploadValidator
import `in`.alzuhraacademy.portal.data.remote.dto.AppCircleEventsResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.MessagesResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.StoriesResponseDto
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicUnitTests {

    @Test
    fun authInterceptor_attachesBearerAndDeviceToken_and401EmitsKicked() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"success":true}"""))
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"success":false,"error":"kicked"}"""))
        server.start()

        try {
            val tokenProvider = object : TokenProvider {
                override fun getDeviceToken(): String = "tok_test_abc123"
            }
            val bus = SessionEventBus()
            val client = OkHttpClient.Builder()
                .addInterceptor(AuthInterceptor(tokenProvider))
                .addInterceptor(UnauthorizedInterceptor(tokenProvider, bus))
                .build()

            val resp1 = client.newCall(
                Request.Builder().url(server.url("/batches.php")).build()
            ).execute()
            assertEquals(200, resp1.code)
            val recorded1 = server.takeRequest()
            assertEquals("Bearer tok_test_abc123", recorded1.getHeader("Authorization"))
            assertEquals("tok_test_abc123", recorded1.getHeader("X-Device-Token"))
            assertEquals("application/json", recorded1.getHeader("Accept"))

            var receivedEvent: SessionEvent? = null
            val collector = launch(start = CoroutineStart.UNDISPATCHED) {
                receivedEvent = bus.events.first()
            }

            val resp2 = client.newCall(
                Request.Builder().url(server.url("/messages.php?batch_id=1")).build()
            ).execute()
            assertEquals(401, resp2.code)
            collector.join()
            assertEquals(SessionEvent.Kicked, receivedEvent)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun dateFormatters_parsesMysqlIstAndGroupsLabels() {
        // 2026-04-12 00:30:00 IST (+05:30) == 2026-04-11 19:00:00 UTC
        val tsToday = DateFormatters.parseServerTimestampMs("2026-04-12 10:15:00")
        val tsSameDayEvening = DateFormatters.parseServerTimestampMs("2026-04-12 22:45:00")
        val tsYesterday = DateFormatters.parseServerTimestampMs("2026-04-11 23:55:00")
        val tsOlder = DateFormatters.parseServerTimestampMs("2026-03-05 14:20:00")

        assertTrue(tsToday > 0L)
        assertEquals("TODAY", DateFormatters.getWhatsAppDateLabel(tsToday, nowMs = tsSameDayEvening))
        assertEquals("YESTERDAY", DateFormatters.getWhatsAppDateLabel(tsYesterday, nowMs = tsSameDayEvening))
        assertEquals("05 MAR 2026", DateFormatters.getWhatsAppDateLabel(tsOlder, nowMs = tsSameDayEvening))

        // Student 30-minute delete window verification
        val twentyNineMinsLater = tsToday + 29L * 60L * 1000L
        val thirtyOneMinsLater = tsToday + 31L * 60L * 1000L
        assertTrue(DateFormatters.canStudentDeleteMessage(isOwnMessage = true, createdAtMs = tsToday, nowMs = twentyNineMinsLater))
        assertFalse(DateFormatters.canStudentDeleteMessage(isOwnMessage = true, createdAtMs = tsToday, nowMs = thirtyOneMinsLater))
        assertFalse(DateFormatters.canStudentDeleteMessage(isOwnMessage = false, createdAtMs = tsToday, nowMs = twentyNineMinsLater))
    }

    @Test
    fun arabicTypography_detectsArabicScriptAndLinks() {
        assertTrue(ArabicTypography.containsArabic("السلام عليكم ورحمة الله"))
        assertTrue(ArabicTypography.containsArabic("Dars 1 - أكاديمية الزهراء"))
        assertFalse(ArabicTypography.containsArabic("Welcome to Al Zuhra Connect 123"))
        assertFalse(ArabicTypography.containsArabic(""))

        val links = ArabicTypography.findLinks("Join https://meet.google.com/abc-defg-hij or email mailto:info@alzuhraacademy.in.")
        assertEquals(2, links.size)
        assertEquals("https://meet.google.com/abc-defg-hij", links[0].url)
        assertEquals("mailto:info@alzuhraacademy.in", links[1].url)
    }

    @Test
    fun uploadValidator_enforcesCountSizeExtensionAndVideoDuration() {
        val validBatch = listOf(
            UploadCandidate("notes.pdf", 2 * 1024 * 1024L, "application/pdf"),
            UploadCandidate("lecture.mp4", 10 * 1024 * 1024L, "video/mp4", videoDurationSeconds = 120L)
        )
        assertEquals(UploadValidationResult.Valid, UploadValidator.validateBatch(validBatch))

        // > 25 files rejected
        val tooMany = (1..26).map { UploadCandidate("img_$it.jpg", 1024L, "image/jpeg") }
        assertTrue(UploadValidator.validateBatch(tooMany) is UploadValidationResult.Invalid)

        // > 50 MB rejected
        val tooBig = UploadCandidate("big.pdf", AppConfig.MAX_UPLOAD_FILE_BYTES + 1L, "application/pdf")
        assertTrue(UploadValidator.validateSingle(tooBig) is UploadValidationResult.Invalid)

        // Unsupported extension rejected
        val badExt = UploadCandidate("script.exe", 512L, "application/octet-stream")
        assertTrue(UploadValidator.validateSingle(badExt) is UploadValidationResult.Invalid)

        // Video > 300s rejected
        val longVideo = UploadCandidate("clip.mp4", 1024L, "video/mp4", videoDurationSeconds = 301L)
        assertTrue(UploadValidator.validateSingle(longVideo) is UploadValidationResult.Invalid)
    }

    @Test
    fun moshiDtos_handlesPhpEmptyArrayForStoriesAndCurrentUserId() {
        val moshi = NetworkModule.createMoshi()
        val storiesAdapter = moshi.adapter(StoriesResponseDto::class.java)

        // PHP empty associative array encoded as []
        val emptyParsed = storiesAdapter.fromJson("""{"success":1,"stories_by_batch":[]}""")
        assertNotNull(emptyParsed)
        assertTrue(emptyParsed!!.success)
        assertTrue(emptyParsed.storiesByBatch.isEmpty())

        // Non-empty object map
        val mapParsed = storiesAdapter.fromJson(
            """{"success":true,"stories_by_batch":{"7":[{"id":"st_1","batch_id":7,"media_url":"https://alzuhraacademy.in/s.jpg","media_type":"image","has_viewed":0}]}}"""
        )
        assertEquals(1, mapParsed!!.storiesByBatch["7"]?.size)
        assertFalse(mapParsed.storiesByBatch["7"]!!.first().hasViewed)

        // MessagesResponseDto current_user_id identity check
        val msgAdapter = moshi.adapter(MessagesResponseDto::class.java)
        val msgResp = msgAdapter.fromJson(
            """{"success":true,"batch_id":1,"group_id":3,"current_user_id":42,"messages":[{"id":100,"group_id":3,"sender_id":42,"sender_role":"student","sender_name":"Amina","message_type":"text","message_text":"Salam","is_pinned":0,"is_edited":0,"created_at":"2026-04-12 10:00:00"}]}"""
        )
        assertEquals(42, msgResp!!.currentUserId)
        assertEquals(42, msgResp.messages.first().senderId)
        assertFalse(msgResp.messages.first().isPinned)

        // AppCircleEventsResponseDto (app_events.php) read receipts & live presence check
        val eventsAdapter = moshi.adapter(AppCircleEventsResponseDto::class.java)
        val events = eventsAdapter.fromJson(
            """{"success":true,"batch_id":7,"max_delivered_by_others_id":120,"max_read_by_others_id":118,"readers":[{"user_key":"student:9","chat_user_id":55,"user_name":"Fatima","user_role":"student","last_delivered_message_id":120,"last_read_message_id":118,"delivered_at":"2026-04-12 10:05:00","read_at":"2026-04-12 10:06:00"}],"online_count":2,"online_users":[{"user_key":"teacher:3","user_name":"Ustaza Maryam","user_role":"teacher","last_active_at":"2026-04-12 10:06:10"}]}"""
        )
        assertNotNull(events)
        assertTrue(events!!.success)
        assertEquals(120L, events.maxDeliveredByOthersId)
        assertEquals(118L, events.maxReadByOthersId)
        assertEquals(2, events.onlineCount)
        assertEquals("Fatima", events.readers.first().userName)
    }

    @Test
    fun urduScriptAndLongMessageCollapse_workAccurately() {
        // Urdu-specific characters (پ چ ٹ ڈ ڑ گ ے) & Arabic title
        assertTrue(ArabicTypography.containsArabic("أكاديمية الزهراء للبنات"))
        assertTrue(ArabicTypography.containsArabic("السلام علیکم، آج کا سبق پڑھنے کے لیے شکریہ"))
        assertFalse(ArabicTypography.shouldCollapseMessage("Short greeting"))

        // Long text (> 340 chars) collapses cleanly with ellipsis and auto-expands on hidden search match
        val longMessage = "Al Zuhra Academy lesson summary. ".repeat(15) + "SpecialKeywordAtEnd"
        assertTrue(ArabicTypography.shouldCollapseMessage(longMessage))
        val preview = ArabicTypography.collapsedPreviewText(longMessage)
        assertTrue(preview.endsWith("…"))
        assertTrue(preview.length <= ArabicTypography.COLLAPSE_CHAR_LIMIT + 1)
        assertTrue(ArabicTypography.searchMatchesBeyondCollapse(longMessage, "SpecialKeywordAtEnd"))
        assertFalse(ArabicTypography.searchMatchesBeyondCollapse(longMessage, "Al Zuhra"))

        // Multi-line message (>= 7 newlines) collapses
        val multiLine = (1..9).joinToString("\n") { "Line $it" }
        assertTrue(ArabicTypography.shouldCollapseMessage(multiLine))
    }
}
