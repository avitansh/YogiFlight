package com.aviamitech.yogiflight

import io.ktor.http.encodeURLParameter
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.Foundation.currentLocale
import platform.UIKit.UIApplication

/**
 * iPhone's way of doing the few things that differ between phones.
 * Written on Windows, where iPhone code cannot be compiled: first build and test this on a Mac.
 */
class IosPlatform : Platform {
    private val defaults = NSUserDefaults.standardUserDefaults

    override val use24h: Boolean
        get() {
            // "j" asks for the hour in the user's preferred style; an "a" in the answer means AM/PM is used.
            val format = NSDateFormatter.dateFormatFromTemplate("j", options = 0u, locale = NSLocale.currentLocale)
            return format?.contains("a") == false
        }

    override fun loadState(): String? = defaults.stringForKey(STATE_KEY)

    override fun saveState(json: String) {
        defaults.setObject(json, forKey = STATE_KEY)
    }

    override fun composeMessage(phones: List<String>, text: String): Boolean {
        val addresses = phones.joinToString(",") { it.encodeURLParameter() }
        val url = NSURL.URLWithString("sms:/open?addresses=$addresses&body=${text.encodeURLParameter()}") ?: return false
        UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
        return true
    }

    private companion object {
        const val STATE_KEY = "state"
    }
}
