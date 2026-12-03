package com.pocketrescue

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

object CrashLogger {
    private const val FILE_NAME = "last_crash.txt"

    fun install(context: Context) {
        val appContext = context.applicationContext
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val file = File(appContext.filesDir, FILE_NAME)
                file.writeText(
                    "Crash on thread: ${thread.name}\n" +
                    "Time: ${System.currentTimeMillis()}\n\n" +
                    sw.toString()
                )
            } catch (e: Exception) {
                // if even logging fails, don't block the real crash handler
            }
            // Still let the system handle it normally (shows "App stopped")
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    fun readLastCrash(context: Context): String? {
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        return if (file.exists()) file.readText() else null
    }
}
