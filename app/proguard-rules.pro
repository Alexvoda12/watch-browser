# GeckoView's native code calls back into these classes by name. The AAR
# consumer rules only keep the public geckoview API and annotated JNI
# targets; keeping all of org.mozilla.* prevents R8 from stripping an
# internal class that libxul.so looks up at runtime.
-keep class org.mozilla.** { *; }

# Keep Room generated implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class * { @androidx.room.* <methods>; }

# WebView JavaScript interface is intentionally not used.
-dontwarn org.jetbrains.annotations.**

# geckoview-exoplayer2 is excluded from the APK to save space; GeckoView still
# references its HLS/media classes. They are only needed for HLS playback.
-dontwarn org.mozilla.thirdparty.com.google.android.exoplayer2.**
-dontwarn org.mozilla.gecko.media.**

# snakeyaml (a GeckoView dependency) references desktop java.beans classes.
-dontwarn java.beans.**
