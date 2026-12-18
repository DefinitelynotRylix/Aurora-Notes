package com.aurora.notes.ui.theme

import androidx.compose.ui.graphics.Color

enum class NoteCardColor(
    val id: String,
    val label: String,
    val lightCard: Color,
    val lightBorder: Color,
    val lightEditorBg: Color,
    val lightChromeBg: Color,
    val lightSwatch: Color,
    val darkCard: Color,
    val darkBorder: Color,
    val darkEditorBg: Color,
    val darkChromeBg: Color,
    val darkSwatch: Color
) {
    DEFAULT(
        id = "",
        label = "Default",
        lightCard = Color(0xFFFFFFFF),
        lightBorder = Color(0xFFEADBFC),
        lightEditorBg = Color(0xFFFFFFFF),
        lightChromeBg = Color(0xFFFFFFFF),
        lightSwatch = Color(0xFFFFFFFF),
        darkCard = Color(0xFF1B1524),
        darkBorder = Color(0xFF322742),
        darkEditorBg = Color(0xFF1B1524),
        darkChromeBg = Color(0xFF1B1524),
        darkSwatch = Color(0xFF1B1524)
    ),
    LAVENDER(
        id = "lavender",
        label = "Lavender",
        lightCard = Color(0xFFF4EEFF),
        lightBorder = Color(0xFFD9C8FC),
        lightEditorBg = Color(0xFFF8F4FF),
        lightChromeBg = Color(0xFFF4EEFF),
        lightSwatch = Color(0xFFE3D5FF),
        darkCard = Color(0xFF251B36),
        darkBorder = Color(0xFF493469),
        darkEditorBg = Color(0xFF21182F),
        darkChromeBg = Color(0xFF251B36),
        darkSwatch = Color(0xFF49326E)
    ),
    SKY(
        id = "sky",
        label = "Sky",
        lightCard = Color(0xFFEDF5FF),
        lightBorder = Color(0xFFC3DDFC),
        lightEditorBg = Color(0xFFF3F8FF),
        lightChromeBg = Color(0xFFEDF5FF),
        lightSwatch = Color(0xFFD6E9FF),
        darkCard = Color(0xFF182433),
        darkBorder = Color(0xFF2F4B6C),
        darkEditorBg = Color(0xFF16202D),
        darkChromeBg = Color(0xFF182433),
        darkSwatch = Color(0xFF234060)
    ),
    SAGE(
        id = "sage",
        label = "Sage",
        lightCard = Color(0xFFEDF7F1),
        lightBorder = Color(0xFFC1E2CE),
        lightEditorBg = Color(0xFFF2F9F5),
        lightChromeBg = Color(0xFFEDF7F1),
        lightSwatch = Color(0xFFD7F0E1),
        darkCard = Color(0xFF182620),
        darkBorder = Color(0xFF2E4D3E),
        darkEditorBg = Color(0xFF16221C),
        darkChromeBg = Color(0xFF182620),
        darkSwatch = Color(0xFF234636)
    ),
    AMBER(
        id = "amber",
        label = "Amber",
        lightCard = Color(0xFFFFF6E5),
        lightBorder = Color(0xFFF2DBAE),
        lightEditorBg = Color(0xFFFFF9EE),
        lightChromeBg = Color(0xFFFFF6E5),
        lightSwatch = Color(0xFFFCE8BC),
        darkCard = Color(0xFF2B2316),
        darkBorder = Color(0xFF564528),
        darkEditorBg = Color(0xFF251E14),
        darkChromeBg = Color(0xFF2B2316),
        darkSwatch = Color(0xFF524020)
    ),
    ROSE(
        id = "rose",
        label = "Rose",
        lightCard = Color(0xFFFDEEF3),
        lightBorder = Color(0xFFF2C6D6),
        lightEditorBg = Color(0xFFFEF4F7),
        lightChromeBg = Color(0xFFFDEEF3),
        lightSwatch = Color(0xFFFAD6E3),
        darkCard = Color(0xFF2D1A23),
        darkBorder = Color(0xFF5A3346),
        darkEditorBg = Color(0xFF26171F),
        darkChromeBg = Color(0xFF2D1A23),
        darkSwatch = Color(0xFF522B3C)
    ),
    PEACH(
        id = "peach",
        label = "Peach",
        lightCard = Color(0xFFFFF1EA),
        lightBorder = Color(0xFFF4CDBB),
        lightEditorBg = Color(0xFFFFF6F1),
        lightChromeBg = Color(0xFFFFF1EA),
        lightSwatch = Color(0xFFFDE0CE),
        darkCard = Color(0xFF2D1F18),
        darkBorder = Color(0xFF5A3C2E),
        darkEditorBg = Color(0xFF261B15),
        darkChromeBg = Color(0xFF2D1F18),
        darkSwatch = Color(0xFF543627)
    );

    fun cardSurface(isDark: Boolean): Color = if (isDark) darkCard else lightCard
    fun cardBorder(isDark: Boolean): Color = if (isDark) darkBorder else lightBorder
    fun editorBackground(isDark: Boolean): Color = if (isDark) darkEditorBg else lightEditorBg
    fun editorChrome(isDark: Boolean): Color = if (isDark) darkChromeBg else lightChromeBg
    fun swatchColor(isDark: Boolean): Color = if (isDark) darkSwatch else lightSwatch

    companion object {
        fun fromId(raw: String?): NoteCardColor {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.id == clean } ?: DEFAULT
        }
    }
}

enum class NoteHighlightColor(
    val id: String,
    val label: String,
    val swatch: Color,
    val lightBg: Color,
    val darkBg: Color
) {
    YELLOW(
        id = "yellow",
        label = "Yellow",
        swatch = Color(0xFFFDE047),
        lightBg = Color(0x73FDE047),
        darkBg = Color(0x4DFACC15)
    ),
    PURPLE(
        id = "purple",
        label = "Purple",
        swatch = Color(0xFFC4B5FD),
        lightBg = Color(0x80C4B5FD),
        darkBg = Color(0x57A78BFA)
    ),
    GREEN(
        id = "green",
        label = "Green",
        swatch = Color(0xFF86EFAC),
        lightBg = Color(0x7586EFAC),
        darkBg = Color(0x474ADE80)
    ),
    BLUE(
        id = "blue",
        label = "Blue",
        swatch = Color(0xFF93C5FD),
        lightBg = Color(0x7A93C5FD),
        darkBg = Color(0x5260A5FA)
    ),
    PINK(
        id = "pink",
        label = "Pink",
        swatch = Color(0xFFF9A8D4),
        lightBg = Color(0x7AF9A8D4),
        darkBg = Color(0x52F472B6)
    );

    fun backgroundColor(isDark: Boolean): Color = if (isDark) darkBg else lightBg

    companion object {
        fun fromId(raw: String?): NoteHighlightColor? {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return if (clean.isEmpty()) null else entries.firstOrNull { it.id == clean }
        }
    }
}
