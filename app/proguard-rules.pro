# Al Zuhra Academy Portal R8 / ProGuard Keep Rules

# Keep WebView JavaScript Interface bridges
-keepclassmembers class in.alzuhraacademy.portal.ui.webview.AlZuhraDownloadBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class in.alzuhraacademy.portal.ui.webview.AlZuhraPushBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes *Annotation*

# Keep Moshi DTOs and generated adapters
-keep class in.alzuhraacademy.portal.data.remote.dto.** { *; }
-keep class com.squareup.moshi.** { *; }
-keepclassmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}

# Keep Retrofit service interfaces and method signatures
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep class in.alzuhraacademy.portal.data.remote.ChatApiService { *; }

# Keep Room entities and DAOs
-keep class in.alzuhraacademy.portal.data.local.entity.** { *; }
-keep class in.alzuhraacademy.portal.data.local.AlZuhraDatabase_Impl { *; }

# Keep Firebase Messaging Service and WorkManager Workers
-keep class in.alzuhraacademy.portal.push.AlZuhraMessagingService { *; }
-keep class in.alzuhraacademy.portal.data.worker.** { *; }
