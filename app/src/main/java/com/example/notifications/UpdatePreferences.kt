package com.example.notifications

import android.content.Context
import android.content.SharedPreferences

object UpdatePreferences {
    private const val PREFS_NAME = "dreadwater_update_prefs"
    private const val KEY_LAST_KNOWN_SIGNATURE = "last_known_index_signature"
    private const val KEY_LAST_NOTIFIED_SIGNATURE = "last_notified_index_signature"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getLastKnownSignature(context: Context): String? =
        prefs(context).getString(KEY_LAST_KNOWN_SIGNATURE, null)

    fun setLastKnownSignature(context: Context, signature: String) {
        prefs(context).edit()
            .putString(KEY_LAST_KNOWN_SIGNATURE, signature)
            .putString(KEY_LAST_NOTIFIED_SIGNATURE, signature)
            .apply()
    }

    fun getLastNotifiedSignature(context: Context): String? =
        prefs(context).getString(KEY_LAST_NOTIFIED_SIGNATURE, null)

    fun setLastNotifiedSignature(context: Context, signature: String) {
        prefs(context).edit()
            .putString(KEY_LAST_NOTIFIED_SIGNATURE, signature)
            .apply()
    }
}
