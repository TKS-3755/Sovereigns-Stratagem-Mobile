package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

enum class AppTheme(
    val title: String,
    val subtitle: String,
    val previewBg: Color,
    val previewPrimary: Color,
    val previewBorder: Color,
    val isDark: Boolean,
    val hasRadiantBloom: Boolean = false
) {
    PURE_LIGHT(
        title = "Pure Light",
        subtitle = "#FFFFFF Clean Minimal",
        previewBg = Color(0xFFFFFFFF),
        previewPrimary = Color(0xFF4F46E5),
        previewBorder = Color(0xFFCBD5E1),
        isDark = false
    ),
    NEUTRAL_DARK(
        title = "Neutral Dark",
        subtitle = "Charcoal & #D3D3D3 Gray",
        previewBg = Color(0xFF131316),
        previewPrimary = Color(0xFFA78BFA),
        previewBorder = Color(0xFF3F3F46),
        isDark = true
    ),
    CELESTIAL_BLOOM(
        title = "Celestial Bloom",
        subtitle = "White #FFFFFF + Golden Bloom",
        previewBg = Color(0xFFFFFFFF),
        previewPrimary = Color(0xFFD97706),
        previewBorder = Color(0xFFFCD34D),
        isDark = false,
        hasRadiantBloom = true
    ),
    OBSIDIAN_BLACK(
        title = "Obsidian Black",
        subtitle = "Pitch #000000 True OLED",
        previewBg = Color(0xFF000000),
        previewPrimary = Color(0xFFC084FC),
        previewBorder = Color(0xFF27272A),
        isDark = true
    ),
    CLASSIC_BENTO(
        title = "Classic Bento",
        subtitle = "Royal Iris & Lilac #FEF7FF",
        previewBg = Color(0xFFFEF7FF),
        previewPrimary = Color(0xFF6750A4),
        previewBorder = Color(0xFFCAC4D0),
        isDark = false
    );

    fun getColorScheme(): ColorScheme {
        return when (this) {
            PURE_LIGHT -> lightColorScheme(
                primary = Color(0xFF4F46E5),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFEEF2FF),
                onPrimaryContainer = Color(0xFF312E81),
                secondary = Color(0xFF0284C7),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE0F2FE),
                onSecondaryContainer = Color(0xFF0369A1),
                tertiary = Color(0xFF475569),
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFF1F5F9),
                onTertiaryContainer = Color(0xFF0F172A),
                background = Color(0xFFFFFFFF),
                onBackground = Color(0xFF0F172A),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF0F172A),
                surfaceVariant = Color(0xFFF8FAFC),
                onSurfaceVariant = Color(0xFF475569),
                outline = Color(0xFFCBD5E1),
                outlineVariant = Color(0xFFE2E8F0),
                error = Color(0xFFDC2626),
                onError = Color.White,
                errorContainer = Color(0xFFFEE2E2),
                onErrorContainer = Color(0xFF991B1B)
            )

            NEUTRAL_DARK -> darkColorScheme(
                primary = Color(0xFFA78BFA),
                onPrimary = Color(0xFF1E1B4B),
                primaryContainer = Color(0xFF312E81),
                onPrimaryContainer = Color(0xFFDDD6FE),
                secondary = Color(0xFF38BDF8),
                onSecondary = Color(0xFF082F49),
                secondaryContainer = Color(0xFF075985),
                onSecondaryContainer = Color(0xFFBAE6FD),
                tertiary = Color(0xFFD3D3D3),
                onTertiary = Color(0xFF18181B),
                tertiaryContainer = Color(0xFF27272A),
                onTertiaryContainer = Color(0xFFF4F4F5),
                background = Color(0xFF121214),
                onBackground = Color(0xFFF4F4F5),
                surface = Color(0xFF18181C),
                onSurface = Color(0xFFF4F4F5),
                surfaceVariant = Color(0xFF24242C),
                onSurfaceVariant = Color(0xFFD3D3D3),
                outline = Color(0xFF52525B),
                outlineVariant = Color(0xFF3F3F46),
                error = Color(0xFFEF4444),
                onError = Color.White,
                errorContainer = Color(0xFF7F1D1D),
                onErrorContainer = Color(0xFFFECACA)
            )

            CELESTIAL_BLOOM -> lightColorScheme(
                primary = Color(0xFFD97706),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFEF3C7),
                onPrimaryContainer = Color(0xFF78350F),
                secondary = Color(0xFF0891B2),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFCFFAFE),
                onSecondaryContainer = Color(0xFF164E63),
                tertiary = Color(0xFF78716C),
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFFFFBEB),
                onTertiaryContainer = Color(0xFF1C1917),
                background = Color(0xFFFFFFFF),
                onBackground = Color(0xFF1C1917),
                surface = Color(0xFFFCFCFD),
                onSurface = Color(0xFF1C1917),
                surfaceVariant = Color(0xFFFFFDF5),
                onSurfaceVariant = Color(0xFF57534E),
                outline = Color(0xFFFCD34D),
                outlineVariant = Color(0xFFFDE68A),
                error = Color(0xFFDC2626),
                onError = Color.White,
                errorContainer = Color(0xFFFEE2E2),
                onErrorContainer = Color(0xFF991B1B)
            )

            OBSIDIAN_BLACK -> darkColorScheme(
                primary = Color(0xFFC084FC),
                onPrimary = Color(0xFF2E1065),
                primaryContainer = Color(0xFF3B0764),
                onPrimaryContainer = Color(0xFFF3E8FF),
                secondary = Color(0xFFF43F5E),
                onSecondary = Color(0xFF4C0519),
                secondaryContainer = Color(0xFF881337),
                onSecondaryContainer = Color(0xFFFFE4E6),
                tertiary = Color(0xFFA1A1AA),
                onTertiary = Color.Black,
                tertiaryContainer = Color(0xFF18181B),
                onTertiaryContainer = Color(0xFFFAFAFA),
                background = Color(0xFF000000),
                onBackground = Color(0xFFFFFFFF),
                surface = Color(0xFF09090B),
                onSurface = Color(0xFFFFFFFF),
                surfaceVariant = Color(0xFF121216),
                onSurfaceVariant = Color(0xFFA1A1AA),
                outline = Color(0xFF3F3F46),
                outlineVariant = Color(0xFF27272A),
                error = Color(0xFFFF2E54),
                onError = Color.White,
                errorContainer = Color(0xFF5C0A19),
                onErrorContainer = Color(0xFFFFCCD5)
            )

            CLASSIC_BENTO -> lightColorScheme(
                primary = BentoPrimary,
                onPrimary = Color.White,
                primaryContainer = BentoPrimaryContainer,
                onPrimaryContainer = BentoOnPrimaryContainer,
                secondary = BentoPrimaryDark,
                onSecondary = Color.White,
                secondaryContainer = BentoPrimaryLight,
                onSecondaryContainer = BentoPrimaryDark,
                tertiary = BentoTextSecondary,
                onTertiary = Color.White,
                tertiaryContainer = BentoSurfaceVariant,
                onTertiaryContainer = BentoTextPrimary,
                background = BentoBg,
                onBackground = BentoTextPrimary,
                surface = BentoSurface,
                onSurface = BentoTextPrimary,
                surfaceVariant = BentoSurfaceVariant,
                onSurfaceVariant = BentoTextSecondary,
                outline = BentoBorder,
                outlineVariant = BentoBorderLight,
                error = BentoError,
                onError = Color.White,
                errorContainer = BentoErrorContainer,
                onErrorContainer = BentoError
            )
        }
    }

    fun getBoardColors(): BoardThemePalette {
        return when (this) {
            PURE_LIGHT -> BoardThemePalette(
                lightSquare = Color(0xFFFFFFFF),
                darkSquare = Color(0xFFE2E8F0),
                citadelWhite = Color(0xFFF1F5F9),
                citadelWhiteBorder = Color(0xFF4F46E5),
                citadelBlack = Color(0xFFE2E8F0),
                citadelBlackBorder = Color(0xFF1E293B),
                frontierRiver = Color(0xFF94A3B8),
                frontierBg = Color(0x1A475569)
            )

            NEUTRAL_DARK -> BoardThemePalette(
                lightSquare = Color(0xFF26262E),
                darkSquare = Color(0xFF191920),
                citadelWhite = Color(0xFF312E48),
                citadelWhiteBorder = Color(0xFFA78BFA),
                citadelBlack = Color(0xFF201E2E),
                citadelBlackBorder = Color(0xFF818CF8),
                frontierRiver = Color(0xFF52525B),
                frontierBg = Color(0x333F3F46)
            )

            CELESTIAL_BLOOM -> BoardThemePalette(
                lightSquare = Color(0xFFFFFFFF),
                darkSquare = Color(0xFFFEF3C7),
                citadelWhite = Color(0xFFFFFBEB),
                citadelWhiteBorder = Color(0xFFF59E0B),
                citadelBlack = Color(0xFFFDE68A),
                citadelBlackBorder = Color(0xFFD97706),
                frontierRiver = Color(0xFF06B6D4),
                frontierBg = Color(0x26F59E0B)
            )

            OBSIDIAN_BLACK -> BoardThemePalette(
                lightSquare = Color(0xFF18181B),
                darkSquare = Color(0xFF09090B),
                citadelWhite = Color(0xFF241538),
                citadelWhiteBorder = Color(0xFFC084FC),
                citadelBlack = Color(0xFF1A0B28),
                citadelBlackBorder = Color(0xFF9333EA),
                frontierRiver = Color(0xFFF43F5E),
                frontierBg = Color(0x3327272A)
            )

            CLASSIC_BENTO -> BoardThemePalette(
                lightSquare = Color(0xFFF3E5F5),
                darkSquare = Color(0xFFE1BEE7),
                citadelWhite = Color(0xFFEDE7F6),
                citadelWhiteBorder = Color(0xFF6750A4),
                citadelBlack = Color(0xFFD1C4E9),
                citadelBlackBorder = Color(0xFF21005D),
                frontierRiver = Color(0xFF7E7787),
                frontierBg = Color(0x3349454F)
            )
        }
    }
}

data class BoardThemePalette(
    val lightSquare: Color,
    val darkSquare: Color,
    val citadelWhite: Color,
    val citadelWhiteBorder: Color,
    val citadelBlack: Color,
    val citadelBlackBorder: Color,
    val frontierRiver: Color,
    val frontierBg: Color
)
