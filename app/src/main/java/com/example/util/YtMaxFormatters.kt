package com.example.util

import android.net.Uri
import java.util.Locale
import kotlin.math.abs

object YtMaxFormatters {

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0L) return "0:00"
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hrs > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%d:%02d", mins, secs)
        }
    }

    fun formatMillis(ms: Long): String {
        return formatDuration((ms.coerceAtLeast(0L)) / 1000L)
    }

    fun formatCount(count: Long): String {
        if (count < 0) return ""
        return when {
            count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", count / 1_000_000_000.0)
            count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
            count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
            else -> count.toString()
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unlimited"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun extractVideoId(urlOrId: String): String {
        val trimmed = urlOrId.trim()
        if (trimmed.length == 11 && !trimmed.contains("/") && !trimmed.contains(".")) {
            return trimmed
        }
        return runCatching {
            val uri = Uri.parse(trimmed)
            val segments = uri.pathSegments
            val candidate = when {
                uri.host?.contains("youtu.be", ignoreCase = true) == true -> uri.lastPathSegment
                segments.contains("shorts") -> segments.getOrNull(segments.indexOf("shorts") + 1)
                segments.contains("embed") -> segments.getOrNull(segments.indexOf("embed") + 1)
                segments.contains("live") -> segments.getOrNull(segments.indexOf("live") + 1)
                segments.contains("v") -> segments.getOrNull(segments.indexOf("v") + 1)
                else -> uri.getQueryParameter("v")
            }
            candidate?.takeIf { it.isNotBlank() } ?: trimmed
        }.getOrDefault(trimmed)
    }

    fun canonicalWatchUrl(videoIdOrUrl: String): String {
        val id = extractVideoId(videoIdOrUrl)
        return if (id.length == 11 && !id.contains("://")) {
            "https://www.youtube.com/watch?v=$id"
        } else {
            videoIdOrUrl
        }
    }

    fun buildCacheKey(videoId: String, itag: Int, streamType: String): String {
        return "${videoId}_itag${itag}_${streamType}"
    }

    /**
     * Parses timestamp links in video descriptions like 1:23 or 01:02:03 to milliseconds.
     */
    fun parseTimestampToMs(text: String): Long? {
        val parts = text.trim().split(":")
        return when (parts.size) {
            2 -> {
                val m = parts[0].toLongOrNull() ?: return null
                val s = parts[1].toLongOrNull() ?: return null
                (m * 60L + s) * 1000L
            }
            3 -> {
                val h = parts[0].toLongOrNull() ?: return null
                val m = parts[1].toLongOrNull() ?: return null
                val s = parts[2].toLongOrNull() ?: return null
                (h * 3600L + m * 60L + s) * 1000L
            }
            else -> null
        }
    }

    fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80).ifBlank { "ytmax_media_${abs(name.hashCode())}" }
    }
}
