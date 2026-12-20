package com.hamdy.fileorganizer.core

import android.content.Context

/**
 * Minimal crash recorder (v2, kept deliberately tiny): the old app "exited
 * by itself" with no trace, so v2 records the last uncaught error to
 * SharedPreferences and shows it as a plain note on the next launch instead
 * of dying silently. Processing errors are additionally caught per-file in
 * the view model and shown on screen.
 */
object CrashNote {

    private const val PREFS = "crash_note"
    private const val KEY = "last_error"

    @Volatile private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY, "${error.javaClass.simpleName}: ${error.message ?: ""}")
                    .commit()
            } catch (ignored: Exception) { }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }
}
