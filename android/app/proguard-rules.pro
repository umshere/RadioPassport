# Elsewhere Android R8 / ProGuard keep rules

# Keep data models and kotlinx.serialization generated serializers
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class com.elsewheremusic.app.data.** { *; }
-keep class com.elsewheremusic.app.data.** { *; }

-keepclassmembers class kotlinx.serialization.json.** { *; }
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-dontwarn kotlinx.serialization.**

# AndroidX Media3 (ExoPlayer, HLS, Session)
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Google Cast OptionsProvider
-keep class com.elsewheremusic.app.audio.ElsewhereCastOptionsProvider { *; }

# Coil / Coroutines / Guava ListenableFuture warnings
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
