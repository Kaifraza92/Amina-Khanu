package `in`.alzuhraacademy.portal

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import `in`.alzuhraacademy.portal.core.config.RoutePolicy
import `in`.alzuhraacademy.portal.core.network.NetworkModule
import `in`.alzuhraacademy.portal.core.network.SessionEventBus
import `in`.alzuhraacademy.portal.core.security.SecureTokenStore
import `in`.alzuhraacademy.portal.data.local.AlZuhraDatabase
import `in`.alzuhraacademy.portal.data.local.MediaDiskCache
import `in`.alzuhraacademy.portal.data.local.PreferencesStore
import `in`.alzuhraacademy.portal.data.remote.ChatApiService
import `in`.alzuhraacademy.portal.data.repository.AdminRepository
import `in`.alzuhraacademy.portal.data.repository.AudioPlaybackController
import `in`.alzuhraacademy.portal.data.repository.AuthRepository
import `in`.alzuhraacademy.portal.data.repository.ChatRepository
import `in`.alzuhraacademy.portal.data.repository.MediaRepository
import `in`.alzuhraacademy.portal.data.repository.StoryRepository
import `in`.alzuhraacademy.portal.push.NotificationHelper
import `in`.alzuhraacademy.portal.push.PushTokenManager
import okhttp3.OkHttpClient

class AppContainer(application: Application) {
    val routePolicy: RoutePolicy = RoutePolicy.fromAssets(application)
    val secureTokenStore: SecureTokenStore = SecureTokenStore(application)
    val sessionEventBus: SessionEventBus = SessionEventBus()
    val preferencesStore: PreferencesStore = PreferencesStore(application)
    val database: AlZuhraDatabase = AlZuhraDatabase.create(application)
    val mediaDiskCache: MediaDiskCache = MediaDiskCache(
        context = application,
        mediaCacheDao = database.mediaCacheDao(),
        messageDao = database.messageDao()
    )
    val okHttpClient: OkHttpClient = NetworkModule.createOkHttpClient(
        tokenProvider = secureTokenStore,
        sessionEventBus = sessionEventBus
    )
    val apiService: ChatApiService = NetworkModule.createChatApiService(
        okHttpClient = okHttpClient
    )
    val pushTokenManager: PushTokenManager = PushTokenManager(
        context = application,
        apiService = apiService,
        preferencesStore = preferencesStore
    )
    val authRepository: AuthRepository = AuthRepository(
        apiService = apiService,
        secureTokenStore = secureTokenStore,
        database = database,
        mediaDiskCache = mediaDiskCache,
        preferencesStore = preferencesStore,
        pushTokenManager = pushTokenManager
    )
    val chatRepository: ChatRepository = ChatRepository(
        context = application,
        apiService = apiService,
        database = database
    )
    val storyRepository: StoryRepository = StoryRepository(
        context = application,
        apiService = apiService
    )
    val mediaRepository: MediaRepository = MediaRepository(
        context = application,
        okHttpClient = okHttpClient,
        mediaDiskCache = mediaDiskCache
    )
    val adminRepository: AdminRepository = AdminRepository(
        apiService = apiService
    )
    val audioPlaybackController: AudioPlaybackController = AudioPlaybackController(application)
}

class AlZuhraApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(container.okHttpClient)
            .crossfade(true)
            .build()
    }
}
