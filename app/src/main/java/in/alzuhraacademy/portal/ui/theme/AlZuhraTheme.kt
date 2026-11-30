package `in`.alzuhraacademy.portal.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

// --- Verified Exact Monochrome Sanctuary Palette (COMPLETE_UI_UX_SPECIFICATION.md) ---
val Obsidian = Color(0xFF09090B)
val PureBlack = Color(0xFF000000)
val DarkSurface = Color(0xFF111114)
val DarkSurfaceCard = Color(0xFF18181B)
val DarkSurfaceHover = Color(0xFF222226)
val DarkSurfaceBorder = Color(0xFF27272A)
val DarkReceivedBubble = Color(0xFF121214)
val DarkWallpaperBg = Color(0xFF0C0C0E)

val PureWhite = Color(0xFFFFFFFF)
val LightBg = Color(0xFFFCFCFD)
val LightCard = Color(0xFFF4F4F5)
val LightBorder = Color(0xFFE4E4E7)
val LightWallpaperBg = Color(0xFFF7F7F9)

// Zinc scale
val Zinc300 = Color(0xFFD4D4D8)
val Zinc400 = Color(0xFFA1A1AA)
val Zinc500 = Color(0xFF71717A)
val Zinc600 = Color(0xFF52525B)
val Zinc700 = Color(0xFF3F3F46)

// Semantic Accents
val Emerald500 = Color(0xFF10B981)
val Emerald400 = Color(0xFF34D399)
val Teal400 = Color(0xFF2DD4BF)
val Cyan400 = Color(0xFF22D3EE)
val Amber500 = Color(0xFFF59E0B)
val Amber200 = Color(0xFFFDE68A)
val Amber900 = Color(0xFF78350F)
val Purple500 = Color(0xFFA855F7)
val Purple400 = Color(0xFFC084FC)
val Rose500 = Color(0xFFF43F5E)
val Red500 = Color(0xFFEF4444)
val Blue500 = Color(0xFF3B82F6)
val Blue400 = Color(0xFF60A5FA)

// --- Bundled Local Fonts (Poppins for English, Amiri & Mirza for Urdu/Arabic) ---
val PoppinsFontFamily = FontFamily(
    Font(R.font.poppins, FontWeight.Light),
    Font(R.font.poppins, FontWeight.Normal),
    Font(R.font.poppins, FontWeight.Medium),
    Font(R.font.poppins, FontWeight.SemiBold),
    Font(R.font.poppins, FontWeight.Bold)
)

val AmiriFontFamily = FontFamily(
    Font(R.font.amiri, FontWeight.Normal),
    Font(R.font.amiri, FontWeight.Medium),
    Font(R.font.amiri, FontWeight.SemiBold),
    Font(R.font.amiri, FontWeight.Bold)
)

val MirzaFontFamily = FontFamily(
    Font(R.font.mirza, FontWeight.Normal),
    Font(R.font.mirza, FontWeight.Medium),
    Font(R.font.mirza, FontWeight.SemiBold),
    Font(R.font.mirza, FontWeight.Bold)
)

enum class UrduScriptFont(val key: String) {
    AMIRI("amiri"),
    MIRZA("mirza");

    companion object {
        fun fromKey(key: String?): UrduScriptFont =
            if (key.equals(MIRZA.key, ignoreCase = true)) MIRZA else AMIRI
    }
}

val LocalUrduScriptFont = staticCompositionLocalOf { UrduScriptFont.AMIRI }

fun arabicMessageTextStyle(font: UrduScriptFont = UrduScriptFont.AMIRI): TextStyle = when (font) {
    UrduScriptFont.AMIRI -> TextStyle(
        fontFamily = AmiriFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 19.sp,
        lineHeight = 34.sp,
        textDirection = TextDirection.Rtl
    )
    UrduScriptFont.MIRZA -> TextStyle(
        fontFamily = MirzaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.4.sp,
        lineHeight = 33.sp,
        textDirection = TextDirection.Rtl
    )
}

val ArabicMessageTextStyle: TextStyle = arabicMessageTextStyle(UrduScriptFont.AMIRI)

@Immutable
data class AlZuhraExtendedColors(
    val isDark: Boolean,
    val appBackground: Color,
    val surface: Color,
    val surfaceCard: Color,
    val surfaceHover: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val sentBubbleBg: Color,
    val sentBubbleText: Color,
    val sentBubbleBorder: Color,
    val receivedBubbleBg: Color,
    val receivedBubbleText: Color,
    val receivedBubbleBorder: Color,
    val replyQuoteBg: Color,
    val replyQuoteAccent: Color,
    val datePillBg: Color,
    val datePillText: Color,
    val datePillBorder: Color,
    val wallpaperBg: Color,
    val wallpaperDot: Color,
    val feeBannerBg: Color,
    val feeBannerText: Color,
    val feeBannerBorder: Color,
    val searchHighlightBg: Color,
    val linkColor: Color
)

val DarkExtendedColors = AlZuhraExtendedColors(
    isDark = true,
    appBackground = Obsidian,
    surface = DarkSurface,
    surfaceCard = DarkSurfaceCard,
    surfaceHover = DarkSurfaceHover,
    border = DarkSurfaceBorder,
    textPrimary = PureWhite,
    textSecondary = Zinc400,
    textMuted = Zinc500,
    sentBubbleBg = PureBlack,
    sentBubbleText = PureWhite,
    sentBubbleBorder = DarkSurfaceBorder,
    receivedBubbleBg = DarkReceivedBubble,
    receivedBubbleText = PureWhite,
    receivedBubbleBorder = DarkSurfaceBorder,
    replyQuoteBg = Color(0x14FFFFFF),
    replyQuoteAccent = PureWhite,
    datePillBg = Color(0xD918181B),
    datePillText = Zinc400,
    datePillBorder = Color(0x1FFFFFFF),
    wallpaperBg = DarkWallpaperBg,
    wallpaperDot = Color(0x09FFFFFF),
    feeBannerBg = Color(0x26F59E0B),
    feeBannerText = Amber200,
    feeBannerBorder = Color(0x55F59E0B),
    searchHighlightBg = Color(0x66F59E0B),
    linkColor = Blue400
)

val LightExtendedColors = AlZuhraExtendedColors(
    isDark = false,
    appBackground = PureWhite,
    surface = LightBg,
    surfaceCard = LightCard,
    surfaceHover = LightBorder,
    border = LightBorder,
    textPrimary = PureBlack,
    textSecondary = Zinc600,
    textMuted = Zinc500,
    sentBubbleBg = PureWhite,
    sentBubbleText = PureBlack,
    sentBubbleBorder = PureBlack,
    receivedBubbleBg = PureWhite,
    receivedBubbleText = PureBlack,
    receivedBubbleBorder = PureBlack,
    replyQuoteBg = Color(0x0D000000),
    replyQuoteAccent = PureBlack,
    datePillBg = Color(0xD9FFFFFF),
    datePillText = Zinc700,
    datePillBorder = Color(0x14000000),
    wallpaperBg = LightWallpaperBg,
    wallpaperDot = Color(0x0D18181B),
    feeBannerBg = Color(0x26F59E0B),
    feeBannerText = Amber900,
    feeBannerBorder = Color(0x66F59E0B),
    searchHighlightBg = Color(0x88FDE68A),
    linkColor = Blue500
)

val LocalAlZuhraColors = staticCompositionLocalOf { DarkExtendedColors }

private val DarkM3Scheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = PureBlack,
    primaryContainer = DarkSurfaceHover,
    onPrimaryContainer = PureWhite,
    secondary = Emerald400,
    onSecondary = PureBlack,
    tertiary = Amber500,
    onTertiary = PureBlack,
    background = Obsidian,
    onBackground = PureWhite,
    surface = DarkSurface,
    onSurface = PureWhite,
    surfaceVariant = DarkSurfaceCard,
    onSurfaceVariant = Zinc400,
    outline = DarkSurfaceBorder,
    error = Rose500,
    onError = PureWhite
)

private val LightM3Scheme = lightColorScheme(
    primary = PureBlack,
    onPrimary = PureWhite,
    primaryContainer = LightCard,
    onPrimaryContainer = PureBlack,
    secondary = Emerald500,
    onSecondary = PureWhite,
    tertiary = Amber500,
    onTertiary = PureBlack,
    background = PureWhite,
    onBackground = PureBlack,
    surface = LightBg,
    onSurface = PureBlack,
    surfaceVariant = LightCard,
    onSurfaceVariant = Zinc600,
    outline = LightBorder,
    error = Rose500,
    onError = PureWhite
)

val AlZuhraTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.4.sp
    )
)

val AlZuhraShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

val SentBubbleShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 3.dp, bottomStart = 18.dp)
val ReceivedBubbleShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 3.dp)

@Composable
fun AlZuhraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    urduScriptFont: UrduScriptFont = UrduScriptFont.AMIRI,
    content: @Composable () -> Unit
) {
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val m3Scheme = if (darkTheme) DarkM3Scheme else LightM3Scheme

    CompositionLocalProvider(
        LocalAlZuhraColors provides extendedColors,
        LocalUrduScriptFont provides urduScriptFont
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = AlZuhraTypography,
            shapes = AlZuhraShapes,
            content = content
        )
    }
}
