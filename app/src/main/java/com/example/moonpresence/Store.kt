package com.example.moonpresence

import android.content.Context
import android.content.SharedPreferences

object Store {
    fun prefs(c: Context): SharedPreferences = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    private fun b(p: SharedPreferences, k: String) =
        (p.getString(k, "") ?: "").toByteArray(Charsets.UTF_8)

    /** Gửi presence theo cấu hình đã lưu. */
    fun applyPresence(p: SharedPreferences) {
        Native.nativeSetPresence(
            b(p, "name"), b(p, "details"), b(p, "state"), b(p, "btnLabel"), b(p, "btnUrl"),
            p.getBoolean("timer", true), p.getLong("startEpoch", 0L)
        )
    }
}
