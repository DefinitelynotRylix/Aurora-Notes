package com.aurora.notes.ui.theme

import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NoteThemePalette(
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val chromeBg: Color,
    val chromeBorder: Color,
    val accent: Color,
    val decorPrimary: Color,
    val decorSecondary: Color,
    val swatchTop: Color,
    val swatchMid: Color,
    val swatchBottom: Color
)

data class NoteThemeExportPalette(
    val outerBg: Color,
    val cardBg: Color,
    val cardBorder: Color,
    val divider: Color,
    val tagBg: Color,
    val tagBorder: Color,
    val tagText: Color,
    val titleText: Color,
    val dateText: Color,
    val bodyText: Color,
    val checkedText: Color,
    val checkboxFill: Color,
    val checkboxStroke: Color,
    val bullet: Color,
    val footerText: Color,
    val footerBg: Color
)

enum class NoteTheme(
    val id: String,
    val label: String
) {
    PLAIN(id = "", label = "Plain"),
    SUNBURST(id = "sunburst", label = "Sunburst"),
    OCEAN(id = "ocean", label = "Ocean"),
    BLOSSOM(id = "blossom", label = "Blossom"),
    MEADOW(id = "meadow", label = "Meadow"),
    AURORA(id = "aurora", label = "Aurora");

    fun palette(isDark: Boolean): NoteThemePalette? = when (this) {
        PLAIN -> null
        SUNBURST -> if (isDark) {
            NoteThemePalette(
                bgTop = Color(0xFF1A173B),
                bgMid = Color(0xFF5D2C55),
                bgBottom = Color(0xFF4A2B22),
                chromeBg = Color(0xD12A1818),
                chromeBorder = Color(0x47FBBF24),
                accent = Color(0xFFFBBF24),
                decorPrimary = Color(0x3DFBBF24),
                decorSecondary = Color(0x38F97316),
                swatchTop = Color(0xFF1E1842),
                swatchMid = Color(0xFF9E4B45),
                swatchBottom = Color(0xFF4F3120)
            )
        } else {
            NoteThemePalette(
                bgTop = Color(0xFF7AD7F7),
                bgMid = Color(0xFFFFF4CF),
                bgBottom = Color(0xFFFFDFB0),
                chromeBg = Color(0xCCFFECC6),
                chromeBorder = Color(0x47D97706),
                accent = Color(0xFFB45309),
                decorPrimary = Color(0xC7FFFFFF),
                decorSecondary = Color(0x38EA580C),
                swatchTop = Color(0xFF6CCFF6),
                swatchMid = Color(0xFFFFF2C2),
                swatchBottom = Color(0xFFEFC587)
            )
        }
        OCEAN -> if (isDark) {
            NoteThemePalette(
                bgTop = Color(0xFF051120),
                bgMid = Color(0xFF0B243B),
                bgBottom = Color(0xFF061B2B),
                chromeBg = Color(0xDB071726),
                chromeBorder = Color(0x4238BDF8),
                accent = Color(0xFF38BDF8),
                decorPrimary = Color(0x3894D2F0),
                decorSecondary = Color(0x6B0E74A0),
                swatchTop = Color(0xFF051324),
                swatchMid = Color(0xFF123D5A),
                swatchBottom = Color(0xFF051B2C)
            )
        } else {
            NoteThemePalette(
                bgTop = Color(0xFF83CBEB),
                bgMid = Color(0xFFEAF9FF),
                bgBottom = Color(0xFFC7EBF7),
                chromeBg = Color(0xD6D0F0FC),
                chromeBorder = Color(0x3D0284C7),
                accent = Color(0xFF0369A1),
                decorPrimary = Color(0xDBFFFFFF),
                decorSecondary = Color(0x470E7490),
                swatchTop = Color(0xFF7FC8EB),
                swatchMid = Color(0xFFE7F8FF),
                swatchBottom = Color(0xFF105A86)
            )
        }
        BLOSSOM -> if (isDark) {
            NoteThemePalette(
                bgTop = Color(0xFF2C1222),
                bgMid = Color(0xFF3E1A30),
                bgBottom = Color(0xFF2D1526),
                chromeBg = Color(0xD62E1222),
                chromeBorder = Color(0x47F472B6),
                accent = Color(0xFFF472B6),
                decorPrimary = Color(0x57FFB3D6),
                decorSecondary = Color(0x42F472B6),
                swatchTop = Color(0xFF4D1935),
                swatchMid = Color(0xFF831843),
                swatchBottom = Color(0xFF3A1529)
            )
        } else {
            NoteThemePalette(
                bgTop = Color(0xFFFFD6E8),
                bgMid = Color(0xFFFFF2F7),
                bgBottom = Color(0xFFFFD0E3),
                chromeBg = Color(0xD6FFE0EE),
                chromeBorder = Color(0x42DB2777),
                accent = Color(0xFFBE185D),
                decorPrimary = Color(0xE0FFFFFF),
                decorSecondary = Color(0x59F472B6),
                swatchTop = Color(0xFFFFC7DF),
                swatchMid = Color(0xFFFFF0F6),
                swatchBottom = Color(0xFFFFA8CE)
            )
        }
        MEADOW -> if (isDark) {
            NoteThemePalette(
                bgTop = Color(0xFF0D182C),
                bgMid = Color(0xFF172A3D),
                bgBottom = Color(0xFF0A1A15),
                chromeBg = Color(0xD6101E26),
                chromeBorder = Color(0x3D4ADE80),
                accent = Color(0xFF4ADE80),
                decorPrimary = Color(0x294ADE80),
                decorSecondary = Color(0x8C145338),
                swatchTop = Color(0xFF0E1A30),
                swatchMid = Color(0xFF193433),
                swatchBottom = Color(0xFF0B1D16)
            )
        } else {
            NoteThemePalette(
                bgTop = Color(0xFF9ED9EC),
                bgMid = Color(0xFFEEF9E2),
                bgBottom = Color(0xFFCAE7BF),
                chromeBg = Color(0xD6DAF4E0),
                chromeBorder = Color(0x4216A34A),
                accent = Color(0xFF15803D),
                decorPrimary = Color(0xD1FFFFFF),
                decorSecondary = Color(0x57228B57),
                swatchTop = Color(0xFF9ED9EC),
                swatchMid = Color(0xFFE7F7E8),
                swatchBottom = Color(0xFF45804D)
            )
        }
        AURORA -> if (isDark) {
            NoteThemePalette(
                bgTop = Color(0xFF060D21),
                bgMid = Color(0xFF0A1B33),
                bgBottom = Color(0xFF071422),
                chromeBg = Color(0xDB071324),
                chromeBorder = Color(0x4D34D399),
                accent = Color(0xFF34D399),
                decorPrimary = Color(0x5710EB92),
                decorSecondary = Color(0x4DA855F7),
                swatchTop = Color(0xFF081229),
                swatchMid = Color(0xFF00D084),
                swatchBottom = Color(0xFF9333EA)
            )
        } else {
            NoteThemePalette(
                bgTop = Color(0xFFC7DCFF),
                bgMid = Color(0xFFDFFAF1),
                bgBottom = Color(0xFFC9ECE8),
                chromeBg = Color(0xD1CDECEE),
                chromeBorder = Color(0x4D0D9488),
                accent = Color(0xFF0F766E),
                decorPrimary = Color(0x5210B981),
                decorSecondary = Color(0x478B5CF6),
                swatchTop = Color(0xFF2B2D74),
                swatchMid = Color(0xFF10B981),
                swatchBottom = Color(0xFF38BDF8)
            )
        }
    }

    fun exportPalette(isDark: Boolean): NoteThemeExportPalette? = when (this) {
        PLAIN -> null
        SUNBURST -> if (isDark) {
            NoteThemeExportPalette(
                outerBg = Color(0xFF19142B),
                cardBg = Color(0xFF2B1D26),
                cardBorder = Color(0xFFD97706),
                divider = Color(0x47FBBF24),
                tagBg = Color(0x38FBBF24),
                tagBorder = Color(0x6BFBBF24),
                tagText = Color(0xFFFDE68A),
                titleText = Color(0xFFFFFBEB),
                dateText = Color(0xFFFCD34D),
                bodyText = Color(0xFFFEF3C7),
                checkedText = Color(0xFFC4A484),
                checkboxFill = Color(0xFFF59E0B),
                checkboxStroke = Color(0xFFFBBF24),
                bullet = Color(0xFFFBBF24),
                footerText = Color(0xFFFFF8EB),
                footerBg = Color(0x9E2A1A14)
            )
        } else {
            NoteThemeExportPalette(
                outerBg = Color(0xFFCBEFFF),
                cardBg = Color(0xFFFFF4CC),
                cardBorder = Color(0xFFE59F3A),
                divider = Color(0x38C25900),
                tagBg = Color(0xB8FFFFFF),
                tagBorder = Color(0x57D97706),
                tagText = Color(0xFF9A4400),
                titleText = Color(0xFF2A1D12),
                dateText = Color(0xFF6E4E2E),
                bodyText = Color(0xFF3A281A),
                checkedText = Color(0xFF8A6F56),
                checkboxFill = Color(0xFFC25900),
                checkboxStroke = Color(0xFFC25900),
                bullet = Color(0xFFC25900),
                footerText = Color(0xFF3A2512),
                footerBg = Color(0xB8FFF8E6)
            )
        }
        OCEAN -> if (isDark) {
            NoteThemeExportPalette(
                outerBg = Color(0xFF061826),
                cardBg = Color(0xFF0C2D42),
                cardBorder = Color(0xFF2C8EB8),
                divider = Color(0x4738BDF8),
                tagBg = Color(0x3338BDF8),
                tagBorder = Color(0x6B38BDF8),
                tagText = Color(0xFFBAE6FD),
                titleText = Color(0xFFF0F9FF),
                dateText = Color(0xFF7DD3FC),
                bodyText = Color(0xFFE0F2FE),
                checkedText = Color(0xFF7DA2B8),
                checkboxFill = Color(0xFF0EA5E9),
                checkboxStroke = Color(0xFF38BDF8),
                bullet = Color(0xFF38BDF8),
                footerText = Color(0xFFE0F2FE),
                footerBg = Color(0xA8081E2C)
            )
        } else {
            NoteThemeExportPalette(
                outerBg = Color(0xFFC8F0FF),
                cardBg = Color(0xFFE6F9FF),
                cardBorder = Color(0xFF52B4DC),
                divider = Color(0x380369A1),
                tagBg = Color(0xC2FFFFFF),
                tagBorder = Color(0x520284C7),
                tagText = Color(0xFF0369A1),
                titleText = Color(0xFF0C2838),
                dateText = Color(0xFF366580),
                bodyText = Color(0xFF14384E),
                checkedText = Color(0xFF5C7E94),
                checkboxFill = Color(0xFF0369A1),
                checkboxStroke = Color(0xFF0284C7),
                bullet = Color(0xFF0284C7),
                footerText = Color(0xFFFFFFFF),
                footerBg = Color(0xB80E629C)
            )
        }
        BLOSSOM -> if (isDark) {
            NoteThemeExportPalette(
                outerBg = Color(0xFF220E1B),
                cardBg = Color(0xFF341628),
                cardBorder = Color(0xFFC04E85),
                divider = Color(0x47F472B6),
                tagBg = Color(0x33F472B6),
                tagBorder = Color(0x6BF472B6),
                tagText = Color(0xFFFBCFE8),
                titleText = Color(0xFFFFF1F7),
                dateText = Color(0xFFF9A8D4),
                bodyText = Color(0xFFFCE7F3),
                checkedText = Color(0xFFB3849D),
                checkboxFill = Color(0xFFEC4899),
                checkboxStroke = Color(0xFFF472B6),
                bullet = Color(0xFFF472B6),
                footerText = Color(0xFFFFF1F7),
                footerBg = Color(0xAD2E1222)
            )
        } else {
            NoteThemeExportPalette(
                outerBg = Color(0xFFFFD9EB),
                cardBg = Color(0xFFFFF0F6),
                cardBorder = Color(0xFFEC90BA),
                divider = Color(0x33BE185D),
                tagBg = Color(0xC7FFFFFF),
                tagBorder = Color(0x4DDB2777),
                tagText = Color(0xFF9D174D),
                titleText = Color(0xFF341323),
                dateText = Color(0xFF7D425D),
                bodyText = Color(0xFF441D30),
                checkedText = Color(0xFF916378),
                checkboxFill = Color(0xFFBE185D),
                checkboxStroke = Color(0xFFDB2777),
                bullet = Color(0xFFDB2777),
                footerText = Color(0xFF831843),
                footerBg = Color(0xC7FFF5FA)
            )
        }
        MEADOW -> if (isDark) {
            NoteThemeExportPalette(
                outerBg = Color(0xFF091A1D),
                cardBg = Color(0xFF122E27),
                cardBorder = Color(0xFF2D8A57),
                divider = Color(0x424ADE80),
                tagBg = Color(0x2E4ADE80),
                tagBorder = Color(0x614ADE80),
                tagText = Color(0xFFBBF7D0),
                titleText = Color(0xFFF0FDF4),
                dateText = Color(0xFF86EFAC),
                bodyText = Color(0xFFDCFCE7),
                checkedText = Color(0xFF7EA58D),
                checkboxFill = Color(0xFF16A34A),
                checkboxStroke = Color(0xFF4ADE80),
                bullet = Color(0xFF4ADE80),
                footerText = Color(0xFFECFDF5),
                footerBg = Color(0xAD0B2019)
            )
        } else {
            NoteThemeExportPalette(
                outerBg = Color(0xFFD2F5D8),
                cardBg = Color(0xFFECFCF0),
                cardBorder = Color(0xFF65BA7B),
                divider = Color(0x3815803D),
                tagBg = Color(0xC7FFFFFF),
                tagBorder = Color(0x4D16A34A),
                tagText = Color(0xFF166534),
                titleText = Color(0xFF132B1D),
                dateText = Color(0xFF3D6B4F),
                bodyText = Color(0xFF1A3B27),
                checkedText = Color(0xFF62856F),
                checkboxFill = Color(0xFF15803D),
                checkboxStroke = Color(0xFF16A34A),
                bullet = Color(0xFF16A34A),
                footerText = Color(0xFFFFFFFF),
                footerBg = Color(0xB81E6B3E)
            )
        }
        AURORA -> if (isDark) {
            NoteThemeExportPalette(
                outerBg = Color(0xFF040917),
                cardBg = Color(0xFF09182E),
                cardBorder = Color(0xFF1FB88A),
                divider = Color(0x4734D399),
                tagBg = Color(0x2E34D399),
                tagBorder = Color(0x6634D399),
                tagText = Color(0xFFA7F3D0),
                titleText = Color(0xFFECFDF5),
                dateText = Color(0xFF6EE7B7),
                bodyText = Color(0xFFE2E8F0),
                checkedText = Color(0xFF7D9AB0),
                checkboxFill = Color(0xFF10B981),
                checkboxStroke = Color(0xFF34D399),
                bullet = Color(0xFF34D399),
                footerText = Color(0xFFECFDF5),
                footerBg = Color(0xB8060D21)
            )
        } else {
            NoteThemeExportPalette(
                outerBg = Color(0xFFC8E6EC),
                cardBg = Color(0xFFE3F8F3),
                cardBorder = Color(0xFF4EB1AC),
                divider = Color(0x380F766E),
                tagBg = Color(0xC7FFFFFF),
                tagBorder = Color(0x520D9488),
                tagText = Color(0xFF0F766E),
                titleText = Color(0xFF102A34),
                dateText = Color(0xFF3B6470),
                bodyText = Color(0xFF163844),
                checkedText = Color(0xFF5F7F8A),
                checkboxFill = Color(0xFF0F766E),
                checkboxStroke = Color(0xFF0D9488),
                bullet = Color(0xFF0D9488),
                footerText = Color(0xFFECFDF5),
                footerBg = Color(0xBD0F2A3A)
            )
        }
    }

    companion object {
        fun fromId(raw: String?): NoteTheme {
            val clean = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return entries.firstOrNull { it.id == clean } ?: PLAIN
        }
    }
}

enum class NoteTemplateLineKind {
    HEADING,
    TEXT,
    CHECKBOX,
    BULLET,
    NUMBERED,
    BLANK
}

data class NoteTemplateLine(
    val kind: NoteTemplateLineKind,
    val text: String = "",
    val num: Int = 1
)

data class NoteTemplate(
    val id: String,
    val label: String,
    val subtitle: String,
    val category: String,
    val defaultTitle: String,
    val useDateInTitle: Boolean = false,
    val lines: List<NoteTemplateLine>
)

data class BuiltNoteTemplate(
    val title: String,
    val body: String,
    val headingRanges: List<IntRange>
)

val AURORA_NOTE_TEMPLATES: List<NoteTemplate> = listOf(
    NoteTemplate(
        id = "journal",
        label = "Daily Journal",
        subtitle = "Date, gratitude & focus",
        category = "Personal",
        defaultTitle = "Daily Journal",
        useDateInTitle = true,
        lines = listOf(
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Grateful For"),
            NoteTemplateLine(NoteTemplateLineKind.BULLET),
            NoteTemplateLine(NoteTemplateLineKind.BULLET),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Today's Focus"),
            NoteTemplateLine(NoteTemplateLineKind.CHECKBOX),
            NoteTemplateLine(NoteTemplateLineKind.CHECKBOX),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Highlights & Reflection"),
            NoteTemplateLine(NoteTemplateLineKind.TEXT)
        )
    ),
    NoteTemplate(
        id = "meeting",
        label = "Meeting Notes",
        subtitle = "Agenda & action items",
        category = "Work",
        defaultTitle = "Meeting Notes",
        useDateInTitle = true,
        lines = listOf(
            NoteTemplateLine(NoteTemplateLineKind.TEXT, "Attendees: "),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Agenda"),
            NoteTemplateLine(NoteTemplateLineKind.NUMBERED, num = 1),
            NoteTemplateLine(NoteTemplateLineKind.NUMBERED, num = 2),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Key Decisions"),
            NoteTemplateLine(NoteTemplateLineKind.BULLET),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Action Items"),
            NoteTemplateLine(NoteTemplateLineKind.CHECKBOX),
            NoteTemplateLine(NoteTemplateLineKind.CHECKBOX)
        )
    ),
    NoteTemplate(
        id = "todo",
        label = "To-Do List",
        subtitle = "Grouped checklist",
        category = "Planning",
        defaultTitle = "To-Do List",
        lines = listOf(
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Top Priority"),
            NoteTemplateLine(NoteTemplateLineKind.CHECKBOX),
            NoteTemplateLine(NoteTemplateLineKind.CHECKBOX),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Today"),
            NoteTemplateLine(NoteTemplateLineKind.CHECKBOX),
            NoteTemplateLine(NoteTemplateLineKind.CHECKBOX),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Later"),
            NoteTemplateLine(NoteTemplateLineKind.CHECKBOX)
        )
    ),
    NoteTemplate(
        id = "study",
        label = "Study Notes",
        subtitle = "Key ideas & summary",
        category = "Learning",
        defaultTitle = "Study Notes",
        lines = listOf(
            NoteTemplateLine(NoteTemplateLineKind.TEXT, "Topic: "),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Key Concepts"),
            NoteTemplateLine(NoteTemplateLineKind.BULLET),
            NoteTemplateLine(NoteTemplateLineKind.BULLET),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Examples"),
            NoteTemplateLine(NoteTemplateLineKind.TEXT),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Summary & Review Questions"),
            NoteTemplateLine(NoteTemplateLineKind.CHECKBOX)
        )
    ),
    NoteTemplate(
        id = "weekly",
        label = "Weekly Plan",
        subtitle = "Goals & Mon–Fri",
        category = "Planning",
        defaultTitle = "Weekly Plan",
        lines = listOf(
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Top 3 Goals"),
            NoteTemplateLine(NoteTemplateLineKind.NUMBERED, num = 1),
            NoteTemplateLine(NoteTemplateLineKind.NUMBERED, num = 2),
            NoteTemplateLine(NoteTemplateLineKind.NUMBERED, num = 3),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Schedule"),
            NoteTemplateLine(NoteTemplateLineKind.TEXT, "Mon: "),
            NoteTemplateLine(NoteTemplateLineKind.TEXT, "Tue: "),
            NoteTemplateLine(NoteTemplateLineKind.TEXT, "Wed: "),
            NoteTemplateLine(NoteTemplateLineKind.TEXT, "Thu: "),
            NoteTemplateLine(NoteTemplateLineKind.TEXT, "Fri: "),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "End-of-Week Check-In"),
            NoteTemplateLine(NoteTemplateLineKind.TEXT)
        )
    ),
    NoteTemplate(
        id = "project",
        label = "Project Brief",
        subtitle = "Scope & milestones",
        category = "Work",
        defaultTitle = "Project Brief",
        lines = listOf(
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Goal"),
            NoteTemplateLine(NoteTemplateLineKind.TEXT),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Milestones"),
            NoteTemplateLine(NoteTemplateLineKind.CHECKBOX),
            NoteTemplateLine(NoteTemplateLineKind.CHECKBOX),
            NoteTemplateLine(NoteTemplateLineKind.CHECKBOX),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Open Questions"),
            NoteTemplateLine(NoteTemplateLineKind.BULLET),
            NoteTemplateLine(NoteTemplateLineKind.BLANK),
            NoteTemplateLine(NoteTemplateLineKind.HEADING, "Links & Notes"),
            NoteTemplateLine(NoteTemplateLineKind.TEXT)
        )
    )
)

fun buildNoteTemplate(template: NoteTemplate, nowMillis: Long = System.currentTimeMillis()): BuiltNoteTemplate {
    val formattedTitle = if (template.useDateInTitle) {
        val dateText = SimpleDateFormat("MMM d", Locale.US).format(Date(nowMillis))
        "${template.defaultTitle} · $dateText"
    } else {
        template.defaultTitle
    }
    val sb = StringBuilder()
    val headingRanges = ArrayList<IntRange>()
    template.lines.forEachIndexed { index, line ->
        if (index > 0) sb.append('\n')
        val start = sb.length
        when (line.kind) {
            NoteTemplateLineKind.HEADING -> {
                sb.append(line.text)
                if (line.text.isNotEmpty()) {
                    headingRanges.add(start until sb.length)
                }
            }
            NoteTemplateLineKind.CHECKBOX -> {
                sb.append("☐ ")
                sb.append(line.text)
            }
            NoteTemplateLineKind.BULLET -> {
                sb.append("• ")
                sb.append(line.text)
            }
            NoteTemplateLineKind.NUMBERED -> {
                sb.append("${line.num}. ")
                sb.append(line.text)
            }
            NoteTemplateLineKind.TEXT -> sb.append(line.text)
            NoteTemplateLineKind.BLANK -> Unit
        }
    }
    return BuiltNoteTemplate(
        title = formattedTitle,
        body = sb.toString(),
        headingRanges = headingRanges
    )
}
