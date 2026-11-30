package `in`.alzuhraacademy.portal.core.network

import com.example.BuildConfig
import com.squareup.moshi.FromJson
import com.squareup.moshi.JsonReader
import com.squareup.moshi.Moshi
import com.squareup.moshi.ToJson
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import `in`.alzuhraacademy.portal.core.config.AppConfig
import `in`.alzuhraacademy.portal.core.security.TokenProvider
import `in`.alzuhraacademy.portal.data.remote.ChatApiService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

sealed class SessionEvent {
    data object Kicked : SessionEvent()
}

class SessionEventBus {
    private val _events = MutableSharedFlow<SessionEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<SessionEvent> = _events.asSharedFlow()

    fun emitKicked() {
        _events.tryEmit(SessionEvent.Kicked)
    }
}

class AuthInterceptor(
    private val tokenProvider: TokenProvider
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val builder = original.newBuilder()
            .header("Accept", "application/json")
        val token = tokenProvider.getDeviceToken()
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
            builder.header("X-Device-Token", token)
        }
        return chain.proceed(builder.build())
    }
}

class UnauthorizedInterceptor(
    private val tokenProvider: TokenProvider,
    private val sessionEventBus: SessionEventBus
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        if (response.code == 401) {
            val action = request.url.queryParameter("action")
            val isExplicitLogin = request.url.encodedPath.endsWith("auth.php") &&
                (action == "login" || action == "sso_exchange")
            if (!isExplicitLogin && !tokenProvider.getDeviceToken().isNullOrBlank()) {
                sessionEventBus.emitKicked()
            }
        }
        return response
    }
}

/**
 * PHP PDO endpoints frequently emit booleans as 0/1/"0"/"1"/true/false and integers as numeric strings.
 * These lenient adapters guarantee zero parsing crashes against live PHP JSON payloads.
 */
class FlexiblePhpJsonAdapters {
    @FromJson
    fun fromJsonBoolean(reader: JsonReader): Boolean {
        return when (reader.peek()) {
            JsonReader.Token.BOOLEAN -> reader.nextBoolean()
            JsonReader.Token.NUMBER -> reader.nextInt() != 0
            JsonReader.Token.STRING -> {
                val s = reader.nextString().trim().lowercase()
                s == "1" || s == "true" || s == "yes"
            }
            JsonReader.Token.NULL -> {
                reader.nextNull<Unit>()
                false
            }
            else -> {
                reader.skipValue()
                false
            }
        }
    }

    @ToJson
    fun toJsonBoolean(value: Boolean): Boolean = value
}

object NetworkModule {
    fun createMoshi(): Moshi = Moshi.Builder()
        .add(FlexiblePhpJsonAdapters())
        .add(`in`.alzuhraacademy.portal.data.remote.dto.FlexibleStoriesMapAdapter())
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun createOkHttpClient(
        tokenProvider: TokenProvider,
        sessionEventBus: SessionEventBus
    ): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
            redactHeader("Authorization")
            redactHeader("X-Device-Token")
            redactHeader("Cookie")
        }
        return OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor(tokenProvider))
            .addInterceptor(UnauthorizedInterceptor(tokenProvider, sessionEventBus))
            .addInterceptor(logging)
            .build()
    }

    fun createChatApiService(
        baseUrl: String = AppConfig.CHAT_API_BASE_URL,
        okHttpClient: OkHttpClient,
        moshi: Moshi = createMoshi()
    ): ChatApiService {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ChatApiService::class.java)
    }
}
