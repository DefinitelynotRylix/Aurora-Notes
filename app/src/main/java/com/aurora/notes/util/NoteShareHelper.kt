package com.aurora.notes.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.aurora.notes.model.InkStroke
import com.aurora.notes.model.Note
import com.aurora.notes.model.NoteImage
import com.aurora.notes.model.NoteType
import com.aurora.notes.model.PageBackground
import com.aurora.notes.ui.theme.NoteCardColor
import com.aurora.notes.ui.theme.NoteTheme
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

enum class ShareNoteFormat(
    val label: String,
    val extension: String,
    val mimeType: String
) {
    MARKDOWN("Markdown (.md)", "md", "text/markdown"),
    NOTE_IMAGE("Note Image (.png)", "png", "image/png")
}

object NoteShareHelper {

    private fun stripHtmlTags(raw: String): String {
        return raw
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</p>|</div>|</li>|</h1>|</h2>|</h3>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]*>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
    }

    private fun stripImageMarkers(rawBody: String): String {
        val markerRegex = Regex("\\[\\[AURORA_IMG:([^\\]]+)\\]\\]")
        return markerRegex.replace(rawBody, "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun convertLinesToMarkdown(bodyWithoutImages: String): String {
        return bodyWithoutImages.lines().joinToString("\n") { line ->
            when {
                line.startsWith("☐ • ") -> "- [ ] ${line.removePrefix("☐ • ")}"
                line.startsWith("☑ • ") -> "- [x] ${line.removePrefix("☑ • ")}"
                line.startsWith("☐ ") -> "- [ ] ${line.removePrefix("☐ ")}"
                line.startsWith("☑ ") -> "- [x] ${line.removePrefix("☑ ")}"
                line.startsWith("• ") -> "- ${line.removePrefix("• ")}"
                else -> line
            }
        }
    }

    fun formatSingleNote(
        rawNote: Note,
        format: ShareNoteFormat,
        embedBase64Images: Boolean = false
    ): String {
        val note = PrivateStorageManager.decryptNoteFromRoom(rawNote)
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val updatedStr = dateFormat.format(Date(note.updatedAt))
        val title = note.title.trim().ifBlank { "Untitled Note" }
        val textOnlyBody = stripImageMarkers(stripHtmlTags(note.content))
        val cleanBody = convertLinesToMarkdown(textOnlyBody)
        val tagsList = note.tags.map { it.trim().removePrefix("#").trim() }.filter { it.isNotBlank() }

        return buildString {
            appendLine("# $title")
            appendLine()
            val metaParts = mutableListOf<String>()
            if (note.category.isNotBlank()) {
                metaParts.add("**Category:** ${note.category}")
            }
            if (tagsList.isNotEmpty()) {
                metaParts.add("**Tags:** ${tagsList.joinToString(" ") { "#$it" }}")
            }
            metaParts.add("**Updated:** $updatedStr")
            appendLine("> ${metaParts.joinToString(" | ")}")
            appendLine()

            if (cleanBody.isNotBlank()) {
                appendLine(cleanBody)
                appendLine()
            }

            if (note.checklist.isNotEmpty()) {
                appendLine("### Checklist")
                note.checklist.forEach { item ->
                    val mark = if (item.completed) "x" else " "
                    appendLine("- [$mark] ${item.text}")
                }
                appendLine()
            }
        }.trimEnd() + "\n"
    }

    fun formatNotes(
        notes: List<Note>,
        format: ShareNoteFormat,
        embedBase64Images: Boolean = false
    ): String {
        if (notes.isEmpty()) return ""
        val plainNotes = notes.map { PrivateStorageManager.decryptNoteFromRoom(it) }
        if (plainNotes.size == 1) return formatSingleNote(plainNotes.first(), format, embedBase64Images)

        val separator = "\n\n---\n\n"
        return plainNotes.joinToString(separator) {
            formatSingleNote(it, format, embedBase64Images).trimEnd()
        } + "\n"
    }

    private data class PreparedLine(
        val hasCheckbox: Boolean,
        val isChecked: Boolean,
        val hasBullet: Boolean,
        val layout: StaticLayout
    )

    private data class PreparedImage(
        val bitmap: Bitmap,
        val drawWidth: Int,
        val drawHeight: Int
    )

    private sealed class PreparedBlock {
        data class LinesBlock(val lines: List<PreparedLine>) : PreparedBlock()
        data class ImageBlock(val image: PreparedImage) : PreparedBlock()
        data class InkCanvasBlock(
            val background: PageBackground,
            val strokes: List<InkStroke>,
            val drawHeight: Int
        ) : PreparedBlock()
    }

    private data class NotePngPalette(
        val outerBg: Int,
        val cardBg: Int,
        val cardBorder: Int,
        val divider: Int,
        val tagBg: Int,
        val tagBorder: Int,
        val tagText: Int,
        val titleText: Int,
        val dateText: Int,
        val bodyText: Int,
        val checkedText: Int,
        val checkboxFill: Int,
        val checkboxStroke: Int,
        val bullet: Int,
        val footerText: Int
    )

    private fun resolveNotePngPalette(cardColor: String?, isDarkTheme: Boolean): NotePngPalette {
        val token = NoteCardColor.fromId(cardColor)
        if (isDarkTheme) {
            return when (token) {
                NoteCardColor.DEFAULT -> NotePngPalette(
                    outerBg = Color.parseColor("#0D0B14"),
                    cardBg = Color.parseColor("#161224"),
                    cardBorder = Color.parseColor("#4C2E85"),
                    divider = Color.parseColor("#2A243D"),
                    tagBg = Color.parseColor("#24193C"),
                    tagBorder = Color.parseColor("#6D28D9"),
                    tagText = Color.parseColor("#A78BFA"),
                    titleText = Color.parseColor("#F5F3FF"),
                    dateText = Color.parseColor("#9CA3AF"),
                    bodyText = Color.parseColor("#EDE9FE"),
                    checkedText = Color.parseColor("#9CA3AF"),
                    checkboxFill = Color.parseColor("#7C3AED"),
                    checkboxStroke = Color.parseColor("#A78BFA"),
                    bullet = Color.parseColor("#A78BFA"),
                    footerText = Color.parseColor("#7C3AED")
                )
                NoteCardColor.LAVENDER -> NotePngPalette(
                    outerBg = Color.parseColor("#130E1D"),
                    cardBg = token.cardSurface(true).toArgb(),
                    cardBorder = token.cardBorder(true).toArgb(),
                    divider = Color.parseColor("#3A2954"),
                    tagBg = Color.parseColor("#2F2245"),
                    tagBorder = Color.parseColor("#5B4083"),
                    tagText = Color.parseColor("#D8C7FC"),
                    titleText = Color.parseColor("#F5F3FF"),
                    dateText = Color.parseColor("#B5ACC6"),
                    bodyText = Color.parseColor("#ECE7F6"),
                    checkedText = Color.parseColor("#9C93AE"),
                    checkboxFill = Color.parseColor("#7C3AED"),
                    checkboxStroke = Color.parseColor("#A78BFA"),
                    bullet = Color.parseColor("#A78BFA"),
                    footerText = Color.parseColor("#A78BFA")
                )
                NoteCardColor.SKY -> NotePngPalette(
                    outerBg = Color.parseColor("#0D151F"),
                    cardBg = token.cardSurface(true).toArgb(),
                    cardBorder = token.cardBorder(true).toArgb(),
                    divider = Color.parseColor("#263D59"),
                    tagBg = Color.parseColor("#203247"),
                    tagBorder = Color.parseColor("#3C628E"),
                    tagText = Color.parseColor("#BBD9FB"),
                    titleText = Color.parseColor("#F2F7FD"),
                    dateText = Color.parseColor("#A6B8CC"),
                    bodyText = Color.parseColor("#E4EEF9"),
                    checkedText = Color.parseColor("#8EA0B5"),
                    checkboxFill = Color.parseColor("#7C3AED"),
                    checkboxStroke = Color.parseColor("#A78BFA"),
                    bullet = Color.parseColor("#A78BFA"),
                    footerText = Color.parseColor("#A78BFA")
                )
                NoteCardColor.SAGE -> NotePngPalette(
                    outerBg = Color.parseColor("#0D1612"),
                    cardBg = token.cardSurface(true).toArgb(),
                    cardBorder = token.cardBorder(true).toArgb(),
                    divider = Color.parseColor("#253F33"),
                    tagBg = Color.parseColor("#20342B"),
                    tagBorder = Color.parseColor("#3B6752"),
                    tagText = Color.parseColor("#BBE6D0"),
                    titleText = Color.parseColor("#F2FAF5"),
                    dateText = Color.parseColor("#A6BEB1"),
                    bodyText = Color.parseColor("#E3F2EA"),
                    checkedText = Color.parseColor("#8DA598"),
                    checkboxFill = Color.parseColor("#7C3AED"),
                    checkboxStroke = Color.parseColor("#A78BFA"),
                    bullet = Color.parseColor("#A78BFA"),
                    footerText = Color.parseColor("#A78BFA")
                )
                NoteCardColor.AMBER -> NotePngPalette(
                    outerBg = Color.parseColor("#18130C"),
                    cardBg = token.cardSurface(true).toArgb(),
                    cardBorder = token.cardBorder(true).toArgb(),
                    divider = Color.parseColor("#453720"),
                    tagBg = Color.parseColor("#3A2F1C"),
                    tagBorder = Color.parseColor("#6F5832"),
                    tagText = Color.parseColor("#F6DCAA"),
                    titleText = Color.parseColor("#FDF8EE"),
                    dateText = Color.parseColor("#C7BBA5"),
                    bodyText = Color.parseColor("#F4ECDD"),
                    checkedText = Color.parseColor("#ABA08C"),
                    checkboxFill = Color.parseColor("#7C3AED"),
                    checkboxStroke = Color.parseColor("#A78BFA"),
                    bullet = Color.parseColor("#A78BFA"),
                    footerText = Color.parseColor("#A78BFA")
                )
                NoteCardColor.ROSE -> NotePngPalette(
                    outerBg = Color.parseColor("#190E14"),
                    cardBg = token.cardSurface(true).toArgb(),
                    cardBorder = token.cardBorder(true).toArgb(),
                    divider = Color.parseColor("#482938"),
                    tagBg = Color.parseColor("#3C222F"),
                    tagBorder = Color.parseColor("#74425A"),
                    tagText = Color.parseColor("#F6C7DA"),
                    titleText = Color.parseColor("#FDF2F6"),
                    dateText = Color.parseColor("#C8ADB9"),
                    bodyText = Color.parseColor("#F5E5EC"),
                    checkedText = Color.parseColor("#AC929E"),
                    checkboxFill = Color.parseColor("#7C3AED"),
                    checkboxStroke = Color.parseColor("#A78BFA"),
                    bullet = Color.parseColor("#A78BFA"),
                    footerText = Color.parseColor("#A78BFA")
                )
                NoteCardColor.PEACH -> NotePngPalette(
                    outerBg = Color.parseColor("#19110D"),
                    cardBg = token.cardSurface(true).toArgb(),
                    cardBorder = token.cardBorder(true).toArgb(),
                    divider = Color.parseColor("#483024"),
                    tagBg = Color.parseColor("#3D2A20"),
                    tagBorder = Color.parseColor("#744D3B"),
                    tagText = Color.parseColor("#F8CEB8"),
                    titleText = Color.parseColor("#FDF5F1"),
                    dateText = Color.parseColor("#C8B3A7"),
                    bodyText = Color.parseColor("#F5E9E2"),
                    checkedText = Color.parseColor("#AC988C"),
                    checkboxFill = Color.parseColor("#7C3AED"),
                    checkboxStroke = Color.parseColor("#A78BFA"),
                    bullet = Color.parseColor("#A78BFA"),
                    footerText = Color.parseColor("#A78BFA")
                )
            }
        } else {
            return when (token) {
                NoteCardColor.DEFAULT -> NotePngPalette(
                    outerBg = Color.parseColor("#F2EEF8"),
                    cardBg = token.cardSurface(false).toArgb(),
                    cardBorder = token.cardBorder(false).toArgb(),
                    divider = Color.parseColor("#EADBFC"),
                    tagBg = Color.parseColor("#F4EBFF"),
                    tagBorder = Color.parseColor("#D9C8FC"),
                    tagText = Color.parseColor("#5925DC"),
                    titleText = Color.parseColor("#1E1A24"),
                    dateText = Color.parseColor("#6B6578"),
                    bodyText = Color.parseColor("#2C2736"),
                    checkedText = Color.parseColor("#797487"),
                    checkboxFill = Color.parseColor("#6D28D9"),
                    checkboxStroke = Color.parseColor("#7C3AED"),
                    bullet = Color.parseColor("#7C3AED"),
                    footerText = Color.parseColor("#6D28D9")
                )
                NoteCardColor.LAVENDER -> NotePngPalette(
                    outerBg = Color.parseColor("#E7DAFF"),
                    cardBg = token.cardSurface(false).toArgb(),
                    cardBorder = token.cardBorder(false).toArgb(),
                    divider = Color.parseColor("#DFD0FC"),
                    tagBg = Color.parseColor("#E9DDFD"),
                    tagBorder = Color.parseColor("#C9B2F7"),
                    tagText = Color.parseColor("#4D1FB8"),
                    titleText = Color.parseColor("#1E1A24"),
                    dateText = Color.parseColor("#5F5770"),
                    bodyText = Color.parseColor("#2C2736"),
                    checkedText = Color.parseColor("#726A82"),
                    checkboxFill = Color.parseColor("#6D28D9"),
                    checkboxStroke = Color.parseColor("#7C3AED"),
                    bullet = Color.parseColor("#7C3AED"),
                    footerText = Color.parseColor("#6D28D9")
                )
                NoteCardColor.SKY -> NotePngPalette(
                    outerBg = Color.parseColor("#D8EAFF"),
                    cardBg = token.cardSurface(false).toArgb(),
                    cardBorder = token.cardBorder(false).toArgb(),
                    divider = Color.parseColor("#C9E0FC"),
                    tagBg = Color.parseColor("#DCEBFF"),
                    tagBorder = Color.parseColor("#ADCFF9"),
                    tagText = Color.parseColor("#1E4E8C"),
                    titleText = Color.parseColor("#17212E"),
                    dateText = Color.parseColor("#516275"),
                    bodyText = Color.parseColor("#243242"),
                    checkedText = Color.parseColor("#67778A"),
                    checkboxFill = Color.parseColor("#6D28D9"),
                    checkboxStroke = Color.parseColor("#7C3AED"),
                    bullet = Color.parseColor("#7C3AED"),
                    footerText = Color.parseColor("#6D28D9")
                )
                NoteCardColor.SAGE -> NotePngPalette(
                    outerBg = Color.parseColor("#D9F0E2"),
                    cardBg = token.cardSurface(false).toArgb(),
                    cardBorder = token.cardBorder(false).toArgb(),
                    divider = Color.parseColor("#C5E5D1"),
                    tagBg = Color.parseColor("#DBEFE3"),
                    tagBorder = Color.parseColor("#A6D6B9"),
                    tagText = Color.parseColor("#1E5C3B"),
                    titleText = Color.parseColor("#18261F"),
                    dateText = Color.parseColor("#50665B"),
                    bodyText = Color.parseColor("#24362C"),
                    checkedText = Color.parseColor("#677B71"),
                    checkboxFill = Color.parseColor("#6D28D9"),
                    checkboxStroke = Color.parseColor("#7C3AED"),
                    bullet = Color.parseColor("#7C3AED"),
                    footerText = Color.parseColor("#6D28D9")
                )
                NoteCardColor.AMBER -> NotePngPalette(
                    outerBg = Color.parseColor("#FBE8C0"),
                    cardBg = token.cardSurface(false).toArgb(),
                    cardBorder = token.cardBorder(false).toArgb(),
                    divider = Color.parseColor("#F3DEB4"),
                    tagBg = Color.parseColor("#FAEBC9"),
                    tagBorder = Color.parseColor("#E7C88B"),
                    tagText = Color.parseColor("#7A4F0B"),
                    titleText = Color.parseColor("#261F14"),
                    dateText = Color.parseColor("#6B5E49"),
                    bodyText = Color.parseColor("#362D1E"),
                    checkedText = Color.parseColor("#80735E"),
                    checkboxFill = Color.parseColor("#6D28D9"),
                    checkboxStroke = Color.parseColor("#7C3AED"),
                    bullet = Color.parseColor("#7C3AED"),
                    footerText = Color.parseColor("#6D28D9")
                )
                NoteCardColor.ROSE -> NotePngPalette(
                    outerBg = Color.parseColor("#FAD8E4"),
                    cardBg = token.cardSurface(false).toArgb(),
                    cardBorder = token.cardBorder(false).toArgb(),
                    divider = Color.parseColor("#F4CBD9"),
                    tagBg = Color.parseColor("#F9DCE6"),
                    tagBorder = Color.parseColor("#EBB1C6"),
                    tagText = Color.parseColor("#8A2448"),
                    titleText = Color.parseColor("#26171E"),
                    dateText = Color.parseColor("#6B525D"),
                    bodyText = Color.parseColor("#36232C"),
                    checkedText = Color.parseColor("#806873"),
                    checkboxFill = Color.parseColor("#6D28D9"),
                    checkboxStroke = Color.parseColor("#7C3AED"),
                    bullet = Color.parseColor("#7C3AED"),
                    footerText = Color.parseColor("#6D28D9")
                )
                NoteCardColor.PEACH -> NotePngPalette(
                    outerBg = Color.parseColor("#FCE0CF"),
                    cardBg = token.cardSurface(false).toArgb(),
                    cardBorder = token.cardBorder(false).toArgb(),
                    divider = Color.parseColor("#F5D2C1"),
                    tagBg = Color.parseColor("#FBE2D4"),
                    tagBorder = Color.parseColor("#ECB8A0"),
                    tagText = Color.parseColor("#8F3D1A"),
                    titleText = Color.parseColor("#261B15"),
                    dateText = Color.parseColor("#6B564A"),
                    bodyText = Color.parseColor("#362820"),
                    checkedText = Color.parseColor("#806C60"),
                    checkboxFill = Color.parseColor("#6D28D9"),
                    checkboxStroke = Color.parseColor("#7C3AED"),
                    bullet = Color.parseColor("#7C3AED"),
                    footerText = Color.parseColor("#6D28D9")
                )
            }
        }
    }

    private data class PreparedNoteCard(
        val palette: NotePngPalette,
        val noteTheme: NoteTheme,
        val footerBgColor: Int?,
        val titleLayout: StaticLayout,
        val tagsText: String,
        val dateText: String,
        val blocks: List<PreparedBlock>,
        val cardHeight: Int
    )

    /**
     * Renders a full-length viewable bitmap of the note(s), including title, tags, date,
     * formatted text, checkboxes, bullets, handwritten ink pages, and decrypted embedded images.
     */
    fun renderNotesToFullLengthBitmap(
        notes: List<Note>,
        inkByNoteId: Map<String, Pair<PageBackground, List<InkStroke>>> = emptyMap(),
        isDarkTheme: Boolean = true
    ): Bitmap {
        val plainNotes = notes.map { PrivateStorageManager.decryptNoteFromRoom(it) }
        val canvasWidth = 1080
        val outerPadding = 48
        val cardPadding = 44
        val contentWidth = canvasWidth - (outerPadding * 2) - (cardPadding * 2)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 2f
        }
        val tagBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val tagStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F3FF")
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A78BFA")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9CA3AF")
            textSize = 23f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EDE9FE")
            textSize = 30f
        }
        val checkedBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9CA3AF")
            textSize = 30f
            flags = Paint.STRIKE_THRU_TEXT_FLAG or Paint.ANTI_ALIAS_FLAG
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7C3AED")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        fun buildStaticLayout(text: CharSequence, paint: TextPaint, width: Int): StaticLayout {
            val safeWidth = max(width, 120)
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                StaticLayout.Builder.obtain(text, 0, text.length, paint, safeWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(6f, 1.12f)
                    .setIncludePad(false)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                StaticLayout(text, paint, safeWidth, Layout.Alignment.ALIGN_NORMAL, 1.12f, 6f, false)
            }
        }

        // First pass: measure exact full height required
        val dateFormat = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.US)
        var totalHeight = outerPadding

        val preparedCards = mutableListOf<PreparedNoteCard>()
        val markerRegex = Regex("\\[\\[AURORA_IMG:([^\\]]+)\\]\\]")

        for (note in plainNotes) {
            var cardInnerHeight = cardPadding
            val titleStr = note.title.trim().ifBlank { "Untitled Note" }
            val titleLayout = buildStaticLayout(titleStr, titlePaint, contentWidth)
            cardInnerHeight += titleLayout.height + 16

            val tagsList = note.tags.map { it.trim().removePrefix("#").trim() }.filter { it.isNotBlank() }
            val tagsText = tagsList.joinToString("   ") { "#$it" }
            val dateText = "Updated ${dateFormat.format(Date(note.updatedAt))}"
            cardInnerHeight += 38
            if (tagsText.isNotEmpty()) {
                cardInnerHeight += 46
            }
            cardInnerHeight += 28 // Divider + spacing

            val imageById = note.images.associateBy { it.id }
            val renderedImageIds = mutableSetOf<String>()
            val blocks = mutableListOf<PreparedBlock>()

            fun parseTextIntoLinesBlock(segmentText: String): PreparedBlock.LinesBlock {
                val cleanSeg = segmentText.trim('\r')
                if (cleanSeg.isEmpty()) return PreparedBlock.LinesBlock(emptyList())
                val lines = cleanSeg.split("\n").map { rawLine ->
                    var rem = rawLine
                    var hasCheckbox = false
                    var isChecked = false
                    var hasBullet = false

                    if (rem.startsWith("☐ ")) {
                        hasCheckbox = true
                        isChecked = false
                        rem = rem.removePrefix("☐ ")
                    } else if (rem.startsWith("☑ ")) {
                        hasCheckbox = true
                        isChecked = true
                        rem = rem.removePrefix("☑ ")
                    }
                    if (rem.startsWith("• ")) {
                        hasBullet = true
                        rem = rem.removePrefix("• ")
                    }
                    val indentPx = (if (hasCheckbox) 46 else 0) + (if (hasBullet) 32 else 0)
                    val paintToUse = if (isChecked) checkedBodyPaint else bodyPaint
                    val lineLayout = buildStaticLayout(rem, paintToUse, contentWidth - indentPx)
                    PreparedLine(
                        hasCheckbox = hasCheckbox,
                        isChecked = isChecked,
                        hasBullet = hasBullet,
                        layout = lineLayout
                    )
                }
                return PreparedBlock.LinesBlock(lines)
            }

            fun prepareBitmapBlock(imgItem: NoteImage): PreparedBlock.ImageBlock? {
                val bmp = PrivateStorageManager.loadDecryptedNoteImageBitmap(imgItem.uri) ?: return null
                val maxW = if (imgItem.isExpanded) contentWidth else (contentWidth * 0.65f).roundToInt()
                val scale = maxW.toFloat() / max(bmp.width, 1).toFloat()
                val targetW = maxW.coerceAtLeast(180)
                val targetH = (bmp.height * scale).roundToInt().coerceIn(120, 1400)
                return PreparedBlock.ImageBlock(PreparedImage(bmp, targetW, targetH))
            }

            val rawContent = stripHtmlTags(note.content)
            var lastIdx = 0
            for (match in markerRegex.findAll(rawContent)) {
                val beforeText = rawContent.substring(lastIdx, match.range.first).trim('\n')
                if (beforeText.isNotEmpty()) {
                    val lb = parseTextIntoLinesBlock(beforeText)
                    blocks.add(lb)
                    lb.lines.forEach { cardInnerHeight += max(it.layout.height, 38) + 14 }
                }
                val imgId = match.groupValues[1]
                renderedImageIds.add(imgId)
                val imgItem = imageById[imgId]
                if (imgItem != null) {
                    val ib = prepareBitmapBlock(imgItem)
                    if (ib != null) {
                        blocks.add(ib)
                        cardInnerHeight += ib.image.drawHeight + 24
                    }
                }
                lastIdx = match.range.last + 1
            }

            val tailText = rawContent.substring(lastIdx).trim('\n')
            if (tailText.isNotEmpty()) {
                val lb = parseTextIntoLinesBlock(tailText)
                blocks.add(lb)
                lb.lines.forEach { cardInnerHeight += max(it.layout.height, 38) + 14 }
            }

            // Also include any unreferenced images
            for (imgItem in note.images) {
                if (!renderedImageIds.contains(imgItem.id)) {
                    val ib = prepareBitmapBlock(imgItem)
                    if (ib != null) {
                        blocks.add(ib)
                        cardInnerHeight += ib.image.drawHeight + 24
                    }
                }
            }

            // Render handwritten ink page when note contains stylus strokes
            val inkPair = inkByNoteId[note.id]
            if (inkPair != null && note.noteType != NoteType.TEXT) {
                val (inkBg, inkStrokes) = inkPair
                val visibleInk = inkStrokes.filter { !it.isErased }
                if (visibleInk.isNotEmpty()) {
                    val inkHeight = InkStrokeRenderer.computeInkPageExportHeight(
                        strokes = visibleInk,
                        targetWidthPx = contentWidth.toFloat(),
                        minHeightPx = 560
                    )
                    blocks.add(
                        PreparedBlock.InkCanvasBlock(
                            background = inkBg,
                            strokes = visibleInk,
                            drawHeight = inkHeight
                        )
                    )
                    cardInnerHeight += inkHeight + 24
                }
            }

            // Include separate checklist items if present
            if (note.checklist.isNotEmpty()) {
                val checklistLines = note.checklist.map { item ->
                    val paintToUse = if (item.completed) checkedBodyPaint else bodyPaint
                    val lineLayout = buildStaticLayout(item.text, paintToUse, contentWidth - 46)
                    PreparedLine(
                        hasCheckbox = true,
                        isChecked = item.completed,
                        hasBullet = false,
                        layout = lineLayout
                    )
                }
                blocks.add(PreparedBlock.LinesBlock(checklistLines))
                checklistLines.forEach { cardInnerHeight += max(it.layout.height, 38) + 14 }
            }

            val noteTheme = NoteTheme.fromId(note.noteTheme)
            val themeExport = noteTheme.exportPalette(isDarkTheme)
            val extraScenicPad = if (themeExport != null) 88 else 0
            cardInnerHeight += cardPadding + 36 + extraScenicPad // Footer watermark + scenic margin
            if (themeExport != null) {
                cardInnerHeight = max(cardInnerHeight, 520)
            }
            val resolvedPalette = if (themeExport != null) {
                NotePngPalette(
                    outerBg = themeExport.outerBg.toArgb(),
                    cardBg = themeExport.cardBg.toArgb(),
                    cardBorder = themeExport.cardBorder.toArgb(),
                    divider = themeExport.divider.toArgb(),
                    tagBg = themeExport.tagBg.toArgb(),
                    tagBorder = themeExport.tagBorder.toArgb(),
                    tagText = themeExport.tagText.toArgb(),
                    titleText = themeExport.titleText.toArgb(),
                    dateText = themeExport.dateText.toArgb(),
                    bodyText = themeExport.bodyText.toArgb(),
                    checkedText = themeExport.checkedText.toArgb(),
                    checkboxFill = themeExport.checkboxFill.toArgb(),
                    checkboxStroke = themeExport.checkboxStroke.toArgb(),
                    bullet = themeExport.bullet.toArgb(),
                    footerText = themeExport.footerText.toArgb()
                )
            } else {
                resolveNotePngPalette(note.cardColor, isDarkTheme)
            }
            preparedCards.add(
                PreparedNoteCard(
                    palette = resolvedPalette,
                    noteTheme = noteTheme,
                    footerBgColor = themeExport?.footerBg?.toArgb(),
                    titleLayout = titleLayout,
                    tagsText = tagsText,
                    dateText = dateText,
                    blocks = blocks,
                    cardHeight = cardInnerHeight
                )
            )
            totalHeight += cardInnerHeight + 36
        }

        totalHeight = max(totalHeight + outerPadding - 36, 480)
        val outputBitmap = Bitmap.createBitmap(canvasWidth, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outputBitmap)
        val outerPalette = preparedCards.firstOrNull()?.palette
            ?: resolveNotePngPalette(null, isDarkTheme)
        bgPaint.color = outerPalette.outerBg
        canvas.drawRect(0f, 0f, canvasWidth.toFloat(), totalHeight.toFloat(), bgPaint)

        val checkboxBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val checkMarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val bulletPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        var currentTop = outerPadding.toFloat()
        for (card in preparedCards) {
            val p = card.palette
            cardPaint.color = p.cardBg
            cardStrokePaint.color = p.cardBorder
            dividerPaint.color = p.divider
            tagBgPaint.color = p.tagBg
            tagStrokePaint.color = p.tagBorder
            metaPaint.color = p.tagText
            titlePaint.color = p.titleText
            datePaint.color = p.dateText
            bodyPaint.color = p.bodyText
            checkedBodyPaint.color = p.checkedText
            bulletPaint.color = p.bullet
            footerPaint.color = p.footerText

            val cardRect = RectF(
                outerPadding.toFloat(),
                currentTop,
                (canvasWidth - outerPadding).toFloat(),
                currentTop + card.cardHeight
            )
            canvas.save()
            val cardClip = Path().apply {
                addRoundRect(cardRect, 36f, 36f, Path.Direction.CW)
            }
            canvas.clipPath(cardClip)
            canvas.drawRoundRect(cardRect, 36f, 36f, cardPaint)
            if (card.noteTheme != NoteTheme.PLAIN) {
                NoteThemeCanvasRenderer.drawThemeOnCanvas(
                    canvas = canvas,
                    rect = cardRect,
                    theme = card.noteTheme,
                    isDark = isDarkTheme
                )
            }
            canvas.restore()
            canvas.drawRoundRect(cardRect, 36f, 36f, cardStrokePaint)

            var y = currentTop + cardPadding
            val leftX = (outerPadding + cardPadding).toFloat()
            val rightX = (canvasWidth - outerPadding - cardPadding).toFloat()

            // Draw Title
            canvas.save()
            canvas.translate(leftX, y)
            card.titleLayout.draw(canvas)
            canvas.restore()
            y += card.titleLayout.height + 16f

            // Draw Date
            canvas.drawText(card.dateText, leftX, y + 22f, datePaint)
            y += 38f

            // Draw Tags
            if (card.tagsText.isNotEmpty()) {
                val tagWidth = (metaPaint.measureText(card.tagsText) + 32f).coerceAtMost(contentWidth.toFloat())
                val pillRect = RectF(leftX, y, leftX + tagWidth, y + 36f)
                canvas.drawRoundRect(pillRect, 12f, 12f, tagBgPaint)
                canvas.drawRoundRect(pillRect, 12f, 12f, tagStrokePaint)
                canvas.drawText(card.tagsText, leftX + 16f, y + 26f, metaPaint)
                y += 46f
            }

            // Divider
            y += 10f
            canvas.drawLine(leftX, y, rightX, y, dividerPaint)
            y += 18f

            // Draw Blocks (Lines + Embedded Images)
            for (block in card.blocks) {
                when (block) {
                    is PreparedBlock.LinesBlock -> {
                        for (line in block.lines) {
                            var lineX = leftX
                            if (line.hasCheckbox) {
                                val boxSize = 28f
                                val boxTop = y + 4f
                                val boxRect = RectF(lineX, boxTop, lineX + boxSize, boxTop + boxSize)
                                if (line.isChecked) {
                                    checkboxBoxPaint.style = Paint.Style.FILL
                                    checkboxBoxPaint.color = p.checkboxFill
                                    canvas.drawRoundRect(boxRect, 8f, 8f, checkboxBoxPaint)
                                    val checkPath = Path().apply {
                                        moveTo(lineX + 7f, boxTop + 14f)
                                        lineTo(lineX + 12.5f, boxTop + 20f)
                                        lineTo(lineX + 21.5f, boxTop + 8.5f)
                                    }
                                    canvas.drawPath(checkPath, checkMarkPaint)
                                } else {
                                    checkboxBoxPaint.style = Paint.Style.STROKE
                                    checkboxBoxPaint.strokeWidth = 2.6f
                                    checkboxBoxPaint.color = p.checkboxStroke
                                    canvas.drawRoundRect(boxRect, 8f, 8f, checkboxBoxPaint)
                                }
                                lineX += 46f
                            }

                            if (line.hasBullet) {
                                canvas.drawCircle(lineX + 10f, y + 18f, 5.5f, bulletPaint)
                                lineX += 32f
                            }

                            canvas.save()
                            canvas.translate(lineX, y)
                            line.layout.draw(canvas)
                            canvas.restore()
                            y += max(line.layout.height, 38) + 14f
                        }
                    }

                    is PreparedBlock.ImageBlock -> {
                        val img = block.image
                        val destRect = RectF(
                            leftX,
                            y + 6f,
                            leftX + img.drawWidth,
                            y + 6f + img.drawHeight
                        )
                        val clipPath = Path().apply {
                            addRoundRect(destRect, 20f, 20f, Path.Direction.CW)
                        }
                        canvas.save()
                        canvas.clipPath(clipPath)
                        canvas.drawBitmap(img.bitmap, null, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
                        canvas.restore()
                        canvas.drawRoundRect(destRect, 20f, 20f, cardStrokePaint)
                        y += img.drawHeight + 24f
                    }

                    is PreparedBlock.InkCanvasBlock -> {
                        val destRect = RectF(
                            leftX,
                            y + 6f,
                            rightX,
                            y + 6f + block.drawHeight
                        )
                        val clipPath = Path().apply {
                            addRoundRect(destRect, 20f, 20f, Path.Direction.CW)
                        }
                        canvas.save()
                        canvas.clipPath(clipPath)
                        InkStrokeRenderer.renderInkPageOnAndroidCanvas(
                            canvas = canvas,
                            rect = destRect,
                            background = block.background,
                            strokes = block.strokes
                        )
                        canvas.restore()
                        canvas.drawRoundRect(destRect, 20f, 20f, cardStrokePaint)
                        y += block.drawHeight + 24f
                    }
                }
            }

            // Footer watermark (with subtle frosted backing pill on themed exports for legibility)
            val footerLabel = "Aurora Notes"
            if (card.footerBgColor != null) {
                val tw = footerPaint.measureText(footerLabel)
                val pillTop = currentTop + card.cardHeight - 54f
                val pillRect = RectF(leftX - 14f, pillTop, leftX + tw + 14f, pillTop + 36f)
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = card.footerBgColor }
                canvas.drawRoundRect(pillRect, 18f, 18f, pillPaint)
                canvas.drawText(footerLabel, leftX, pillTop + 26f, footerPaint)
            } else {
                canvas.drawText(
                    footerLabel,
                    leftX,
                    currentTop + card.cardHeight - 24f,
                    footerPaint
                )
            }

            currentTop += card.cardHeight + 36f
        }

        return outputBitmap
    }

    /**
     * Saves the full-length rendered note image directly into the Android Gallery
     * (`Pictures/AuroraNotes`) via `MediaStore.Images.Media`.
     */
    fun saveNoteImageToGallery(
        context: Context,
        notes: List<Note>,
        inkByNoteId: Map<String, Pair<PageBackground, List<InkStroke>>> = emptyMap(),
        isDarkTheme: Boolean = true
    ): Boolean {
        if (notes.isEmpty()) return false
        return try {
            val bitmap = renderNotesToFullLengthBitmap(notes, inkByNoteId, isDarkTheme)
            val fileName = buildSuggestedFileName(notes, ShareNoteFormat.NOTE_IMAGE)
            val resolver = context.contentResolver

            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AuroraNotes")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                ?: return false

            resolver.openOutputStream(imageUri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            } ?: return false

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(imageUri, contentValues, null, null)
            }

            Toast.makeText(
                context,
                "Saved full-length note image to Android Gallery!",
                Toast.LENGTH_LONG
            ).show()
            true
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Failed to save image to Gallery: ${e.localizedMessage ?: "Storage error"}",
                Toast.LENGTH_SHORT
            ).show()
            false
        }
    }

    fun sanitizeNoteTitleForFileName(rawTitle: String): String {
        return rawTitle
            .trim()
            .ifBlank { "Untitled_Note" }
            .replace(Regex("[^a-zA-Z0-9._\\- ]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .replace(Regex("\\.{2,}"), "_")
            .trimStart('.')
            .take(48)
            .ifBlank { "Aurora_Note" }
    }

    private fun resolveSafeChildFile(parentDir: File, fileName: String): File {
        val cleanName = fileName.substringAfterLast('/').substringAfterLast('\\')
        val candidate = File(parentDir, cleanName).canonicalFile
        val base = parentDir.canonicalPath
        require(candidate.path.startsWith(base + File.separator)) {
            "Unsafe export file path rejected."
        }
        return candidate
    }

    /**
     * Generates a unique file name (e.g., `My_Note.md`) for every note in [notes]
     * so multiple selected notes are saved as separate `.md` files without colliding.
     */
    fun buildUniqueNoteFileNames(notes: List<Note>, format: ShareNoteFormat): List<String> {
        val plainNotes = notes.map { PrivateStorageManager.decryptNoteFromRoom(it) }
        val usedNamesLower = mutableSetOf<String>()
        return plainNotes.map { note ->
            val base = sanitizeNoteTitleForFileName(note.title)
            var candidate = "$base.${format.extension}"
            var counter = 2
            while (!usedNamesLower.add(candidate.lowercase(Locale.US))) {
                candidate = "${base}_$counter.${format.extension}"
                counter++
            }
            candidate
        }
    }

    fun buildSuggestedFileName(notes: List<Note>, format: ShareNoteFormat): String {
        val plainNotes = notes.map { PrivateStorageManager.decryptNoteFromRoom(it) }
        if (plainNotes.isEmpty()) return "Aurora_Note.${format.extension}"
        if (plainNotes.size == 1) {
            val baseName = sanitizeNoteTitleForFileName(plainNotes.first().title)
            return "$baseName.${format.extension}"
        }
        return if (format == ShareNoteFormat.MARKDOWN) {
            val names = buildUniqueNoteFileNames(plainNotes, format)
            "${plainNotes.size} separate .md files (${names.joinToString(", ")})"
        } else {
            val dateStr = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            "Aurora_Notes_${plainNotes.size}_$dateStr.${format.extension}"
        }
    }

    fun shareToAppsAndContacts(
        context: Context,
        notes: List<Note>,
        format: ShareNoteFormat,
        asFileAttachment: Boolean = false,
        inkByNoteId: Map<String, Pair<PageBackground, List<InkStroke>>> = emptyMap(),
        isDarkTheme: Boolean = true
    ) {
        if (notes.isEmpty()) return
        val plainNotes = notes.map { PrivateStorageManager.decryptNoteFromRoom(it) }
        val fileName = buildSuggestedFileName(plainNotes, format)
        val subject = if (plainNotes.size == 1) {
            plainNotes.first().title.ifBlank { "Aurora Note" }
        } else {
            "${plainNotes.size} Aurora Notes"
        }

        try {
            if (format == ShareNoteFormat.NOTE_IMAGE) {
                val bitmap = renderNotesToFullLengthBitmap(plainNotes, inkByNoteId, isDarkTheme)
                val sharedDir = File(context.cacheDir, "shared_notes").apply { mkdirs() }
                val file = resolveSafeChildFile(sharedDir, fileName)
                file.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    out.flush()
                }
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(sendIntent, "Share Full-Length Note Image")
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
            } else {
                val sharedDir = File(context.cacheDir, "shared_notes").apply {
                    mkdirs()
                    listFiles()?.forEach { it.delete() }
                }
                val individualNames = buildUniqueNoteFileNames(plainNotes, ShareNoteFormat.MARKDOWN)
                val streamUris = ArrayList<Uri>()

                // Create a separate .md file for each selected note (note text only, no images exported)
                plainNotes.forEachIndexed { index, note ->
                    val singleMdContent = formatSingleNote(note, format, embedBase64Images = false)
                    val mdFile = resolveSafeChildFile(sharedDir, individualNames[index])
                    mdFile.writeText(singleMdContent, Charsets.UTF_8)
                    streamUris.add(
                        FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            mdFile
                        )
                    )
                }

                val sendIntent = if (streamUris.size > 1) {
                    Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                        type = format.mimeType
                        putExtra(Intent.EXTRA_SUBJECT, subject)
                        putParcelableArrayListExtra(Intent.EXTRA_STREAM, streamUris)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                } else {
                    val singleText = formatSingleNote(plainNotes.first(), format, embedBase64Images = false)
                    Intent(Intent.ACTION_SEND).apply {
                        type = format.mimeType
                        putExtra(Intent.EXTRA_SUBJECT, subject)
                        putExtra(Intent.EXTRA_TEXT, singleText)
                        putExtra(Intent.EXTRA_STREAM, streamUris.first())
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
                val chooser = Intent.createChooser(
                    sendIntent,
                    if (plainNotes.size > 1) "Share ${plainNotes.size} Markdown (.md) Files" else "Share ${format.label}"
                )
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Unable to open share sheet: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    fun writeNoteToChosenUri(
        context: Context,
        uri: Uri,
        notes: List<Note>,
        format: ShareNoteFormat,
        inkByNoteId: Map<String, Pair<PageBackground, List<InkStroke>>> = emptyMap(),
        isDarkTheme: Boolean = true
    ): Boolean {
        return try {
            val plainNotes = notes.map { PrivateStorageManager.decryptNoteFromRoom(it) }
            if (format == ShareNoteFormat.NOTE_IMAGE) {
                val bitmap = renderNotesToFullLengthBitmap(plainNotes, inkByNoteId, isDarkTheme)
                val bos = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, bos)
                val pngBytes = bos.toByteArray()
                context.contentResolver.openOutputStream(uri, "wt")?.use { outputStream ->
                    outputStream.write(pngBytes)
                    outputStream.flush()
                } ?: context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(pngBytes)
                    outputStream.flush()
                } ?: return false
            } else {
                val singleContent = formatSingleNote(plainNotes.first(), format, embedBase64Images = false)
                context.contentResolver.openOutputStream(uri, "wt")?.use { outputStream ->
                    outputStream.write(singleContent.toByteArray(Charsets.UTF_8))
                    outputStream.flush()
                } ?: context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(singleContent.toByteArray(Charsets.UTF_8))
                    outputStream.flush()
                } ?: return false
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
