package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class AppAccentTheme(
    val id: String,
    val primaryLight: Color,
    val onPrimaryLight: Color,
    val primaryContainerLight: Color,
    val onPrimaryContainerLight: Color,
    val secondaryLight: Color,
    val primaryDark: Color,
    val onPrimaryDark: Color,
    val primaryContainerDark: Color,
    val onPrimaryContainerDark: Color,
    val secondaryDark: Color,
    val swatchColor: Color
) {
    AEGEAN(
        id = "aegean",
        primaryLight = Color(0xFF155EEF),
        onPrimaryLight = Color(0xFFFFFFFF),
        primaryContainerLight = Color(0xFFDCE8FF),
        onPrimaryContainerLight = Color(0xFF0A2463),
        secondaryLight = Color(0xFF0EA5E9),
        primaryDark = Color(0xFF8BB4FF),
        onPrimaryDark = Color(0xFF00296B),
        primaryContainerDark = Color(0xFF0B3D99),
        onPrimaryContainerDark = Color(0xFFDCE8FF),
        secondaryDark = Color(0xFF38BDF8),
        swatchColor = Color(0xFF155EEF)
    ),
    EMERALD(
        id = "emerald",
        primaryLight = Color(0xFF047857),
        onPrimaryLight = Color(0xFFFFFFFF),
        primaryContainerLight = Color(0xFFD1FAE5),
        onPrimaryContainerLight = Color(0xFF022C22),
        secondaryLight = Color(0xFF10B981),
        primaryDark = Color(0xFF6EE7B7),
        onPrimaryDark = Color(0xFF003828),
        primaryContainerDark = Color(0xFF065F46),
        onPrimaryContainerDark = Color(0xFFD1FAE5),
        secondaryDark = Color(0xFF34D399),
        swatchColor = Color(0xFF047857)
    ),
    CORAL(
        id = "coral",
        primaryLight = Color(0xFFC2410C),
        onPrimaryLight = Color(0xFFFFFFFF),
        primaryContainerLight = Color(0xFFFFEDD5),
        onPrimaryContainerLight = Color(0xFF431407),
        secondaryLight = Color(0xFFF97316),
        primaryDark = Color(0xFFFDBA74),
        onPrimaryDark = Color(0xFF531A00),
        primaryContainerDark = Color(0xFF9A3412),
        onPrimaryContainerDark = Color(0xFFFFEDD5),
        secondaryDark = Color(0xFFFB923C),
        swatchColor = Color(0xFFC2410C)
    ),
    INDIGO(
        id = "indigo",
        primaryLight = Color(0xFF4338CA),
        onPrimaryLight = Color(0xFFFFFFFF),
        primaryContainerLight = Color(0xFFE0E7FF),
        onPrimaryContainerLight = Color(0xFF1E1B4B),
        secondaryLight = Color(0xFF6366F1),
        primaryDark = Color(0xFFA5B4FC),
        onPrimaryDark = Color(0xFF1A1662),
        primaryContainerDark = Color(0xFF3730A3),
        onPrimaryContainerDark = Color(0xFFE0E7FF),
        secondaryDark = Color(0xFF818CF8),
        swatchColor = Color(0xFF4338CA)
    ),
    SLATE(
        id = "slate",
        primaryLight = Color(0xFF0F2540),
        onPrimaryLight = Color(0xFFFFFFFF),
        primaryContainerLight = Color(0xFFDCE4EE),
        onPrimaryContainerLight = Color(0xFF0B192C),
        secondaryLight = Color(0xFF3B82F6),
        primaryDark = Color(0xFF94A3B8),
        onPrimaryDark = Color(0xFF0F172A),
        primaryContainerDark = Color(0xFF1E293B),
        onPrimaryContainerDark = Color(0xFFE2E8F0),
        secondaryDark = Color(0xFF60A5FA),
        swatchColor = Color(0xFF0F2540)
    );

    companion object {
        fun fromId(id: String?): AppAccentTheme =
            entries.firstOrNull { it.id == id } ?: AEGEAN
    }
}

val AlabasterBackground = Color(0xFFF4F7FB)
val PureWhiteSurface = Color(0xFFFFFFFF)
val SoftSurfaceVariant = Color(0xFFE8EEF6)
val DeepAegeanInk = Color(0xFF0D1B2A)
val MutedSlateText = Color(0xFF4B5C72)
val SubtleOutline = Color(0xFFCBD5E1)
val SubtleOutlineVariant = Color(0xFFE2E8F0)

val NightBackground = Color(0xFF0B1320)
val NightSurface = Color(0xFF111C2D)
val NightSurfaceVariant = Color(0xFF1B2A41)
val CrispLightInk = Color(0xFFF1F5F9)
val MutedLightInk = Color(0xFF94A3B8)
val NightOutline = Color(0xFF334155)
val NightOutlineVariant = Color(0xFF1E293B)

val SemanticSuccess = Color(0xFF0F9D7A)
val SemanticErrorLight = Color(0xFFDC2626)
val SemanticErrorDark = Color(0xFFF87171)
