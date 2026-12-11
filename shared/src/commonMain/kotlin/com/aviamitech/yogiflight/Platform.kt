package com.aviamitech.yogiflight

/** The few things each phone has to do in its own way. Android and iPhone each supply one of these. */
interface Platform {
    /** Whether the phone is set to show times as 14:30 rather than 2:30 PM. */
    val use24h: Boolean

    /** The saved app state as text, or null on first run. */
    fun loadState(): String?

    fun saveState(json: String)

    /**
     * Opens the phone's messaging app with [text] and the recipients filled in; the traveller taps Send.
     * Returns false when no messaging app could be opened.
     */
    fun composeMessage(phones: List<String>, text: String): Boolean
}
