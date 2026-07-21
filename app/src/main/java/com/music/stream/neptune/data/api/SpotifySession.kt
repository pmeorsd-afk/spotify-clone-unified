package com.music.stream.neptune.data.api

import android.content.Context
import android.content.SharedPreferences

object SpotifySession {
    private const val PREF_NAME = "spotify_session"
    private const val KEY_SP_DC = "sp_dc"
    private const val KEY_SP_KEY = "sp_key"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getSpDc(context: Context): String? = prefs(context).getString(KEY_SP_DC, null)
    fun getSpKey(context: Context): String? = prefs(context).getString(KEY_SP_KEY, null)

    fun save(context: Context, spDc: String, spKey: String = "") {
        prefs(context).edit()
            .putString(KEY_SP_DC, spDc)
            .putString(KEY_SP_KEY, spKey)
            .apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }

    fun isLoggedIn(context: Context): Boolean = !getSpDc(context).isNullOrBlank()
}
