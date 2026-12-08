package io.nega.biniam.filaplayer.model

enum class PlayerOrientation(val title: String) {
    Free("Free (Sensor)"),
    Video("Match Video Aspect"),
    Portrait("Portrait"),
    Landscape("Landscape")
}

enum class BackgroundPlaybackMode(val title: String) {
    Always("Always"),
    AudioOnly("Audio Only"),
    VideoOnly("Video Only"),
    Never("Never")
}

enum class VideoAspect(val title: String) {
    Crop("Crop to Fill"),
    Fit("Fit Screen"),
    Stretch("Stretch")
}

enum class SingleActionGesture(val title: String) {
    None("None"),
    Seek("Seek (Fast Forward/Rewind)"),
    PlayPause("Play / Pause")
}

enum class LoopMode {
    NORMAL,
    REPEAT_ONE,
    SHUFFLE
}

enum class DragAction {
    NONE,
    VOLUME,
    BRIGHTNESS,
    SEEK
}

enum class Decoder(val title: String, val value: String) {
    AutoCopy("Auto", "auto-copy"),
    Auto("Auto", "auto"),
    SW("SW", "no"),
    HW("HW", "mediacodec-copy"),
    HWPlus("HW+", "mediacodec");

    companion object {
        fun getDecoderFromValue(value: String): Decoder =
            entries.firstOrNull { it.value == value } ?: Auto
    }
}