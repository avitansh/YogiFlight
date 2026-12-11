package com.aviamitech.yogiflight

import androidx.compose.runtime.Composable

/** A name and number chosen from the phone's contacts. */
data class PickedContact(val name: String, val phone: String)

/**
 * Gives a function that opens the phone's own contact chooser. The phone hands back only the number
 * chosen, so the app needs no permission to read contacts.
 *
 * [onPicked] gets the choice, or null when it had no number; it is not called if the chooser is closed.
 * The function returns false when the phone has no chooser to open.
 */
@Composable
expect fun rememberContactPicker(onPicked: (PickedContact?) -> Unit): () -> Boolean
