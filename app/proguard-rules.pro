# ProGuard / R8 rules for TV Player for iBroadcast (Release)
-keepattributes *Annotation*

# Keep our playback service & activity referenced from AndroidManifest.xml
-keep class com.ibroadcast.firetv.MainActivity { *; }
-keep class com.ibroadcast.firetv.playback.PlaybackService { *; }

# Keep projectM JNI bridge classes
-keep class nl.neerdael.projectm.** { *; }

# Suppress harmless optional platform warnings from OkHttp / Conscrypt / Kotlin
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn java.lang.invoke.**
