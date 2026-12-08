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