package com.novaai.core.util

object Time {
    fun nowMillis(): Long = System.currentTimeMillis()

    /** Compact relative/absolute timestamp for the agent activity log. */
    fun stamp(millis: Long = nowMillis()): String {
        val t = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
        return t.format(java.util.Date(millis))
    }
}
