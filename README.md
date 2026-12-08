# FilaPlayer 🎬

[![Platform](https://img.shields.io/badge/Platform-Android-green.svg)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-1.9.25-blue.svg)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material3-purple.svg)](https://developer.android.com/jetpack/compose)
[![Engine](https://img.shields.io/badge/Engine-libmpv%20v0.1.2-orange.svg)](https://mpv.io)
[![License](https://img.shields.io/badge/License-MIT-lightgrey.svg)](LICENSE)

A high-performance, modular video player library for Android powered by **libmpv** and built natively for **Jetpack Compose**. Designed for seamless integration into any team project with pluggable media interception, gesture controls, background audio playback, Picture-in-Picture (PiP), and an in-app docking MiniPlayer.

---

## ✨ Features

- ⚡ **libmpv Core Engine**: Hardware-accelerated decoding (`vo=gpu`, `hwdec=auto-copy`) with support for virtually all video containers, audio codecs, and network/local streams.
- 🎛️ **Modern Gesture Suite**:
  - Vertical swipe on the right edge for volume with liquid HUD pill animation.
  - Vertical swipe on the left edge for screen brightness.
  - Horizontal drag scrubbing with live timestamp preview.
  - Double-tap on screen edges to skip forward/backward with animated chevron indicators.
- 🧩 **Pluggable Media Interceptors**: Intercept media before playback to decrypt on-the-fly (AES, custom DRM), inject authorization headers, or pre-buffer without coupling your business logic to the player.
- 🪟 **Picture-in-Picture (PiP)**: Native Android PiP mode with play/pause action buttons.
- 🎧 **Background Audio Service**: MediaSession-compatible foreground service with media control notifications.
- 📱 **In-App MiniPlayer**: Dockable Compose bottom widget with real-time progress indicator, play/pause, and dismiss actions.
- 🎨 **Glassmorphism UI**: High-speed, GPU-accelerated frosted glass controls and localized vignettes.
- 🔁 **Playback Controls**: Variable speed (0.5x – 2.0x), aspect ratio cycling (Fit, Crop, Stretch), and A-B section looping.

---

## 📦 Installation

### Option 1: JitPack

1. In your project's `settings.gradle`:
```groovy
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url 'https://jitpack.io' }
    }
}
```

2. In your app's `build.gradle`:
```groovy
dependencies {
    implementation 'com.github.Fila-Dev-Team:filaplayer:1.0.0'
}
```

### Option 2: Project Module / Git Submodule

If included directly in your repository as a subproject:
```groovy
dependencies {
    implementation project(':filaplayer')
}
```

---

## 🚀 Quick Start

### 1. Launching Fullscreen Playback

Create a playlist of `PlayerMediaItem`s and launch `FilaPlayerActivity`:

```kotlin
import io.nega.biniam.filaplayer.model.PlayerMediaItem
import io.nega.biniam.filaplayer.ui.FilaPlayerActivity

val playlist = listOf(
    PlayerMediaItem(
        uri = Uri.parse("https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"),
        title = "Big Buck Bunny"
    ),
    PlayerMediaItem(
        uri = Uri.fromFile(File(localVideoPath)),
        title = "Local Highlights",
        extraParams = mapOf("custom_id" to "12345")
    )
)

// Launch player at index 0
val intent = FilaPlayerActivity.createIntent(context, playlist, startIndex = 0)
context.startActivity(intent)
```

---

### 2. Docking the In-App MiniPlayer

Embed `InAppMiniPlayer` into your root `Scaffold` or bottom navigation overlay:

```kotlin
import io.nega.biniam.filaplayer.controller.InAppMiniPlayer
import io.nega.biniam.filaplayer.controller.MiniPlayerManager
import io.nega.biniam.filaplayer.ui.FilaPlayerActivity

@Composable
fun MainScreen(miniPlayerManager: MiniPlayerManager = MiniPlayerManager.default) {
    val showMiniPlayer by miniPlayerManager.showMiniPlayer.collectAsState()
    val context = LocalContext.current

    Box(modifier = Modifier.fillMaxSize()) {
        // Your screen content...

        // Floating MiniPlayer above navigation bar
        if (showMiniPlayer) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            ) {
                InAppMiniPlayer(
                    miniPlayerManager = miniPlayerManager,
                    context = context,
                    onExpand = {
                        val intent = Intent(context, FilaPlayerActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                        }
                        context.startActivity(intent)
                    }
                )
            }
        }
    }
}
```

---

### 3. Custom Media Interceptors (e.g., Encryption / DRM)

If your app serves encrypted files (e.g., AES partial decryption), implement `MediaSourceInterceptor` and register it on application startup:

```kotlin
import io.nega.biniam.filaplayer.interceptor.MediaSourceInterceptor
import io.nega.biniam.filaplayer.interceptor.MediaSourceInterceptorRegistry
import io.nega.biniam.filaplayer.interceptor.ResolvedMedia
import io.nega.biniam.filaplayer.model.PlayerMediaItem

class CustomDecryptionInterceptor : MediaSourceInterceptor {
    override suspend fun resolveMedia(item: PlayerMediaItem, context: Context): ResolvedMedia {
        val encryptionKey = item.extraParams["key"]
        
        // Return raw URI if unencrypted
        if (encryptionKey.isNullOrBlank()) {
            return ResolvedMedia(playbackUri = item.uri)
        }

        // Decrypt on-the-fly into a temporary cache file
        val tempFile = File(context.cacheDir, "decrypted_${System.currentTimeMillis()}.mp4")
        decryptFile(File(item.uri.path!!), tempFile, encryptionKey)

        return ResolvedMedia(
            playbackUri = Uri.fromFile(tempFile),
            mediaPath = tempFile.absolutePath,
            onRelease = {
                // Automatically invoked by FilaPlayerActivity when the track finishes or changes
                tempFile.delete()
            }
        )
    }
}

// In your Application class:
class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        MediaSourceInterceptorRegistry.interceptor = CustomDecryptionInterceptor()
    }
}
```

---

## ⚙️ Player Preferences

Access user preferences reactively via `FilaPlayerPreferences`:

```kotlin
val preferences = FilaPlayerPreferences(context)

// Modify preferences programmatically or bind to UI switches:
preferences.useExternalPlayer.set(true)
preferences.volumeGesture.set(true)
preferences.brightnessGesture.set(true)
preferences.enableGlassPlayerControls.set(true)

// Read reactive states inside Jetpack Compose:
@Composable
fun SettingsContent(preferences: FilaPlayerPreferences) {
    val isGlassEnabled by preferences.enableGlassPlayerControls.collectAsState()
    
    Switch(
        checked = isGlassEnabled,
        onCheckedChange = { preferences.enableGlassPlayerControls.set(it) }
    )
}
```

---

## 🛡️ ProGuard Rules

The library includes consumer ProGuard rules (`consumer-rules.pro`) that automatically prevent libmpv and MediaSession from being obfuscated:

```proguard
-keep class dev.jdtech.mpv.** { *; }
-keep interface dev.jdtech.mpv.** { *; }
-keep class io.nega.biniam.filaplayer.engine.** { *; }
-keep class androidx.media.** { *; }
-keep class android.support.v4.media.** { *; }
```

---

## 📄 License

```text
Copyright (c) 2026 Biniam Nega & FILA Sports Team

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.
```