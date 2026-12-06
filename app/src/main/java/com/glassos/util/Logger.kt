package com.glassos.util

import android.util.Log
import com.example.BuildConfig

object Logger {
    private const val TAG = "GlassOS"

    fun d(area: String, message: String) {
        if (BuildConfig.DEBUG) {
            Log.d("$TAG/$area", redact(message))
        }
    }

    fun i(area: String, message: String) {
        Log.i("$TAG/$area", redact(message))
    }

    fun w(area: String, message: String, throwable: Throwable? = null) {
        Log.w("$TAG/$area", redact(message), throwable)
    }

    fun e(area: String, message: String, throwable: Throwable? = null) {
        Log.e("$TAG/$area", redact(message), throwable)
    }

    fun redact(raw: String): String {
        return raw
            .replace(Regex("(client_id|key|Authorization|Bearer)\\s*[:=]\\s*[^\\s,&]+", RegexOption.IGNORE_CASE), "$1=[REDACTED]")
    }
}
