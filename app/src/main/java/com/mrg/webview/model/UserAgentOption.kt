package com.mrg.webview.model

enum class UserAgentMode(val id: Int, val label: String) {
    DEFAULT(0, "Bawaan HP (Android)"),
    DESKTOP(1, "Desktop (Chrome Windows)"),
    IPHONE(2, "iPhone (Safari)"),
    CUSTOM(3, "Kustom…");

    companion object {
        const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        const val IPHONE_UA =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) " +
                "AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 " +
                "Mobile/15E148 Safari/604.1"

        fun fromId(id: Int): UserAgentMode = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
