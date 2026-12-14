package com.example.data.innertube

import android.util.Log
import com.metrolist.innertubex.InnerTubeLogEvent
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.innertubex.InnerTubeLogger

/**
 * Redacts all sensitive fields (raw stream URLs, PO-tokens, cookies, SAPISID, signatures)
 * before emitting any diagnostic log line.
 */
class RedactingInnerTubeLogger(
    private val enabled: Boolean = false
) : InnerTubeLogger {

    override fun log(event: InnerTubeLogEvent) {
        if (!enabled) return
        val sanitizedMessage = scrubSensitive(event.message)
        val sanitizedDetails = event.details.entries.joinToString(", ") { (k, v) ->
            val keyLower = k.lowercase()
            if (SENSITIVE_KEYS.any { keyLower.contains(it) }) {
                "$k=[REDACTED]"
            } else {
                "$k=${scrubSensitive(v)}"
            }
        }
        val line = if (sanitizedDetails.isBlank()) {
            "[${event.tag}] $sanitizedMessage"
        } else {
            "[${event.tag}] $sanitizedMessage ($sanitizedDetails)"
        }
        when (event.level) {
            InnerTubeLogLevel.ERROR -> Log.e("MetroplayITX", line)
            InnerTubeLogLevel.WARN -> Log.w("MetroplayITX", line)
            InnerTubeLogLevel.INFO -> Log.i("MetroplayITX", line)
            InnerTubeLogLevel.DEBUG -> Log.d("MetroplayITX", line)
        }
    }

    companion object {
        private val SENSITIVE_KEYS = listOf(
            "cookie", "sapisid", "auth", "potoken", "po_token",
            "signature", "sig", "url", "stream", "token", "header"
        )
        private val URL_REGEX = Regex("https?://[^\\s\"']+")
        private val AUTH_PARAM_REGEX = Regex("(?i)(cookie|sapisid|pot|po_token|sig|lsig|n|authorization)=[^&\\s]+")

        fun scrubSensitive(input: String): String {
            return input
                .replace(URL_REGEX, "[URL_REDACTED]")
                .replace(AUTH_PARAM_REGEX, "$1=[REDACTED]")
        }
    }
}
