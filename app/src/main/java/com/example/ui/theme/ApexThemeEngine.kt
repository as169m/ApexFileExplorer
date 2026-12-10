package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

val RobotoMonoFamily = FontFamily(
    Font(R.font.roboto_mono, FontWeight.Normal),
    Font(R.font.roboto_mono, FontWeight.Bold)
)

data class ApexThemePreset(
    val id: String,
    val name: String,
    val category: String,
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val elevatedSurface: Color,
    val primary: Color,
    val secondary: Color,
    val terminalAccent: Color,
    val folderAccent: Color,
    val success: Color,
    val error: Color,
    val onBackground: Color,
    val onSurfaceVariant: Color
) {
    fun toColorScheme(): ColorScheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = if (primary.luminanceApprox() > 0.55f) Color(0xFF04101A) else Color.White,
            primaryContainer = elevatedSurface,
            onPrimaryContainer = onBackground,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = surface,
            onSecondaryContainer = onBackground,
            tertiary = terminalAccent,
            background = background,
            onBackground = onBackground,
            surface = surface,
            onSurface = onBackground,
            surfaceVariant = elevatedSurface,
            onSurfaceVariant = onSurfaceVariant,
            outline = onSurfaceVariant.copy(alpha = 0.28f),
            error = error,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = elevatedSurface,
            onPrimaryContainer = onBackground,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = surface,
            onSecondaryContainer = onBackground,
            tertiary = terminalAccent,
            background = background,
            onBackground = onBackground,
            surface = surface,
            onSurface = onBackground,
            surfaceVariant = elevatedSurface,
            onSurfaceVariant = onSurfaceVariant,
            outline = onSurfaceVariant.copy(alpha = 0.28f),
            error = error,
            onError = Color.White
        )
    }
}

private fun Color.luminanceApprox(): Float = 0.299f * red + 0.587f * green + 0.114f * blue

object ApexThemeCatalog {
    val allThemes: List<ApexThemePreset> = listOf(
        ApexThemePreset(
            "cyberpunk_blue", "Cyberpunk Blue", "Developer Dark", true,
            Color(0xFF080C14), Color(0xFF0F172A), Color(0xFF1E293B),
            Color(0xFF00D9FF), Color(0xFF7C3AED), Color(0xFF00FF41), Color(0xFFF59E0B),
            Color(0xFF22C55E), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFF94A3B8)
        ),
        ApexThemePreset(
            "midnight_amoled", "Midnight AMOLED", "AMOLED", true,
            Color(0xFF000000), Color(0xFF0A0D12), Color(0xFF161B24),
            Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFF34D399), Color(0xFFFBBF24),
            Color(0xFF22C55E), Color(0xFFF43F5E), Color(0xFFF8FAFC), Color(0xFF94A3B8)
        ),
        ApexThemePreset(
            "matrix_green", "Matrix Green", "Terminal", true,
            Color(0xFF030A05), Color(0xFF07160B), Color(0xFF0F2916),
            Color(0xFF00FF41), Color(0xFF10B981), Color(0xFF4ADE80), Color(0xFF86EFAC),
            Color(0xFF22C55E), Color(0xFFEF4444), Color(0xFFE6FFE9), Color(0xFF6EE7B7)
        ),
        ApexThemePreset(
            "kali_dark", "Kali-Inspired Dark", "Security", true,
            Color(0xFF0A0F1A), Color(0xFF121A2B), Color(0xFF1D283E),
            Color(0xFF2563EB), Color(0xFF06B6D4), Color(0xFF22D3EE), Color(0xFFF59E0B),
            Color(0xFF10B981), Color(0xFFEF4444), Color(0xFFF1F5F9), Color(0xFF94A3B8)
        ),
        ApexThemePreset(
            "vscode_dark", "VS Code Dark", "IDE", true,
            Color(0xFF1E1E1E), Color(0xFF252526), Color(0xFF333333),
            Color(0xFF007ACC), Color(0xFF4EC9B0), Color(0xFF6A9955), Color(0xFFDCDCAA),
            Color(0xFF4EC9B0), Color(0xFFF14C4C), Color(0xFFD4D4D4), Color(0xFF9CDCFE)
        ),
        ApexThemePreset(
            "dracula", "Dracula", "IDE", true,
            Color(0xFF1E1F29), Color(0xFF282A36), Color(0xFF383A4E),
            Color(0xFFBD93F9), Color(0xFFFF79C6), Color(0xFF50FA7B), Color(0xFFFFB86C),
            Color(0xFF50FA7B), Color(0xFFFF5555), Color(0xFFF8F8F2), Color(0xFF8B94B8)
        ),
        ApexThemePreset(
            "nord", "Nord", "IDE", true,
            Color(0xFF242933), Color(0xFF2E3440), Color(0xFF3B4252),
            Color(0xFF88C0D0), Color(0xFF81A1C1), Color(0xFFA3BE8C), Color(0xFFEBCB8B),
            Color(0xFFA3BE8C), Color(0xFFBF616A), Color(0xFFECEFF4), Color(0xFFD8DEE9)
        ),
        ApexThemePreset(
            "tokyo_night", "Tokyo Night", "IDE", true,
            Color(0xFF16161E), Color(0xFF1A1B26), Color(0xFF24283B),
            Color(0xFF7AA2F7), Color(0xFFBB9AF7), Color(0xFF9ECE6A), Color(0xFFE0AF68),
            Color(0xFF9ECE6A), Color(0xFFF7768E), Color(0xFFC0CAF5), Color(0xFF787C99)
        ),
        ApexThemePreset(
            "github_dark", "GitHub Dark", "IDE", true,
            Color(0xFF0D1117), Color(0xFF161B22), Color(0xFF21262D),
            Color(0xFF58A6FF), Color(0xFFBC8CFF), Color(0xFF3FB950), Color(0xFFD29922),
            Color(0xFF3FB950), Color(0xFFF85149), Color(0xFFF0F6FC), Color(0xFF8B949E)
        ),
        ApexThemePreset(
            "retro_amber", "Retro Amber Terminal", "Terminal", true,
            Color(0xFF120C04), Color(0xFF1C1306), Color(0xFF2D1F0A),
            Color(0xFFFFB000), Color(0xFFF97316), Color(0xFFFDE047), Color(0xFFF59E0B),
            Color(0xFF84CC16), Color(0xFFEF4444), Color(0xFFFFF3D6), Color(0xFFD9A05B)
        ),
        ApexThemePreset(
            "midnight_commander", "Midnight Commander", "Classic", true,
            Color(0xFF000044), Color(0xFF000066), Color(0xFF001A88),
            Color(0xFF00E5FF), Color(0xFFFFD600), Color(0xFF00FF66), Color(0xFFFFD600),
            Color(0xFF00E676), Color(0xFFFF5252), Color(0xFFFFFFFF), Color(0xFFB3E5FC)
        ),
        ApexThemePreset(
            "windows_classic", "Explorer Classic", "Light", false,
            Color(0xFFF3F6FA), Color(0xFFFFFFFF), Color(0xFFE6EEF8),
            Color(0xFF0067C0), Color(0xFF4F46E5), Color(0xFF059669), Color(0xFFD97706),
            Color(0xFF16A34A), Color(0xFFDC2626), Color(0xFF0F172A), Color(0xFF475569)
        ),
        ApexThemePreset(
            "professional_navy", "Professional Navy", "Executive", true,
            Color(0xFF071324), Color(0xFF0E2038), Color(0xFF183153),
            Color(0xFF38BDF8), Color(0xFF6366F1), Color(0xFF2DD4BF), Color(0xFFF59E0B),
            Color(0xFF22C55E), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFF94A3B8)
        ),
        ApexThemePreset(
            "glassmorphism", "Frost Glass", "Modern", true,
            Color(0xFF0B1120), Color(0xFF152238), Color(0xFF233554),
            Color(0xFF67E8F9), Color(0xFFC084FC), Color(0xFF34D399), Color(0xFFFBBF24),
            Color(0xFF34D399), Color(0xFFFB7185), Color(0xFFF8FAFC), Color(0xFFA5B4FC)
        ),
        ApexThemePreset(
            "royal_gold", "Royal Gold", "Luxury", true,
            Color(0xFF0D0B08), Color(0xFF17130D), Color(0xFF261F15),
            Color(0xFFEAB308), Color(0xFFD97706), Color(0xFFFDE047), Color(0xFFF59E0B),
            Color(0xFF22C55E), Color(0xFFEF4444), Color(0xFFFAF6EE), Color(0xFFC4B59A)
        ),
        ApexThemePreset(
            "neon_purple", "Neon Synthwave", "Cyber", true,
            Color(0xFF0C0618), Color(0xFF170D2E), Color(0xFF27174A),
            Color(0xFFC026D3), Color(0xFF06B6D4), Color(0xFF22D3EE), Color(0xFFF472B6),
            Color(0xFF34D399), Color(0xFFFB7185), Color(0xFFFAF5FF), Color(0xFFC4B5FD)
        ),
        ApexThemePreset(
            "monochrome", "Monochrome Ink", "Minimal", true,
            Color(0xFF09090B), Color(0xFF141417), Color(0xFF222227),
            Color(0xFFFAFAFA), Color(0xFFA1A1AA), Color(0xFFD4D4D8), Color(0xFFE4E4E7),
            Color(0xFF4ADE80), Color(0xFFF87171), Color(0xFFFAFAFA), Color(0xFFA1A1AA)
        ),
        ApexThemePreset(
            "ocean_blue", "Deep Ocean", "Nature", true,
            Color(0xFF04141F), Color(0xFF082233), Color(0xFF0F354D),
            Color(0xFF0EA5E9), Color(0xFF14B8A6), Color(0xFF2DD4BF), Color(0xFFF59E0B),
            Color(0xFF10B981), Color(0xFFF43F5E), Color(0xFFF0F9FF), Color(0xFF7DD3FC)
        ),
        ApexThemePreset(
            "minimal_white", "Minimal White", "Light", false,
            Color(0xFFFAFAFA), Color(0xFFFFFFFF), Color(0xFFF1F5F9),
            Color(0xFF0F172A), Color(0xFF2563EB), Color(0xFF059669), Color(0xFFD97706),
            Color(0xFF16A34A), Color(0xFFDC2626), Color(0xFF09090B), Color(0xFF64748B)
        ),
        ApexThemePreset(
            "futuristic_hud", "Futuristic HUD", "Sci-Fi", true,
            Color(0xFF030B12), Color(0xFF071826), Color(0xFF0E2B42),
            Color(0xFF00F0FF), Color(0xFFFF3D81), Color(0xFF00FF9D), Color(0xFFFFB800),
            Color(0xFF00FF9D), Color(0xFFFF3D81), Color(0xFFE6FAFF), Color(0xFF75B9D1)
        )
    )

    fun byId(id: String): ApexThemePreset = allThemes.firstOrNull { it.id == id } ?: allThemes.first()
}

val LocalApexTheme = staticCompositionLocalOf { ApexThemeCatalog.allThemes.first() }

val ApexTypography = Typography(
    displaySmall = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp),
    headlineMedium = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    headlineSmall = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    titleLarge = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    titleMedium = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    titleSmall = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp),
    labelSmall = TextStyle(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Normal, fontSize = 10.sp, lineHeight = 14.sp)
)

@Composable
fun ApexFileExplorerTheme(
    themeId: String = "cyberpunk_blue",
    content: @Composable () -> Unit
) {
    val preset = ApexThemeCatalog.byId(themeId)
    CompositionLocalProvider(LocalApexTheme provides preset) {
        androidx.compose.material3.MaterialTheme(
            colorScheme = preset.toColorScheme(),
            typography = ApexTypography,
            content = content
        )
    }
}
