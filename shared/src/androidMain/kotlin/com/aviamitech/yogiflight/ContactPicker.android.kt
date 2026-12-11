package com.aviamitech.yogiflight

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Reads the name and number behind the address the contact chooser returned. */
private fun readContact(context: Context, uri: Uri): PickedContact? = runCatching {
    val columns = arrayOf(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER,
    )
    context.contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst()) return@use null
        val phone = cursor.getString(1)?.trim().orEmpty()
        if (phone.isEmpty()) null else PickedContact(cursor.getString(0)?.trim().orEmpty(), phone)
    }
}.getOrNull()

@Composable
actual fun rememberContactPicker(onPicked: (PickedContact?) -> Unit): () -> Boolean {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) onPicked(readContact(context, uri))
    }
    return remember(launcher) {
        {
            try {
                launcher.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
                true
            } catch (e: ActivityNotFoundException) {
                false
            }
        }
    }
}
