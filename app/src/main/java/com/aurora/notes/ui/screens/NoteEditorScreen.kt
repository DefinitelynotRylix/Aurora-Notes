package com.aurora.notes.ui.screens

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorReset
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.notes.model.ChecklistItem
import com.aurora.notes.model.InkPage
import com.aurora.notes.model.InkPointBlobCodec
import com.aurora.notes.model.InkStroke
import com.aurora.notes.model.InkUndoAction
import com.aurora.notes.model.Note
import com.aurora.notes.model.NoteImage
import com.aurora.notes.model.NoteType
import com.aurora.notes.model.PageBackground
import com.aurora.notes.model.StrokeTool
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import com.aurora.notes.ui.components.AuroraCheckboxPopBurst
import com.aurora.notes.ui.components.FrostedGlassVariant
import com.aurora.notes.ui.components.HandwritingCanvas
import com.aurora.notes.ui.components.HandwritingToolState
import com.aurora.notes.ui.components.ReminderPickerDialog
import com.aurora.notes.ui.components.ShareNoteDialog
import com.aurora.notes.ui.components.frostedAuroraSurface
import com.aurora.notes.util.ReminderHelper
import com.aurora.notes.util.ReminderStatus
import com.aurora.notes.util.SearchHighlightHelper
import androidx.compose.material.icons.filled.Dashboard
import com.aurora.notes.ui.components.NoteTemplatesDialog
import com.aurora.notes.ui.components.NoteThemeBackdropCanvas
import com.aurora.notes.ui.components.NoteThemeMiniPreview
import com.aurora.notes.ui.components.rememberAuroraAdaptiveLayout
import com.aurora.notes.ui.theme.AURORA_NOTE_TEMPLATES
import com.aurora.notes.ui.theme.AuroraDangerRed
import com.aurora.notes.ui.theme.AuroraRoyalViolet
import com.aurora.notes.ui.theme.LocalAuroraDarkTheme
import com.aurora.notes.ui.theme.LocalAuroraDynamicColors
import com.aurora.notes.ui.theme.NoteCardColor
import com.aurora.notes.ui.theme.NoteHighlightColor
import com.aurora.notes.ui.theme.NoteTemplate
import com.aurora.notes.ui.theme.NoteTheme
import com.aurora.notes.ui.theme.buildNoteTemplate
import com.aurora.notes.util.InkStrokeRenderer
import com.aurora.notes.util.LinkHelper
import com.aurora.notes.util.PrivateStorageManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.min

private const val UNCHECKED_BOX_PREFIX = "☐ "
private const val CHECKED_BOX_PREFIX = "☑ "
private const val BULLET_LINE_PREFIX = "• "
private val NUMBERED_PREFIX_REGEX = Regex("^(\\d{1,4})\\. ")
private val BARE_NUMBERED_PREFIX_REGEX = Regex("^(\\d{1,4})\\.$")

private val CANONICAL_IMG_MARKER_REGEX = Regex("(?<!\\n)(\\[\\[AURORA_IMG:[^\\]]+\\]\\])")
private val CLEAN_BODY_IMG_REGEX = Regex("\\[\\[AURORA_IMG:[^\\]]+\\]\\]")
private val SEGMENT_MARKER_REGEX = Regex("\\n?\\[\\[AURORA_IMG:([^\\]]+)\\]\\]\\n?")

private data class ParsedLinePrefix(
    val hasCheckbox: Boolean,
    val checkboxPrefix: String,
    val hasBullet: Boolean,
    val hasNumbered: Boolean = false,
    val numberValue: Int? = null,
    val numberedPrefix: String = "",
    val cleanBody: String
) {
    val totalPrefixLength: Int
        get() = (if (hasCheckbox) 2 else 0) +
            (if (hasBullet) 2 else if (hasNumbered) numberedPrefix.length else 0)

    val canonicalPrefix: String
        get() = (if (hasCheckbox) checkboxPrefix else "") +
            (if (hasBullet) BULLET_LINE_PREFIX else if (hasNumbered) numberedPrefix else "")
}

private fun parseLinePrefixes(line: String): ParsedLinePrefix {
    if (line.isEmpty()) {
        return ParsedLinePrefix(
            hasCheckbox = false,
            checkboxPrefix = UNCHECKED_BOX_PREFIX,
            hasBullet = false,
            cleanBody = line
        )
    }
    val firstChar = line[0]
    if (firstChar != '☐' && firstChar != '☑' && firstChar != '•' && !firstChar.isDigit()) {
        return ParsedLinePrefix(
            hasCheckbox = false,
            checkboxPrefix = UNCHECKED_BOX_PREFIX,
            hasBullet = false,
            cleanBody = line
        )
    }

    var rem = line
    var hasCheckbox = false
    var checkboxPrefix = UNCHECKED_BOX_PREFIX
    var hasBullet = false
    var hasNumbered = false
    var numberValue: Int? = null
    var numberedPrefix = ""

    repeat(2) {
        when {
            !hasCheckbox && (rem.startsWith(UNCHECKED_BOX_PREFIX) || rem.startsWith(CHECKED_BOX_PREFIX)) -> {
                hasCheckbox = true
                checkboxPrefix = rem.substring(0, 2)
                rem = rem.substring(2)
            }
            !hasCheckbox && (rem.startsWith("☐") || rem.startsWith("☑")) -> {
                hasCheckbox = true
                checkboxPrefix = "${rem[0]} "
                rem = rem.substring(1).removePrefix(" ")
            }
            !hasBullet && !hasNumbered && rem.startsWith(BULLET_LINE_PREFIX) -> {
                hasBullet = true
                rem = rem.substring(2)
            }
            !hasBullet && !hasNumbered && rem.startsWith("•") -> {
                hasBullet = true
                rem = rem.substring(1).removePrefix(" ")
            }
            !hasBullet && !hasNumbered && rem.isNotEmpty() && rem[0].isDigit() -> {
                val match = NUMBERED_PREFIX_REGEX.find(rem)
                if (match != null) {
                    val parsedNum = match.groupValues[1].toIntOrNull()
                    if (parsedNum != null && parsedNum in 1..9999) {
                        hasNumbered = true
                        numberValue = parsedNum
                        numberedPrefix = match.value
                        rem = rem.substring(match.value.length)
                    }
                }
            }
        }
    }
    return ParsedLinePrefix(
        hasCheckbox = hasCheckbox,
        checkboxPrefix = checkboxPrefix,
        hasBullet = hasBullet,
        hasNumbered = hasNumbered,
        numberValue = numberValue,
        numberedPrefix = numberedPrefix,
        cleanBody = rem
    )
}

private fun findLineStart(text: String, offset: Int): Int {
    val safe = offset.coerceIn(0, text.length)
    if (safe == 0) return 0
    val prevNewline = text.lastIndexOf('\n', safe - 1)
    return if (prevNewline == -1) 0 else prevNewline + 1
}

private fun findLineEnd(text: String, lineStart: Int): Int {
    val nextNewline = text.indexOf('\n', lineStart.coerceIn(0, text.length))
    return if (nextNewline == -1) text.length else nextNewline
}

private fun getParsedLineAt(text: String, lineStart: Int): ParsedLinePrefix {
    val safeStart = lineStart.coerceIn(0, text.length)
    val lineEnd = findLineEnd(text, safeStart)
    return parseLinePrefixes(text.substring(safeStart, lineEnd))
}

private fun parseLineOrBareNumberedOnEnter(line: String): ParsedLinePrefix {
    val parsed = parseLinePrefixes(line)
    if (parsed.hasBullet || parsed.hasNumbered) return parsed
    val match = BARE_NUMBERED_PREFIX_REGEX.find(parsed.cleanBody) ?: return parsed
    val num = match.groupValues[1].toIntOrNull() ?: return parsed
    if (num !in 1..9999) return parsed
    return parsed.copy(
        hasNumbered = true,
        numberValue = num,
        numberedPrefix = "$num. ",
        cleanBody = ""
    )
}

private fun hasNonLatinComposingScript(text: String, range: TextRange): Boolean {
    val s = range.min.coerceIn(0, text.length)
    val e = range.max.coerceIn(0, text.length)
    for (i in s until e) {
        val code = text[i].code
        if (code in 0x3040..0x30FF || // Hiragana & Katakana
            code in 0x3100..0x312F || // Bopomofo
            code in 0x3400..0x4DBF || // CJK Unified Ideographs Extension A
            code in 0x4E00..0x9FFF || // CJK Unified Ideographs
            code in 0xAC00..0xD7AF || // Hangul Syllables
            code in 0x1100..0x11FF || // Hangul Jamo
            code in 0x3130..0x318F    // Hangul Compatibility Jamo
        ) {
            return true
        }
    }
    return false
}

private fun shouldClearCompositionForStrikethrough(
    text: String,
    composition: TextRange?,
    spans: List<StyledCharSpan>,
    isStrikethroughActive: Boolean,
    baseOffset: Int = 0
): Boolean {
    if (composition == null || composition.collapsed) return false
    if (hasNonLatinComposingScript(text, composition)) return false
    if (isStrikethroughActive) return true
    val absStart = baseOffset + composition.min
    val absEnd = baseOffset + composition.max
    return spans.any { it.isStrikethrough && it.start < absEnd && it.end > absStart }
}

private fun computePreviousLineNumber(
    text: String,
    lineStart: Int,
    allowBareNumbered: Boolean = false
): Int {
    if (lineStart <= 0) return 0
    val prevLineStart = findLineStart(text, (lineStart - 1).coerceAtLeast(0))
    val prevLineEnd = findLineEnd(text, prevLineStart)
    val prevLine = text.substring(prevLineStart, prevLineEnd)
    val prevParsed = if (allowBareNumbered) {
        parseLineOrBareNumberedOnEnter(prevLine)
    } else {
        parseLinePrefixes(prevLine)
    }
    return if (prevParsed.hasNumbered) (prevParsed.numberValue ?: 0) else 0
}

/**
 * Enforces the -1 rule: on any line that has a checkbox, bullet, or numbered prefix,
 * the cursor/selection cannot enter before the user text start (`lineStart + totalPrefixLength`).
 */
private fun clampSelectionToMinusOneRule(text: String, selection: TextRange): TextRange {
    fun clampOffset(offset: Int): Int {
        val safe = offset.coerceIn(0, text.length)
        val lineStart = findLineStart(text, safe)
        val parsed = getParsedLineAt(text, lineStart)
        val minAllowed = lineStart + parsed.totalPrefixLength
        return if ((parsed.hasCheckbox || parsed.hasBullet || parsed.hasNumbered) && safe < minAllowed) {
            minAllowed.coerceAtMost(text.length)
        } else {
            safe
        }
    }
    return TextRange(clampOffset(selection.start), clampOffset(selection.end))
}

/**
 * Intercepts taps directly on the `☐ ` / `☑ ` checkbox prefix in `PointerEventPass.Initial`
 * before `BasicTextField` consumes the pointer event or clamps the cursor, so tapping any
 * checkbox inside the note editor always checks/unchecks it on the first tap.
 */
private fun Modifier.checkboxPrefixTapDetector(
    enabled: Boolean,
    hitWidthPx: Float,
    getText: () -> String,
    getLayout: () -> TextLayoutResult?,
    onToggleLineCheckbox: (lineStart: Int, parsed: ParsedLinePrefix) -> Unit
): Modifier = if (!enabled) {
    this
} else {
    this.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val layout = getLayout() ?: return@awaitEachGesture
            val text = getText()
            if (text.isEmpty() || layout.lineCount == 0) return@awaitEachGesture

            val tapY = down.position.y
            val lineIdx = layout.getLineForVerticalPosition(tapY).coerceIn(0, layout.lineCount - 1)
            val lineTop = layout.getLineTop(lineIdx) - 8f
            val lineBottom = layout.getLineBottom(lineIdx) + 8f
            if (tapY !in lineTop..lineBottom) return@awaitEachGesture

            val lineStart = layout.getLineStart(lineIdx).coerceIn(0, text.length)
            val parsed = getParsedLineAt(text, lineStart)
            if (!parsed.hasCheckbox) return@awaitEachGesture

            val prefixRightX = try {
                layout.getHorizontalPosition((lineStart + 2).coerceAtMost(text.length), usePrimaryDirection = true)
            } catch (_: Exception) {
                0f
            }
            val maxCheckboxX = maxOf(prefixRightX + 20f, hitWidthPx)
            if (down.position.x !in 0f..maxCheckboxX) return@awaitEachGesture

            down.consume()
            val up = waitForUpOrCancellation(pass = PointerEventPass.Initial)
            if (up != null) {
                up.consume()
                onToggleLineCheckbox(lineStart, parsed)
            }
        }
    }
}

/**
 * Strictly detects taps landing directly inside rendered URL glyph bounding boxes
 * (never on blank space, line endings, or adjacent padding). Ignores drags/scrolls.
 */
private fun Modifier.strictLinkTapDetector(
    enabled: Boolean,
    getLinks: () -> List<com.aurora.notes.util.DetectedUrlRange>,
    getLayout: () -> TextLayoutResult?,
    getTextLength: () -> Int,
    baseOffset: Int = 0,
    onOpenUrl: (String) -> Unit
): Modifier = if (!enabled) {
    this
} else {
    this.pointerInput(baseOffset) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val layout = getLayout() ?: return@awaitEachGesture
            val links = getLinks()
            if (links.isEmpty()) return@awaitEachGesture
            val hitLink = LinkHelper.findLinkAtStrictPosition(
                position = down.position,
                links = links,
                layout = layout,
                textLength = getTextLength(),
                baseOffset = baseOffset
            ) ?: return@awaitEachGesture

            val slop = viewConfiguration.touchSlop
            var movedPastSlop = false
            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if ((change.position - down.position).getDistance() > slop) {
                    movedPastSlop = true
                    break
                }
                if (!change.pressed) {
                    if (!movedPastSlop) {
                        val upHit = LinkHelper.findLinkAtStrictPosition(
                            position = change.position,
                            links = getLinks(),
                            layout = getLayout() ?: layout,
                            textLength = getTextLength(),
                            baseOffset = baseOffset
                        )
                        if (upHit != null && upHit.normalizedUrl == hitLink.normalizedUrl) {
                            change.consume()
                            onOpenUrl(hitLink.normalizedUrl)
                        }
                    }
                    break
                }
            }
        }
    }
}

/**
 * Normalizes line prefixes and handles Enter key continuation when Bullet List and/or Checkbox
 * mode is active so pressing Enter NEVER deletes the bullet or checkbox and continues on every new line
 * until the user disables the button.
 */
private data class NormalizedEditResult(
    val text: String,
    val selection: TextRange,
    val didRemovePrefix: Boolean = false,
    val removedLineHasCheckbox: Boolean = false,
    val removedLineHasBullet: Boolean = false,
    val removedLineHasNumbered: Boolean = false
)

/**
 * Normalizes line prefixes, handles Backspace deletion of bullet (`• `) / numbered (`1. `) / checkbox (`☐ `, `☑ `) prefixes
 * while keeping writing behind prefixes disabled (-1 rule), and continues active list prefixes on Enter.
 */
private fun normalizeCheckboxLinesAfterEdit(
    oldText: String,
    newText: String,
    newSelection: TextRange,
    isCheckboxModeActive: Boolean,
    isBulletModeActive: Boolean,
    isNumberedModeActive: Boolean = false
): NormalizedEditResult {
    if (newText.isEmpty() && oldText.isEmpty() && !isCheckboxModeActive && !isBulletModeActive && !isNumberedModeActive) {
        return NormalizedEditResult(newText, TextRange(0))
    }

    // Fast path when text was not modified (e.g. cursor movement, long-press text selection,
    // or dragging the two Android selection teardrop handles character-by-character):
    // preserve both start and end of newSelection so native text selection handles never collapse!
    if (oldText == newText) {
        return NormalizedEditResult(newText, clampSelectionToMinusOneRule(newText, newSelection))
    }

    val plainDiff = diffPlainTextEdit(oldText, newText)
    val isPureDeletion = plainDiff.inserted.isEmpty() && plainDiff.deleted.isNotEmpty()

    // Pressing Backspace at the start of line content (touching the bullet, numbered, or checkbox prefix)
    // deletes the innermost prefix cleanly without allowing writing behind any remaining prefix.
    if (isPureDeletion && !plainDiff.deleted.contains('\n')) {
        val oldLineStart = findLineStart(oldText, plainDiff.editStart)
        val oldLineEnd = findLineEnd(oldText, oldLineStart)
        val oldParsed = parseLinePrefixes(oldText.substring(oldLineStart, oldLineEnd))
        val prefixEnd = oldLineStart + oldParsed.totalPrefixLength
        if ((oldParsed.hasCheckbox || oldParsed.hasBullet || oldParsed.hasNumbered) &&
            plainDiff.editStart >= oldLineStart &&
            plainDiff.editStart + plainDiff.deleted.length <= prefixEnd
        ) {
            val cbLen = if (oldParsed.hasCheckbox) 2 else 0
            val stripInnerList = if (oldParsed.hasCheckbox && (oldParsed.hasBullet || oldParsed.hasNumbered)) {
                plainDiff.editStart >= oldLineStart + cbLen
            } else {
                oldParsed.hasBullet || oldParsed.hasNumbered
            }
            val nextHasCheckbox = if (stripInnerList) oldParsed.hasCheckbox else false
            val nextHasBullet = if (stripInnerList) false else oldParsed.hasBullet
            val nextHasNumbered = if (stripInnerList) false else oldParsed.hasNumbered
            val nextPrefix = (if (nextHasCheckbox) oldParsed.checkboxPrefix else "") +
                (if (nextHasBullet) BULLET_LINE_PREFIX else if (nextHasNumbered) oldParsed.numberedPrefix else "")
            val strippedText = oldText.substring(0, oldLineStart) +
                nextPrefix +
                oldParsed.cleanBody +
                oldText.substring(oldLineEnd)
            val nextCursor = (oldLineStart + nextPrefix.length).coerceIn(0, strippedText.length)
            return NormalizedEditResult(
                text = strippedText,
                selection = TextRange(nextCursor),
                didRemovePrefix = true,
                removedLineHasCheckbox = nextHasCheckbox,
                removedLineHasBullet = nextHasBullet,
                removedLineHasNumbered = nextHasNumbered
            )
        }
    }

    // Normalize any CRLF (\r\n), lone CR (\r), or stray zero-width space ('\u200B') from IME /
    // alignment boundaries while keeping cursor and selection offsets exact.
    var workingText = newText
    var workingSelStart = newSelection.start.coerceIn(0, workingText.length)
    var workingSelEnd = newSelection.end.coerceIn(0, workingText.length)
    if (workingText.indexOf('\r') != -1 || workingText.indexOf('\u200B') != -1) {
        val sb = StringBuilder(workingText.length)
        var adjStart = workingSelStart
        var adjEnd = workingSelEnd
        var i = 0
        while (i < workingText.length) {
            val ch = workingText[i]
            if (ch == '\r') {
                if (i + 1 < workingText.length && workingText[i + 1] == '\n') {
                    if (i < workingSelStart) adjStart--
                    if (i < workingSelEnd) adjEnd--
                } else {
                    sb.append('\n')
                }
            } else if (ch == '\u200B') {
                if (i < workingSelStart) adjStart--
                if (i < workingSelEnd) adjEnd--
            } else {
                sb.append(ch)
            }
            i++
        }
        workingText = sb.toString()
        workingSelStart = adjStart.coerceIn(0, workingText.length)
        workingSelEnd = adjEnd.coerceIn(0, workingText.length)
    }
    var workingCursor = workingSelStart.coerceIn(0, workingText.length)

    val oldNewlineCount = oldText.count { it == '\n' }
    val newNewlineCount = workingText.count { it == '\n' }
    val insertedNewlineCount = (newNewlineCount - oldNewlineCount).coerceAtLeast(0)
    val pressedEnter = insertedNewlineCount > 0 ||
        (workingCursor > 0 && workingText[workingCursor - 1] == '\n' && workingText != oldText)

    // Detect if the user pressed Enter / Send (including rapid multi-newline batches or when the IME
    // trimmed the trailing space of a numbered prefix like "2." before inserting '\n').
    if (pressedEnter) {
        val enterLines = workingText.split('\n').toMutableList()
        val anchorForEnter = minOf(
            (workingCursor - 1).coerceAtLeast(0),
            plainDiff.editStart.coerceIn(0, workingText.length)
        )
        val firstTargetLine = (getLineIndexAtOffset(workingText, anchorForEnter) + 1)
            .coerceIn(1, enterLines.lastIndex.coerceAtLeast(1))
        val targetCount = insertedNewlineCount.coerceAtLeast(1)
        val lastTargetLine = (firstTargetLine + targetCount - 1)
            .coerceAtMost(enterLines.lastIndex)

        if (firstTargetLine <= enterLines.lastIndex) {
            var enterModified = false
            // Compute exact start offsets for lines before editing
            val origLineStarts = IntArray(enterLines.size)
            var scanOffset = 0
            for (li in enterLines.indices) {
                origLineStarts[li] = scanOffset
                scanOffset += enterLines[li].length + 1
            }
            var cumulativeDelta = 0
            var minCursorForCurrentLine = 0

            for (lineIdx in firstTargetLine..lastTargetLine) {
                // Canonicalize a space-trimmed bare numbered line (e.g. "2." -> "2. ") before continuing
                val prevRaw = enterLines[lineIdx - 1]
                val prevParsed = parseLineOrBareNumberedOnEnter(prevRaw)
                if (prevParsed.hasNumbered) {
                    val canonicalPrev = prevParsed.canonicalPrefix + prevParsed.cleanBody
                    if (canonicalPrev != prevRaw) {
                        val prevDelta = canonicalPrev.length - prevRaw.length
                        val prevLineStart = origLineStarts[lineIdx - 1] + cumulativeDelta
                        enterLines[lineIdx - 1] = canonicalPrev
                        enterModified = true
                        if (workingCursor >= prevLineStart + prevRaw.length) {
                            workingCursor += prevDelta
                        }
                        cumulativeDelta += prevDelta
                    }
                }

                val continueCb = isCheckboxModeActive || prevParsed.hasCheckbox
                val continueBullet = isBulletModeActive || prevParsed.hasBullet
                val continueNumbered = !continueBullet && (isNumberedModeActive || prevParsed.hasNumbered)
                val nextNumPrefix = if (continueNumbered) {
                    val prevNum = prevParsed.numberValue ?: 0
                    "${(prevNum + 1).coerceIn(1, 9999)}. "
                } else {
                    ""
                }
                val autoPrefix =
                    (if (continueCb) UNCHECKED_BOX_PREFIX else "") +
                        (if (continueBullet) BULLET_LINE_PREFIX else nextNumPrefix)

                if (autoPrefix.isNotEmpty()) {
                    val curRaw = enterLines[lineIdx]
                    val curLineParsed = parseLinePrefixes(curRaw)
                    val desiredCurLine = autoPrefix + curLineParsed.cleanBody
                    val curLineStartNow = origLineStarts[lineIdx] + cumulativeDelta
                    if (curRaw != desiredCurLine) {
                        val lineDelta = desiredCurLine.length - curRaw.length
                        enterLines[lineIdx] = desiredCurLine
                        enterModified = true
                        if (workingCursor >= curLineStartNow) {
                            workingCursor += lineDelta
                        }
                        cumulativeDelta += lineDelta
                    }
                    minCursorForCurrentLine = maxOf(minCursorForCurrentLine, curLineStartNow + autoPrefix.length)
                }
            }

            if (enterModified) {
                workingText = enterLines.joinToString("\n")
            }
            if (workingCursor < minCursorForCurrentLine) {
                workingCursor = minCursorForCurrentLine
            }
        }
    }

    val lines = workingText.split('\n')
    var modified = workingText != newText
    var charOffset = 0
    val cursorLineIdx = workingText.substring(0, workingCursor.coerceIn(0, workingText.length)).count { it == '\n' }

    val normalizedLines = lines.mapIndexed { idx, line ->
        val lStart = charOffset
        charOffset += line.length + 1

        val parsed = parseLinePrefixes(line)
        if (parsed.hasCheckbox || parsed.hasBullet || parsed.hasNumbered) {
            val canonical = parsed.canonicalPrefix + parsed.cleanBody
            if (canonical != line) {
                modified = true
                val lenDiff = canonical.length - line.length
                if (workingCursor >= lStart) {
                    workingCursor = (workingCursor + lenDiff).coerceAtLeast(lStart + parsed.totalPrefixLength)
                }
                canonical
            } else {
                line
            }
        } else if (
            idx == cursorLineIdx &&
            line.isEmpty() &&
            oldText != newText &&
            !isPureDeletion &&
            (isCheckboxModeActive || isBulletModeActive || isNumberedModeActive)
        ) {
            // If the IME cleared or cut off the active line prefix during rapid Enter / composition flush,
            // keep the active Checkbox / Bullet / Numbered prefix alive until the user explicitly disables the button.
            val restoredNumPrefix = if (!isBulletModeActive && isNumberedModeActive) {
                val prevNum = computePreviousLineNumber(workingText, lStart, allowBareNumbered = true)
                "${(prevNum + 1).coerceIn(1, 9999)}. "
            } else {
                ""
            }
            val restoredPrefix =
                (if (isCheckboxModeActive) UNCHECKED_BOX_PREFIX else "") +
                    (if (isBulletModeActive) BULLET_LINE_PREFIX else restoredNumPrefix)
            modified = true
            workingCursor += restoredPrefix.length
            restoredPrefix
        } else {
            line
        }
    }

    val finalString = if (modified) normalizedLines.joinToString("\n") else workingText
    val desiredRange = if (!modified && !newSelection.collapsed) {
        TextRange(
            workingSelStart.coerceIn(0, finalString.length),
            workingSelEnd.coerceIn(0, finalString.length)
        )
    } else {
        TextRange(workingCursor.coerceIn(0, finalString.length))
    }
    val finalRange = clampSelectionToMinusOneRule(finalString, desiredRange)
    return NormalizedEditResult(finalString, finalRange)
}


enum class TextSizeMode {
    SMALL,
    MEDIUM,
    LARGE
}

enum class NoteTextAlign {
    LEFT,
    CENTER,
    RIGHT;

    fun toComposeTextAlign(): TextAlign = when (this) {
        LEFT -> TextAlign.Left
        CENTER -> TextAlign.Center
        RIGHT -> TextAlign.Right
    }
}

data class StyledCharSpan(
    val start: Int,
    val end: Int,
    val sizeMode: TextSizeMode,
    val isBold: Boolean,
    val isItalic: Boolean,
    val highlight: String? = null,
    val isUnderline: Boolean = false,
    val isStrikethrough: Boolean = false
)

private data class LineAlignmentEntry(
    val lineIndex: Int,
    val align: NoteTextAlign
)

private data class StyleDocumentPayload(
    val spans: List<StyledCharSpan> = emptyList(),
    val lineAlignments: List<LineAlignmentEntry> = emptyList()
)

private data class EditorUndoSnapshot(
    val title: String,
    val bodyText: String,
    val selection: TextRange,
    val spans: List<StyledCharSpan>,
    val lineAlignments: Map<Int, NoteTextAlign> = emptyMap(),
    val checklist: List<ChecklistItem>,
    val images: List<NoteImage>
)

private enum class EditorEditGroupKind {
    WORD_INSERT,
    WORD_DELETE,
    ATOMIC
}

private data class EditorEditGroup(
    val field: String,
    val kind: EditorEditGroupKind,
    val rangeStart: Int,
    val rangeEnd: Int
)

private data class TextEditDiff(
    val editStart: Int,
    val deleted: String,
    val inserted: String
)

private fun diffPlainTextEdit(oldText: String, newText: String): TextEditDiff {
    val minLen = min(oldText.length, newText.length)
    var prefixLen = 0
    while (prefixLen < minLen && oldText[prefixLen] == newText[prefixLen]) {
        prefixLen++
    }
    var suffixLen = 0
    val maxSuffix = minLen - prefixLen
    while (
        suffixLen < maxSuffix &&
        oldText[oldText.length - 1 - suffixLen] == newText[newText.length - 1 - suffixLen]
    ) {
        suffixLen++
    }
    return TextEditDiff(
        editStart = prefixLen,
        deleted = oldText.substring(prefixLen, oldText.length - suffixLen),
        inserted = newText.substring(prefixLen, newText.length - suffixLen)
    )
}

private fun isWordChar(ch: Char): Boolean {
    return ch.isLetterOrDigit() || Character.getType(ch) == Character.NON_SPACING_MARK.toInt()
}

private fun isAllWordChars(text: String): Boolean {
    if (text.isEmpty()) return false
    for (i in text.indices) {
        if (!isWordChar(text[i])) return false
    }
    return true
}

/**
 * Evaluates whether a text change should coalesce into the current undo group:
 * - Typing a whole word continuously (letters/digits) coalesces into one undo step.
 * - Pasting (or any multi-character bulk insert) is an isolated atomic step so Undo removes only the pasted item.
 * - Spaces, dots, question marks, punctuation, symbols, and newlines always start a separate undo step so Undo
 *   removes them first and the word behind them next.
 */
private fun evaluateTextEditGrouping(
    oldText: String,
    newText: String,
    field: String,
    prevGroup: EditorEditGroup?,
    forceNewEntry: Boolean = false
): Pair<Boolean, EditorEditGroup> {
    val diff = diffPlainTextEdit(oldText, newText)
    val editStart = diff.editStart
    val deleted = diff.deleted
    val inserted = diff.inserted
    val editEndAfter = editStart + inserted.length

    if (forceNewEntry) {
        return false to EditorEditGroup(field, EditorEditGroupKind.ATOMIC, editStart, editEndAfter)
    }

    // Pure insertion
    if (deleted.isEmpty() && inserted.isNotEmpty()) {
        // Multi-character insert (paste / swipe / suggestion): isolated atomic step
        if (inserted.length > 1) {
            return false to EditorEditGroup(field, EditorEditGroupKind.ATOMIC, editStart, editEndAfter)
        }

        // Single word character: coalesce with contiguous word typing in the same field
        if (isAllWordChars(inserted)) {
            val canCoalesce = prevGroup != null &&
                prevGroup.field == field &&
                prevGroup.kind == EditorEditGroupKind.WORD_INSERT &&
                editStart == prevGroup.rangeEnd
            return if (canCoalesce) {
                true to EditorEditGroup(field, EditorEditGroupKind.WORD_INSERT, prevGroup!!.rangeStart, editEndAfter)
            } else {
                false to EditorEditGroup(field, EditorEditGroupKind.WORD_INSERT, editStart, editEndAfter)
            }
        }

        // Space, dot, question mark, punctuation, newline, symbol -> discrete step
        return false to EditorEditGroup(field, EditorEditGroupKind.ATOMIC, editStart, editEndAfter)
    }

    // Pure deletion
    if (inserted.isEmpty() && deleted.isNotEmpty()) {
        if (deleted.length > 1) {
            return false to EditorEditGroup(field, EditorEditGroupKind.ATOMIC, editStart, editStart)
        }

        if (isAllWordChars(deleted)) {
            val canCoalesce = prevGroup != null &&
                prevGroup.field == field &&
                prevGroup.kind == EditorEditGroupKind.WORD_DELETE &&
                (editStart + deleted.length == prevGroup.rangeStart || editStart == prevGroup.rangeStart)
            return if (canCoalesce) {
                true to EditorEditGroup(field, EditorEditGroupKind.WORD_DELETE, editStart, editStart)
            } else {
                false to EditorEditGroup(field, EditorEditGroupKind.WORD_DELETE, editStart, editStart)
            }
        }

        return false to EditorEditGroup(field, EditorEditGroupKind.ATOMIC, editStart, editStart)
    }

    // Replacement inside an active word (e.g. IME autocorrect / accent composition refining letters)
    if (
        prevGroup != null &&
        prevGroup.field == field &&
        prevGroup.kind == EditorEditGroupKind.WORD_INSERT &&
        editStart >= prevGroup.rangeStart &&
        editStart + deleted.length <= prevGroup.rangeEnd &&
        isAllWordChars(inserted)
    ) {
        val delta = inserted.length - deleted.length
        return true to EditorEditGroup(
            field = field,
            kind = EditorEditGroupKind.WORD_INSERT,
            rangeStart = prevGroup.rangeStart,
            rangeEnd = prevGroup.rangeEnd + delta
        )
    }

    return false to EditorEditGroup(field, EditorEditGroupKind.ATOMIC, editStart, editEndAfter)
}

private val spanGson = Gson()

private fun parseStyleDocument(json: String, maxLen: Int): Pair<List<StyledCharSpan>, Map<Int, NoteTextAlign>> {
    val trimmed = json.trim()
    if (trimmed.isBlank()) return emptyList<StyledCharSpan>() to emptyMap()
    return try {
        if (trimmed.startsWith("{")) {
            val payload = spanGson.fromJson(trimmed, StyleDocumentPayload::class.java)
            val validSpans = mergeSpans(
                (payload?.spans ?: emptyList()).mapNotNull { sp ->
                    val s = sp.start.coerceIn(0, maxLen)
                    val e = sp.end.coerceIn(0, maxLen)
                    if (s < e) sp.copy(start = s, end = e) else null
                }
            )
            val alignMap = LinkedHashMap<Int, NoteTextAlign>()
            (payload?.lineAlignments ?: emptyList()).forEach { entry ->
                if (entry.lineIndex >= 0 && entry.align != NoteTextAlign.LEFT) {
                    alignMap[entry.lineIndex] = entry.align
                }
            }
            validSpans to alignMap
        } else {
            val type = object : TypeToken<List<StyledCharSpan>>() {}.type
            val raw: List<StyledCharSpan> = spanGson.fromJson(trimmed, type) ?: emptyList()
            val validSpans = mergeSpans(
                raw.mapNotNull { sp ->
                    val s = sp.start.coerceIn(0, maxLen)
                    val e = sp.end.coerceIn(0, maxLen)
                    if (s < e) sp.copy(start = s, end = e) else null
                }
            )
            validSpans to emptyMap()
        }
    } catch (_: Exception) {
        emptyList<StyledCharSpan>() to emptyMap()
    }
}

private fun serializeStyleDocument(spans: List<StyledCharSpan>, lineAlignments: Map<Int, NoteTextAlign>): String {
    val nonLeft = lineAlignments
        .filter { (idx, align) -> idx >= 0 && align != NoteTextAlign.LEFT }
        .entries
        .sortedBy { it.key }
        .map { LineAlignmentEntry(lineIndex = it.key, align = it.value) }
    if (spans.isEmpty() && nonLeft.isEmpty()) return ""
    if (nonLeft.isEmpty()) return spanGson.toJson(spans)
    return spanGson.toJson(StyleDocumentPayload(spans = spans, lineAlignments = nonLeft))
}

private fun getLineIndexAtOffset(text: String, offset: Int): Int {
    val safe = offset.coerceIn(0, text.length)
    var count = 0
    for (i in 0 until safe) {
        if (text[i] == '\n') count++
    }
    return count
}

private fun getLineCount(text: String): Int = text.count { it == '\n' } + 1

private fun applyTextEditToLineAlignments(
    oldText: String,
    newText: String,
    oldAlignments: Map<Int, NoteTextAlign>,
    activeAlign: NoteTextAlign,
    cursorBeforeEdit: Int? = null
): Map<Int, NoteTextAlign> {
    if (oldText == newText) return oldAlignments
    val diff = diffPlainTextEdit(oldText, newText)
    val anchorOffset = if (cursorBeforeEdit != null) {
        minOf(cursorBeforeEdit.coerceIn(0, oldText.length), diff.editStart)
    } else {
        diff.editStart
    }
    val editLine = getLineIndexAtOffset(oldText, anchorOffset)
    val deletedNewlines = diff.deleted.count { it == '\n' }
    val insertedNewlines = diff.inserted.count { it == '\n' }
    val lineDelta = insertedNewlines - deletedNewlines
    val newLineCount = getLineCount(newText)
    val isWholeLeadingLineDeleted =
        deletedNewlines > 0 &&
        insertedNewlines == 0 &&
        diff.inserted.isEmpty() &&
        diff.deleted.endsWith("\n") &&
        (diff.editStart == 0 || oldText[diff.editStart - 1] == '\n')

    val result = HashMap<Int, NoteTextAlign>()
    oldAlignments.forEach { (idx, align) ->
        if (align == NoteTextAlign.LEFT || idx < 0) return@forEach
        if (idx < editLine) {
            if (idx < newLineCount) result[idx] = align
        } else if (idx == editLine) {
            if (!isWholeLeadingLineDeleted && idx < newLineCount) result[idx] = align
        } else if (
            idx > editLine + deletedNewlines ||
            (isWholeLeadingLineDeleted && idx == editLine + deletedNewlines)
        ) {
            val shifted = idx + lineDelta
            if (shifted in 0 until newLineCount) {
                result[shifted] = align
            }
        }
    }

    if (oldText.isEmpty() && newText.isNotEmpty() && activeAlign != NoteTextAlign.LEFT) {
        result[0] = oldAlignments[0] ?: activeAlign
    }

    if (insertedNewlines > 0) {
        val sourceAlign = oldAlignments[editLine]
            ?: if (oldText.isEmpty()) activeAlign else NoteTextAlign.LEFT
        if (sourceAlign != NoteTextAlign.LEFT) {
            for (i in 1..insertedNewlines) {
                val targetLine = editLine + i
                if (targetLine < newLineCount) {
                    result[targetLine] = sourceAlign
                }
            }
        }
    }

    if (newText.isEmpty()) {
        val keep0 = oldAlignments[0] ?: activeAlign
        result.clear()
        if (keep0 != NoteTextAlign.LEFT) {
            result[0] = keep0
        }
    }

    return result
}

private fun mergeSpans(spans: List<StyledCharSpan>): List<StyledCharSpan> {
    if (spans.isEmpty()) return emptyList()
    val sorted = spans.filter { it.start < it.end }.sortedBy { it.start }
    if (sorted.isEmpty()) return emptyList()
    val result = ArrayList<StyledCharSpan>(sorted.size)
    var current = sorted[0]
    for (i in 1 until sorted.size) {
        val next = sorted[i]
        if (next.start <= current.end &&
            next.sizeMode == current.sizeMode &&
            next.isBold == current.isBold &&
            next.isItalic == current.isItalic &&
            next.isUnderline == current.isUnderline &&
            next.isStrikethrough == current.isStrikethrough &&
            next.highlight == current.highlight
        ) {
            current = current.copy(end = maxOf(current.end, next.end))
        } else {
            result.add(current)
            current = next
        }
    }
    result.add(current)
    return result
}

private fun applyTextEditToSpans(
    oldText: String,
    newText: String,
    oldSpans: List<StyledCharSpan>,
    activeSizeMode: TextSizeMode,
    isBoldActive: Boolean,
    isItalicActive: Boolean,
    activeHighlight: String? = null,
    isUnderlineActive: Boolean = false,
    isStrikethroughActive: Boolean = false
): List<StyledCharSpan> {
    if (newText.isEmpty()) return emptyList()
    if (oldText == newText) return oldSpans

    val minLen = min(oldText.length, newText.length)
    var prefixLen = 0
    while (prefixLen < minLen && oldText[prefixLen] == newText[prefixLen]) {
        prefixLen++
    }

    var suffixLen = 0
    while (
        suffixLen < (oldText.length - prefixLen) &&
        suffixLen < (newText.length - prefixLen) &&
        oldText[oldText.length - 1 - suffixLen] == newText[newText.length - 1 - suffixLen]
    ) {
        suffixLen++
    }

    val delStart = prefixLen
    val delEnd = oldText.length - suffixLen
    val insStart = prefixLen
    val insEnd = newText.length - suffixLen
    val delta = newText.length - oldText.length

    val adjusted = ArrayList<StyledCharSpan>(oldSpans.size + 2)
    for (sp in oldSpans) {
        when {
            sp.end <= delStart -> adjusted.add(sp)
            sp.start >= delEnd -> adjusted.add(sp.copy(start = sp.start + delta, end = sp.end + delta))
            else -> {
                if (sp.start < delStart) {
                    adjusted.add(sp.copy(end = delStart))
                }
                if (sp.end > delEnd) {
                    adjusted.add(sp.copy(start = insEnd, end = sp.end + delta))
                }
            }
        }
    }

    // Add a span for newly typed text if a non-default style is active
    val normalizedHighlight = activeHighlight?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    if (insEnd > insStart && (
            activeSizeMode != TextSizeMode.SMALL ||
                isBoldActive ||
                isItalicActive ||
                isUnderlineActive ||
                isStrikethroughActive ||
                normalizedHighlight != null
            )
    ) {
        adjusted.add(
            StyledCharSpan(
                start = insStart,
                end = insEnd,
                sizeMode = activeSizeMode,
                isBold = isBoldActive,
                isItalic = isItalicActive,
                highlight = normalizedHighlight,
                isUnderline = isUnderlineActive,
                isStrikethrough = isStrikethroughActive
            )
        )
    }

    return mergeSpans(adjusted)
}

/**
 * Applies a style update across a selected character range `[selStart, selEnd)` in `oldSpans`,
 * splitting any partially overlapping spans and applying the updated style to the selected slice.
 */
private fun applyStyleToSelectionRange(
    oldSpans: List<StyledCharSpan>,
    rangeStart: Int,
    rangeEnd: Int,
    targetSizeMode: TextSizeMode,
    targetBold: Boolean,
    targetItalic: Boolean,
    targetHighlight: String? = null,
    targetUnderline: Boolean = false,
    targetStrikethrough: Boolean = false
): List<StyledCharSpan> {
    if (rangeEnd <= rangeStart) return oldSpans
    val normalizedHighlight = targetHighlight?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    val result = ArrayList<StyledCharSpan>(oldSpans.size + 3)

    for (sp in oldSpans) {
        when {
            sp.end <= rangeStart || sp.start >= rangeEnd -> result.add(sp)
            else -> {
                if (sp.start < rangeStart) {
                    result.add(sp.copy(end = rangeStart))
                }
                if (sp.end > rangeEnd) {
                    result.add(sp.copy(start = rangeEnd))
                }
            }
        }
    }

    if (
        targetSizeMode != TextSizeMode.SMALL ||
        targetBold ||
        targetItalic ||
        targetUnderline ||
        targetStrikethrough ||
        normalizedHighlight != null
    ) {
        result.add(
            StyledCharSpan(
                start = rangeStart,
                end = rangeEnd,
                sizeMode = targetSizeMode,
                isBold = targetBold,
                isItalic = targetItalic,
                highlight = normalizedHighlight,
                isUnderline = targetUnderline,
                isStrikethrough = targetStrikethrough
            )
        )
    }

    return mergeSpans(result)
}

/**
 * Value-equal `VisualTransformation` implementation backed by an immutable `spans` snapshot
 * and `baseOffset` so Compose's `BasicTextField` always detects span updates and re-filters immediately.
 */
private data class RichNoteVisualTransformation(
    val spans: List<StyledCharSpan>,
    val links: List<com.aurora.notes.util.DetectedUrlRange> = emptyList(),
    val baseOffset: Int = 0,
    val lineAlignments: Map<Int, NoteTextAlign> = emptyMap(),
    val baseLineIndex: Int = 0,
    val isDarkTheme: Boolean = false,
    val findQuery: String = "",
    val activeFindRange: IntRange? = null
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val len = raw.length
        // Group consecutive lines with the same alignment into contiguous ParagraphStyle runs.
        // In Android's StaticLayout, a Paragraph whose substring ends with '\n' adds a phantom
        // empty trailing line (causing double-spaced gaps between every line). Replacing only the
        // '\n' delimiter at a boundary between two different alignments with a zero-width space
        // ('\u200B') preserves exact 1:1 OffsetMapping.Identity while keeping single-line spacing.
        var displayText = raw
        val alignRuns = ArrayList<Triple<Int, Int, NoteTextAlign>>()
        if (len > 0 && lineAlignments.values.any { it != NoteTextAlign.LEFT }) {
            val lineStarts = ArrayList<Int>()
            val lineEnds = ArrayList<Int>()
            val lineAlignList = ArrayList<NoteTextAlign>()
            var scanPos = 0
            var scanLineIdx = 0
            while (scanPos <= len) {
                val nlPos = findLineEnd(raw, scanPos)
                lineStarts.add(scanPos)
                lineEnds.add(nlPos)
                lineAlignList.add(lineAlignments[baseLineIndex + scanLineIdx] ?: NoteTextAlign.LEFT)
                if (nlPos >= len) break
                scanPos = nlPos + 1
                scanLineIdx++
            }

            val chars = raw.toCharArray()
            var replacedAny = false
            var i = 0
            while (i < lineStarts.size) {
                val isTrailingEmpty = (i == lineStarts.lastIndex && lineStarts[i] == len && len > 0)
                if (isTrailingEmpty && alignRuns.isNotEmpty() && alignRuns.last().second >= len) {
                    break
                }
                val runStart = if (isTrailingEmpty) len - 1 else lineStarts[i]
                val runAlign = lineAlignList[i]
                var j = i
                while (j + 1 < lineStarts.size && lineAlignList[j + 1] == runAlign) {
                    j++
                }
                val isLastRun = (j == lineStarts.lastIndex)
                val isNextEmptyTrailing =
                    (j + 1 == lineStarts.lastIndex && lineStarts[j + 1] == len)
                val canSplitNextEmptyTrailing =
                    isNextEmptyTrailing && lineEnds[j] > runStart
                val runEnd = when {
                    isLastRun -> len
                    canSplitNextEmptyTrailing -> lineEnds[j]
                    else -> (lineEnds[j] + 1).coerceAtMost(len)
                }
                if (runStart < runEnd) {
                    alignRuns.add(Triple(runStart, runEnd, runAlign))
                    val endsOnRealTrailingEmpty = isNextEmptyTrailing && !canSplitNextEmptyTrailing
                    if (
                        !isLastRun &&
                        !canSplitNextEmptyTrailing &&
                        !endsOnRealTrailingEmpty &&
                        runEnd - 1 in chars.indices &&
                        chars[runEnd - 1] == '\n'
                    ) {
                        chars[runEnd - 1] = '\u200B'
                        replacedAny = true
                    }
                    if (isTrailingEmpty && runStart in chars.indices && chars[runStart] == '\n') {
                        chars[runStart] = '\u200B'
                        replacedAny = true
                    }
                }
                i = j + 1
            }

            if (replacedAny && !(alignRuns.size == 1 && raw == "\n")) {
                displayText = String(chars)
            }
        }

        val annotated = buildAnnotatedString {
            append(displayText)

            if (alignRuns.size > 1 || (alignRuns.size == 1 && alignRuns[0].third != NoteTextAlign.LEFT)) {
                for ((rStart, rEnd, rAlign) in alignRuns) {
                    if (rStart < rEnd) {
                        addStyle(
                            style = ParagraphStyle(textAlign = rAlign.toComposeTextAlign()),
                            start = rStart,
                            end = rEnd
                        )
                    }
                }
            }

            for (span in spans) {
                val localStart = (span.start - baseOffset).coerceIn(0, len)
                val localEnd = (span.end - baseOffset).coerceIn(0, len)
                if (localStart < localEnd) {
                    val fontSize = when (span.sizeMode) {
                        TextSizeMode.SMALL -> 15.sp
                        TextSizeMode.MEDIUM -> 19.sp
                        TextSizeMode.LARGE -> 24.sp
                    }
                    val highlightBg = NoteHighlightColor.fromId(span.highlight)?.backgroundColor(isDarkTheme)
                        ?: Color.Unspecified
                    val decoration = when {
                        span.isUnderline && span.isStrikethrough ->
                            TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                        span.isUnderline -> TextDecoration.Underline
                        span.isStrikethrough -> TextDecoration.LineThrough
                        else -> TextDecoration.None
                    }
                    addStyle(
                        style = SpanStyle(
                            fontSize = fontSize,
                            fontWeight = if (span.isBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (span.isItalic) FontStyle.Italic else FontStyle.Normal,
                            background = highlightBg,
                            textDecoration = decoration
                        ),
                        start = localStart,
                        end = localEnd
                    )
                }
            }

            // Style inline per-line checkboxes (`☐ ` and `☑ `), bullets (`• `), and numbers (`1. `) on the same line
            var lineStart = 0
            while (lineStart < len) {
                val lineEnd = findLineEnd(raw, lineStart)
                val firstCh = raw[lineStart]
                if (firstCh == '☐' || firstCh == '☑' || firstCh == '•' || firstCh.isDigit()) {
                    val parsed = getParsedLineAt(raw, lineStart)
                    if (parsed.hasCheckbox) {
                        addStyle(
                            style = SpanStyle(
                                color = AuroraRoyalViolet,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            ),
                            start = lineStart,
                            end = (lineStart + 1).coerceAtMost(len)
                        )
                        if (parsed.checkboxPrefix == CHECKED_BOX_PREFIX && lineStart + parsed.totalPrefixLength < lineEnd) {
                            addStyle(
                                style = SpanStyle(
                                    color = AuroraRoyalViolet.copy(alpha = 0.58f),
                                    textDecoration = TextDecoration.LineThrough
                                ),
                                start = lineStart + parsed.totalPrefixLength,
                                end = lineEnd
                            )
                        }
                    }
                    if (parsed.hasBullet) {
                        val bulletPos = lineStart + (if (parsed.hasCheckbox) 2 else 0)
                        if (bulletPos < len) {
                            addStyle(
                                style = SpanStyle(
                                    color = AuroraRoyalViolet,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                ),
                                start = bulletPos,
                                end = (bulletPos + 1).coerceAtMost(len)
                            )
                        }
                    } else if (parsed.hasNumbered) {
                        val numStart = lineStart + (if (parsed.hasCheckbox) 2 else 0)
                        val numEnd = (numStart + parsed.numberedPrefix.trimEnd().length).coerceAtMost(len)
                        if (numStart < numEnd) {
                            addStyle(
                                style = SpanStyle(
                                    color = AuroraRoyalViolet,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                ),
                                start = numStart,
                                end = numEnd
                            )
                        }
                    }
                }
                lineStart = lineEnd + 1
            }

            for (link in links) {
                val ls = (link.start - baseOffset).coerceIn(0, len)
                val le = (link.end - baseOffset).coerceIn(0, len)
                if (ls < le) {
                    addStyle(
                        style = SpanStyle(
                            color = LinkHelper.LinkPurpleColor,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = TextDecoration.Underline
                        ),
                        start = ls,
                        end = le
                    )
                }
            }

            if (findQuery.isNotBlank() && len > 0) {
                val matchBg = if (isDarkTheme) Color(0x5CFACC15) else Color(0x85FDE047)
                val matchFg = if (isDarkTheme) Color(0xFFFFFBEB) else Color(0xFF1E1A24)
                val activeBg = if (isDarkTheme) Color(0xEB9D5AF5) else Color(0xD97C3AED)
                val localMatches = SearchHighlightHelper.findMatchRanges(raw, findQuery)
                for (range in localMatches) {
                    val absStart = baseOffset + range.first
                    val absEnd = baseOffset + range.last
                    val isActive = activeFindRange != null &&
                        activeFindRange.first == absStart &&
                        activeFindRange.last == absEnd
                    addStyle(
                        style = SpanStyle(
                            background = if (isActive) activeBg else matchBg,
                            color = if (isActive) Color.White else matchFg,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        start = range.first,
                        end = (range.last + 1).coerceAtMost(len)
                    )
                }
            }
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NoteEditorScreen(
    note: Note,
    userTags: List<String> = emptyList(),
    initialSearchQuery: String = "",
    isMethodLockedInitially: Boolean = true,
    isRevealAnimating: Boolean = false,
    onSaveAndClose: (Note) -> Unit,
    onSaveInPlace: (Note) -> Unit = {},
    onDiscardAndClose: () -> Unit = {},
    onUnarchiveNote: ((String) -> Unit)? = null,
    onDeleteNote: ((String) -> Unit)? = null,
    onRestoreFromTrash: ((String) -> Unit)? = null,
    onDeletePermanently: ((String) -> Unit)? = null,
    onDeleteTagGlobal: ((String) -> Unit)? = null,
    onCreateTagGlobal: ((String) -> Unit)? = null,
    onLoadInkForNote: (suspend (String) -> Pair<InkPage?, List<InkStroke>>)? = null,
    onSaveInkBatch: ((Note, InkPage, List<InkStroke>, List<String>, List<String>) -> Unit)? = null,
    onPredictiveBackProgress: (progress: Float, swipeEdge: Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val currentRevealAnimating by rememberUpdatedState(isRevealAnimating)
    val adaptive = rememberAuroraAdaptiveLayout()
    val coroutineScope = rememberCoroutineScope()
    val isTrashedReadOnly = note.isDeleted
    val isArchivedReadOnly = note.isArchived && !note.isDeleted
    val isReadOnly = isTrashedReadOnly || isArchivedReadOnly
    var showPermanentDeleteConfirm by remember(note.id) { mutableStateOf(false) }
    var showRenameTitleDialog by remember(note.id) { mutableStateOf(false) }
    var renameTitleInput by remember(note.id) { mutableStateOf(note.title) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val initialNoteType = remember(note.id) {
        if (note.noteType == NoteType.HANDWRITING) {
            NoteType.HANDWRITING
        } else if (note.noteType == NoteType.MIXED && note.content.isBlank() && note.checklist.isEmpty() && note.images.isEmpty()) {
            NoteType.HANDWRITING
        } else {
            NoteType.TEXT
        }
    }
    var currentNoteType by remember(note.id) { mutableStateOf(initialNoteType) }
    val isExistingSavedNote = remember(note.id) {
        note.title.isNotBlank() ||
            note.content.isNotBlank() ||
            note.checklist.isNotEmpty() ||
            note.images.isNotEmpty() ||
            note.noteType != NoteType.TEXT
    }
    var isMethodLocked by remember(note.id) {
        mutableStateOf(
            isMethodLockedInitially ||
                isExistingSavedNote ||
                initialNoteType == NoteType.HANDWRITING ||
                isReadOnly
        )
    }
    val isHandwritingMode = currentNoteType == NoteType.HANDWRITING
    var isFullscreenFocus by remember(note.id) { mutableStateOf(false) }

    val editorView = LocalView.current
    val isAuroraDark = LocalAuroraDarkTheme.current
    val isDynamicColors = LocalAuroraDynamicColors.current
    var cardColorId by remember(note.id) { mutableStateOf(note.cardColor) }
    var noteThemeId by remember(note.id) { mutableStateOf(note.noteTheme) }
    val activeCardColorToken = remember(cardColorId) { NoteCardColor.fromId(cardColorId) }
    val activeNoteTheme = remember(noteThemeId) { NoteTheme.fromId(noteThemeId) }
    val isThemeActive = !isHandwritingMode && activeNoteTheme != NoteTheme.PLAIN
    val isCardColorActive = activeCardColorToken != NoteCardColor.DEFAULT
    val activeThemePalette = remember(activeNoteTheme, isAuroraDark, isHandwritingMode) {
        if (isHandwritingMode) null else activeNoteTheme.palette(isAuroraDark)
    }
    val editorChromeAccent = activeThemePalette?.accent
        ?: if (isDynamicColors) MaterialTheme.colorScheme.primary else AuroraRoyalViolet
    DisposableEffect(isHandwritingMode, isAuroraDark, editorView) {
        val window = (editorView.context as? Activity)?.window
        if (window != null && isHandwritingMode) {
            WindowCompat.getInsetsController(window, editorView).isAppearanceLightStatusBars = true
        }
        onDispose {
            if (window != null) {
                WindowCompat.getInsetsController(window, editorView).isAppearanceLightStatusBars = !isAuroraDark
            }
        }
    }
    var title by remember(note.id) { mutableStateOf(note.title) }
    var isPinned by remember(note.id) { mutableStateOf(note.isPinned) }
    val tags = remember(note.id) { mutableStateListOf(*note.tags.toTypedArray()) }
    val checklistItems = remember(note.id) { mutableStateListOf(*note.checklist.toTypedArray()) }
    val noteImages = remember(note.id) { mutableStateListOf(*note.images.toTypedArray()) }
    var activeImageMenuId by remember(note.id) { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val inkPrefs = remember(context) {
        context.getSharedPreferences("aurora_handwriting_prefs", Context.MODE_PRIVATE)
    }

    // Ink handwriting vector state (loaded from Room InkPage + InkStroke binary blobs; latest tool options restored from prefs)
    var inkPageId by remember(note.id) { mutableStateOf(UUID.randomUUID().toString()) }
    var inkPageCreatedAt by remember(note.id) { mutableLongStateOf(System.currentTimeMillis()) }
    var inkPageBackground by remember(note.id) {
        val savedBg = inkPrefs.getString("background", PageBackground.RULED.name)
        val restoredBg = PageBackground.entries.firstOrNull { it.name == savedBg } ?: PageBackground.RULED
        mutableStateOf(restoredBg)
    }
    val inkStrokes = remember(note.id) { mutableStateListOf<InkStroke>() }
    val inkToolState = remember(note.id) {
        val defaultArgb = InkStrokeRenderer.COLOR_PRESETS.first().argb
        val savedColor = inkPrefs.getInt("colorArgb", defaultArgb)
        val validColor = if (((savedColor ushr 24) and 0xFF) == 0xFF) savedColor else defaultArgb
        val defaultWidth = InkStrokeRenderer.WIDTH_PRESETS[1].widthPx
        val savedWidth = inkPrefs.getFloat("widthPx", defaultWidth)
        val validWidth = InkStrokeRenderer.WIDTH_PRESETS.firstOrNull {
            kotlin.math.abs(it.widthPx - savedWidth) < 0.05f
        }?.widthPx ?: defaultWidth
        val defaultRadius = InkStrokeRenderer.ERASER_SIZE_PRESETS[1].radiusDp
        val savedRadius = inkPrefs.getFloat("eraserRadiusDp", defaultRadius)
        val validRadius = InkStrokeRenderer.ERASER_SIZE_PRESETS.firstOrNull {
            kotlin.math.abs(it.radiusDp - savedRadius) < 0.5f
        }?.radiusDp ?: defaultRadius
        val savedToolName = inkPrefs.getString("brushTool", StrokeTool.PEN.name)
        val restoredBrush = StrokeTool.entries.firstOrNull {
            it.name == savedToolName && it.isDrawingBrush()
        } ?: StrokeTool.PEN
        HandwritingToolState(
            initialTool = restoredBrush,
            initialColorArgb = validColor,
            initialWidthPx = validWidth,
            initialEraserRadiusDp = validRadius
        )
    }
    val inkUndoStack = remember(note.id) { mutableStateListOf<InkUndoAction>() }
    val inkRedoStack = remember(note.id) { mutableStateListOf<InkUndoAction>() }
    val dirtyUpsertStrokeIds = remember(note.id) { HashSet<String>() }
    val dirtyEraseStrokeIds = remember(note.id) { HashSet<String>() }
    val dirtyRestoreStrokeIds = remember(note.id) { HashSet<String>() }
    val activeEraseRemovedOriginals = remember(note.id) { LinkedHashSet<String>() }
    val activeEraseCreatedIds = remember(note.id) { HashSet<String>() }
    var nextInkZOrder by remember(note.id) { mutableIntStateOf(1) }
    var cachedInkPreviewPng by remember(note.id) { mutableStateOf<ByteArray?>(null) }
    var inkPreviewDirty by remember(note.id) { mutableStateOf(false) }
    var inkPreviewRevision by remember(note.id) { mutableIntStateOf(0) }
    var inkBatchRevision by remember(note.id) { mutableIntStateOf(0) }
    var inkImmediateFlushPending by remember(note.id) { mutableStateOf(false) }
    var inkModifiedSinceOpen by remember(note.id) { mutableStateOf(false) }

    fun findInkStrokeIndex(strokeId: String): Int {
        val lastIdx = inkStrokes.lastIndex
        if (lastIdx >= 0 && inkStrokes[lastIdx].id == strokeId) return lastIdx
        return inkStrokes.indexOfLast { it.id == strokeId }
    }


    var displayedUpdatedAt by remember(note.id) { mutableLongStateOf(note.updatedAt) }

    // Save indicator & 3-state checkmark lifecycle: idle (grey) -> dirty (purple) -> saved (green 2.6s) -> idle (grey)
    var isSavedClean by remember(note.id) { mutableStateOf(true) }
    var showSavedIndicator by remember(note.id) { mutableStateOf(false) }
    var hasUnsavedModifications by remember(note.id) { mutableStateOf(false) }

    LaunchedEffect(showSavedIndicator) {
        if (showSavedIndicator) {
            delay(2600L)
            showSavedIndicator = false
        }
    }

    fun markNoteDirty() {
        hasUnsavedModifications = true
        isSavedClean = false
        showSavedIndicator = false
    }

    var newChecklistInput by remember { mutableStateOf("") }
    var showAddChecklistDialog by remember { mutableStateOf(false) }
    var pendingDeleteTag by remember { mutableStateOf<String?>(null) }

    // Default size is SMALL (normal), and NO size button is highlighted by default
    var isBoldActive by remember { mutableStateOf(false) }
    var isItalicActive by remember { mutableStateOf(false) }
    var isUnderlineActive by remember { mutableStateOf(false) }
    var isStrikethroughActive by remember { mutableStateOf(false) }
    var activeSizeMode by remember { mutableStateOf(TextSizeMode.SMALL) }
    var activeHighlight by remember { mutableStateOf<NoteHighlightColor?>(null) }
    var showHighlightPopover by remember { mutableStateOf(false) }
    var showAlignPopover by remember { mutableStateOf(false) }
    var showTemplatesDialog by remember { mutableStateOf(false) }
    var showEditorMoreMenu by remember { mutableStateOf(false) }
    var reminderAt by remember(note.id) { mutableStateOf(note.reminderAt) }
    var reminderRepeat by remember(note.id) { mutableStateOf(note.reminderRepeat) }
    var showReminderDialog by remember { mutableStateOf(false) }

    // Explicit active / inactive toggle states for Bullet List, Numbered List, and Checkbox
    var isBulletModeActive by remember(note.id) { mutableStateOf(false) }
    var isNumberedModeActive by remember(note.id) { mutableStateOf(false) }
    var isCheckboxModeActive by remember(note.id) { mutableStateOf(false) }
    var lastSyncedLineStart by remember(note.id) { mutableIntStateOf(-1) }
    var activeSegIndex by remember(note.id) { mutableIntStateOf(0) }
    var pendingToolbarCursorOverride by remember(note.id) { mutableIntStateOf(-1) }
    var pendingToolbarTimestamp by remember(note.id) { mutableLongStateOf(0L) }
    var forceClearSegCompositionToken by remember(note.id) { mutableIntStateOf(0) }

    val initialCanonicalContent = remember(note.id) {
        note.content.replace(CANONICAL_IMG_MARKER_REGEX, "\n$1")
    }

    var bodyValue by remember(note.id) {
        mutableStateOf(
            TextFieldValue(
                text = initialCanonicalContent,
                selection = TextRange(initialCanonicalContent.length)
            )
        )
    }

    val initialParsedStyles = remember(note.id) {
        parseStyleDocument(note.styleSpansJson, initialCanonicalContent.length)
    }
    var charSpans by remember(note.id) {
        mutableStateOf(initialParsedStyles.first)
    }
    var lineAlignments by remember(note.id) {
        mutableStateOf(initialParsedStyles.second)
    }
    var activeTextAlign by remember(note.id) {
        mutableStateOf(
            initialParsedStyles.second[getLineIndexAtOffset(initialCanonicalContent, initialCanonicalContent.length)]
                ?: NoteTextAlign.LEFT
        )
    }

    // Track last-saved baseline values so leaving without modifying anything NEVER changes updatedAt
    var baselineTitle by remember(note.id) { mutableStateOf(note.title.trim()) }
    var baselineContent by remember(note.id) { mutableStateOf(initialCanonicalContent) }
    var baselineSpans by remember(note.id) { mutableStateOf(initialParsedStyles.first) }
    var baselineLineAlignments by remember(note.id) { mutableStateOf(initialParsedStyles.second) }
    var baselineChecklists by remember(note.id) {
        mutableStateOf(note.checklist.filter { it.text.trim().isNotEmpty() })
    }
    var baselineImages by remember(note.id) { mutableStateOf(note.images.toList()) }
    var baselineTags by remember(note.id) { mutableStateOf(note.tags.toList()) }
    var baselineCardColor by remember(note.id) { mutableStateOf(note.cardColor) }
    var baselineNoteTheme by remember(note.id) { mutableStateOf(note.noteTheme) }
    var baselineReminderAt by remember(note.id) { mutableStateOf(note.reminderAt) }
    var baselineReminderRepeat by remember(note.id) { mutableStateOf(note.reminderRepeat) }
    var baselinePinned by remember(note.id) { mutableStateOf(note.isPinned) }

    fun hasActualNonPinChanges(): Boolean {
        if (!hasUnsavedModifications && !inkModifiedSinceOpen) return false
        if (inkModifiedSinceOpen) return true
        val cleanTitle = title.trim()
        val validChecklists = checklistItems.filter { it.text.trim().isNotEmpty() }
        return cleanTitle != baselineTitle ||
            bodyValue.text != baselineContent ||
            charSpans != baselineSpans ||
            lineAlignments != baselineLineAlignments ||
            validChecklists != baselineChecklists ||
            noteImages.toList() != baselineImages ||
            tags.toList() != baselineTags ||
            cardColorId != baselineCardColor ||
            noteThemeId != baselineNoteTheme ||
            reminderAt != baselineReminderAt ||
            reminderRepeat != baselineReminderRepeat
    }

    fun hasActualContentChanges(): Boolean {
        return hasActualNonPinChanges() || (hasUnsavedModifications && isPinned != baselinePinned)
    }

    // Word-aware, delimiter-boundary & paste-isolated Undo & Redo history stack:
    // Typing a whole word continuously groups into one step; spaces, dots, question marks,
    // punctuation, newlines, and pasted items each produce their own discrete undo/redo step.
    val undoStack = remember(note.id) { mutableStateListOf<EditorUndoSnapshot>() }
    val redoStack = remember(note.id) { mutableStateListOf<EditorUndoSnapshot>() }
    var activeEditGroup by remember(note.id) { mutableStateOf<EditorEditGroup?>(null) }
    val historyMaxDepth = 500

    fun captureCurrentSnapshot(): EditorUndoSnapshot = EditorUndoSnapshot(
        title = title,
        bodyText = bodyValue.text,
        selection = bodyValue.selection,
        spans = charSpans.toList(),
        lineAlignments = lineAlignments.toMap(),
        checklist = checklistItems.toList(),
        images = noteImages.toList()
    )

    fun pushUndoSnapshot(snapshot: EditorUndoSnapshot) {
        if (undoStack.lastOrNull() != snapshot) {
            undoStack.add(snapshot)
            if (undoStack.size > historyMaxDepth) {
                undoStack.removeAt(0)
            }
        }
        redoStack.clear()
    }

    @Suppress("UNUSED_PARAMETER")
    fun recordHistoryBeforeEdit(forceNew: Boolean = true) {
        if (isReadOnly) return
        pushUndoSnapshot(captureCurrentSnapshot())
        activeEditGroup = null
    }

    fun recordTextEditBeforeChange(
        field: String,
        oldText: String,
        newText: String,
        wasComposing: Boolean = false
    ) {
        if (isReadOnly || oldText == newText) return
        val prevGroup = if (redoStack.isEmpty()) activeEditGroup else null

        // Handle IME word-suggestion commit that appends word suffix + trailing space/punctuation
        // in one event (e.g. composing "hell" -> "hello "): coalesce the word completion, then push
        // the completed word so Undo removes the space/punctuation first and the whole word next.
        if (
            wasComposing &&
            prevGroup != null &&
            prevGroup.field == field &&
            prevGroup.kind == EditorEditGroupKind.WORD_INSERT &&
            undoStack.isNotEmpty() &&
            redoStack.isEmpty()
        ) {
            val diff = diffPlainTextEdit(oldText, newText)
            if (
                diff.deleted.isEmpty() &&
                diff.inserted.length >= 2 &&
                diff.editStart == prevGroup.rangeEnd &&
                isAllWordChars(diff.inserted.dropLast(1)) &&
                !isWordChar(diff.inserted.last())
            ) {
                val wordPart = diff.inserted.dropLast(1)
                val completedText = oldText.substring(0, diff.editStart) + wordPart + oldText.substring(diff.editStart)
                val wordEnd = diff.editStart + wordPart.length
                val intermediateSnapshot = if (field == "body") {
                    val intermediateSpans = applyTextEditToSpans(
                        oldText = oldText,
                        newText = completedText,
                        oldSpans = charSpans,
                        activeSizeMode = activeSizeMode,
                        isBoldActive = isBoldActive,
                        isItalicActive = isItalicActive,
                        activeHighlight = activeHighlight?.id,
                        isUnderlineActive = isUnderlineActive,
                        isStrikethroughActive = isStrikethroughActive
                    )
                    captureCurrentSnapshot().copy(
                        bodyText = completedText,
                        selection = TextRange(wordEnd.coerceIn(0, completedText.length)),
                        spans = intermediateSpans
                    )
                } else {
                    captureCurrentSnapshot().copy(title = completedText)
                }
                pushUndoSnapshot(intermediateSnapshot)
                activeEditGroup = EditorEditGroup(
                    field = field,
                    kind = EditorEditGroupKind.ATOMIC,
                    rangeStart = wordEnd,
                    rangeEnd = wordEnd + 1
                )
                return
            }
        }

        val (shouldCoalesce, nextGroup) = evaluateTextEditGrouping(
            oldText = oldText,
            newText = newText,
            field = field,
            prevGroup = prevGroup,
            forceNewEntry = false
        )

        if (shouldCoalesce && undoStack.isNotEmpty() && redoStack.isEmpty()) {
            activeEditGroup = nextGroup
        } else {
            pushUndoSnapshot(captureCurrentSnapshot())
            activeEditGroup = nextGroup
        }
    }

    fun applyHistorySnapshot(snapshot: EditorUndoSnapshot) {
        activeImageMenuId = null
        activeEditGroup = null
        title = snapshot.title
        charSpans = snapshot.spans
        lineAlignments = snapshot.lineAlignments
        val clampedSel = TextRange(
            snapshot.selection.start.coerceIn(0, snapshot.bodyText.length),
            snapshot.selection.end.coerceIn(0, snapshot.bodyText.length)
        )
        bodyValue = TextFieldValue(
            text = snapshot.bodyText,
            selection = clampedSel,
            composition = null
        )
        checklistItems.clear()
        checklistItems.addAll(snapshot.checklist)
        noteImages.clear()
        noteImages.addAll(snapshot.images)

        val lineStart = findLineStart(snapshot.bodyText, clampedSel.start)
        lastSyncedLineStart = lineStart
        val parsed = getParsedLineAt(snapshot.bodyText, lineStart)
        isCheckboxModeActive = parsed.hasCheckbox
        isBulletModeActive = parsed.hasBullet
        isNumberedModeActive = parsed.hasNumbered
        activeTextAlign = snapshot.lineAlignments[getLineIndexAtOffset(snapshot.bodyText, clampedSel.start)]
            ?: NoteTextAlign.LEFT

        val cleanTitle = snapshot.title.trim()
        val validChecklists = snapshot.checklist.filter { it.text.trim().isNotEmpty() }
        val matchesBaseline = cleanTitle == baselineTitle &&
            snapshot.bodyText == baselineContent &&
            snapshot.spans == baselineSpans &&
            snapshot.lineAlignments == baselineLineAlignments &&
            validChecklists == baselineChecklists &&
            snapshot.images == baselineImages &&
            tags.toList() == baselineTags &&
            cardColorId == baselineCardColor &&
            isPinned == baselinePinned
        hasUnsavedModifications = !matchesBaseline
        isSavedClean = matchesBaseline
        showSavedIndicator = false
    }

    fun performUndo() {
        if (isReadOnly || undoStack.isEmpty()) return
        val previous = undoStack.removeAt(undoStack.lastIndex)
        redoStack.add(captureCurrentSnapshot())
        if (redoStack.size > historyMaxDepth) {
            redoStack.removeAt(0)
        }
        applyHistorySnapshot(previous)
    }

    fun performRedo() {
        if (isReadOnly || redoStack.isEmpty()) return
        val next = redoStack.removeAt(redoStack.lastIndex)
        undoStack.add(captureCurrentSnapshot())
        if (undoStack.size > historyMaxDepth) {
            undoStack.removeAt(0)
        }
        applyHistorySnapshot(next)
    }

    fun computeEffectiveNoteType(): NoteType {
        return currentNoteType
    }

    fun buildCurrentNoteSnapshot(timestamp: Long): Note {
        return note.copy(
            title = title.trim(),
            noteType = computeEffectiveNoteType(),
            content = bodyValue.text,
            styleSpansJson = serializeStyleDocument(charSpans, lineAlignments),
            checklist = checklistItems.filter { it.text.trim().isNotEmpty() },
            images = noteImages.toList(),
            tags = tags.toList(),
            category = tags.firstOrNull() ?: "",
            cardColor = cardColorId,
            noteTheme = noteThemeId,
            reminderAt = reminderAt,
            reminderRepeat = if (reminderAt != null) reminderRepeat else "none",
            isPinned = isPinned,
            updatedAt = timestamp
        )
    }

    fun flushPendingInkBatch(
        timestamp: Long = System.currentTimeMillis(),
        forceAllStrokes: Boolean = false,
        precomputedPreviewBytes: ByteArray? = cachedInkPreviewPng,
        hasPrecomputedPreview: Boolean = false
    ) {
        if (isReadOnly || onSaveInkBatch == null) return
        val hasInkContent = inkStrokes.isNotEmpty() ||
            dirtyUpsertStrokeIds.isNotEmpty() ||
            dirtyEraseStrokeIds.isNotEmpty() ||
            dirtyRestoreStrokeIds.isNotEmpty() ||
            inkModifiedSinceOpen
        if (!hasInkContent) return

        val upsertList = if (forceAllStrokes) {
            inkStrokes.toList()
        } else if (dirtyUpsertStrokeIds.isEmpty()) {
            emptyList()
        } else {
            val upsertSet = HashSet(dirtyUpsertStrokeIds)
            inkStrokes.filter { it.id in upsertSet }
        }
        val eraseIds = if (forceAllStrokes || dirtyEraseStrokeIds.isEmpty()) emptyList() else dirtyEraseStrokeIds.toList()
        val restoreIds = if (forceAllStrokes || dirtyRestoreStrokeIds.isEmpty()) emptyList() else dirtyRestoreStrokeIds.toList()
        dirtyUpsertStrokeIds.clear()
        dirtyEraseStrokeIds.clear()
        dirtyRestoreStrokeIds.clear()

        val previewBytes = if (hasPrecomputedPreview) {
            precomputedPreviewBytes
        } else if (inkPreviewDirty || cachedInkPreviewPng == null) {
            InkStrokeRenderer.generatePreviewPngBytes(
                background = inkPageBackground,
                strokes = inkStrokes.toList()
            ).also {
                cachedInkPreviewPng = it
                inkPreviewDirty = false
            }
        } else {
            cachedInkPreviewPng
        }
        val page = InkPage(
            id = inkPageId,
            noteId = note.id,
            pageIndex = 0,
            background = inkPageBackground,
            createdAt = inkPageCreatedAt,
            previewPng = previewBytes
        )
        val snapshot = buildCurrentNoteSnapshot(timestamp)
        onSaveInkBatch(snapshot, page, upsertList, eraseIds, restoreIds)
    }

    fun performInkUndo() {
        if (isReadOnly || inkUndoStack.isEmpty()) return
        val action = inkUndoStack.removeAt(inkUndoStack.lastIndex)
        inkRedoStack.add(action)
        when (action) {
            is InkUndoAction.AddStroke -> {
                val idx = findInkStrokeIndex(action.strokeId)
                if (idx >= 0) {
                    inkStrokes[idx] = inkStrokes[idx].copy(isErased = true)
                    dirtyRestoreStrokeIds.remove(action.strokeId)
                    dirtyUpsertStrokeIds.remove(action.strokeId)
                    dirtyEraseStrokeIds.add(action.strokeId)
                }
            }
            is InkUndoAction.EraseStrokes -> {
                val idSet = action.strokeIds.toSet()
                for (i in inkStrokes.indices) {
                    if (inkStrokes[i].id in idSet) {
                        val sid = inkStrokes[i].id
                        inkStrokes[i] = inkStrokes[i].copy(isErased = false)
                        dirtyEraseStrokeIds.remove(sid)
                        dirtyRestoreStrokeIds.add(sid)
                    }
                }
            }
            is InkUndoAction.EraseSplit -> {
                val restoreSet = action.removedStrokeIds.toSet()
                val hideSet = action.addedStrokes.map { it.id }.toSet()
                for (i in inkStrokes.indices) {
                    val s = inkStrokes[i]
                    if (s.id in restoreSet) {
                        inkStrokes[i] = s.copy(isErased = false)
                        dirtyEraseStrokeIds.remove(s.id)
                        dirtyRestoreStrokeIds.add(s.id)
                    } else if (s.id in hideSet) {
                        inkStrokes[i] = s.copy(isErased = true)
                        dirtyRestoreStrokeIds.remove(s.id)
                        dirtyUpsertStrokeIds.remove(s.id)
                        dirtyEraseStrokeIds.add(s.id)
                    }
                }
            }
            is InkUndoAction.ChangeBackground -> {
                inkPageBackground = action.prevBackground
            }
        }
        inkModifiedSinceOpen = true
        inkPreviewDirty = true
        inkPreviewRevision++
        inkImmediateFlushPending = true
        inkBatchRevision++
        markNoteDirty()
    }

    fun performInkRedo() {
        if (isReadOnly || inkRedoStack.isEmpty()) return
        val action = inkRedoStack.removeAt(inkRedoStack.lastIndex)
        inkUndoStack.add(action)
        when (action) {
            is InkUndoAction.AddStroke -> {
                val idx = findInkStrokeIndex(action.strokeId)
                if (idx >= 0) {
                    inkStrokes[idx] = inkStrokes[idx].copy(isErased = false)
                    dirtyEraseStrokeIds.remove(action.strokeId)
                    dirtyRestoreStrokeIds.add(action.strokeId)
                }
            }
            is InkUndoAction.EraseStrokes -> {
                val idSet = action.strokeIds.toSet()
                for (i in inkStrokes.indices) {
                    if (inkStrokes[i].id in idSet) {
                        val sid = inkStrokes[i].id
                        inkStrokes[i] = inkStrokes[i].copy(isErased = true)
                        dirtyRestoreStrokeIds.remove(sid)
                        dirtyUpsertStrokeIds.remove(sid)
                        dirtyEraseStrokeIds.add(sid)
                    }
                }
            }
            is InkUndoAction.EraseSplit -> {
                val hideSet = action.removedStrokeIds.toSet()
                val restoreById = action.addedStrokes.associateBy { it.id }.toMutableMap()
                for (i in inkStrokes.indices) {
                    val s = inkStrokes[i]
                    if (s.id in hideSet) {
                        inkStrokes[i] = s.copy(isErased = true)
                        dirtyRestoreStrokeIds.remove(s.id)
                        dirtyUpsertStrokeIds.remove(s.id)
                        dirtyEraseStrokeIds.add(s.id)
                    } else if (restoreById.containsKey(s.id)) {
                        inkStrokes[i] = s.copy(isErased = false)
                        dirtyEraseStrokeIds.remove(s.id)
                        dirtyRestoreStrokeIds.add(s.id)
                        restoreById.remove(s.id)
                    }
                }
                for (missingAdded in restoreById.values) {
                    val activeCopy = missingAdded.copy(isErased = false)
                    inkStrokes.add(activeCopy)
                    if (activeCopy.zOrder >= nextInkZOrder) {
                        nextInkZOrder = activeCopy.zOrder + 1
                    }
                    dirtyUpsertStrokeIds.add(activeCopy.id)
                }
            }
            is InkUndoAction.ChangeBackground -> {
                inkPageBackground = action.nextBackground
            }
        }
        inkModifiedSinceOpen = true
        inkPreviewDirty = true
        inkPreviewRevision++
        inkImmediateFlushPending = true
        inkBatchRevision++
        markNoteDirty()
    }

    // Immediate transactional flush on stroke down/finish/erase; lightweight 240ms batching mid-drag.
    // Passes cachedInkPreviewPng directly so drawing stays O(1) instead of re-rasterizing the whole page per stroke.
    LaunchedEffect(inkBatchRevision) {
        if (inkBatchRevision > 0 && !isReadOnly) {
            if (!inkImmediateFlushPending) {
                delay(240L)
            }
            inkImmediateFlushPending = false
            flushPendingInkBatch(
                precomputedPreviewBytes = cachedInkPreviewPng,
                hasPrecomputedPreview = true
            )
        }
    }

    // Debounced off-main-thread thumbnail preview regeneration after ink edits settle (~900ms idle)
    LaunchedEffect(inkPreviewRevision) {
        if (inkPreviewRevision > 0 && !isReadOnly && inkPreviewDirty) {
            delay(900L)
            if (!inkPreviewDirty) return@LaunchedEffect
            val bgSnapshot = inkPageBackground
            val strokesSnapshot = inkStrokes.toList()
            val preview = withContext(Dispatchers.Default) {
                InkStrokeRenderer.generatePreviewPngBytes(
                    background = bgSnapshot,
                    strokes = strokesSnapshot
                )
            }
            cachedInkPreviewPng = preview
            inkPreviewDirty = false
            flushPendingInkBatch(
                precomputedPreviewBytes = preview,
                hasPrecomputedPreview = true
            )
        }
    }

    // Strict keyboard/focus blocking while Handwriting Mode is active (deferred until reveal finishes so animation stays 60fps+)
    LaunchedEffect(isHandwritingMode, isRevealAnimating) {
        if (isHandwritingMode && !isRevealAnimating) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    // Initialize active/inactive button states and reload vector ink strokes from Room
    LaunchedEffect(note.id) {
        val safeCursor = bodyValue.selection.start.coerceIn(0, bodyValue.text.length)
        val lineStart = findLineStart(bodyValue.text, safeCursor)
        lastSyncedLineStart = lineStart
        val parsed = getParsedLineAt(bodyValue.text, lineStart)
        isCheckboxModeActive = parsed.hasCheckbox
        isBulletModeActive = parsed.hasBullet
        isNumberedModeActive = parsed.hasNumbered
        activeTextAlign = lineAlignments[getLineIndexAtOffset(bodyValue.text, safeCursor)] ?: NoteTextAlign.LEFT
        inkToolState.selectedTool = StrokeTool.PEN

        if (onLoadInkForNote != null) {
            val (loadedPage, loadedStrokes) = withContext(Dispatchers.IO) {
                onLoadInkForNote(note.id)
            }
            // Wait for the circular open reveal animation to settle before committing strokes to UI state
            while (currentRevealAnimating) {
                delay(16L)
            }
            if (loadedPage != null) {
                inkPageId = loadedPage.id
                inkPageCreatedAt = loadedPage.createdAt
                inkPageBackground = loadedPage.background
                cachedInkPreviewPng = loadedPage.previewPng
                inkPreviewDirty = false
                inkStrokes.clear()
                inkStrokes.addAll(loadedStrokes)
                nextInkZOrder = (loadedStrokes.maxOfOrNull { it.zOrder } ?: 0) + 1
            }
        }
    }

    val editorScrollState = rememberScrollState()
    val bodyFocusRequester = remember { FocusRequester() }
    val segFocusRequesters = remember(note.id, noteImages.size) {
        List(noteImages.size + 1) { FocusRequester() }
    }

    fun requestActiveEditorFocus() {
        if (noteImages.isEmpty()) {
            runCatching { bodyFocusRequester.requestFocus() }
        } else {
            val targetIdx = activeSegIndex.coerceIn(0, segFocusRequesters.lastIndex)
            runCatching { segFocusRequesters[targetIdx].requestFocus() }
        }
    }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val segLayoutResults = remember(note.id, noteImages.size) { mutableStateMapOf<Int, TextLayoutResult>() }
    val segTopOffsetsInBodyPx = remember(note.id, noteImages.size) { mutableStateMapOf<Int, Float>() }
    var isBodyTextFocused by remember(note.id) { mutableStateOf(false) }
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    var bodyTopInColumnPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val checkboxHitWidthPx = with(density) { 34.dp.toPx() }
    val editorHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var checkboxPopToken by remember { mutableIntStateOf(0) }
    var checkboxPopCenterPx by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var checkboxPopSegIdx by remember { mutableIntStateOf(-1) }
    val checkboxBurstHalfPx = with(density) { 9.dp.toPx() }

    val activeScrollLayout = if (noteImages.isEmpty()) {
        textLayoutResult
    } else {
        segLayoutResults[activeSegIndex]
    }

    // Keep the active cursor line comfortably visible above the bottom editing toolbar and keyboard
    // whenever typing wraps onto a new row, Enter adds a line, the layout grows, or the keyboard resizes.
    LaunchedEffect(
        bodyValue.text,
        bodyValue.selection,
        activeScrollLayout,
        viewportHeightPx,
        editorScrollState.maxValue,
        activeSegIndex,
        isBodyTextFocused,
        noteImages.size
    ) {
        if (isReadOnly || !isBodyTextFocused) return@LaunchedEffect
        if (!bodyValue.selection.collapsed) return@LaunchedEffect
        val layout = activeScrollLayout ?: return@LaunchedEffect
        if (viewportHeightPx <= 0) return@LaunchedEffect

        val fieldTopInColumnPx: Float
        val expectedTextLength: Int
        val rawLocalCursorOffset: Int

        if (noteImages.isEmpty()) {
            fieldTopInColumnPx = bodyTopInColumnPx
            expectedTextLength = bodyValue.text.length
            rawLocalCursorOffset = bodyValue.selection.end
        } else {
            val matches = SEGMENT_MARKER_REGEX.findAll(bodyValue.text).toList()
            val segStart = if (activeSegIndex <= 0) {
                0
            } else {
                matches.getOrNull(activeSegIndex - 1)?.let { it.range.last + 1 } ?: bodyValue.text.length
            }
            val segEnd = matches.getOrNull(activeSegIndex)?.range?.first ?: bodyValue.text.length
            fieldTopInColumnPx = bodyTopInColumnPx + (segTopOffsetsInBodyPx[activeSegIndex] ?: 0f)
            expectedTextLength = (segEnd - segStart).coerceAtLeast(0)
            rawLocalCursorOffset = bodyValue.selection.end - segStart
        }

        // Wait for the fresh TextLayoutResult matching the latest edit so wrapped lines never read stale rects.
        if (layout.layoutInput.text.length != expectedTextLength) return@LaunchedEffect

        val cursorOffset = rawLocalCursorOffset.coerceIn(0, expectedTextLength)
        val cursorRect = try {
            layout.getCursorRect(cursorOffset)
        } catch (_: Exception) {
            return@LaunchedEffect
        }

        val lineHeightPx = cursorRect.height.coerceAtLeast(with(density) { 23.sp.toPx() })
        val preferredBottomClearancePx = maxOf(with(density) { 64.dp.toPx() }, lineHeightPx * 2.1f)
        val bottomClearancePx = minOf(preferredBottomClearancePx, viewportHeightPx * 0.35f)
        val topClearancePx = with(density) { 32.dp.toPx() }

        val cursorBottomInContent = fieldTopInColumnPx + cursorRect.bottom
        val cursorTopInContent = fieldTopInColumnPx + cursorRect.top

        val visibleTop = editorScrollState.value.toFloat()
        val visibleBottomThreshold = visibleTop + viewportHeightPx - bottomClearancePx

        if (cursorBottomInContent > visibleBottomThreshold) {
            val targetScroll = (cursorBottomInContent - viewportHeightPx + bottomClearancePx)
                .toInt()
                .coerceIn(0, editorScrollState.maxValue)
            if (targetScroll > editorScrollState.value) {
                editorScrollState.scrollTo(targetScroll)
            }
        } else if (cursorTopInContent < visibleTop + topClearancePx) {
            val targetScroll = (cursorTopInContent - topClearancePx)
                .toInt()
                .coerceIn(0, editorScrollState.maxValue)
            if (targetScroll < editorScrollState.value) {
                editorScrollState.scrollTo(targetScroll)
            }
        }
    }

    // Native Android File Picker for inserting lossless images into the note
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { pickedUri: Uri? ->
        if (pickedUri != null && !isReadOnly) {
            val savedPath = PrivateStorageManager.saveLosslessNoteImage(context, pickedUri)
            if (savedPath != null) {
                recordHistoryBeforeEdit(forceNew = true)
                val newImg = NoteImage(
                    id = UUID.randomUUID().toString(),
                    uri = savedPath,
                    isExpanded = false
                )
                noteImages.add(newImg)
                val marker = "[[AURORA_IMG:${newImg.id}]]"
                val curText = bodyValue.text
                val curCursor = bodyValue.selection.end.coerceIn(0, curText.length)
                val lineEnd = findLineEnd(curText, findLineStart(curText, curCursor))
                val prefixBefore = if (lineEnd == 0 || curText[lineEnd - 1] != '\n') "\n" else ""
                val suffixAfter = "\n"
                val inserted = "$prefixBefore$marker$suffixAfter"
                val updatedText = curText.substring(0, lineEnd) + inserted + curText.substring(lineEnd)
                val newCursorPos = (lineEnd + inserted.length).coerceIn(0, updatedText.length)
                charSpans = applyTextEditToSpans(
                    oldText = curText,
                    newText = updatedText,
                    oldSpans = charSpans,
                    activeSizeMode = TextSizeMode.SMALL,
                    isBoldActive = false,
                    isItalicActive = false
                )
                lineAlignments = applyTextEditToLineAlignments(
                    oldText = curText,
                    newText = updatedText,
                    oldAlignments = lineAlignments,
                    activeAlign = activeTextAlign,
                    cursorBeforeEdit = curCursor
                )
                bodyValue = TextFieldValue(
                    text = updatedText,
                    selection = TextRange(newCursorPos)
                )
                activeSegIndex = noteImages.size
                markNoteDirty()
            }
        }
    }

    val detectedBodyLinks = remember(bodyValue.text) {
        LinkHelper.extractLinks(bodyValue.text)
    }

    val wordLetterStats = remember(bodyValue.text) {
        PrivateStorageManager.computeWordAndLetterCounts("", bodyValue.text)
    }

    // In-note Find bar state (shared across single-field and image-segmented editors)
    var showFindBar by remember(note.id) { mutableStateOf(false) }
    var findQuery by remember(note.id) { mutableStateOf(initialSearchQuery) }
    var activeFindIdx by remember(note.id) { mutableIntStateOf(0) }
    val findFocusRequester = remember { FocusRequester() }
    val findMatchRanges = remember(bodyValue.text, findQuery, showFindBar) {
        if (!showFindBar || findQuery.isBlank()) {
            emptyList()
        } else {
            SearchHighlightHelper.findMatchRanges(bodyValue.text, findQuery)
        }
    }
    LaunchedEffect(findMatchRanges.size) {
        if (findMatchRanges.isEmpty()) {
            activeFindIdx = 0
        } else if (activeFindIdx >= findMatchRanges.size) {
            activeFindIdx = 0
        }
    }
    val activeFindRange = remember(findMatchRanges, activeFindIdx) {
        findMatchRanges.getOrNull(activeFindIdx.coerceIn(0, (findMatchRanges.size - 1).coerceAtLeast(0)))
    }
    LaunchedEffect(showFindBar) {
        if (showFindBar) {
            runCatching { findFocusRequester.requestFocus() }
        }
    }

    // Value-based VisualTransformation keeps IME typing 100% lag-free and immediately reflects charSpans & alignment updates
    val richVisualTransformation = remember(
        charSpans,
        detectedBodyLinks,
        lineAlignments,
        isAuroraDark,
        showFindBar,
        findQuery,
        activeFindRange
    ) {
        RichNoteVisualTransformation(
            spans = charSpans.toList(),
            links = detectedBodyLinks,
            baseOffset = 0,
            lineAlignments = lineAlignments,
            baseLineIndex = 0,
            isDarkTheme = isAuroraDark,
            findQuery = if (showFindBar) findQuery else "",
            activeFindRange = if (showFindBar) activeFindRange else null
        )
    }

    fun handleExitEditor() {
        onPredictiveBackProgress(0f, 0)
        if (isReadOnly) {
            onDiscardAndClose()
            return
        }
        val cleanTitle = title.trim()
        val cleanBody = bodyValue.text
            .replace(CLEAN_BODY_IMG_REGEX, "")
            .trim()
        val validChecklists = checklistItems.filter { it.text.trim().isNotEmpty() }
        val hasActiveInk = inkStrokes.any { !it.isErased }

        // If user created a note and added nothing (neither text, checklist, images, tags, reminder, nor ink), discard it
        if (cleanTitle.isEmpty() && cleanBody.isEmpty() && validChecklists.isEmpty() && noteImages.isEmpty() && !hasActiveInk && tags.toList() == baselineTags && cardColorId == baselineCardColor && noteThemeId == baselineNoteTheme && reminderAt == baselineReminderAt && reminderRepeat == baselineReminderRepeat) {
            onDiscardAndClose()
            return
        }

        // If user only viewed the note (or already saved via Checkmark) and made no modifications,
        // close without re-saving so the note's updatedAt date is never changed!
        if (!hasActualContentChanges()) {
            onDiscardAndClose()
            return
        }

        val shouldBumpTimestamp = hasActualNonPinChanges()
        val nextUpdatedAt = if (shouldBumpTimestamp) System.currentTimeMillis() else displayedUpdatedAt
        displayedUpdatedAt = nextUpdatedAt
        val updatedNote = buildCurrentNoteSnapshot(nextUpdatedAt)
        if (currentNoteType == NoteType.HANDWRITING) {
            flushPendingInkBatch(nextUpdatedAt, forceAllStrokes = false)
            onSaveAndClose(updatedNote)
        } else {
            onSaveAndClose(updatedNote)
        }
    }

    fun handleSaveStayInEditor() {
        if (isReadOnly || isSavedClean) return

        // Close user keyboard and clear focus while staying in the Note Editor
        focusManager.clearFocus()
        keyboardController?.hide()
        activeImageMenuId = null

        val cleanTitle = title.trim()
        val cleanBody = bodyValue.text
            .replace(CLEAN_BODY_IMG_REGEX, "")
            .trim()
        val validChecklists = checklistItems.filter { it.text.trim().isNotEmpty() }
        val hasActiveInk = inkStrokes.any { !it.isErased }

        if (hasActualContentChanges() &&
            (cleanTitle.isNotEmpty() || cleanBody.isNotEmpty() || validChecklists.isNotEmpty() || noteImages.isNotEmpty() || hasActiveInk || tags.isNotEmpty() || cardColorId != baselineCardColor || noteThemeId != baselineNoteTheme || reminderAt != baselineReminderAt || reminderRepeat != baselineReminderRepeat || currentNoteType == NoteType.HANDWRITING)
        ) {
            val nextUpdatedAt = if (hasActualNonPinChanges()) System.currentTimeMillis() else displayedUpdatedAt
            displayedUpdatedAt = nextUpdatedAt
            val updatedNote = buildCurrentNoteSnapshot(nextUpdatedAt)
            if (currentNoteType == NoteType.HANDWRITING) {
                val hasInkChanges = inkStrokes.isNotEmpty() ||
                    dirtyUpsertStrokeIds.isNotEmpty() ||
                    dirtyEraseStrokeIds.isNotEmpty() ||
                    dirtyRestoreStrokeIds.isNotEmpty() ||
                    inkPreviewDirty
                if (hasInkChanges) {
                    flushPendingInkBatch(nextUpdatedAt, forceAllStrokes = false)
                } else {
                    onSaveInPlace(updatedNote)
                }
            } else {
                onSaveInPlace(updatedNote)
            }

            baselineTitle = cleanTitle
            baselineContent = bodyValue.text
            baselineSpans = charSpans
            baselineLineAlignments = lineAlignments
            baselineChecklists = validChecklists
            baselineImages = noteImages.toList()
            baselineTags = tags.toList()
            baselineCardColor = cardColorId
            baselineNoteTheme = noteThemeId
            baselineReminderAt = reminderAt
            baselineReminderRepeat = reminderRepeat
            baselinePinned = isPinned
            inkModifiedSinceOpen = false
        }

        activeEditGroup = null
        hasUnsavedModifications = false
        isSavedClean = true
        showSavedIndicator = true
    }

    val isSubDialogOpen = showAddChecklistDialog || pendingDeleteTag != null || showRenameTitleDialog || showTemplatesDialog

    PredictiveBackHandler(enabled = !isSubDialogOpen) { progress ->
        try {
            progress.collect { backEvent ->
                onPredictiveBackProgress(backEvent.progress, backEvent.swipeEdge)
            }
            handleExitEditor()
        } catch (_: CancellationException) {
            onPredictiveBackProgress(0f, 0)
        }
    }

    BackHandler(enabled = isSubDialogOpen) {
        when {
            showTemplatesDialog -> showTemplatesDialog = false
            pendingDeleteTag != null -> pendingDeleteTag = null
            showRenameTitleDialog -> showRenameTitleDialog = false
            showAddChecklistDialog -> showAddChecklistDialog = false
        }
    }

    if (pendingDeleteTag != null && !isReadOnly) {
        AlertDialog(
            modifier = Modifier.widthIn(max = adaptive.dialogMaxWidth),
            onDismissRequest = { pendingDeleteTag = null },
            title = { Text("Delete Tag #${pendingDeleteTag}?") },
            text = {
                Text(
                    "Remove #${pendingDeleteTag} from your tags? Your notes will not be deleted and will return to All.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val tag = pendingDeleteTag
                        pendingDeleteTag = null
                        if (tag != null) {
                            tags.remove(tag)
                            markNoteDirty()
                            onDeleteTagGlobal?.invoke(tag)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AuroraDangerRed)
                ) {
                    Text("Delete Tag", color = Color.White)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingDeleteTag = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAddChecklistDialog && !isReadOnly) {
        AlertDialog(
            modifier = Modifier.widthIn(max = adaptive.dialogMaxWidth),
            onDismissRequest = { showAddChecklistDialog = false },
            title = { Text("Add Checklist Item", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                OutlinedTextField(
                    value = newChecklistInput,
                    onValueChange = { newChecklistInput = it },
                    placeholder = { Text("Task description...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newChecklistInput.trim()
                        if (clean.isNotEmpty()) {
                            recordHistoryBeforeEdit(forceNew = true)
                            checklistItems.add(ChecklistItem(text = clean, completed = false))
                            newChecklistInput = ""
                            markNoteDirty()
                        }
                        showAddChecklistDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = editorChromeAccent)
                ) {
                    Text("Add Item", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddChecklistDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showRenameTitleDialog && !isReadOnly) {
        val draftTags = remember(showRenameTitleDialog, note.id) {
            mutableStateListOf(*tags.toTypedArray())
        }
        var newTagInput by remember(showRenameTitleDialog, note.id) { mutableStateOf("") }
        val createdLocalTags = remember(showRenameTitleDialog, note.id) { mutableStateListOf<String>() }

        LaunchedEffect(tags.toList()) {
            draftTags.removeAll { d -> tags.none { it.equals(d, ignoreCase = true) } && userTags.none { it.equals(d, ignoreCase = true) } && createdLocalTags.none { it.equals(d, ignoreCase = true) } }
        }

        val addNewTagToDraft = {
            val cleanTag = newTagInput.trim().removePrefix("#").trim()
            if (cleanTag.isNotBlank() && !cleanTag.equals("All", ignoreCase = true)) {
                val canonical = (userTags + createdLocalTags + draftTags)
                    .firstOrNull { it.equals(cleanTag, ignoreCase = true) }
                    ?: cleanTag
                if (draftTags.none { it.equals(canonical, ignoreCase = true) }) {
                    draftTags.add(canonical)
                }
                if (createdLocalTags.none { it.equals(canonical, ignoreCase = true) }) {
                    createdLocalTags.add(canonical)
                }
                onCreateTagGlobal?.invoke(canonical)
                newTagInput = ""
            }
        }

        Dialog(
            onDismissRequest = { showRenameTitleDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val dialogBg = if (isAuroraDark) Color(0xFF1C1921) else Color(0xFFFFFFFF)
            val dialogFieldBg = if (isAuroraDark) Color.White.copy(alpha = 0.06f) else Color(0xFF1E1A24).copy(alpha = 0.048f)
            val dialogHairline = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isAuroraDark) 0.09f else 0.08f)
            val dialogMutedText = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f)

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = dialogBg,
                border = BorderStroke(0.8.dp, dialogHairline),
                tonalElevation = 0.dp,
                shadowElevation = if (isAuroraDark) 16.dp else 10.dp,
                modifier = Modifier
                    .fillMaxWidth(0.90f)
                    .widthIn(max = adaptive.dialogMaxWidth)
                    .heightIn(max = (adaptive.screenHeightDp * 0.88f).dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            horizontal = if (adaptive.isCompactHeightLandscape) 16.dp else 20.dp,
                            vertical = if (adaptive.isCompactHeightLandscape) 14.dp else 18.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(if (adaptive.isCompactHeightLandscape) 10.dp else 14.dp)
                ) {
                    // Clean Header (no decorative icon box or glow)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Title & tags",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showRenameTitleDialog = false }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = dialogMutedText,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    // Borderless Tonal Title Input
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Title",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = dialogMutedText
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(dialogFieldBg)
                                .padding(horizontal = 13.dp, vertical = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (renameTitleInput.isEmpty()) {
                                Text(
                                    text = "Untitled note",
                                    fontSize = 14.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.36f)
                                )
                            }
                            BasicTextField(
                                value = renameTitleInput,
                                onValueChange = { renameTitleInput = it },
                                singleLine = true,
                                cursorBrush = SolidColor(editorChromeAccent),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Calm Tags Section
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tags",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = dialogMutedText
                            )
                            Text(
                                text = "Hold to delete",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)
                            )
                        }

                        val availableTags = remember(userTags, draftTags.toList(), createdLocalTags.toList()) {
                            (userTags + draftTags + createdLocalTags)
                                .map { it.trim().removePrefix("#").trim() }
                                .filter { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
                                .distinctBy { it.lowercase() }
                        }

                        if (availableTags.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                availableTags.forEach { tag ->
                                    val isAttached = draftTags.any { it.equals(tag, ignoreCase = true) }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(
                                                if (isAttached) {
                                                    editorChromeAccent
                                                } else {
                                                    dialogFieldBg
                                                }
                                            )
                                            .combinedClickable(
                                                onClick = {
                                                    if (isAttached) {
                                                        draftTags.removeAll { it.equals(tag, ignoreCase = true) }
                                                    } else {
                                                        draftTags.add(tag)
                                                    }
                                                },
                                                onLongClick = { pendingDeleteTag = tag }
                                            )
                                            .padding(horizontal = 11.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = tag,
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isAttached) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isAttached) {
                                                Color.White
                                            } else {
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Compact Borderless Add-Tag Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(dialogFieldBg)
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (newTagInput.isEmpty()) {
                                    Text(
                                        text = "New tag",
                                        fontSize = 13.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.36f)
                                    )
                                }
                                BasicTextField(
                                    value = newTagInput,
                                    onValueChange = { newTagInput = it },
                                    singleLine = true,
                                    cursorBrush = SolidColor(editorChromeAccent),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { addNewTagToDraft() }),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            val hasTagDraft = newTagInput.trim().isNotEmpty()
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        if (hasTagDraft) {
                                            editorChromeAccent.copy(alpha = if (isAuroraDark) 0.22f else 0.14f)
                                        } else {
                                            dialogFieldBg
                                        }
                                    )
                                    .clickable(enabled = hasTagDraft) { addNewTagToDraft() }
                                    .padding(horizontal = 15.dp)
                            ) {
                                Text(
                                    text = "Add",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasTagDraft) {
                                        if (isAuroraDark) Color(0xFFD6B8FF) else editorChromeAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                                    }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = dialogHairline, thickness = 0.75.dp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showRenameTitleDialog = false }
                                .padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = "Cancel",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = dialogMutedText
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(editorChromeAccent)
                                .clickable {
                                    addNewTagToDraft()
                                    val clean = renameTitleInput.trim()
                                    if (clean != title) {
                                        title = clean
                                        markNoteDirty()
                                    }
                                    if (draftTags.toList() != tags.toList()) {
                                        tags.clear()
                                        tags.addAll(draftTags)
                                        markNoteDirty()
                                    }
                                    showRenameTitleDialog = false
                                }
                                .padding(horizontal = 18.dp)
                        ) {
                            Text(
                                text = "Save",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }

    var showShareDialog by remember { mutableStateOf(false) }

    if (showReminderDialog && !isReadOnly) {
        ReminderPickerDialog(
            initialReminderAt = reminderAt,
            initialReminderRepeat = reminderRepeat,
            onSave = { nextAt, nextRepeat ->
                reminderAt = nextAt
                reminderRepeat = if (nextAt != null) nextRepeat else "none"
                val nextUpdatedAt = System.currentTimeMillis()
                displayedUpdatedAt = nextUpdatedAt
                val updatedNote = buildCurrentNoteSnapshot(nextUpdatedAt)
                onSaveInPlace(updatedNote)
                baselineReminderAt = reminderAt
                baselineReminderRepeat = reminderRepeat
                showSavedIndicator = true
            },
            onDismiss = { showReminderDialog = false }
        )
    }

    if (showShareDialog) {
        val currentSnapshot = buildCurrentNoteSnapshot(displayedUpdatedAt).let { snap ->
            if (snap.title.isBlank()) snap.copy(title = "Untitled Note") else snap
        }
        val liveInkMap = if (inkStrokes.isNotEmpty()) {
            mapOf(note.id to (inkPageBackground to inkStrokes.toList()))
        } else {
            emptyMap()
        }
        ShareNoteDialog(
            notes = listOf(currentSnapshot),
            initialInkByNoteId = liveInkMap,
            onLoadInkForNote = onLoadInkForNote,
            onDismiss = { showShareDialog = false }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
    if (isThemeActive) {
        NoteThemeBackdropCanvas(
            theme = activeNoteTheme,
            isDarkTheme = isAuroraDark,
            modifier = Modifier.fillMaxSize()
        )
    }
    Scaffold(
        containerColor = if (isHandwritingMode) {
            MaterialTheme.colorScheme.background
        } else if (isThemeActive) {
            Color.Transparent
        } else {
            activeCardColorToken.editorBackground(isAuroraDark)
        },
        modifier = Modifier.onPreviewKeyEvent {
            // Strictly block all hardware/software key input while Handwriting Canvas Mode is active
            isHandwritingMode && !isReadOnly && !isSubDialogOpen && !showShareDialog
        },
        topBar = {
            if (!isFullscreenFocus && (!isHandwritingMode || isReadOnly)) {
                val topBarChipBg = if (isHandwritingMode) {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                } else {
                    MaterialTheme.colorScheme.background
                }
                val topBarChipBorder = MaterialTheme.colorScheme.outline.copy(
                    alpha = if (isHandwritingMode) 0.58f else 0.5f
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding(),
                    color = if (isHandwritingMode || isThemeActive) {
                        Color.Transparent
                    } else {
                        activeCardColorToken.editorBackground(isAuroraDark)
                    },
                    border = null
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = if (adaptive.isTablet) 20.dp else 10.dp,
                                    vertical = if (adaptive.isCompactHeightLandscape) 4.dp else 8.dp
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .then(
                                        if (isHandwritingMode && !isReadOnly) {
                                            Modifier.weight(1f, fill = false)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .frostedAuroraSurface(
                                            shape = RoundedCornerShape(9.dp),
                                            variant = FrostedGlassVariant.NEUTRAL,
                                            useBackdropBlur = isHandwritingMode
                                        )
                                        .clickable { handleExitEditor() }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                if (isHandwritingMode && !isReadOnly) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = topBarChipBg,
                                        border = BorderStroke(1.dp, topBarChipBorder),
                                        shadowElevation = 3.dp,
                                        modifier = Modifier.clickable {
                                            renameTitleInput = title
                                            showRenameTitleDialog = true
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = "Rename Title",
                                                tint = editorChromeAccent,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = title.ifBlank { "Handwritten Note" },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp
                                                ),
                                                modifier = Modifier.widthIn(max = 140.dp)
                                            )
                                        }
                                    }
                                } else {
                                    // Read-only Archived/Trash context is shown once in the metadata row below the note stats.
                                }
                            }

                    if (isReadOnly) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .padding(start = 6.dp)
                                .clipToBounds(),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = !showFindBar || isHandwritingMode,
                                enter = androidx.compose.animation.slideInHorizontally(
                                    animationSpec = tween(durationMillis = 230)
                                ) { it / 2 } + androidx.compose.animation.fadeIn(tween(180)),
                                exit = androidx.compose.animation.slideOutHorizontally(
                                    animationSpec = tween(durationMillis = 210)
                                ) { it / 2 } + androidx.compose.animation.fadeOut(tween(150))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (!isHandwritingMode) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .frostedAuroraSurface(
                                                    shape = RoundedCornerShape(9.dp),
                                                    variant = FrostedGlassVariant.NEUTRAL,
                                                    borderWidth = 0.dp,
                                                    useBackdropBlur = false,
                                                    enableGlow = false
                                                )
                                                .clickable {
                                                    if (findQuery.isBlank()) {
                                                        findQuery = initialSearchQuery
                                                    }
                                                    showFindBar = true
                                                }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = "Find in note",
                                                tint = editorChromeAccent,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    if (isTrashedReadOnly) {
                                        val restoreFg = if (isDynamicColors) editorChromeAccent else if (isAuroraDark) Color(0xFFD4B8FF) else Color(0xFF5925DC)
                                        if (onRestoreFromTrash != null) {
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = restoreFg.copy(alpha = if (isAuroraDark) 0.14f else 0.10f),
                                                border = BorderStroke(0.8.dp, restoreFg.copy(alpha = if (isAuroraDark) 0.24f else 0.20f)),
                                                modifier = Modifier
                                                    .height(32.dp)
                                                    .clickable {
                                                        onRestoreFromTrash(note.id)
                                                        onDiscardAndClose()
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Restore,
                                                        contentDescription = "Restore Note",
                                                        tint = restoreFg,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text(
                                                        text = "Restore",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = restoreFg,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                        if (onDeletePermanently != null) {
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = AuroraDangerRed.copy(alpha = if (isAuroraDark) 0.12f else 0.08f),
                                                border = BorderStroke(0.8.dp, AuroraDangerRed.copy(alpha = 0.24f)),
                                                modifier = Modifier
                                                    .height(32.dp)
                                                    .clickable {
                                                        showPermanentDeleteConfirm = true
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.DeleteForever,
                                                        contentDescription = "Delete Forever",
                                                        tint = if (isAuroraDark) Color(0xFFFB7185) else AuroraDangerRed,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text(
                                                        text = "Delete",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (isAuroraDark) Color(0xFFFB7185) else AuroraDangerRed,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        val restoreFg = if (isDynamicColors) editorChromeAccent else if (isAuroraDark) Color(0xFFD4B8FF) else Color(0xFF5925DC)
                                        if (onUnarchiveNote != null) {
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = restoreFg.copy(alpha = if (isAuroraDark) 0.14f else 0.10f),
                                                border = BorderStroke(0.8.dp, restoreFg.copy(alpha = if (isAuroraDark) 0.24f else 0.20f)),
                                                modifier = Modifier
                                                    .height(32.dp)
                                                    .clickable {
                                                        onUnarchiveNote(note.id)
                                                        onDiscardAndClose()
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Unarchive,
                                                        contentDescription = "Restore Note",
                                                        tint = restoreFg,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text(
                                                        text = "Restore",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = restoreFg,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                        if (onDeleteNote != null) {
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = AuroraDangerRed.copy(alpha = if (isAuroraDark) 0.12f else 0.08f),
                                                border = BorderStroke(0.8.dp, AuroraDangerRed.copy(alpha = 0.24f)),
                                                modifier = Modifier
                                                    .height(32.dp)
                                                    .clickable {
                                                        onDeleteNote(note.id)
                                                        onDiscardAndClose()
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = "Delete Note",
                                                        tint = if (isAuroraDark) Color(0xFFFB7185) else AuroraDangerRed,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text(
                                                        text = "Delete",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (isAuroraDark) Color(0xFFFB7185) else AuroraDangerRed,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (!isHandwritingMode) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showFindBar,
                                    enter = androidx.compose.animation.slideInHorizontally(
                                        animationSpec = tween(durationMillis = 240)
                                    ) { it / 3 } + androidx.compose.animation.expandHorizontally(
                                        animationSpec = tween(durationMillis = 240),
                                        expandFrom = Alignment.End
                                    ) + androidx.compose.animation.fadeIn(tween(180)),
                                    exit = androidx.compose.animation.slideOutHorizontally(
                                        animationSpec = tween(durationMillis = 200)
                                    ) { it / 3 } + androidx.compose.animation.shrinkHorizontally(
                                        animationSpec = tween(durationMillis = 200),
                                        shrinkTowards = Alignment.End
                                    ) + androidx.compose.animation.fadeOut(tween(140))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(32.dp)
                                            .frostedAuroraSurface(
                                                shape = RoundedCornerShape(9.dp),
                                                variant = FrostedGlassVariant.NEUTRAL,
                                                borderWidth = 0.dp,
                                                useBackdropBlur = false,
                                                enableGlow = false
                                            )
                                            .padding(start = 9.dp, end = 3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            tint = editorChromeAccent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (findQuery.isEmpty()) {
                                                Text(
                                                    text = "Find in note...",
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                                    maxLines = 1
                                                )
                                            }
                                            BasicTextField(
                                                value = findQuery,
                                                onValueChange = {
                                                    findQuery = it
                                                    activeFindIdx = 0
                                                },
                                                singleLine = true,
                                                cursorBrush = SolidColor(editorChromeAccent),
                                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = 12.5.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .focusRequester(findFocusRequester)
                                            )
                                        }
                                        if (findQuery.isNotBlank()) {
                                            Text(
                                                text = SearchHighlightHelper.formatMatchCounter(
                                                    activeFindIdx,
                                                    findMatchRanges.size
                                                ),
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (findMatchRanges.isEmpty()) AuroraDangerRed else editorChromeAccent,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 3.dp)
                                            )
                                        }
                                        IconButton(
                                            enabled = findMatchRanges.isNotEmpty(),
                                            onClick = {
                                                activeFindIdx = SearchHighlightHelper.stepMatchIndex(
                                                    activeFindIdx,
                                                    findMatchRanges.size,
                                                    -1
                                                )
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.KeyboardArrowUp,
                                                contentDescription = "Previous match",
                                                tint = if (findMatchRanges.isNotEmpty()) editorChromeAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            enabled = findMatchRanges.isNotEmpty(),
                                            onClick = {
                                                activeFindIdx = SearchHighlightHelper.stepMatchIndex(
                                                    activeFindIdx,
                                                    findMatchRanges.size,
                                                    1
                                                )
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.KeyboardArrowDown,
                                                contentDescription = "Next match",
                                                tint = if (findMatchRanges.isNotEmpty()) editorChromeAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { showFindBar = false },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Close find bar",
                                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                            // Undo Button (32dp frosted glass control)
                            val canUndo = if (isHandwritingMode) inkUndoStack.isNotEmpty() else undoStack.isNotEmpty()
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .frostedAuroraSurface(
                                        shape = RoundedCornerShape(9.dp),
                                        variant = FrostedGlassVariant.NEUTRAL,
                                        useBackdropBlur = isHandwritingMode
                                    )
                                    .clickable(enabled = canUndo) {
                                        if (isHandwritingMode) performInkUndo() else performUndo()
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = "Undo",
                                    modifier = Modifier.size(16.dp),
                                    tint = if (canUndo) {
                                        editorChromeAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
                                    }
                                )
                            }

                            // Redo Button (32dp frosted glass control)
                            val canRedo = if (isHandwritingMode) inkRedoStack.isNotEmpty() else redoStack.isNotEmpty()
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .frostedAuroraSurface(
                                        shape = RoundedCornerShape(9.dp),
                                        variant = FrostedGlassVariant.NEUTRAL,
                                        useBackdropBlur = isHandwritingMode
                                    )
                                    .clickable(enabled = canRedo) {
                                        if (isHandwritingMode) performInkRedo() else performRedo()
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Redo,
                                    contentDescription = "Redo",
                                    modifier = Modifier.size(16.dp),
                                    tint = if (canRedo) {
                                        editorChromeAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
                                    }
                                )
                            }

                            if (isHandwritingMode) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .frostedAuroraSurface(
                                            shape = RoundedCornerShape(9.dp),
                                            variant = FrostedGlassVariant.NEUTRAL,
                                            useBackdropBlur = true
                                        )
                                        .clickable { isFullscreenFocus = !isFullscreenFocus }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.OpenInFull,
                                        contentDescription = "Fullscreen Focus",
                                        tint = editorChromeAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            // Overflow Menu: Title & Tags, Find in Note, Reminder, Share, Note Color
                            val reminderStatus = remember(reminderAt) { ReminderHelper.getStatus(reminderAt) }
                            val reminderTint = when (reminderStatus) {
                                ReminderStatus.OVERDUE -> AuroraDangerRed
                                else -> editorChromeAccent
                            }
                            Box {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .frostedAuroraSurface(
                                            shape = RoundedCornerShape(9.dp),
                                            variant = if (showEditorMoreMenu) FrostedGlassVariant.TINTED else FrostedGlassVariant.NEUTRAL,
                                            useBackdropBlur = isHandwritingMode
                                        )
                                        .clickable { showEditorMoreMenu = !showEditorMoreMenu }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "More options",
                                        tint = if (showEditorMoreMenu) editorChromeAccent else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    if (reminderAt != null) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(reminderTint)
                                        )
                                    }
                                }

                                val menuBg = if (isAuroraDark) Color(0xFF1C1921) else Color(0xFFFFFFFF)
                                val menuTileBg = if (isAuroraDark) Color.White.copy(alpha = 0.055f) else Color(0xFF1E1A24).copy(alpha = 0.045f)
                                val menuHairline = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isAuroraDark) 0.09f else 0.08f)
                                val menuMutedText = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f)
                                val activeFindTileBg = if (isAuroraDark) Color(0xFF8B5CF6).copy(alpha = 0.20f) else AuroraRoyalViolet.copy(alpha = 0.11f)
                                val overdueTileBg = AuroraDangerRed.copy(alpha = if (isAuroraDark) 0.16f else 0.10f)

                                DropdownMenu(
                                    expanded = showEditorMoreMenu,
                                    onDismissRequest = { showEditorMoreMenu = false },
                                    offset = androidx.compose.ui.unit.DpOffset(0.dp, 6.dp),
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = menuBg,
                                    tonalElevation = 0.dp,
                                    shadowElevation = if (isAuroraDark) 18.dp else 12.dp,
                                    border = BorderStroke(0.8.dp, menuHairline),
                                    modifier = Modifier.width(284.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        // Row 1: Title & tags + (Find in note OR Reminder)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            // Title & tags tile
                                            Column(
                                                verticalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 68.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(menuTileBg)
                                                    .clickable {
                                                        showEditorMoreMenu = false
                                                        renameTitleInput = title
                                                        showRenameTitleDialog = true
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 11.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = null,
                                                    tint = editorChromeAccent,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                                Column(modifier = Modifier.padding(top = 8.dp)) {
                                                    Text(
                                                        text = "Title & tags",
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = if (tags.isNotEmpty()) {
                                                            val suffix = if (tags.size > 1) " +${tags.size - 1}" else ""
                                                            "#${tags.first().take(12)}$suffix"
                                                        } else {
                                                            "Name & tags"
                                                        },
                                                        fontSize = 11.sp,
                                                        color = menuMutedText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }

                                            if (!isHandwritingMode) {
                                                // Find in note tile
                                                Column(
                                                    verticalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 68.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(if (showFindBar) activeFindTileBg else menuTileBg)
                                                        .clickable {
                                                            showEditorMoreMenu = false
                                                            if (!showFindBar && findQuery.isBlank()) {
                                                                findQuery = initialSearchQuery
                                                            }
                                                            showFindBar = !showFindBar
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 11.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Search,
                                                        contentDescription = null,
                                                        tint = editorChromeAccent,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                    Column(modifier = Modifier.padding(top = 8.dp)) {
                                                        Text(
                                                            text = if (showFindBar) "Hide find" else "Find in note",
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (showFindBar) editorChromeAccent else MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = if (showFindBar) "Close search" else "Search text",
                                                            fontSize = 11.sp,
                                                            color = menuMutedText,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            } else {
                                                // Handwriting mode places Reminder next to Title & tags
                                                Column(
                                                    verticalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 68.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(if (reminderStatus == ReminderStatus.OVERDUE) overdueTileBg else menuTileBg)
                                                        .clickable {
                                                            showEditorMoreMenu = false
                                                            showReminderDialog = true
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 11.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (reminderStatus == ReminderStatus.OVERDUE) {
                                                            Icons.Default.NotificationsActive
                                                        } else {
                                                            Icons.Default.Notifications
                                                        },
                                                        contentDescription = null,
                                                        tint = reminderTint,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                    Column(modifier = Modifier.padding(top = 8.dp)) {
                                                        Text(
                                                            text = "Reminder",
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = if (reminderAt != null) {
                                                                ReminderHelper.formatShortLabel(reminderAt!!)
                                                            } else {
                                                                "Set alert"
                                                            },
                                                            fontSize = 11.sp,
                                                            fontWeight = if (reminderAt != null) FontWeight.Medium else FontWeight.Normal,
                                                            color = if (reminderAt != null) reminderTint else menuMutedText,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        if (!isHandwritingMode) {
                                            // Row 2: Reminder + Share
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Column(
                                                    verticalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 68.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(if (reminderStatus == ReminderStatus.OVERDUE) overdueTileBg else menuTileBg)
                                                        .clickable {
                                                            showEditorMoreMenu = false
                                                            showReminderDialog = true
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 11.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (reminderStatus == ReminderStatus.OVERDUE) {
                                                            Icons.Default.NotificationsActive
                                                        } else {
                                                            Icons.Default.Notifications
                                                        },
                                                        contentDescription = null,
                                                        tint = reminderTint,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                    Column(modifier = Modifier.padding(top = 8.dp)) {
                                                        Text(
                                                            text = "Reminder",
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = if (reminderAt != null) {
                                                                ReminderHelper.formatShortLabel(reminderAt!!)
                                                            } else {
                                                                "Set alert"
                                                            },
                                                            fontSize = 11.sp,
                                                            fontWeight = if (reminderAt != null) FontWeight.Medium else FontWeight.Normal,
                                                            color = if (reminderAt != null) reminderTint else menuMutedText,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }

                                                Column(
                                                    verticalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 68.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(menuTileBg)
                                                        .clickable {
                                                            showEditorMoreMenu = false
                                                            showShareDialog = true
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 11.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Share,
                                                        contentDescription = null,
                                                        tint = editorChromeAccent,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                    Column(modifier = Modifier.padding(top = 8.dp)) {
                                                        Text(
                                                            text = "Share",
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "Export or send",
                                                            fontSize = 11.sp,
                                                            color = menuMutedText,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            // Handwriting mode: full-width compact Share row
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 44.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(menuTileBg)
                                                    .clickable {
                                                        showEditorMoreMenu = false
                                                        showShareDialog = true
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Share,
                                                        contentDescription = null,
                                                        tint = editorChromeAccent,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                    Text(
                                                        text = "Share",
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                Text(
                                                    text = "Export or send",
                                                    fontSize = 11.sp,
                                                    color = menuMutedText
                                                )
                                            }
                                        }

                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 12.dp),
                                            thickness = 0.8.dp,
                                            color = menuHairline
                                        )

                                        // Note Color Section
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 2.dp)
                                                .padding(bottom = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Note color",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = menuMutedText
                                            )
                                            Text(
                                                text = if (isThemeActive) "Off (theme on)" else activeCardColorToken.label,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isThemeActive) 0.55f else 0.8f)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .alpha(if (isThemeActive) 0.38f else 1f)
                                                .padding(bottom = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            NoteCardColor.entries.forEach { option ->
                                                val isSelected = activeCardColorToken == option && !isThemeActive
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(CircleShape)
                                                        .then(
                                                            if (isSelected) {
                                                                Modifier.border(
                                                                    width = 1.8.dp,
                                                                    color = editorChromeAccent,
                                                                    shape = CircleShape
                                                                )
                                                            } else {
                                                                Modifier
                                                            }
                                                        )
                                                        .clickable(enabled = !isThemeActive) {
                                                            if (isThemeActive && option != NoteCardColor.DEFAULT) return@clickable
                                                            cardColorId = option.id
                                                            showEditorMoreMenu = false
                                                            markNoteDirty()
                                                        }
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .size(if (isSelected) 24.dp else 28.dp)
                                                            .clip(CircleShape)
                                                            .background(option.swatchColor(isAuroraDark))
                                                            .then(
                                                                if (!isSelected) {
                                                                    Modifier.border(
                                                                        width = 1.dp,
                                                                        color = option.cardBorder(isAuroraDark),
                                                                        shape = CircleShape
                                                                    )
                                                                } else {
                                                                    Modifier
                                                                }
                                                            )
                                                    ) {
                                                        if (isSelected) {
                                                            Icon(
                                                                imageVector = Icons.Default.Check,
                                                                contentDescription = option.label,
                                                                tint = if (isAuroraDark) Color.White else AuroraRoyalViolet,
                                                                modifier = Modifier.size(13.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (!isHandwritingMode && !isReadOnly) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(vertical = 12.dp),
                                                thickness = 0.8.dp,
                                                color = menuHairline
                                            )

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 42.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(menuTileBg)
                                                    .clickable {
                                                        showEditorMoreMenu = false
                                                        showTemplatesDialog = true
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Dashboard,
                                                        contentDescription = null,
                                                        tint = editorChromeAccent,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                    Text(
                                                        text = "Templates",
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                Text(
                                                    text = "${AURORA_NOTE_TEMPLATES.size} starters",
                                                    fontSize = 11.sp,
                                                    color = menuMutedText
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(12.dp))

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 2.dp)
                                                    .padding(bottom = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Note theme",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = menuMutedText
                                                )
                                                Text(
                                                    text = if (isCardColorActive) "Off (color on)" else activeNoteTheme.label,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isCardColorActive) 0.55f else 0.8f)
                                                )
                                            }

                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                NoteTheme.entries.chunked(3).forEach { rowOptions ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        rowOptions.forEach { option ->
                                                            val isThemeSelected = activeNoteTheme == option
                                                            val isThemeTileDisabled = isCardColorActive && option != NoteTheme.PLAIN
                                                            Column(
                                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .alpha(if (isThemeTileDisabled) 0.38f else 1f)
                                                                    .clickable(enabled = !isThemeTileDisabled) {
                                                                        if (isCardColorActive && option != NoteTheme.PLAIN) return@clickable
                                                                        noteThemeId = option.id
                                                                        markNoteDirty()
                                                                    }
                                                            ) {
                                                                NoteThemeMiniPreview(
                                                                    theme = option,
                                                                    isActive = isThemeSelected,
                                                                    isDarkTheme = isAuroraDark,
                                                                    accentColor = editorChromeAccent,
                                                                    isDisabled = isThemeTileDisabled
                                                                )
                                                                Text(
                                                                    text = option.label,
                                                                    fontSize = 10.sp,
                                                                    fontWeight = if (isThemeSelected && !isThemeTileDisabled) FontWeight.SemiBold else FontWeight.Medium,
                                                                    color = if (isThemeSelected && !isThemeTileDisabled) editorChromeAccent else menuMutedText,
                                                                    maxLines = 1
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 3-state Checkmark Icon Button:
                            // grey/muted when idle (nothing to save), purple when dirty, green when saved (2.6s) then returns to grey.
                            val isDirty = !isSavedClean
                            val isJustSaved = isSavedClean && showSavedIndicator
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = when {
                                    isDirty -> editorChromeAccent
                                    isJustSaved -> Color(0xFF10B981).copy(alpha = 0.14f)
                                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = if (isAuroraDark) 0.055f else 0.045f)
                                },
                                border = when {
                                    isDirty -> null
                                    isJustSaved -> BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.38f))
                                    else -> BorderStroke(0.8.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = if (isAuroraDark) 0.09f else 0.07f))
                                },
                                shadowElevation = if (isHandwritingMode && isDirty) 3.dp else 0.dp,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clickable(enabled = isDirty) { handleSaveStayInEditor() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = when {
                                            isDirty -> "Save Note"
                                            isJustSaved -> "Saved"
                                            else -> "Nothing to save"
                                        },
                                        modifier = Modifier.size(17.dp),
                                        tint = when {
                                            isDirty -> Color.White
                                            isJustSaved -> Color(0xFF10B981)
                                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)
                                        }
                                    )
                                }
                            }
                    }
                }
                }
                if (showFindBar && !isHandwritingMode && !isReadOnly) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (adaptive.isTablet) 20.dp else 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                                .frostedAuroraSurface(
                                    shape = RoundedCornerShape(12.dp),
                                    variant = FrostedGlassVariant.NEUTRAL,
                                    useBackdropBlur = true
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = editorChromeAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (findQuery.isEmpty()) {
                                    Text(
                                        text = "Find in note...",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        maxLines = 1
                                    )
                                }
                                BasicTextField(
                                    value = findQuery,
                                    onValueChange = {
                                        findQuery = it
                                        activeFindIdx = 0
                                    },
                                    singleLine = true,
                                    cursorBrush = SolidColor(editorChromeAccent),
                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(findFocusRequester)
                                )
                            }
                            if (findQuery.isNotBlank()) {
                                Text(
                                    text = SearchHighlightHelper.formatMatchCounter(
                                        activeFindIdx,
                                        findMatchRanges.size
                                    ),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (findMatchRanges.isEmpty()) AuroraDangerRed else editorChromeAccent,
                                    maxLines = 1
                                )
                            }
                            IconButton(
                                enabled = findMatchRanges.isNotEmpty(),
                                onClick = {
                                    activeFindIdx = SearchHighlightHelper.stepMatchIndex(
                                        activeFindIdx,
                                        findMatchRanges.size,
                                        -1
                                    )
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowUp,
                                    contentDescription = "Previous match",
                                    tint = if (findMatchRanges.isNotEmpty()) editorChromeAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                enabled = findMatchRanges.isNotEmpty(),
                                onClick = {
                                    activeFindIdx = SearchHighlightHelper.stepMatchIndex(
                                        activeFindIdx,
                                        findMatchRanges.size,
                                        1
                                    )
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Next match",
                                    tint = if (findMatchRanges.isNotEmpty()) editorChromeAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { showFindBar = false },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close find bar",
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                }
                }
            }
            }
        },
        bottomBar = {
            if (!isReadOnly && !isHandwritingMode && !isFullscreenFocus) {
                val barBg = if (activeThemePalette != null) {
                    activeThemePalette.chromeBg
                } else if (activeCardColorToken != NoteCardColor.DEFAULT) {
                    activeCardColorToken.editorChrome(isAuroraDark)
                } else if (isAuroraDark) {
                    Color(0xFF1C1921)
                } else {
                    Color(0xFFFFFFFF)
                }
                val barHairline = if (activeThemePalette != null) {
                    activeThemePalette.chromeBorder
                } else if (activeCardColorToken != NoteCardColor.DEFAULT) {
                    activeCardColorToken.cardBorder(isAuroraDark)
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = if (isAuroraDark) 0.09f else 0.08f)
                }
                val barIconTint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isAuroraDark) 0.86f else 0.80f)
                val barDividerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isAuroraDark) 0.11f else 0.10f)
                val popoverBg = if (isAuroraDark) Color(0xFF1C1921) else Color(0xFFFFFFFF)
                val popoverBorder = BorderStroke(
                    0.8.dp,
                    MaterialTheme.colorScheme.onSurface.copy(alpha = if (isAuroraDark) 0.10f else 0.09f)
                )
                val activeBgAlpha = if (isAuroraDark) 0.22f else 0.12f

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding(),
                    color = barBg,
                    tonalElevation = 0.dp,
                    shadowElevation = if (isAuroraDark) 0.dp else 4.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(thickness = 0.8.dp, color = barHairline)
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 520.dp)
                                    .horizontalScroll(rememberScrollState())
                                    .padding(
                                        horizontal = if (adaptive.isTablet) 16.dp else 8.dp,
                                        vertical = if (adaptive.isCompactHeightLandscape) 4.dp else 6.dp
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(if (adaptive.isTablet) 6.dp else 3.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Bold
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 34.dp, height = 38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isBoldActive) editorChromeAccent.copy(alpha = activeBgAlpha) else Color.Transparent)
                                        .clickable {
                                            val nextBold = !isBoldActive
                                            isBoldActive = nextBold
                                            if (!bodyValue.selection.collapsed) {
                                                recordHistoryBeforeEdit(forceNew = true)
                                                val s = bodyValue.selection.min.coerceIn(0, bodyValue.text.length)
                                                val e = bodyValue.selection.max.coerceIn(0, bodyValue.text.length)
                                                charSpans = applyStyleToSelectionRange(
                                                    oldSpans = charSpans,
                                                    rangeStart = s,
                                                    rangeEnd = e,
                                                    targetSizeMode = activeSizeMode,
                                                    targetBold = nextBold,
                                                    targetItalic = isItalicActive,
                                                    targetHighlight = activeHighlight?.id,
                                                    targetUnderline = isUnderlineActive,
                                                    targetStrikethrough = isStrikethroughActive
                                                )
                                            }
                                            markNoteDirty()
                                        }
                                ) {
                                    Icon(
                                        Icons.Default.FormatBold,
                                        contentDescription = "Bold",
                                        tint = if (isBoldActive) editorChromeAccent else barIconTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                // Italic
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 34.dp, height = 38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isItalicActive) editorChromeAccent.copy(alpha = activeBgAlpha) else Color.Transparent)
                                        .clickable {
                                            val nextItalic = !isItalicActive
                                            isItalicActive = nextItalic
                                            if (!bodyValue.selection.collapsed) {
                                                recordHistoryBeforeEdit(forceNew = true)
                                                val s = bodyValue.selection.min.coerceIn(0, bodyValue.text.length)
                                                val e = bodyValue.selection.max.coerceIn(0, bodyValue.text.length)
                                                charSpans = applyStyleToSelectionRange(
                                                    oldSpans = charSpans,
                                                    rangeStart = s,
                                                    rangeEnd = e,
                                                    targetSizeMode = activeSizeMode,
                                                    targetBold = isBoldActive,
                                                    targetItalic = nextItalic,
                                                    targetHighlight = activeHighlight?.id,
                                                    targetUnderline = isUnderlineActive,
                                                    targetStrikethrough = isStrikethroughActive
                                                )
                                            }
                                            markNoteDirty()
                                        }
                                ) {
                                    Icon(
                                        Icons.Default.FormatItalic,
                                        contentDescription = "Italic",
                                        tint = if (isItalicActive) editorChromeAccent else barIconTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                // Underline
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 34.dp, height = 38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isUnderlineActive) editorChromeAccent.copy(alpha = activeBgAlpha) else Color.Transparent)
                                        .clickable {
                                            val nextUnderline = !isUnderlineActive
                                            isUnderlineActive = nextUnderline
                                            if (!bodyValue.selection.collapsed) {
                                                recordHistoryBeforeEdit(forceNew = true)
                                                val s = bodyValue.selection.min.coerceIn(0, bodyValue.text.length)
                                                val e = bodyValue.selection.max.coerceIn(0, bodyValue.text.length)
                                                charSpans = applyStyleToSelectionRange(
                                                    oldSpans = charSpans,
                                                    rangeStart = s,
                                                    rangeEnd = e,
                                                    targetSizeMode = activeSizeMode,
                                                    targetBold = isBoldActive,
                                                    targetItalic = isItalicActive,
                                                    targetHighlight = activeHighlight?.id,
                                                    targetUnderline = nextUnderline,
                                                    targetStrikethrough = isStrikethroughActive
                                                )
                                            }
                                            markNoteDirty()
                                        }
                                ) {
                                    Icon(
                                        Icons.Default.FormatUnderlined,
                                        contentDescription = "Underline",
                                        tint = if (isUnderlineActive) editorChromeAccent else barIconTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                // Strikethrough
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 34.dp, height = 38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isStrikethroughActive) editorChromeAccent.copy(alpha = activeBgAlpha) else Color.Transparent)
                                        .clickable {
                                            val nextStrikethrough = !isStrikethroughActive
                                            isStrikethroughActive = nextStrikethrough
                                            if (!bodyValue.selection.collapsed) {
                                                recordHistoryBeforeEdit(forceNew = true)
                                                val s = bodyValue.selection.min.coerceIn(0, bodyValue.text.length)
                                                val e = bodyValue.selection.max.coerceIn(0, bodyValue.text.length)
                                                charSpans = applyStyleToSelectionRange(
                                                    oldSpans = charSpans,
                                                    rangeStart = s,
                                                    rangeEnd = e,
                                                    targetSizeMode = activeSizeMode,
                                                    targetBold = isBoldActive,
                                                    targetItalic = isItalicActive,
                                                    targetHighlight = activeHighlight?.id,
                                                    targetUnderline = isUnderlineActive,
                                                    targetStrikethrough = nextStrikethrough
                                                )
                                            }
                                            // End active IME composition so Compose doesn't paint a composing
                                            // underline over our LineThrough decoration until focus leaves.
                                            if (bodyValue.composition != null) {
                                                bodyValue = bodyValue.copy(composition = null)
                                            }
                                            if (noteImages.isNotEmpty()) {
                                                forceClearSegCompositionToken++
                                            }
                                            requestActiveEditorFocus()
                                            markNoteDirty()
                                        }
                                ) {
                                    Icon(
                                        Icons.Default.FormatStrikethrough,
                                        contentDescription = "Strikethrough",
                                        tint = if (isStrikethroughActive) editorChromeAccent else barIconTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                // H2
                                TextSizeButton(
                                    label = "H2",
                                    selected = activeSizeMode == TextSizeMode.MEDIUM,
                                    onClick = {
                                        val nextMode = if (activeSizeMode == TextSizeMode.MEDIUM) {
                                            TextSizeMode.SMALL
                                        } else {
                                            TextSizeMode.MEDIUM
                                        }
                                        activeSizeMode = nextMode
                                        if (!bodyValue.selection.collapsed) {
                                            recordHistoryBeforeEdit(forceNew = true)
                                            val s = bodyValue.selection.min.coerceIn(0, bodyValue.text.length)
                                            val e = bodyValue.selection.max.coerceIn(0, bodyValue.text.length)
                                            charSpans = applyStyleToSelectionRange(
                                                oldSpans = charSpans,
                                                rangeStart = s,
                                                rangeEnd = e,
                                                targetSizeMode = nextMode,
                                                targetBold = isBoldActive,
                                                targetItalic = isItalicActive,
                                                targetHighlight = activeHighlight?.id,
                                                targetUnderline = isUnderlineActive,
                                                targetStrikethrough = isStrikethroughActive
                                            )
                                        }
                                        markNoteDirty()
                                    }
                                )

                                // H1
                                TextSizeButton(
                                    label = "H1",
                                    selected = activeSizeMode == TextSizeMode.LARGE,
                                    onClick = {
                                        val nextMode = if (activeSizeMode == TextSizeMode.LARGE) {
                                            TextSizeMode.SMALL
                                        } else {
                                            TextSizeMode.LARGE
                                        }
                                        activeSizeMode = nextMode
                                        if (!bodyValue.selection.collapsed) {
                                            recordHistoryBeforeEdit(forceNew = true)
                                            val s = bodyValue.selection.min.coerceIn(0, bodyValue.text.length)
                                            val e = bodyValue.selection.max.coerceIn(0, bodyValue.text.length)
                                            charSpans = applyStyleToSelectionRange(
                                                oldSpans = charSpans,
                                                rangeStart = s,
                                                rangeEnd = e,
                                                targetSizeMode = nextMode,
                                                targetBold = isBoldActive,
                                                targetItalic = isItalicActive,
                                                targetHighlight = activeHighlight?.id,
                                                targetUnderline = isUnderlineActive,
                                                targetStrikethrough = isStrikethroughActive
                                            )
                                        }
                                        markNoteDirty()
                                    }
                                )

                                // Highlight Popover Trigger
                                Box {
                                    val isHighlightHighlighted = showHighlightPopover || activeHighlight != null
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(width = 32.dp, height = 38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isHighlightHighlighted) editorChromeAccent.copy(alpha = activeBgAlpha) else Color.Transparent)
                                            .clickable {
                                                showAlignPopover = false
                                                showHighlightPopover = !showHighlightPopover
                                            }
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Highlight,
                                                contentDescription = "Highlight Text",
                                                tint = if (isHighlightHighlighted) editorChromeAccent else barIconTint,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Box(
                                                modifier = Modifier
                                                    .width(14.dp)
                                                    .height(3.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(
                                                        activeHighlight?.swatch
                                                            ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
                                                    )
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = showHighlightPopover,
                                        onDismissRequest = { showHighlightPopover = false },
                                        shape = RoundedCornerShape(16.dp),
                                        containerColor = popoverBg,
                                        tonalElevation = 0.dp,
                                        shadowElevation = if (isAuroraDark) 14.dp else 10.dp,
                                        border = popoverBorder
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            NoteHighlightColor.entries.forEach { option ->
                                                val isOptionSelected = activeHighlight == option
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(option.swatch)
                                                        .border(
                                                            width = if (isOptionSelected) 2.dp else 1.dp,
                                                            color = if (isOptionSelected) editorChromeAccent else Color.Black.copy(alpha = 0.14f),
                                                            shape = CircleShape
                                                        )
                                                        .clickable {
                                                            activeHighlight = option
                                                            showHighlightPopover = false
                                                            if (!bodyValue.selection.collapsed) {
                                                                recordHistoryBeforeEdit(forceNew = true)
                                                                val s = bodyValue.selection.min.coerceIn(0, bodyValue.text.length)
                                                                val e = bodyValue.selection.max.coerceIn(0, bodyValue.text.length)
                                                                charSpans = applyStyleToSelectionRange(
                                                                    oldSpans = charSpans,
                                                                    rangeStart = s,
                                                                    rangeEnd = e,
                                                                    targetSizeMode = activeSizeMode,
                                                                    targetBold = isBoldActive,
                                                                    targetItalic = isItalicActive,
                                                                    targetHighlight = option.id,
                                                                    targetUnderline = isUnderlineActive,
                                                                    targetStrikethrough = isStrikethroughActive
                                                                )
                                                            }
                                                            markNoteDirty()
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isOptionSelected) {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = option.label,
                                                            tint = Color(0xFF1E1A24),
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .width(0.8.dp)
                                                    .height(18.dp)
                                                    .background(barDividerColor)
                                            )

                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        activeHighlight = null
                                                        showHighlightPopover = false
                                                        if (!bodyValue.selection.collapsed) {
                                                            recordHistoryBeforeEdit(forceNew = true)
                                                            val s = bodyValue.selection.min.coerceIn(0, bodyValue.text.length)
                                                            val e = bodyValue.selection.max.coerceIn(0, bodyValue.text.length)
                                                            charSpans = applyStyleToSelectionRange(
                                                                oldSpans = charSpans,
                                                                rangeStart = s,
                                                                rangeEnd = e,
                                                                targetSizeMode = activeSizeMode,
                                                                targetBold = isBoldActive,
                                                                targetItalic = isItalicActive,
                                                                targetHighlight = null,
                                                                targetUnderline = isUnderlineActive,
                                                                targetStrikethrough = isStrikethroughActive
                                                            )
                                                        }
                                                        markNoteDirty()
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.FormatColorReset,
                                                    contentDescription = "Clear highlight",
                                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = "Clear",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Subtle Divider
                                Box(
                                    modifier = Modifier
                                        .width(0.8.dp)
                                        .height(18.dp)
                                        .background(barDividerColor)
                                )

                                // Compact Align Popover Trigger
                                fun applyLineAlignment(targetAlign: NoteTextAlign) {
                                    recordHistoryBeforeEdit(forceNew = true)
                                    activeTextAlign = targetAlign
                                    val fullText = bodyValue.text
                                    val selStart = bodyValue.selection.min.coerceIn(0, fullText.length)
                                    val selEndRaw = bodyValue.selection.max.coerceIn(0, fullText.length)
                                    val selEnd = if (selEndRaw > selStart && selEndRaw > 0 && fullText[selEndRaw - 1] == '\n') {
                                        selEndRaw - 1
                                    } else {
                                        selEndRaw
                                    }
                                    val startLine = getLineIndexAtOffset(fullText, selStart)
                                    val endLine = maxOf(startLine, getLineIndexAtOffset(fullText, selEnd))
                                    val updatedAlignments = HashMap(lineAlignments)
                                    for (lineIdx in startLine..endLine) {
                                        if (targetAlign == NoteTextAlign.LEFT) {
                                            updatedAlignments.remove(lineIdx)
                                        } else {
                                            updatedAlignments[lineIdx] = targetAlign
                                        }
                                    }
                                    lineAlignments = updatedAlignments
                                    pendingToolbarCursorOverride = -1
                                    val alignedLineParsed = getParsedLineAt(fullText, findLineStart(fullText, selStart))
                                    if (alignedLineParsed.hasCheckbox) isCheckboxModeActive = true
                                    if (alignedLineParsed.hasBullet) {
                                        isBulletModeActive = true
                                        isNumberedModeActive = false
                                    } else if (alignedLineParsed.hasNumbered) {
                                        isNumberedModeActive = true
                                        isBulletModeActive = false
                                    }
                                    if (shouldClearCompositionForStrikethrough(
                                            text = fullText,
                                            composition = bodyValue.composition,
                                            spans = charSpans,
                                            isStrikethroughActive = isStrikethroughActive
                                        )
                                    ) {
                                        bodyValue = bodyValue.copy(composition = null)
                                        if (noteImages.isNotEmpty()) {
                                            forceClearSegCompositionToken++
                                        }
                                    }
                                    requestActiveEditorFocus()
                                    markNoteDirty()
                                }

                                Box {
                                    val isAlignHighlighted = showAlignPopover || activeTextAlign != NoteTextAlign.LEFT
                                    val currentAlignIcon = when (activeTextAlign) {
                                        NoteTextAlign.CENTER -> Icons.Default.FormatAlignCenter
                                        NoteTextAlign.RIGHT -> Icons.AutoMirrored.Filled.FormatAlignRight
                                        NoteTextAlign.LEFT -> Icons.AutoMirrored.Filled.FormatAlignLeft
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(width = 32.dp, height = 38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isAlignHighlighted) editorChromeAccent.copy(alpha = activeBgAlpha) else Color.Transparent)
                                            .clickable {
                                                showHighlightPopover = false
                                                showAlignPopover = !showAlignPopover
                                            }
                                    ) {
                                        Icon(
                                            imageVector = currentAlignIcon,
                                            contentDescription = "Text alignment",
                                            tint = if (isAlignHighlighted) editorChromeAccent else barIconTint,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = showAlignPopover,
                                        onDismissRequest = { showAlignPopover = false },
                                        shape = RoundedCornerShape(16.dp),
                                        containerColor = popoverBg,
                                        tonalElevation = 0.dp,
                                        shadowElevation = if (isAuroraDark) 14.dp else 10.dp,
                                        border = popoverBorder
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            listOf(
                                                Triple(NoteTextAlign.LEFT, Icons.AutoMirrored.Filled.FormatAlignLeft, "Left"),
                                                Triple(NoteTextAlign.CENTER, Icons.Default.FormatAlignCenter, "Center"),
                                                Triple(NoteTextAlign.RIGHT, Icons.AutoMirrored.Filled.FormatAlignRight, "Right")
                                            ).forEach { (alignOption, iconVec, label) ->
                                                val isAlignSelected = activeTextAlign == alignOption
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(
                                                            if (isAlignSelected) editorChromeAccent.copy(alpha = activeBgAlpha) else Color.Transparent
                                                        )
                                                        .clickable {
                                                            applyLineAlignment(alignOption)
                                                            showAlignPopover = false
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = iconVec,
                                                        contentDescription = "Align $label",
                                                        tint = if (isAlignSelected) editorChromeAccent else barIconTint,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = label,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = if (isAlignSelected) editorChromeAccent else barIconTint
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Subtle Divider
                                Box(
                                    modifier = Modifier
                                        .width(0.8.dp)
                                        .height(18.dp)
                                        .background(barDividerColor)
                                )

                                // Current cursor line metadata for Bullet, Numbered & Checkbox (-1 rule + coexistence)
                                val activeCursor = bodyValue.selection.start.coerceIn(0, bodyValue.text.length)
                                val activeLineStart = findLineStart(bodyValue.text, activeCursor)
                                val activeLineParsed = getParsedLineAt(bodyValue.text, activeLineStart)
                                val isBulletHighlighted = isBulletModeActive || activeLineParsed.hasBullet
                                val isNumberedHighlighted = !isBulletHighlighted && (isNumberedModeActive || activeLineParsed.hasNumbered)
                                val isCheckboxHighlighted = isCheckboxModeActive || activeLineParsed.hasCheckbox

                                fun applyLineFormatToggle(
                                    toggleBullet: Boolean,
                                    toggleCheckbox: Boolean,
                                    toggleNumbered: Boolean = false
                                ) {
                                    recordHistoryBeforeEdit(forceNew = true)
                                    if (noteImages.isNotEmpty()) {
                                        val markerRegex = Regex("\\n?\\[\\[AURORA_IMG:([^\\]]+)\\]\\]\\n?")
                                        val matches = markerRegex.findAll(bodyValue.text).toList()
                                        val segList = ArrayList<String>()
                                        var lastIdx = 0
                                        for (m in matches) {
                                            segList.add(bodyValue.text.substring(lastIdx, m.range.first))
                                            lastIdx = m.range.last + 1
                                        }
                                        segList.add(bodyValue.text.substring(lastIdx))
                                        while (segList.size <= noteImages.size) {
                                            segList.add("")
                                        }

                                        val targetSegIdx = activeSegIndex.coerceIn(0, segList.lastIndex)
                                        var segOffsetStart = 0
                                        for (i in 0 until targetSegIdx) {
                                            segOffsetStart += segList[i].length + "\n[[AURORA_IMG:${noteImages[i].id}]]\n".length
                                        }
                                        val segText = segList[targetSegIdx]
                                        val localCursor = (bodyValue.selection.start - segOffsetStart).coerceIn(0, segText.length)
                                        val lineStart = findLineStart(segText, localCursor)
                                        val lineEnd = findLineEnd(segText, lineStart)
                                        val parsed = getParsedLineAt(segText, lineStart)

                                        val nextBulletState = when {
                                            toggleBullet -> !parsed.hasBullet
                                            toggleNumbered -> false
                                            else -> parsed.hasBullet
                                        }
                                        val nextNumberedState = when {
                                            toggleNumbered -> !parsed.hasNumbered
                                            toggleBullet -> false
                                            else -> parsed.hasNumbered
                                        }
                                        val nextCheckboxState = if (toggleCheckbox) !parsed.hasCheckbox else parsed.hasCheckbox
                                        isBulletModeActive = nextBulletState
                                        isNumberedModeActive = nextNumberedState && !nextBulletState
                                        isCheckboxModeActive = nextCheckboxState

                                        val nextNumPrefix = if (nextNumberedState && !nextBulletState) {
                                            val num = if (parsed.hasNumbered && parsed.numberValue != null) {
                                                parsed.numberValue
                                            } else {
                                                (computePreviousLineNumber(segText, lineStart) + 1).coerceIn(1, 9999)
                                            }
                                            "$num. "
                                        } else {
                                            ""
                                        }
                                        val newPrefix = (if (nextCheckboxState) {
                                            if (parsed.hasCheckbox) parsed.checkboxPrefix else UNCHECKED_BOX_PREFIX
                                        } else "") + (if (nextBulletState) BULLET_LINE_PREFIX else nextNumPrefix)

                                        val rebuiltLine = newPrefix + parsed.cleanBody
                                        val newSegText = segText.substring(0, lineStart) + rebuiltLine + segText.substring(lineEnd)
                                        val offsetInBody = (localCursor - (lineStart + parsed.totalPrefixLength)).coerceIn(0, parsed.cleanBody.length)
                                        val targetInBody = if (localCursor >= lineEnd - 1) parsed.cleanBody.length else offsetInBody
                                        val newLocalCursor = (lineStart + newPrefix.length + targetInBody).coerceIn(0, newSegText.length)

                                        segList[targetSegIdx] = newSegText
                                        val sb = StringBuilder()
                                        var newGlobalCursor = 0
                                        for (i in segList.indices) {
                                            if (i == targetSegIdx) {
                                                newGlobalCursor = sb.length + newLocalCursor
                                            }
                                            sb.append(segList[i])
                                            if (i < noteImages.size) {
                                                sb.append("\n[[AURORA_IMG:${noteImages[i].id}]]\n")
                                            }
                                        }
                                        val fullNewText = sb.toString()
                                        val clampedGlobal = clampSelectionToMinusOneRule(
                                            fullNewText,
                                            TextRange(newGlobalCursor.coerceIn(0, fullNewText.length))
                                        )
                                        pendingToolbarCursorOverride = clampedGlobal.start
                                        pendingToolbarTimestamp = System.currentTimeMillis()
                                        charSpans = applyTextEditToSpans(
                                            oldText = bodyValue.text,
                                            newText = fullNewText,
                                            oldSpans = charSpans,
                                            activeSizeMode = TextSizeMode.SMALL,
                                            isBoldActive = false,
                                            isItalicActive = false
                                        )
                                        if (segText.isEmpty() && activeTextAlign != NoteTextAlign.LEFT) {
                                            val segGlobalLine = getLineIndexAtOffset(fullNewText, clampedGlobal.start)
                                            val updatedAligns = HashMap(lineAlignments)
                                            updatedAligns[segGlobalLine] = activeTextAlign
                                            lineAlignments = updatedAligns
                                        }
                                        bodyValue = TextFieldValue(
                                            text = fullNewText,
                                            selection = clampedGlobal,
                                            composition = null
                                        )
                                        requestActiveEditorFocus()
                                        markNoteDirty()
                                    } else {
                                        val text = bodyValue.text
                                        val cursor = bodyValue.selection.start.coerceIn(0, text.length)
                                        val lineStart = findLineStart(text, cursor)
                                        val lineEnd = findLineEnd(text, lineStart)
                                        val parsed = getParsedLineAt(text, lineStart)

                                        val nextBulletState = when {
                                            toggleBullet -> !parsed.hasBullet
                                            toggleNumbered -> false
                                            else -> parsed.hasBullet
                                        }
                                        val nextNumberedState = when {
                                            toggleNumbered -> !parsed.hasNumbered
                                            toggleBullet -> false
                                            else -> parsed.hasNumbered
                                        }
                                        val nextCheckboxState = if (toggleCheckbox) !parsed.hasCheckbox else parsed.hasCheckbox
                                        isBulletModeActive = nextBulletState
                                        isNumberedModeActive = nextNumberedState && !nextBulletState
                                        isCheckboxModeActive = nextCheckboxState

                                        val nextNumPrefix = if (nextNumberedState && !nextBulletState) {
                                            val num = if (parsed.hasNumbered && parsed.numberValue != null) {
                                                parsed.numberValue
                                            } else {
                                                (computePreviousLineNumber(text, lineStart) + 1).coerceIn(1, 9999)
                                            }
                                            "$num. "
                                        } else {
                                            ""
                                        }
                                        val newPrefix = (if (nextCheckboxState) {
                                            if (parsed.hasCheckbox) parsed.checkboxPrefix else UNCHECKED_BOX_PREFIX
                                        } else "") + (if (nextBulletState) BULLET_LINE_PREFIX else nextNumPrefix)

                                        val rebuiltLine = newPrefix + parsed.cleanBody
                                        val newText = text.substring(0, lineStart) + rebuiltLine + text.substring(lineEnd)
                                        val offsetInBody = (cursor - (lineStart + parsed.totalPrefixLength)).coerceIn(0, parsed.cleanBody.length)
                                        val targetInBody = if (cursor >= lineEnd - 1) parsed.cleanBody.length else offsetInBody
                                        val newCursor = (lineStart + newPrefix.length + targetInBody).coerceIn(0, newText.length)
                                        val clampedSel = clampSelectionToMinusOneRule(newText, TextRange(newCursor))

                                        pendingToolbarCursorOverride = clampedSel.start
                                        pendingToolbarTimestamp = System.currentTimeMillis()

                                        charSpans = applyTextEditToSpans(
                                            oldText = text,
                                            newText = newText,
                                            oldSpans = charSpans,
                                            activeSizeMode = TextSizeMode.SMALL,
                                            isBoldActive = false,
                                            isItalicActive = false
                                        )
                                        if (text.isEmpty() && activeTextAlign != NoteTextAlign.LEFT) {
                                            val updatedAligns = HashMap(lineAlignments)
                                            updatedAligns[0] = activeTextAlign
                                            lineAlignments = updatedAligns
                                        }
                                        bodyValue = TextFieldValue(
                                            text = newText,
                                            selection = clampedSel,
                                            composition = null
                                        )
                                        requestActiveEditorFocus()
                                        markNoteDirty()
                                    }
                                }

                                // Bullet List
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 34.dp, height = 38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isBulletHighlighted) editorChromeAccent.copy(alpha = activeBgAlpha) else Color.Transparent)
                                        .clickable {
                                            applyLineFormatToggle(toggleBullet = true, toggleCheckbox = false, toggleNumbered = false)
                                        }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.FormatListBulleted,
                                        contentDescription = "Bullet List",
                                        tint = if (isBulletHighlighted) editorChromeAccent else barIconTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                // Numbered List
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 34.dp, height = 38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isNumberedHighlighted) editorChromeAccent.copy(alpha = activeBgAlpha) else Color.Transparent)
                                        .clickable {
                                            applyLineFormatToggle(toggleBullet = false, toggleCheckbox = false, toggleNumbered = true)
                                        }
                                ) {
                                    Icon(
                                        Icons.Default.FormatListNumbered,
                                        contentDescription = "Numbered List",
                                        tint = if (isNumberedHighlighted) editorChromeAccent else barIconTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                // Checklist
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 34.dp, height = 38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isCheckboxHighlighted) editorChromeAccent.copy(alpha = activeBgAlpha) else Color.Transparent)
                                        .clickable {
                                            applyLineFormatToggle(toggleBullet = false, toggleCheckbox = true, toggleNumbered = false)
                                        }
                                ) {
                                    Icon(
                                        Icons.Default.CheckBox,
                                        contentDescription = "Toggle Line Checkbox",
                                        tint = if (isCheckboxHighlighted) editorChromeAccent else barIconTint,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                // Insert Image
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 32.dp, height = 38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            imagePickerLauncher.launch("image/*")
                                        }
                                ) {
                                    Icon(
                                        Icons.Default.Image,
                                        contentDescription = "Insert Image",
                                        tint = barIconTint,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                // One-way Handwriting Paintbrush Toggle (blank unlocked notes only)
                                if (!isMethodLocked && title.isEmpty() && bodyValue.text.isEmpty() && checklistItems.isEmpty() && noteImages.isEmpty()) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(width = 32.dp, height = 38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(editorChromeAccent.copy(alpha = activeBgAlpha))
                                            .clickable {
                                                inkToolState.selectedTool = StrokeTool.PEN
                                                currentNoteType = NoteType.HANDWRITING
                                                isMethodLocked = true
                                                focusManager.clearFocus(force = true)
                                                keyboardController?.hide()
                                                markNoteDirty()
                                            }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Brush,
                                            contentDescription = "Switch to Handwriting Mode",
                                            tint = editorChromeAccent,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(if (isFullscreenFocus || isHandwritingMode) PaddingValues(0.dp) else innerPadding)
                .onSizeChanged { viewportHeightPx = it.height },
            contentAlignment = Alignment.TopCenter
        ) {
            if (isHandwritingMode) {
                val latestExitEditor by rememberUpdatedState { handleExitEditor() }
                val latestOpenTitleDialog by rememberUpdatedState {
                    renameTitleInput = title
                    showRenameTitleDialog = true
                }
                val latestInkUndo by rememberUpdatedState { performInkUndo() }
                val latestInkRedo by rememberUpdatedState { performInkRedo() }
                val latestSaveStay by rememberUpdatedState { handleSaveStayInEditor() }
                val latestOpenShare by rememberUpdatedState { showShareDialog = true }
                val latestToggleFullscreen by rememberUpdatedState { isFullscreenFocus = !isFullscreenFocus }
                val latestSelectBackground by rememberUpdatedState { nextBg: PageBackground ->
                    inkPrefs.edit().putString("background", nextBg.name).apply()
                    if (nextBg != inkPageBackground) {
                        inkUndoStack.add(
                            InkUndoAction.ChangeBackground(
                                prevBackground = inkPageBackground,
                                nextBackground = nextBg
                            )
                        )
                        inkRedoStack.clear()
                        inkPageBackground = nextBg
                        inkModifiedSinceOpen = true
                        inkPreviewDirty = true
                        inkPreviewRevision++
                        inkBatchRevision++
                        markNoteDirty()
                    }
                }
                val latestStrokeStarted by rememberUpdatedState { strokeId: String, points: List<com.aurora.notes.model.InkPoint>, colorArgb: Int, baseWidthPx: Float ->
                    val existingIdx = findInkStrokeIndex(strokeId)
                    val encoded = InkPointBlobCodec.encode(points)
                    if (existingIdx >= 0) {
                        inkStrokes[existingIdx] = inkStrokes[existingIdx].copy(
                            colorArgb = colorArgb,
                            baseWidthPx = baseWidthPx,
                            isErased = false,
                            points = encoded
                        )
                    } else {
                        val nextZ = nextInkZOrder++
                        val activeBrush = if (inkToolState.selectedTool.isDrawingBrush()) {
                            inkToolState.selectedTool
                        } else {
                            inkToolState.lastBrushTool
                        }
                        inkStrokes.add(
                            InkStroke(
                                id = strokeId,
                                pageId = inkPageId,
                                zOrder = nextZ,
                                tool = activeBrush,
                                colorArgb = colorArgb,
                                baseWidthPx = baseWidthPx,
                                isErased = false,
                                points = encoded
                            )
                        )
                    }
                    dirtyEraseStrokeIds.remove(strokeId)
                    dirtyRestoreStrokeIds.remove(strokeId)
                    dirtyUpsertStrokeIds.add(strokeId)
                    isMethodLocked = true
                    inkModifiedSinceOpen = true
                    inkImmediateFlushPending = true
                    inkBatchRevision++
                    markNoteDirty()
                }
                val latestStrokeUpdated by rememberUpdatedState { strokeId: String, points: List<com.aurora.notes.model.InkPoint>, colorArgb: Int, baseWidthPx: Float ->
                    val encoded = InkPointBlobCodec.encode(points)
                    val idx = findInkStrokeIndex(strokeId)
                    if (idx >= 0) {
                        inkStrokes[idx] = inkStrokes[idx].copy(
                            colorArgb = colorArgb,
                            baseWidthPx = baseWidthPx,
                            points = encoded
                        )
                    } else {
                        val nextZ = nextInkZOrder++
                        val activeBrush = if (inkToolState.selectedTool.isDrawingBrush()) {
                            inkToolState.selectedTool
                        } else {
                            inkToolState.lastBrushTool
                        }
                        inkStrokes.add(
                            InkStroke(
                                id = strokeId,
                                pageId = inkPageId,
                                zOrder = nextZ,
                                tool = activeBrush,
                                colorArgb = colorArgb,
                                baseWidthPx = baseWidthPx,
                                isErased = false,
                                points = encoded
                            )
                        )
                    }
                    dirtyUpsertStrokeIds.add(strokeId)
                    inkModifiedSinceOpen = true
                    inkBatchRevision++
                    markNoteDirty()
                }
                val latestStrokeFinished by rememberUpdatedState { strokeId: String, points: List<com.aurora.notes.model.InkPoint>, colorArgb: Int, baseWidthPx: Float ->
                    val encoded = InkPointBlobCodec.encode(points)
                    val idx = findInkStrokeIndex(strokeId)
                    if (idx >= 0) {
                        inkStrokes[idx] = inkStrokes[idx].copy(
                            colorArgb = colorArgb,
                            baseWidthPx = baseWidthPx,
                            isErased = false,
                            points = encoded
                        )
                    } else {
                        val nextZ = nextInkZOrder++
                        val activeBrush = if (inkToolState.selectedTool.isDrawingBrush()) {
                            inkToolState.selectedTool
                        } else {
                            inkToolState.lastBrushTool
                        }
                        inkStrokes.add(
                            InkStroke(
                                id = strokeId,
                                pageId = inkPageId,
                                zOrder = nextZ,
                                tool = activeBrush,
                                colorArgb = colorArgb,
                                baseWidthPx = baseWidthPx,
                                isErased = false,
                                points = encoded
                            )
                        )
                    }
                    inkUndoStack.add(InkUndoAction.AddStroke(strokeId))
                    inkRedoStack.clear()
                    dirtyEraseStrokeIds.remove(strokeId)
                    dirtyRestoreStrokeIds.remove(strokeId)
                    dirtyUpsertStrokeIds.add(strokeId)
                    inkModifiedSinceOpen = true
                    inkPreviewDirty = true
                    inkPreviewRevision++
                    inkImmediateFlushPending = true
                    inkBatchRevision++
                    markNoteDirty()
                }
                val latestEraseSplitApplied by rememberUpdatedState { removedIds: List<String>, addedStrokes: List<InkStroke> ->
                    if (removedIds.isNotEmpty() || addedStrokes.isNotEmpty()) {
                        val removedSet = HashSet(removedIds)
                        val removeIndices = mutableListOf<Int>()
                        for (i in inkStrokes.indices) {
                            val s = inkStrokes[i]
                            if (s.id in removedSet && !s.isErased) {
                                if (activeEraseCreatedIds.remove(s.id)) {
                                    dirtyUpsertStrokeIds.remove(s.id)
                                    removeIndices.add(i)
                                } else {
                                    inkStrokes[i] = s.copy(isErased = true)
                                    activeEraseRemovedOriginals.add(s.id)
                                    dirtyRestoreStrokeIds.remove(s.id)
                                    dirtyEraseStrokeIds.add(s.id)
                                }
                            }
                        }
                        for (rIdx in removeIndices.asReversed()) {
                            inkStrokes.removeAt(rIdx)
                        }
                        for (added in addedStrokes) {
                            inkStrokes.add(added)
                            if (added.zOrder >= nextInkZOrder) {
                                nextInkZOrder = added.zOrder + 1
                            }
                            activeEraseCreatedIds.add(added.id)
                            dirtyUpsertStrokeIds.add(added.id)
                        }
                        inkModifiedSinceOpen = true
                        markNoteDirty()
                    }
                }
                val latestEraseGestureComplete by rememberUpdatedState {
                    if (activeEraseRemovedOriginals.isNotEmpty() || activeEraseCreatedIds.isNotEmpty()) {
                        val createdSet = HashSet(activeEraseCreatedIds)
                        val survivingAdded = if (createdSet.isEmpty()) {
                            emptyList()
                        } else {
                            inkStrokes.filter { it.id in createdSet && !it.isErased }
                        }
                        inkUndoStack.add(
                            InkUndoAction.EraseSplit(
                                removedStrokeIds = activeEraseRemovedOriginals.toList(),
                                addedStrokes = survivingAdded
                            )
                        )
                        inkRedoStack.clear()
                        activeEraseRemovedOriginals.clear()
                        activeEraseCreatedIds.clear()
                        inkPreviewDirty = true
                        inkPreviewRevision++
                        inkImmediateFlushPending = true
                        inkBatchRevision++
                    }
                }

                val stableOnBackClick = remember(note.id) { { latestExitEditor() } }
                val stableOnTitleClick = remember(note.id) { { latestOpenTitleDialog() } }
                val stableOnUndoClick = remember(note.id) { { latestInkUndo() } }
                val stableOnRedoClick = remember(note.id) { { latestInkRedo() } }
                val stableOnSaveClick = remember(note.id) { { latestSaveStay() } }
                val stableOnShareClick = remember(note.id) { { latestOpenShare() } }
                val stableOnToggleFullscreen = remember(note.id) { { latestToggleFullscreen() } }
                val stableOnSelectTool = remember(note.id, inkToolState, inkPrefs) {
                    { tool: StrokeTool ->
                        inkToolState.selectedTool = tool
                        if (tool.isDrawingBrush()) {
                            inkToolState.lastBrushTool = tool
                            inkPrefs.edit().putString("brushTool", tool.name).apply()
                        }
                    }
                }
                val stableOnSelectColor = remember(note.id, inkToolState, inkPrefs) {
                    { color: Int ->
                        inkToolState.selectedColorArgb = color
                        inkPrefs.edit().putInt("colorArgb", color).apply()
                    }
                }
                val stableOnSelectWidth = remember(note.id, inkToolState, inkPrefs) {
                    { width: Float ->
                        inkToolState.selectedWidthPx = width
                        inkPrefs.edit().putFloat("widthPx", width).apply()
                    }
                }
                val stableOnSelectEraserRadius = remember(note.id, inkToolState, inkPrefs) {
                    { radiusDp: Float ->
                        inkToolState.selectedEraserRadiusDp = radiusDp
                        inkPrefs.edit().putFloat("eraserRadiusDp", radiusDp).apply()
                    }
                }
                val stableOnSelectBackground = remember(note.id) { { nextBg: PageBackground -> latestSelectBackground(nextBg) } }
                val stableOnStrokeStarted = remember(note.id) {
                    { strokeId: String, points: List<com.aurora.notes.model.InkPoint>, colorArgb: Int, baseWidthPx: Float ->
                        latestStrokeStarted(strokeId, points, colorArgb, baseWidthPx)
                    }
                }
                val stableOnStrokeUpdated = remember(note.id) {
                    { strokeId: String, points: List<com.aurora.notes.model.InkPoint>, colorArgb: Int, baseWidthPx: Float ->
                        latestStrokeUpdated(strokeId, points, colorArgb, baseWidthPx)
                    }
                }
                val stableOnStrokeFinished = remember(note.id) {
                    { strokeId: String, points: List<com.aurora.notes.model.InkPoint>, colorArgb: Int, baseWidthPx: Float ->
                        latestStrokeFinished(strokeId, points, colorArgb, baseWidthPx)
                    }
                }
                val stableOnEraseSplitApplied = remember(note.id) {
                    { removedIds: List<String>, addedStrokes: List<InkStroke> ->
                        latestEraseSplitApplied(removedIds, addedStrokes)
                    }
                }
                val stableOnEraseGestureComplete = remember(note.id) { { latestEraseGestureComplete() } }

                Box(modifier = Modifier.fillMaxSize()) {
                    HandwritingCanvas(
                        strokes = inkStrokes,
                        pageBackground = inkPageBackground,
                        toolState = inkToolState,
                        isReadOnly = isReadOnly,
                        isFullscreenFocus = isFullscreenFocus,
                        isOpeningTransitionActive = isRevealAnimating,
                        topBarOverlayPadding = if (isFullscreenFocus) 0.dp else innerPadding.calculateTopPadding(),
                        noteTitle = title,
                        canUndo = inkUndoStack.isNotEmpty(),
                        canRedo = inkRedoStack.isNotEmpty(),
                        isSavedClean = isSavedClean,
                        showSavedIndicator = showSavedIndicator,
                        showIntegratedHeader = !isReadOnly,
                        onBackClick = stableOnBackClick,
                        onTitleClick = stableOnTitleClick,
                        onUndoClick = stableOnUndoClick,
                        onRedoClick = stableOnRedoClick,
                        onSaveClick = stableOnSaveClick,
                        onShareClick = stableOnShareClick,
                        onToggleFullscreen = stableOnToggleFullscreen,
                        onSelectTool = stableOnSelectTool,
                        onSelectColor = stableOnSelectColor,
                        onSelectWidth = stableOnSelectWidth,
                        onSelectEraserRadius = stableOnSelectEraserRadius,
                        onSelectBackground = stableOnSelectBackground,
                        onStrokeStarted = stableOnStrokeStarted,
                        onStrokeUpdated = stableOnStrokeUpdated,
                        onStrokeFinished = stableOnStrokeFinished,
                        onEraseSplitApplied = stableOnEraseSplitApplied,
                        onEraseGestureComplete = stableOnEraseGestureComplete,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Floating Controls when Fullscreen Focus is active (no selector buttons taking up canvas space)
                    if (isFullscreenFocus) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, editorChromeAccent.copy(alpha = 0.5f)),
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .statusBarsPadding()
                                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                                .padding(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                val canUndo = inkUndoStack.isNotEmpty()
                                IconButton(
                                    onClick = { performInkUndo() },
                                    enabled = canUndo,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = "Undo",
                                        tint = if (canUndo) editorChromeAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                val canRedo = inkRedoStack.isNotEmpty()
                                IconButton(
                                    onClick = { performInkRedo() },
                                    enabled = canRedo,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Redo,
                                        contentDescription = "Redo",
                                        tint = if (canRedo) editorChromeAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { handleSaveStayInEditor() },
                                    enabled = !isSavedClean,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = when {
                                            !isSavedClean -> "Save"
                                            showSavedIndicator -> "Saved"
                                            else -> "Nothing to save"
                                        },
                                        tint = when {
                                            !isSavedClean -> editorChromeAccent
                                            showSavedIndicator -> Color(0xFF10B981)
                                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { isFullscreenFocus = false },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CloseFullscreen,
                                        contentDescription = "Exit Fullscreen",
                                        tint = editorChromeAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth()
                    .widthIn(max = adaptive.editorMaxWidth)
                    .verticalScroll(editorScrollState)
                    .padding(horizontal = if (adaptive.isTablet) 28.dp else 16.dp, vertical = if (adaptive.isTablet) 16.dp else 12.dp)
            ) {
                // Read-only context is presented quietly in the metadata line below the title.

                // Note Title Input
                BasicTextField(
                    value = title,
                    onValueChange = {
                        if (!isReadOnly) {
                            val didChange = it != title
                            if (didChange) {
                                recordTextEditBeforeChange(
                                    field = "title",
                                    oldText = title,
                                    newText = it
                                )
                            }
                            title = it
                            if (didChange) {
                                markNoteDirty()
                            }
                        }
                    },
                    readOnly = isReadOnly,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    textStyle = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    cursorBrush = SolidColor(editorChromeAccent),
                    decorationBox = { innerTextField ->
                        if (title.isEmpty()) {
                            Text(
                                text = "Title",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f)
                                )
                            )
                        }
                        innerTextField()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp)
                )

                // Spacious Metadata Row: Last Edited + Word/Letter Counter + Inline Tag Trigger
                val editorDateFormat = remember { SimpleDateFormat("MMM d, h:mm a", Locale.US) }
                val formattedLastEdited = remember(displayedUpdatedAt) {
                    editorDateFormat.format(Date(displayedUpdatedAt))
                }
                val wordLabel = if (wordLetterStats.words == 1) "word" else "words"
                val letterLabel = if (wordLetterStats.letters == 1) "letter" else "letters"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Edited $formattedLastEdited",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f)
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${wordLetterStats.words} $wordLabel · ${wordLetterStats.letters} $letterLabel",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isReadOnly) {
                            Text(
                                text = if (isTrashedReadOnly) "In Trash · Read-only" else "Archived · Read-only",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = if (isTrashedReadOnly) {
                                        AuroraDangerRed.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.48f)
                                    }
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!isReadOnly) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = if (isDynamicColors) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                            } else if (isAuroraDark) Color(0xFF1E1728) else Color(0xFFFAF8FD),
                            border = BorderStroke(
                                1.dp,
                                if (isDynamicColors) {
                                    MaterialTheme.colorScheme.outlineVariant
                                } else if (isAuroraDark) Color(0xFF342848) else Color(0xFFE2D6F2)
                            ),
                            modifier = Modifier.clickable {
                                renameTitleInput = title
                                showRenameTitleDialog = true
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tag,
                                    contentDescription = "Edit title and tags",
                                    tint = editorChromeAccent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = if (tags.isNotEmpty()) {
                                        "#${tags.first().take(12)}${if (tags.size > 1) " +${tags.size - 1}" else ""}"
                                    } else {
                                        "Add tag"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.sp,
                                        color = if (isDynamicColors) {
                                            editorChromeAccent
                                        } else if (isAuroraDark) Color(0xFFC296FD) else AuroraRoyalViolet
                                    )
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), thickness = 0.8.dp)
                Spacer(modifier = Modifier.height(12.dp))

                // Interactive Checklist Section (read-only when archived)
                if (checklistItems.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        checklistItems.forEachIndexed { idx, item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Checkbox(
                                    checked = item.completed,
                                    enabled = !isReadOnly,
                                    onCheckedChange = { checked ->
                                        if (!isReadOnly) {
                                            recordHistoryBeforeEdit(forceNew = true)
                                            checklistItems[idx] = item.copy(completed = checked)
                                            markNoteDirty()
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = editorChromeAccent),
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                val itemLinks = remember(item.text) { LinkHelper.extractLinks(item.text) }
                                var itemLayoutResult by remember(item.text) { mutableStateOf<TextLayoutResult?>(null) }
                                Text(
                                    text = LinkHelper.buildLinkAnnotatedString(item.text),
                                    onTextLayout = { itemLayoutResult = it },
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.sp,
                                        textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None,
                                        color = if (item.completed) {
                                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.onBackground
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .strictLinkTapDetector(
                                            enabled = itemLinks.isNotEmpty(),
                                            getLinks = { itemLinks },
                                            getLayout = { itemLayoutResult },
                                            getTextLength = { item.text.length },
                                            onOpenUrl = { url ->
                                                LinkHelper.openUrlInDefaultBrowser(context, url)
                                            }
                                        )
                                )
                                if (!isReadOnly) {
                                    IconButton(
                                        onClick = {
                                            recordHistoryBeforeEdit(forceNew = true)
                                            checklistItems.removeAt(idx)
                                            markNoteDirty()
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove item",
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                        if (!isReadOnly) {
                            TextButton(
                                onClick = { showAddChecklistDialog = true },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = editorChromeAccent)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add checklist item", fontSize = 12.sp, color = editorChromeAccent)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), thickness = 0.6.dp)
                    }
                }

                // Link preview pill row removed; inline links open strictly when tapping the URL text itself.

                // Segmented Note Body + Dedicated Lossless Image Blocks:
                // Users can only write ABOVE and UNDER an image (never behind or next to it).
                // Clicking an image brings up a small window next to the pushed image with Resize (extends downward) and Delete (removes image and pulls text up).
                if (noteImages.isEmpty()) {
                    BasicTextField(
                        value = bodyValue,
                        onValueChange = { newValue ->
                            activeImageMenuId = null
                            val oldText = bodyValue.text
                            val newText = newValue.text

                            if (oldText == newText &&
                                newValue.selection.collapsed &&
                                bodyValue.selection.collapsed &&
                                newValue.selection != bodyValue.selection
                            ) {
                                val tappedOffset = newValue.selection.start.coerceIn(0, newText.length)
                                val tappedLineStart = findLineStart(newText, tappedOffset)
                                val parsed = getParsedLineAt(newText, tappedLineStart)

                                if (!isReadOnly && parsed.hasCheckbox && tappedOffset in tappedLineStart..(tappedLineStart + 1)) {
                                    recordHistoryBeforeEdit(forceNew = true)
                                    val isCurrentlyChecked = newText.startsWith(CHECKED_BOX_PREFIX, tappedLineStart)
                                    val replacementPrefix = if (isCurrentlyChecked) UNCHECKED_BOX_PREFIX else CHECKED_BOX_PREFIX
                                    val toggledText = newText.substring(0, tappedLineStart) +
                                        replacementPrefix +
                                        newText.substring(tappedLineStart + 2)
                                    bodyValue = TextFieldValue(
                                        text = toggledText,
                                        selection = TextRange((tappedLineStart + parsed.totalPrefixLength).coerceAtMost(toggledText.length))
                                    )
                                    markNoteDirty()
                                    return@BasicTextField
                                }

                                // Link clicks are handled strictly by glyph bounding-box hit testing in strictLinkTapDetector.
                            }

                            if (isReadOnly) {
                                // Allow native text selection handles even in read-only mode
                                bodyValue = bodyValue.copy(selection = newValue.selection)
                                return@BasicTextField
                            }

                            val effectiveSelection = if (
                                oldText == newText &&
                                newValue.selection.collapsed &&
                                pendingToolbarCursorOverride >= 0 &&
                                (System.currentTimeMillis() - pendingToolbarTimestamp) < 350L
                            ) {
                                TextRange(pendingToolbarCursorOverride.coerceIn(0, newText.length))
                            } else {
                                newValue.selection
                            }

                            val oldCursorBeforeEdit = bodyValue.selection.start
                            val normResult = normalizeCheckboxLinesAfterEdit(
                                oldText = oldText,
                                newText = newText,
                                newSelection = effectiveSelection,
                                isCheckboxModeActive = isCheckboxModeActive,
                                isBulletModeActive = isBulletModeActive,
                                isNumberedModeActive = isNumberedModeActive
                            )
                            val normalizedText = normResult.text
                            val clampedSelection = normResult.selection

                            if (oldText != normalizedText) {
                                recordTextEditBeforeChange(
                                    field = "body",
                                    oldText = oldText,
                                    newText = normalizedText,
                                    wasComposing = bodyValue.composition != null
                                )
                                charSpans = applyTextEditToSpans(
                                    oldText = oldText,
                                    newText = normalizedText,
                                    oldSpans = charSpans,
                                    activeSizeMode = activeSizeMode,
                                    isBoldActive = isBoldActive,
                                    isItalicActive = isItalicActive,
                                    activeHighlight = activeHighlight?.id,
                                    isUnderlineActive = isUnderlineActive,
                                    isStrikethroughActive = isStrikethroughActive
                                )
                                val updatedAlignments = applyTextEditToLineAlignments(
                                    oldText = oldText,
                                    newText = normalizedText,
                                    oldAlignments = lineAlignments,
                                    activeAlign = activeTextAlign,
                                    cursorBeforeEdit = oldCursorBeforeEdit
                                )
                                lineAlignments = updatedAlignments
                                val curLineIdx = getLineIndexAtOffset(normalizedText, clampedSelection.start)
                                activeTextAlign = updatedAlignments[curLineIdx] ?: if (normalizedText.isEmpty()) activeTextAlign else NoteTextAlign.LEFT
                                if (normResult.didRemovePrefix) {
                                    isCheckboxModeActive = normResult.removedLineHasCheckbox
                                    isBulletModeActive = normResult.removedLineHasBullet
                                    isNumberedModeActive = normResult.removedLineHasNumbered
                                } else if (
                                    normalizedText.length < oldText.length &&
                                    normalizedText.count { it == '\n' } <= oldText.count { it == '\n' }
                                ) {
                                    val postLineStart = findLineStart(normalizedText, clampedSelection.start)
                                    val postParsed = getParsedLineAt(normalizedText, postLineStart)
                                    isCheckboxModeActive = postParsed.hasCheckbox
                                    isBulletModeActive = postParsed.hasBullet
                                    isNumberedModeActive = postParsed.hasNumbered
                                }
                                markNoteDirty()
                                lastSyncedLineStart = findLineStart(normalizedText, clampedSelection.start)
                            } else {
                                val newLineStart = findLineStart(normalizedText, clampedSelection.start)
                                if (newLineStart != lastSyncedLineStart) {
                                    lastSyncedLineStart = newLineStart
                                    val movedLineParsed = getParsedLineAt(normalizedText, newLineStart)
                                    isCheckboxModeActive = movedLineParsed.hasCheckbox
                                    isBulletModeActive = movedLineParsed.hasBullet
                                    isNumberedModeActive = movedLineParsed.hasNumbered
                                    val movedLineIdx = getLineIndexAtOffset(normalizedText, clampedSelection.start)
                                    activeTextAlign = lineAlignments[movedLineIdx] ?: if (normalizedText.isEmpty()) activeTextAlign else NoteTextAlign.LEFT
                                }
                            }
                            val clearCompForStrike = shouldClearCompositionForStrikethrough(
                                text = normalizedText,
                                composition = newValue.composition,
                                spans = charSpans,
                                isStrikethroughActive = isStrikethroughActive
                            )
                            bodyValue = if (normalizedText == newValue.text && clampedSelection == newValue.selection && !clearCompForStrike) {
                                newValue
                            } else {
                                TextFieldValue(
                                    text = normalizedText,
                                    selection = clampedSelection,
                                    composition = if (normalizedText != newValue.text || clearCompForStrike) null else newValue.composition
                                )
                            }
                        },
                        readOnly = isReadOnly,
                        singleLine = false,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Default
                        ),
                        onTextLayout = { textLayoutResult = it },
                        visualTransformation = richVisualTransformation,
                        textStyle = TextStyle(
                            fontSize = 15.sp,
                            lineHeight = 23.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = when {
                                bodyValue.text.isEmpty() -> activeTextAlign.toComposeTextAlign()
                                bodyValue.text.endsWith("\n") -> {
                                    val trailingLineIdx = bodyValue.text.count { it == '\n' }
                                    val cursorLineIdx = getLineIndexAtOffset(bodyValue.text, bodyValue.selection.start)
                                    val trailingAlign = lineAlignments[trailingLineIdx]
                                        ?: if (cursorLineIdx == trailingLineIdx) activeTextAlign else NoteTextAlign.LEFT
                                    trailingAlign.toComposeTextAlign()
                                }
                                else -> TextAlign.Left
                            }
                        ),
                        cursorBrush = SolidColor(editorChromeAccent),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 360.dp)
                            ) {
                                if (bodyValue.text.isEmpty() && !isReadOnly) {
                                    Text(
                                        text = "Start typing your note here...",
                                        modifier = Modifier.fillMaxWidth(),
                                        style = TextStyle(
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f),
                                            textAlign = activeTextAlign.toComposeTextAlign()
                                        )
                                    )
                                }
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    propagateMinConstraints = true
                                ) {
                                    innerTextField()
                                }
                                if (checkboxPopToken > 0 && checkboxPopSegIdx == -1) {
                                    AuroraCheckboxPopBurst(
                                        triggerToken = checkboxPopToken,
                                        accentColor = editorChromeAccent,
                                        size = 18.dp,
                                        modifier = Modifier.offset {
                                            IntOffset(
                                                (checkboxPopCenterPx.x - checkboxBurstHalfPx).roundToInt(),
                                                (checkboxPopCenterPx.y - checkboxBurstHalfPx).roundToInt()
                                            )
                                        }
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 360.dp)
                            .focusRequester(bodyFocusRequester)
                            .onFocusChanged { focusState ->
                                isBodyTextFocused = focusState.isFocused
                            }
                            .checkboxPrefixTapDetector(
                                enabled = !isReadOnly,
                                hitWidthPx = checkboxHitWidthPx,
                                getText = { bodyValue.text },
                                getLayout = { textLayoutResult },
                                onToggleLineCheckbox = { tappedLineStart, parsed ->
                                    val curText = bodyValue.text
                                    if (tappedLineStart + 2 <= curText.length) {
                                        recordHistoryBeforeEdit(forceNew = true)
                                        val isCurrentlyChecked = curText.startsWith(CHECKED_BOX_PREFIX, tappedLineStart)
                                        val replacementPrefix = if (isCurrentlyChecked) UNCHECKED_BOX_PREFIX else CHECKED_BOX_PREFIX
                                        val toggledText = curText.substring(0, tappedLineStart) +
                                            replacementPrefix +
                                            curText.substring(tappedLineStart + 2)
                                        if (!isCurrentlyChecked) {
                                            val box = textLayoutResult?.let { layout ->
                                                runCatching { layout.getBoundingBox(tappedLineStart.coerceIn(0, (curText.length - 1).coerceAtLeast(0))) }.getOrNull()
                                            }
                                            if (box != null) {
                                                checkboxPopCenterPx = androidx.compose.ui.geometry.Offset(box.center.x, box.center.y)
                                                checkboxPopSegIdx = -1
                                                checkboxPopToken += 1
                                            }
                                            editorHaptic.performHapticFeedback(
                                                androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
                                            )
                                        }
                                        bodyValue = TextFieldValue(
                                            text = toggledText,
                                            selection = TextRange((tappedLineStart + parsed.totalPrefixLength).coerceAtMost(toggledText.length))
                                        )
                                        markNoteDirty()
                                    }
                                }
                            )
                            .strictLinkTapDetector(
                                enabled = detectedBodyLinks.isNotEmpty(),
                                getLinks = { detectedBodyLinks },
                                getLayout = { textLayoutResult },
                                getTextLength = { bodyValue.text.length },
                                onOpenUrl = { url ->
                                    LinkHelper.openUrlInDefaultBrowser(context, url)
                                }
                            )
                            .onGloballyPositioned { coords ->
                                bodyTopInColumnPx = coords.positionInParent().y
                            }
                    )
                } else {
                    // Split note content by [[AURORA_IMG:<id>]] markers so text is strictly ABOVE and UNDER each image
                    val matches = remember(bodyValue.text) { SEGMENT_MARKER_REGEX.findAll(bodyValue.text).toList() }
                    val textSegments = remember(bodyValue.text, noteImages.size) {
                        val list = ArrayList<String>()
                        var lastIdx = 0
                        for (m in matches) {
                            list.add(bodyValue.text.substring(lastIdx, m.range.first))
                            lastIdx = m.range.last + 1
                        }
                        list.add(bodyValue.text.substring(lastIdx))
                        while (list.size <= noteImages.size) {
                            list.add("")
                        }
                        list
                    }

                    val segmentStartOffsets = remember(textSegments, noteImages.toList()) {
                        val offsets = IntArray(textSegments.size)
                        var running = 0
                        for (i in textSegments.indices) {
                            offsets[i] = running
                            running += textSegments[i].length
                            if (i < noteImages.size) {
                                running += "\n[[AURORA_IMG:${noteImages[i].id}]]\n".length
                            }
                        }
                        offsets
                    }

                    fun rebuildBodyWithSegments(
                        updatedSegments: List<String>,
                        activeSegIdx: Int,
                        segSelection: TextRange,
                        forceHistoryEntry: Boolean = false,
                        skipHistoryRecord: Boolean = false,
                        wasComposing: Boolean = false,
                        cursorBeforeEditOverride: Int? = null
                    ) {
                        val oldFull = bodyValue.text
                        val sb = StringBuilder()
                        var globalSelStart = 0
                        var globalSelEnd = 0
                        for (i in updatedSegments.indices) {
                            if (i == activeSegIdx) {
                                val segLen = updatedSegments[i].length
                                globalSelStart = sb.length + segSelection.start.coerceIn(0, segLen)
                                globalSelEnd = sb.length + segSelection.end.coerceIn(0, segLen)
                            }
                            sb.append(updatedSegments[i])
                            if (i < noteImages.size) {
                                val imgId = noteImages[i].id
                                sb.append("\n[[AURORA_IMG:$imgId]]\n")
                            }
                        }
                        val full = sb.toString()
                        if (oldFull != full) {
                            if (!skipHistoryRecord) {
                                if (forceHistoryEntry) {
                                    recordHistoryBeforeEdit(forceNew = true)
                                } else {
                                    recordTextEditBeforeChange(
                                        field = "body",
                                        oldText = oldFull,
                                        newText = full,
                                        wasComposing = wasComposing
                                    )
                                }
                            }
                            charSpans = applyTextEditToSpans(
                                oldText = oldFull,
                                newText = full,
                                oldSpans = charSpans,
                                activeSizeMode = activeSizeMode,
                                isBoldActive = isBoldActive,
                                isItalicActive = isItalicActive,
                                activeHighlight = activeHighlight?.id,
                                isUnderlineActive = isUnderlineActive,
                                isStrikethroughActive = isStrikethroughActive
                            )
                            val updatedAlignments = applyTextEditToLineAlignments(
                                oldText = oldFull,
                                newText = full,
                                oldAlignments = lineAlignments,
                                activeAlign = activeTextAlign,
                                cursorBeforeEdit = cursorBeforeEditOverride ?: bodyValue.selection.start
                            )
                            lineAlignments = updatedAlignments
                            activeTextAlign = updatedAlignments[getLineIndexAtOffset(full, globalSelStart.coerceIn(0, full.length))]
                                ?: if (full.isEmpty()) activeTextAlign else NoteTextAlign.LEFT
                            markNoteDirty()
                        }
                        bodyValue = TextFieldValue(
                            text = full,
                            selection = TextRange(
                                globalSelStart.coerceIn(0, full.length),
                                globalSelEnd.coerceIn(0, full.length)
                            )
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                bodyTopInColumnPx = coords.positionInParent().y
                            },
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (segIdx in 0..noteImages.size) {
                            val segText = textSegments.getOrElse(segIdx) { "" }
                            val segStartOffset = segmentStartOffsets.getOrElse(segIdx) { 0 }
                            val segBaseLineIndex = remember(bodyValue.text, segStartOffset) {
                                getLineIndexAtOffset(bodyValue.text, segStartOffset.coerceIn(0, bodyValue.text.length))
                            }
                            val segVisualTransformation = remember(
                                charSpans,
                                detectedBodyLinks,
                                segStartOffset,
                                lineAlignments,
                                segBaseLineIndex,
                                isAuroraDark,
                                showFindBar,
                                findQuery,
                                activeFindRange
                            ) {
                                RichNoteVisualTransformation(
                                    spans = charSpans.toList(),
                                    links = detectedBodyLinks,
                                    baseOffset = segStartOffset,
                                    lineAlignments = lineAlignments,
                                    baseLineIndex = segBaseLineIndex,
                                    isDarkTheme = isAuroraDark,
                                    findQuery = if (showFindBar) findQuery else "",
                                    activeFindRange = if (showFindBar) activeFindRange else null
                                )
                            }
                            var segLayoutResult by remember(note.id, segIdx, noteImages.size) {
                                mutableStateOf<TextLayoutResult?>(null)
                            }
                            var segFieldValue by remember(note.id, segIdx, noteImages.size) {
                                mutableStateOf(TextFieldValue(text = segText, selection = TextRange(segText.length)))
                            }
                            LaunchedEffect(forceClearSegCompositionToken) {
                                if (forceClearSegCompositionToken > 0 && segFieldValue.composition != null) {
                                    segFieldValue = segFieldValue.copy(composition = null)
                                }
                            }
                            if (segFieldValue.text != segText) {
                                val desiredLocalStart = if (segIdx == activeSegIndex) {
                                    (bodyValue.selection.start - segStartOffset).coerceIn(0, segText.length)
                                } else {
                                    segFieldValue.selection.start.coerceIn(0, segText.length)
                                }
                                val desiredLocalEnd = if (segIdx == activeSegIndex) {
                                    (bodyValue.selection.end - segStartOffset).coerceIn(0, segText.length)
                                } else {
                                    segFieldValue.selection.end.coerceIn(0, segText.length)
                                }
                                segFieldValue = TextFieldValue(
                                    text = segText,
                                    selection = clampSelectionToMinusOneRule(
                                        segText,
                                        TextRange(desiredLocalStart, desiredLocalEnd)
                                    ),
                                    composition = null
                                )
                            }

                            // Editable text block ABOVE / UNDER the image
                            BasicTextField(
                                value = segFieldValue,
                                onValueChange = { newSegVal ->
                                    activeImageMenuId = null
                                    if (isReadOnly) {
                                        segFieldValue = segFieldValue.copy(selection = newSegVal.selection)
                                        return@BasicTextField
                                    }
                                    activeSegIndex = segIdx
                                    val oldSegText = segFieldValue.text
                                    val effectiveSegSelection = if (
                                        oldSegText == newSegVal.text &&
                                        newSegVal.selection.collapsed &&
                                        pendingToolbarCursorOverride >= 0 &&
                                        (System.currentTimeMillis() - pendingToolbarTimestamp) < 350L
                                    ) {
                                        TextRange((pendingToolbarCursorOverride - segStartOffset).coerceIn(0, newSegVal.text.length))
                                    } else {
                                        newSegVal.selection
                                    }
                                    val normSegResult = normalizeCheckboxLinesAfterEdit(
                                        oldText = oldSegText,
                                        newText = newSegVal.text,
                                        newSelection = effectiveSegSelection,
                                        isCheckboxModeActive = isCheckboxModeActive,
                                        isBulletModeActive = isBulletModeActive,
                                        isNumberedModeActive = isNumberedModeActive
                                    )
                                    val normSeg = normSegResult.text
                                    val clampedSegSel = normSegResult.selection
                                    if (oldSegText == normSeg) {
                                        val newGlobalLineStart = segStartOffset + findLineStart(normSeg, clampedSegSel.start)
                                        if (newGlobalLineStart != lastSyncedLineStart) {
                                            lastSyncedLineStart = newGlobalLineStart
                                            val movedLineParsed = getParsedLineAt(normSeg, findLineStart(normSeg, clampedSegSel.start))
                                            isCheckboxModeActive = movedLineParsed.hasCheckbox
                                            isBulletModeActive = movedLineParsed.hasBullet
                                            isNumberedModeActive = movedLineParsed.hasNumbered
                                            val movedGlobalLine = segBaseLineIndex + getLineIndexAtOffset(normSeg, clampedSegSel.start)
                                            activeTextAlign = lineAlignments[movedGlobalLine] ?: NoteTextAlign.LEFT
                                        }
                                        val clearSegCompForStrike = shouldClearCompositionForStrikethrough(
                                            text = normSeg,
                                            composition = newSegVal.composition,
                                            spans = charSpans,
                                            isStrikethroughActive = isStrikethroughActive,
                                            baseOffset = segStartOffset
                                        )
                                        segFieldValue = TextFieldValue(
                                            text = normSeg,
                                            selection = clampedSegSel,
                                            composition = if (clearSegCompForStrike) null else newSegVal.composition
                                        )
                                        val globalStart = (segStartOffset + clampedSegSel.start).coerceIn(0, bodyValue.text.length)
                                        val globalEnd = (segStartOffset + clampedSegSel.end).coerceIn(0, bodyValue.text.length)
                                        if (bodyValue.selection.start != globalStart || bodyValue.selection.end != globalEnd) {
                                            bodyValue = bodyValue.copy(selection = TextRange(globalStart, globalEnd))
                                        }
                                    } else {
                                        val segWasComposing = segFieldValue.composition != null
                                        val oldSegCursorBeforeEdit = segFieldValue.selection.start.coerceIn(0, oldSegText.length)
                                        lastSyncedLineStart = segStartOffset + findLineStart(normSeg, clampedSegSel.start)
                                        if (normSegResult.didRemovePrefix) {
                                            isCheckboxModeActive = normSegResult.removedLineHasCheckbox
                                            isBulletModeActive = normSegResult.removedLineHasBullet
                                            isNumberedModeActive = normSegResult.removedLineHasNumbered
                                        } else if (
                                            normSeg.length < oldSegText.length &&
                                            normSeg.count { it == '\n' } <= oldSegText.count { it == '\n' }
                                        ) {
                                            val postLineStart = findLineStart(normSeg, clampedSegSel.start)
                                            val postParsed = getParsedLineAt(normSeg, postLineStart)
                                            isCheckboxModeActive = postParsed.hasCheckbox
                                            isBulletModeActive = postParsed.hasBullet
                                            isNumberedModeActive = postParsed.hasNumbered
                                        }
                                        val clearSegCompForStrike = shouldClearCompositionForStrikethrough(
                                            text = normSeg,
                                            composition = newSegVal.composition,
                                            spans = charSpans,
                                            isStrikethroughActive = isStrikethroughActive,
                                            baseOffset = segStartOffset
                                        )
                                        segFieldValue = if (normSeg == newSegVal.text && clampedSegSel == newSegVal.selection && !clearSegCompForStrike) {
                                            newSegVal
                                        } else {
                                            TextFieldValue(
                                                text = normSeg,
                                                selection = clampedSegSel,
                                                composition = if (normSeg != newSegVal.text || clearSegCompForStrike) null else newSegVal.composition
                                            )
                                        }
                                        val updatedList = textSegments.toMutableList()
                                        if (segIdx < updatedList.size) {
                                            updatedList[segIdx] = normSeg
                                        }
                                        rebuildBodyWithSegments(
                                            updatedList,
                                            segIdx,
                                            clampedSegSel,
                                            wasComposing = segWasComposing,
                                            cursorBeforeEditOverride = segStartOffset + oldSegCursorBeforeEdit
                                        )
                                    }
                                },
                                readOnly = isReadOnly,
                                singleLine = false,
                                onTextLayout = {
                                    segLayoutResult = it
                                    segLayoutResults[segIdx] = it
                                },
                                visualTransformation = segVisualTransformation,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Default
                                ),
                                textStyle = TextStyle(
                                    fontSize = 15.sp,
                                    lineHeight = 23.sp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = when {
                                        segText.isEmpty() -> (
                                            lineAlignments[segBaseLineIndex]
                                                ?: if (activeSegIndex == segIdx) activeTextAlign else NoteTextAlign.LEFT
                                        ).toComposeTextAlign()
                                        segText.endsWith("\n") -> {
                                            val trailingLineIdx = segBaseLineIndex + segText.count { it == '\n' }
                                            val cursorGlobalLine = segBaseLineIndex + getLineIndexAtOffset(segText, segFieldValue.selection.start)
                                            val trailingAlign = lineAlignments[trailingLineIdx]
                                                ?: if (activeSegIndex == segIdx && cursorGlobalLine == trailingLineIdx) activeTextAlign else NoteTextAlign.LEFT
                                            trailingAlign.toComposeTextAlign()
                                        }
                                        else -> TextAlign.Left
                                    }
                                ),
                                cursorBrush = SolidColor(editorChromeAccent),
                                decorationBox = { innerTextField ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = if (segIdx == noteImages.size) 160.dp else 32.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            propagateMinConstraints = true
                                        ) {
                                            innerTextField()
                                        }
                                        if (checkboxPopToken > 0 && checkboxPopSegIdx == segIdx) {
                                            AuroraCheckboxPopBurst(
                                                triggerToken = checkboxPopToken,
                                                accentColor = editorChromeAccent,
                                                size = 18.dp,
                                                modifier = Modifier.offset {
                                                    IntOffset(
                                                        (checkboxPopCenterPx.x - checkboxBurstHalfPx).roundToInt(),
                                                        (checkboxPopCenterPx.y - checkboxBurstHalfPx).roundToInt()
                                                    )
                                                }
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .let { mod ->
                                        if (segIdx in segFocusRequesters.indices) {
                                            mod.focusRequester(segFocusRequesters[segIdx])
                                        } else {
                                            mod
                                        }
                                    }
                                    .onFocusChanged { focusState ->
                                        if (focusState.isFocused) {
                                            isBodyTextFocused = true
                                            activeSegIndex = segIdx
                                            val localCursor = segFieldValue.selection.start.coerceIn(0, segFieldValue.text.length)
                                            val localLineStart = findLineStart(segFieldValue.text, localCursor)
                                            lastSyncedLineStart = segStartOffset + localLineStart
                                            val parsed = getParsedLineAt(segFieldValue.text, localLineStart)
                                            isCheckboxModeActive = parsed.hasCheckbox
                                            isBulletModeActive = parsed.hasBullet
                                            isNumberedModeActive = parsed.hasNumbered
                                            val globalLineIdx = segBaseLineIndex + getLineIndexAtOffset(segFieldValue.text, localCursor)
                                            activeTextAlign = lineAlignments[globalLineIdx] ?: NoteTextAlign.LEFT
                                            val globalStart = (segStartOffset + localCursor)
                                                .coerceIn(0, bodyValue.text.length)
                                            val globalEnd = (segStartOffset + segFieldValue.selection.end.coerceIn(0, segFieldValue.text.length))
                                                .coerceIn(0, bodyValue.text.length)
                                            if (bodyValue.selection.start != globalStart || bodyValue.selection.end != globalEnd) {
                                                bodyValue = bodyValue.copy(selection = TextRange(globalStart, globalEnd))
                                            }
                                        } else if (activeSegIndex == segIdx) {
                                            isBodyTextFocused = false
                                        }
                                    }
                                    .onGloballyPositioned { coords ->
                                        segTopOffsetsInBodyPx[segIdx] = coords.positionInParent().y
                                    }
                                    .checkboxPrefixTapDetector(
                                        enabled = !isReadOnly,
                                        hitWidthPx = checkboxHitWidthPx,
                                        getText = { segFieldValue.text },
                                        getLayout = { segLayoutResult },
                                        onToggleLineCheckbox = { tappedLineStart, parsed ->
                                            val curSegText = segFieldValue.text
                                            if (tappedLineStart + 2 <= curSegText.length) {
                                                activeSegIndex = segIdx
                                                val isCurrentlyChecked = curSegText.startsWith(CHECKED_BOX_PREFIX, tappedLineStart)
                                                val replacementPrefix = if (isCurrentlyChecked) UNCHECKED_BOX_PREFIX else CHECKED_BOX_PREFIX
                                                val toggledSeg = curSegText.substring(0, tappedLineStart) +
                                                    replacementPrefix +
                                                    curSegText.substring(tappedLineStart + 2)
                                                if (!isCurrentlyChecked) {
                                                    val box = segLayoutResult?.let { layout ->
                                                        runCatching { layout.getBoundingBox(tappedLineStart.coerceIn(0, (curSegText.length - 1).coerceAtLeast(0))) }.getOrNull()
                                                    }
                                                    if (box != null) {
                                                        checkboxPopCenterPx = androidx.compose.ui.geometry.Offset(box.center.x, box.center.y)
                                                        checkboxPopSegIdx = segIdx
                                                        checkboxPopToken += 1
                                                    }
                                                    editorHaptic.performHapticFeedback(
                                                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
                                                    )
                                                }
                                                val nextCursor = (tappedLineStart + parsed.totalPrefixLength).coerceAtMost(toggledSeg.length)
                                                segFieldValue = TextFieldValue(
                                                    text = toggledSeg,
                                                    selection = TextRange(nextCursor)
                                                )
                                                val updatedList = textSegments.toMutableList()
                                                if (segIdx < updatedList.size) {
                                                    updatedList[segIdx] = toggledSeg
                                                }
                                                markNoteDirty()
                                                rebuildBodyWithSegments(updatedList, segIdx, TextRange(nextCursor), forceHistoryEntry = true)
                                            }
                                        }
                                    )
                                    .strictLinkTapDetector(
                                        enabled = detectedBodyLinks.isNotEmpty(),
                                        getLinks = { detectedBodyLinks },
                                        getLayout = { segLayoutResult },
                                        getTextLength = { segFieldValue.text.length },
                                        baseOffset = segStartOffset,
                                        onOpenUrl = { url ->
                                            LinkHelper.openUrlInDefaultBrowser(context, url)
                                        }
                                    )
                            )

                            // Dedicated Image Block (Cannot write behind or next to the image; only above and under it)
                            if (segIdx < noteImages.size) {
                                val imgItem = noteImages[segIdx]
                                val isMenuOpen = activeImageMenuId == imgItem.id
                                var bitmap by remember(imgItem.uri) {
                                    mutableStateOf(
                                        PrivateStorageManager.getCachedNoteImageBitmap(imgItem.uri)?.asImageBitmap()
                                    )
                                }
                                LaunchedEffect(imgItem.uri) {
                                    if (bitmap == null) {
                                        bitmap = withContext(Dispatchers.IO) {
                                            PrivateStorageManager.loadDecryptedNoteImageDisplayBitmap(
                                                rawPath = imgItem.uri,
                                                maxDimensionPx = 1280
                                            )?.asImageBitmap()
                                        }
                                    }
                                }

                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    // Image stays anchored at its first reserved top line and hugs its natural aspect ratio without grey side bars.
                                    // Default small uses the previous big size (260x280dp); big expands further up to available width / 460dp.
                                    val availableWidthDp = maxWidth.value.coerceAtLeast(260f)
                                    val loadedBmp = bitmap
                                    val imageBoxSize = if (loadedBmp != null) {
                                        val bmpW = loadedBmp.width.coerceAtLeast(1).toFloat()
                                        val bmpH = loadedBmp.height.coerceAtLeast(1).toFloat()
                                        val maxW = if (imgItem.isExpanded) minOf(availableWidthDp, 540f) else minOf(availableWidthDp, 260f)
                                        val maxH = if (imgItem.isExpanded) 460f else 280f
                                        val scale = minOf(maxW / bmpW, maxH / bmpH)
                                        (bmpW * scale).coerceAtLeast(48f).dp to (bmpH * scale).coerceAtLeast(48f).dp
                                    } else {
                                        null
                                    }
                                    val fitsSideMenu = imageBoxSize == null || (imageBoxSize.first.value + 118f <= availableWidthDp)

                                    @Composable
                                    fun ImageThumbnailSurface() {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            border = if (isMenuOpen) BorderStroke(2.dp, editorChromeAccent) else null,
                                            color = if (loadedBmp != null) Color.Transparent else MaterialTheme.colorScheme.surface,
                                            modifier = Modifier
                                                .let { mod ->
                                                    if (imageBoxSize != null) {
                                                        mod.size(width = imageBoxSize.first, height = imageBoxSize.second)
                                                    } else {
                                                        mod.size(if (imgItem.isExpanded) 320.dp else 240.dp)
                                                    }
                                                }
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable(enabled = !isReadOnly) {
                                                    activeImageMenuId = if (isMenuOpen) null else imgItem.id
                                                }
                                        ) {
                                            if (loadedBmp != null) {
                                                Image(
                                                    bitmap = loadedBmp,
                                                    contentDescription = "Inserted note image",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(editorChromeAccent.copy(alpha = 0.08f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Default.Image,
                                                        contentDescription = null,
                                                        tint = editorChromeAccent
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    @Composable
                                    fun ImageFloatingActionMenu() {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            tonalElevation = 6.dp,
                                            shadowElevation = 6.dp,
                                            border = BorderStroke(1.dp, editorChromeAccent.copy(alpha = 0.45f))
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                // Resize Option: Extends image downward & pushes text under it down; clicking again shrinks back & pulls text up
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = editorChromeAccent.copy(alpha = 0.12f),
                                                    modifier = Modifier.clickable {
                                                        recordHistoryBeforeEdit(forceNew = true)
                                                        noteImages[segIdx] = imgItem.copy(isExpanded = !imgItem.isExpanded)
                                                        markNoteDirty()
                                                    }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = if (imgItem.isExpanded) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
                                                            contentDescription = null,
                                                            tint = editorChromeAccent,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = if (imgItem.isExpanded) "Smaller" else "Resize",
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = editorChromeAccent
                                                        )
                                                    }
                                                }

                                                // Delete Option: Removes image completely and fills text under it back into the empty space above
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = AuroraDangerRed.copy(alpha = 0.12f),
                                                    modifier = Modifier.clickable {
                                                        recordHistoryBeforeEdit(forceNew = true)
                                                        val updatedSegments = textSegments.toMutableList()
                                                        val above = updatedSegments.getOrElse(segIdx) { "" }
                                                        val below = updatedSegments.getOrElse(segIdx + 1) { "" }
                                                        val merged = when {
                                                            above.isEmpty() -> below
                                                            below.isEmpty() -> above
                                                            else -> "$above\n$below"
                                                        }
                                                        updatedSegments[segIdx] = merged
                                                        if (segIdx + 1 < updatedSegments.size) {
                                                            updatedSegments.removeAt(segIdx + 1)
                                                        }
                                                        noteImages.removeAt(segIdx)
                                                        activeImageMenuId = null
                                                        markNoteDirty()
                                                        rebuildBodyWithSegments(updatedSegments, segIdx, TextRange(above.length), skipHistoryRecord = true)
                                                    }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = null,
                                                            tint = AuroraDangerRed,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = "Delete",
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = AuroraDangerRed
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (fitsSideMenu) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            ImageThumbnailSurface()
                                            if (isMenuOpen && !isReadOnly) {
                                                ImageFloatingActionMenu()
                                            }
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier.wrapContentSize()
                                        ) {
                                            ImageThumbnailSurface()
                                            if (isMenuOpen && !isReadOnly) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(8.dp)
                                                ) {
                                                    ImageFloatingActionMenu()
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Read-only handwritten ink preview for archived/trashed handwritten or mixed notes
                if (inkStrokes.any { !it.isErased }) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HandwritingCanvas(
                        strokes = inkStrokes.toList(),
                        pageBackground = inkPageBackground,
                        selectedTool = StrokeTool.PEN,
                        selectedColorArgb = inkToolState.selectedColorArgb,
                        selectedWidthPx = inkToolState.selectedWidthPx,
                        selectedEraserRadiusDp = inkToolState.selectedEraserRadiusDp,
                        isReadOnly = true,
                        onSelectTool = {},
                        onSelectColor = {},
                        onSelectWidth = {},
                        onSelectEraserRadius = {},
                        onSelectBackground = {},
                        onStrokeStarted = { _, _, _, _ -> },
                        onStrokeUpdated = { _, _, _, _ -> },
                        onStrokeFinished = { _, _, _, _ -> },
                        onEraseSplitApplied = { _, _ -> },
                        onEraseGestureComplete = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                    )
                }

                // Extra bottom space so the scroll container can always push the cursor and
                // surrounding lines up well above the bottom formatting bar and keyboard
                Spacer(modifier = Modifier.height(160.dp))
            }
            }
        }
    }
    }

    if (showPermanentDeleteConfirm && isTrashedReadOnly) {
        AlertDialog(
            onDismissRequest = { showPermanentDeleteConfirm = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = AuroraDangerRed
                )
            },
            title = { Text("Delete Forever?") },
            text = {
                Text(
                    "This note will be permanently deleted from your device storage and cannot be recovered.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermanentDeleteConfirm = false
                        onDeletePermanently?.invoke(note.id)
                        onDiscardAndClose()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AuroraDangerRed)
                ) {
                    Text("Delete Forever")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showPermanentDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showTemplatesDialog && !isReadOnly) {
        val cleanBodyForTemplateCheck = bodyValue.text
            .replace(CLEAN_BODY_IMG_REGEX, "")
            .replace("\u200B", "")
            .trim()
        NoteTemplatesDialog(
            hasExistingContent = title.trim().isNotEmpty() || cleanBodyForTemplateCheck.isNotEmpty(),
            isDarkTheme = isAuroraDark,
            accentColor = editorChromeAccent,
            onApply = { template: NoteTemplate, replaceNote: Boolean ->
                recordHistoryBeforeEdit(forceNew = true)
                val built = buildNoteTemplate(template)
                val baseOffset: Int
                val nextText: String
                val nextSpans: List<StyledCharSpan>
                if (replaceNote || bodyValue.text.isEmpty()) {
                    baseOffset = 0
                    nextText = built.body
                    title = built.title
                    nextSpans = built.headingRanges.map { range ->
                        StyledCharSpan(
                            start = range.first,
                            end = range.last + 1,
                            sizeMode = TextSizeMode.MEDIUM,
                            isBold = true,
                            isItalic = false
                        )
                    }
                    lineAlignments = emptyMap()
                } else {
                    val separator = if (bodyValue.text.endsWith("\n")) "\n" else "\n\n"
                    baseOffset = bodyValue.text.length + separator.length
                    nextText = bodyValue.text + separator + built.body
                    if (title.trim().isEmpty()) {
                        title = built.title
                    }
                    val addedHeadingSpans = built.headingRanges.map { range ->
                        StyledCharSpan(
                            start = baseOffset + range.first,
                            end = baseOffset + range.last + 1,
                            sizeMode = TextSizeMode.MEDIUM,
                            isBold = true,
                            isItalic = false
                        )
                    }
                    nextSpans = charSpans + addedHeadingSpans
                }
                charSpans = nextSpans
                bodyValue = TextFieldValue(
                    text = nextText,
                    selection = TextRange(nextText.length),
                    composition = null
                )
                isBulletModeActive = false
                isNumberedModeActive = false
                isCheckboxModeActive = false
                showTemplatesDialog = false
                markNoteDirty()
                requestActiveEditorFocus()
            },
            onDismiss = { showTemplatesDialog = false }
        )
    }
}

@Composable
private fun TextSizeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isDark = LocalAuroraDarkTheme.current
    val accent = if (LocalAuroraDynamicColors.current) MaterialTheme.colorScheme.primary else AuroraRoyalViolet
    val idleTint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.86f else 0.80f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 32.dp, height = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = if (isDark) 0.22f else 0.12f) else Color.Transparent)
            .clickable { onClick() }
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) accent else idleTint
        )
    }
}

