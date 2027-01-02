package com.aurora.notes.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration

data class DetectedUrlRange(
    val start: Int,
    val end: Int,
    val rawText: String,
    val normalizedUrl: String
)

object LinkHelper {

    const val URL_ANNOTATION_TAG = "AURORA_CLICKABLE_URL"
    val LinkPurpleColor = Color(0xFF9B51E0)

    private val urlRegex = Regex(
        pattern = """((?:https?://|www\.)[^\s<>"']+)""",
        option = RegexOption.IGNORE_CASE
    )

    private fun trimTrailingPunctuation(raw: String): String {
        var clean = raw
        while (clean.isNotEmpty()) {
            val last = clean.last()
            if (last in charArrayOf('.', ',', ';', ':', '!', '?', '\'', '"')) {
                clean = clean.dropLast(1)
            } else if (last == ')' && clean.count { it == '(' } < clean.count { it == ')' }) {
                clean = clean.dropLast(1)
            } else if (last == ']' && clean.count { it == '[' } < clean.count { it == ']' }) {
                clean = clean.dropLast(1)
            } else {
                break
            }
        }
        return clean
    }

    private val explicitSchemeRegex = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")

    fun normalizeBrowserUrl(rawUrl: String): String {
        val sanitized = rawUrl.trim().filter { it.code >= 0x20 && it.code != 0x7F }
        if (sanitized.isEmpty()) return ""
        val hasScheme = explicitSchemeRegex.containsMatchIn(sanitized)
        if (hasScheme &&
            !sanitized.startsWith("http://", ignoreCase = true) &&
            !sanitized.startsWith("https://", ignoreCase = true)
        ) {
            return ""
        }
        val candidate = if (hasScheme) sanitized else "https://$sanitized"
        val parsed = runCatching { Uri.parse(candidate) }.getOrNull() ?: return ""
        val scheme = parsed.scheme?.lowercase().orEmpty()
        if ((scheme != "http" && scheme != "https") || parsed.host.isNullOrBlank()) {
            return ""
        }
        if (!parsed.userInfo.isNullOrEmpty()) {
            return ""
        }
        return candidate
    }

    fun extractLinks(text: String): List<DetectedUrlRange> {
        if (text.length < 4) return emptyList()
        if (!text.contains("http", ignoreCase = true) && !text.contains("www.", ignoreCase = true)) {
            return emptyList()
        }
        val results = ArrayList<DetectedUrlRange>()
        val matches = urlRegex.findAll(text)
        for (match in matches) {
            val rawMatch = match.value
            val cleanUrl = trimTrailingPunctuation(rawMatch)
            if (cleanUrl.length >= 4) {
                val normalized = normalizeBrowserUrl(cleanUrl)
                if (normalized.isNotEmpty()) {
                    val startIdx = match.range.first
                    val endIdx = startIdx + cleanUrl.length
                    results.add(
                        DetectedUrlRange(
                            start = startIdx,
                            end = endIdx,
                            rawText = cleanUrl,
                            normalizedUrl = normalized
                        )
                    )
                }
            }
        }
        return results
    }

    fun buildLinkAnnotatedString(
        text: String,
        linkColor: Color = LinkPurpleColor
    ): AnnotatedString {
        val links = extractLinks(text)
        return buildAnnotatedString {
            append(text)
            for (link in links) {
                val s = link.start.coerceIn(0, text.length)
                val e = link.end.coerceIn(0, text.length)
                if (s < e) {
                    addStyle(
                        style = SpanStyle(
                            color = linkColor,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = TextDecoration.Underline
                        ),
                        start = s,
                        end = e
                    )
                    addStringAnnotation(
                        tag = URL_ANNOTATION_TAG,
                        annotation = link.normalizedUrl,
                        start = s,
                        end = e
                    )
                }
            }
        }
    }

    /**
     * Returns the detected link ONLY when [position] lands strictly inside the rendered
     * bounding box of one of that link's non-whitespace characters (zero expansion padding).
     */
    fun findLinkAtStrictPosition(
        position: Offset,
        links: List<DetectedUrlRange>,
        layout: TextLayoutResult,
        textLength: Int,
        baseOffset: Int = 0
    ): DetectedUrlRange? {
        if (links.isEmpty() || textLength <= 0 || layout.lineCount == 0) return null
        val layoutTextLen = layout.layoutInput.text.length
        val maxIdx = minOf(textLength, layoutTextLen)
        if (maxIdx <= 0) return null
        val text = layout.layoutInput.text.text
        for (link in links) {
            val localStart = (link.start - baseOffset).coerceIn(0, maxIdx)
            val localEnd = (link.end - baseOffset).coerceIn(0, maxIdx)
            if (localStart >= localEnd) continue
            for (i in localStart until localEnd) {
                val ch = text[i]
                if (ch.isWhitespace()) continue
                val box = try {
                    layout.getBoundingBox(i)
                } catch (_: Exception) {
                    continue
                }
                if (box.right > box.left && box.bottom > box.top &&
                    position.x >= box.left && position.x <= box.right &&
                    position.y >= box.top && position.y <= box.bottom
                ) {
                    return link
                }
            }
        }
        return null
    }

    /**
     * Opens the given URL in the user's Android default set browser.
     */
    fun openUrlInDefaultBrowser(context: Context, rawUrl: String) {
        val normalizedUrl = normalizeBrowserUrl(rawUrl)
        if (normalizedUrl.isEmpty()) return
        try {
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(normalizedUrl)).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(browserIntent)
        } catch (_: Exception) {
            Toast.makeText(
                context,
                "No default browser found to open $normalizedUrl",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
