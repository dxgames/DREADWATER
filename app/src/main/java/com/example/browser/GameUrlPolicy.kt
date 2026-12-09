package com.example.browser

import android.net.Uri

object GameUrlPolicy {
    const val TARGET_URL = "https://dxgames.github.io/DREADWATER/"
    private const val ALLOWED_HOST = "dxgames.github.io"
    private const val ALLOWED_PATH_PREFIX = "/dreadwater"

    val NO_CACHE_HEADERS: Map<String, String> = mapOf(
        "Cache-Control" to "no-cache, no-store, must-revalidate",
        "Pragma" to "no-cache",
        "Expires" to "0",
    )

    fun isAllowedNavigation(uri: Uri?): Boolean {
        if (uri == null) return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "https") return false
        val host = uri.host?.lowercase() ?: return false
        if (host != ALLOWED_HOST) return false
        val normalizedPath = (uri.path ?: "").lowercase().trimEnd('/')
        return normalizedPath == ALLOWED_PATH_PREFIX ||
            normalizedPath.startsWith("$ALLOWED_PATH_PREFIX/")
    }

    fun isAllowedUrlString(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return isAllowedNavigation(Uri.parse(url))
    }

    val VIBRATION_POLYFILL_JS = """
        (function() {
          if (window.__dreadwaterHapticsPatched) return;
          window.__dreadwaterHapticsPatched = true;
          var nativeVibrate = navigator.vibrate ? navigator.vibrate.bind(navigator) : null;
          navigator.vibrate = function(pattern) {
            try {
              if (typeof pattern === 'number') {
                if (pattern <= 0) {
                  window.DreadwaterHaptics.cancel();
                } else {
                  window.DreadwaterHaptics.vibrate(Math.round(pattern));
                }
                return true;
              } else if (Array.isArray(pattern)) {
                if (pattern.length === 0) {
                  window.DreadwaterHaptics.cancel();
                  return true;
                }
                var sanitized = [];
                for (var i = 0; i < pattern.length; i++) {
                  sanitized.push(Math.max(0, Math.round(Number(pattern[i]) || 0)));
                }
                window.DreadwaterHaptics.vibratePattern(sanitized.join(','));
                return true;
              }
            } catch (err) {
              if (nativeVibrate) return nativeVibrate(pattern);
            }
            return false;
          };
        })();
    """.trimIndent()
}
