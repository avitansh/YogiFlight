package com.aviamitech.yogiflight

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import java.io.File

/** Android's way of doing the few things that differ between phones. */
class AndroidPlatform(context: Context) : Platform {
    private val app = context.applicationContext
    private val file = File(app.filesDir, "state.json")

    override val use24h: Boolean get() = DateFormat.is24HourFormat(app)

    override fun loadState(): String? = runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull()

    override fun saveState(json: String) {
        // Written to a temporary file first, so a crash part-way cannot leave a broken file behind.
        runCatching {
            val temp = File(file.parentFile, file.name + ".tmp")
            temp.writeText(json)
            if (!temp.renameTo(file)) {
                file.delete()
                temp.renameTo(file)
            }
        }
    }

    override fun composeMessage(phones: List<String>, text: String): Boolean = try {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + phones.joinToString(";")))
            .putExtra("sms_body", text)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}
