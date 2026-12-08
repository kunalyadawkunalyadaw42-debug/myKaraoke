# Keep Room database & entities
-keep class com.mykaraoke.app.data.db.** { *; }

# Keep android-youtube-player JS bridge
-keepclassmembers class com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayerBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.pierfrancescosoffritti.androidyoutubeplayer.core.player.** { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
