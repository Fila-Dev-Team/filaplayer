# Keep libmpv JNI bindings and observers
-keep class dev.jdtech.mpv.** { *; }
-keep interface dev.jdtech.mpv.** { *; }

# Keep player engine components
-keep class io.nega.filaplayer.engine.** { *; }

# Keep MediaSession and notification classes
-keep class androidx.media.** { *; }
-keep class android.support.v4.media.** { *; }