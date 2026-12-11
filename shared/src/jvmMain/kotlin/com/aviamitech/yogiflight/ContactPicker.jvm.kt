package com.aviamitech.yogiflight

import androidx.compose.runtime.Composable

/** The PC build exists only to run the shared tests, so it has no contacts to choose from. */
@Composable
actual fun rememberContactPicker(onPicked: (PickedContact?) -> Unit): () -> Boolean = { false }
