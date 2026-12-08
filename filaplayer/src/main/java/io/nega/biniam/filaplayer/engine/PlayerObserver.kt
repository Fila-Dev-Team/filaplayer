package io.nega.biniam.filaplayer.engine

import dev.jdtech.mpv.MPVLib

class PlayerObserver(
    private val onPropertyChangeBool: (String, Boolean) -> Unit = { _, _ -> },
    private val onPropertyChangeLong: (String, Long) -> Unit = { _, _ -> },
    private val onPropertyChangeDouble: (String, Double) -> Unit = { _, _ -> },
    private val onPropertyChangeString: (String, String) -> Unit = { _, _ -> },
    private val onEventReceived: (Int) -> Unit = {}
) : MPVLib.EventObserver {

    override fun eventProperty(property: String, value: Boolean) {
        onPropertyChangeBool(property, value)
    }

    override fun eventProperty(property: String, value: Long) {
        onPropertyChangeLong(property, value)
    }

    override fun eventProperty(property: String, value: Double) {
        onPropertyChangeDouble(property, value)
    }

    override fun eventProperty(property: String, value: String) {
        onPropertyChangeString(property, value)
    }

    override fun eventProperty(property: String) {}

    override fun event(eventId: Int) {
        onEventReceived(eventId)
    }
}