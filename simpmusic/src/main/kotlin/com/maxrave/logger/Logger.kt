/*
 * SimpMusic - https://github.com/maxrave-dev/SimpMusic
 * Copyright (C) 2023-present maxrave-dev and contributors
 * Licensed under GPLv3 (see LICENSE_SIMPMUSIC).
 */

package com.maxrave.logger

import android.util.Log

object Logger {
    fun d(tag: String, message: String) {
        runCatching { Log.d(tag, message) }
    }

    fun i(tag: String, message: String) {
        runCatching { Log.i(tag, message) }
    }

    fun w(tag: String, message: String) {
        runCatching { Log.w(tag, message) }
    }

    fun e(tag: String, message: String, e: Throwable? = null) {
        runCatching {
            if (e != null) Log.e(tag, message, e) else Log.e(tag, message)
        }
    }
}

enum class LogLevel {
    DEBUG,
    INFO,
    WARN,
    ERROR,
}
