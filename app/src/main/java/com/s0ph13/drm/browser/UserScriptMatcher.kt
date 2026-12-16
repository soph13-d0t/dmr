package com.s0ph13.drm.browser

/** Matches a page URL against a simple glob pattern such as `https://example.com/`. */
object UserScriptMatcher {
    fun matches(pattern: String, url: String): Boolean {
        val trimmed = pattern.trim()
        if (trimmed.isEmpty()) return false
        val regex = buildString {
            append('^')
            trimmed.forEach { char ->
                when (char) {
                    '*' -> append(".*")
                    '?' -> append('.')
                    else -> append(Regex.escape(char.toString()))
                }
            }
            append('$')
        }
        return runCatching { Regex(regex, RegexOption.IGNORE_CASE).matches(url) }
            .getOrDefault(false)
    }
}
