package com.clipbook.app.ui.navigation

enum class ClipBookDestination(
    val route: String,
    val label: String,
) {
    Home("home", "홈"),
    Segments("segments", "저장 구간"),
    Settings("settings", "설정"),
}

object ClipBookRoutes {
    const val Player = "player/{audioSourceId}?segmentId={segmentId}"

    fun player(
        audioSourceId: String,
        segmentId: String? = null,
    ): String {
        val encodedId = encodeNavArg(audioSourceId)
        return if (segmentId.isNullOrBlank()) {
            "player/$encodedId"
        } else {
            "player/$encodedId?segmentId=${encodeNavArg(segmentId)}"
        }
    }

    private fun encodeNavArg(value: String): String {
        return java.net.URLEncoder.encode(value, Charsets.UTF_8.name())
    }

    fun decodeNavArg(value: String): String {
        return java.net.URLDecoder.decode(value, Charsets.UTF_8.name())
    }
}
