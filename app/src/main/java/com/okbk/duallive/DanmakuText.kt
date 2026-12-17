package com.okbk.duallive

private const val MAX_DANMAKU_CODE_POINTS = 4096
private val lineBreak = Regex("\r\n|[\r\n\u0085\u2028\u2029]")

internal fun String.toDanmakuText(): String {
    // Bound work before replacing line breaks, without splitting a surrogate pair.
    val bounded = if (length <= MAX_DANMAKU_CODE_POINTS) this else {
        var end = 0
        var remaining = MAX_DANMAKU_CODE_POINTS
        while (end < length && remaining-- > 0) {
            end += Character.charCount(codePointAt(end))
        }
        substring(0, end)
    }
    return lineBreak.replace(bounded, " ")
}
