package `in`.alzuhraacademy.portal.data.remote

import `in`.alzuhraacademy.portal.data.remote.dto.AdminUserUpdateRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.AdminUsersListResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.AppCircleEventsResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.AppDeliveredRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.AppHeartbeatRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.AppMarkReadRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.AuthResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.BatchesResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.CircleInfoResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.DeleteMessageRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.ForwardMessageRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.GenericResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.LoginRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.MediaRepoResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.MessagesResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.NotificationPreferencesDto
import `in`.alzuhraacademy.portal.data.remote.dto.NotificationPreferencesRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.PinRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.PushSubscribeRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.PushUnsubscribeRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.ReactRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.SendMessageRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.SendMessageResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.SsoExchangeRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.StoriesResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.StoryActionRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.StoryUploadResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.StoryViewsResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.TypingRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.TypingResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.UploadResponseDto
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

interface ChatApiService {

    // --- Authentication ---
    @GET("auth.php")
    suspend fun verifySession(
        @Query("action") action: String = "verify"
    ): Response<AuthResponseDto>

    @POST("auth.php")
    suspend fun login(
        @Query("action") action: String = "login",
        @Body body: LoginRequestDto
    ): Response<AuthResponseDto>

    @POST("auth.php")
    suspend fun ssoExchange(
        @Query("action") action: String = "sso_exchange",
        @Body body: SsoExchangeRequestDto
    ): Response<AuthResponseDto>

    @POST("auth.php")
    suspend fun logout(
        @Query("action") action: String = "logout"
    ): Response<GenericResponseDto>

    // --- Learning Circles (Batches) ---
    @GET("batches.php")
    suspend fun getBatches(): Response<BatchesResponseDto>

    @GET("info.php")
    suspend fun getCircleInfo(
        @Query("batch_id") batchId: Int
    ): Response<CircleInfoResponseDto>

    @GET("media.php")
    suspend fun getCircleMedia(
        @Query("batch_id") batchId: Int,
        @Query("tab") tab: String = "all"
    ): Response<MediaRepoResponseDto>

    // --- Messages ---
    @GET("messages.php")
    suspend fun getMessages(
        @Query("batch_id") batchId: Int,
        @Query("limit") limit: Int = 100
    ): Response<MessagesResponseDto>

    @POST("send.php")
    suspend fun sendMessage(
        @Body body: SendMessageRequestDto
    ): Response<SendMessageResponseDto>

    @POST("messages.php")
    suspend fun deleteMessage(
        @Query("action") action: String = "delete",
        @Body body: DeleteMessageRequestDto
    ): Response<GenericResponseDto>

    @POST("messages.php")
    suspend fun forwardAttachment(
        @Query("action") action: String = "forward",
        @Body body: ForwardMessageRequestDto
    ): Response<SendMessageResponseDto>

    @Multipart
    @POST("upload.php")
    suspend fun uploadAttachment(
        @Part file: MultipartBody.Part,
        @Part("batch_id") batchId: RequestBody,
        @Part("file_category") fileCategory: RequestBody,
        @Part("caption") caption: RequestBody,
        @Part("message_text") messageText: RequestBody,
        @Part("parent_id") parentId: RequestBody? = null
    ): Response<UploadResponseDto>

    @POST("react.php")
    suspend fun toggleReaction(
        @Body body: ReactRequestDto
    ): Response<GenericResponseDto>

    @POST("pin.php")
    suspend fun togglePin(
        @Body body: PinRequestDto
    ): Response<GenericResponseDto>

    // --- Typing ---
    @GET("typing.php")
    suspend fun getTypingUsers(
        @Query("action") action: String = "get",
        @Query("batch_id") batchId: Int
    ): Response<TypingResponseDto>

    @POST("typing.php")
    suspend fun sendTyping(
        @Body body: TypingRequestDto
    ): Response<GenericResponseDto>

    // --- Notifications ---
    @GET("notifications.php")
    suspend fun getNotificationPreferences(
        @Query("action") action: String = "preferences"
    ): Response<NotificationPreferencesDto>

    @POST("notifications.php")
    suspend fun updateNotificationPreferences(
        @Query("action") action: String = "preferences",
        @Body body: NotificationPreferencesRequestDto
    ): Response<NotificationPreferencesDto>

    @POST("notifications.php")
    suspend fun subscribePush(
        @Query("action") action: String = "subscribe",
        @Body body: PushSubscribeRequestDto
    ): Response<GenericResponseDto>

    @POST("notifications.php")
    suspend fun unsubscribePush(
        @Query("action") action: String = "unsubscribe",
        @Body body: PushUnsubscribeRequestDto
    ): Response<GenericResponseDto>

    // --- 24h Circle Stories ---
    @GET("stories.php")
    suspend fun getStories(): Response<StoriesResponseDto>

    @Multipart
    @POST("stories.php")
    suspend fun uploadStory(
        @Part file: MultipartBody.Part,
        @Part("batch_id") batchId: RequestBody,
        @Part("caption") caption: RequestBody
    ): Response<StoryUploadResponseDto>

    @POST("stories.php")
    suspend fun viewStory(
        @Query("action") action: String = "view",
        @Body body: StoryActionRequestDto
    ): Response<GenericResponseDto>

    @GET("stories.php")
    suspend fun getStoryViews(
        @Query("action") action: String = "views",
        @Query("story_id") storyId: String
    ): Response<StoryViewsResponseDto>

    @POST("stories.php")
    suspend fun replyToStory(
        @Query("action") action: String = "reply",
        @Body body: StoryActionRequestDto
    ): Response<GenericResponseDto>

    @POST("stories.php")
    suspend fun deleteStory(
        @Query("action") action: String = "delete",
        @Body body: StoryActionRequestDto
    ): Response<GenericResponseDto>

    // --- Admin Users ---
    @GET("admin_users.php")
    suspend fun listAdminUsers(
        @Query("action") action: String = "list",
        @Query("search") search: String = "",
        @Query("role") role: String = ""
    ): Response<AdminUsersListResponseDto>

    @POST("admin_users.php")
    suspend fun updateAdminUser(
        @Query("action") action: String = "update",
        @Body body: AdminUserUpdateRequestDto
    ): Response<GenericResponseDto>

    // --- App-Only Events (Read Receipts, Delivery Watermarks & Live Presence) ---
    @GET("app_events.php")
    suspend fun getAppCircleEvents(
        @Query("action") action: String = "state",
        @Query("batch_id") batchId: Int
    ): Response<AppCircleEventsResponseDto>

    @POST("app_events.php")
    suspend fun postAppMarkRead(
        @Query("action") action: String = "mark_read",
        @Body body: AppMarkReadRequestDto
    ): Response<GenericResponseDto>

    @POST("app_events.php")
    suspend fun postAppDelivered(
        @Query("action") action: String = "delivered",
        @Body body: AppDeliveredRequestDto
    ): Response<GenericResponseDto>

    @POST("app_events.php")
    suspend fun postAppHeartbeat(
        @Query("action") action: String = "heartbeat",
        @Body body: AppHeartbeatRequestDto
    ): Response<GenericResponseDto>
}
