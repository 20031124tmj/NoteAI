package com.noteai.app

import android.app.Application
import android.util.Log
import com.noteai.app.data.db.NoteDatabase

class NoteAIApplication : Application() {

    companion object {
        private const val TAG = "NoteAI"
    }

    val database: NoteDatabase by lazy { NoteDatabase.getInstance(this) }

    override fun onCreate() {
        super.onCreate()

        // 设置全局未捕获异常处理器，便于排查崩溃
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e(TAG, "Uncaught exception in thread: ${thread.name}", throwable)
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }
}
