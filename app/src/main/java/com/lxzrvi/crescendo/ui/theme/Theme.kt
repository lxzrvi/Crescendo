package com.lxzrvi.crescendo.ui.theme

import java.io.File
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.content.SharedPreferences
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.R

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int): FontFamily = FontFamily(
    listOf(
        FontWeight.Light, FontWeight.Normal, FontWeight.Medium,
        FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold,
    ).map { w ->
        Font(resId = res, weight = w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
    },
)

/** The typefaces offered in Settings. */
enum class AppFont(val label: String, private val build: () -> FontFamily) {
    INTER("Inter", { variable(R.font.inter_variable) }),
    SYSTEM("System", { FontFamily.Default }),
    POPPINS("Poppins", {
        FontFamily(
            Font(R.font.poppins_regular, FontWeight.Normal),
            Font(R.font.poppins_medium, FontWeight.Medium),
            Font(R.font.poppins_semibold, FontWeight.SemiBold),
            Font(R.font.poppins_bold, FontWeight.Bold),
            Font(R.font.poppins_extrabold, FontWeight.ExtraBold),
        )
    }),
    OUTFIT("Outfit", { variable(R.font.outfit) }),
    MANROPE("Manrope", { variable(R.font.manrope) }),
    JAKARTA("Jakarta Sans", { variable(R.font.plus_jakarta) }),
    DM_SANS("DM Sans", { variable(R.font.dm_sans) }),
    FIGTREE("Figtree", { variable(R.font.figtree) }),
    MONTSERRAT("Montserrat", { variable(R.font.montserrat) }),
    NUNITO("Nunito", { variable(R.font.nunito) }),
    SORA("Sora", { variable(R.font.sora) }),
    CUSTOM("Custom", { FontFamily.Default });

    private val built: FontFamily by lazy { build() }

    /** The custom one changes whenever another file is picked. */
    val family: FontFamily get() = if (this == CUSTOM) FontSettings.custom ?: built else built
}

object FontSettings {
    private var prefs: SharedPreferences? = null
    var current by mutableStateOf(AppFont.POPPINS)
        private set

    /** The typeface made from the user's own file, if one was chosen. */
    var custom by mutableStateOf<FontFamily?>(null)
        private set

    private fun file(context: Context) = File(context.filesDir, "custom_font")

    private fun familyOf(file: File): FontFamily? =
        if (!file.exists()) null
        else runCatching { Typeface.Builder(file).build() }.getOrNull()?.let { FontFamily(Font(file)) }

    /** Copies the picked .ttf / .otf in and switches to it; false when it is not a font. */
    fun setCustom(context: Context, uri: Uri): Boolean {
        val fresh = File(context.filesDir, "custom_font.new")
        val ok = runCatching {
            context.contentResolver.openInputStream(uri)!!.use { from -> fresh.outputStream().use { from.copyTo(it) } }
            familyOf(fresh) != null
        }.getOrDefault(false)
        if (!ok || !fresh.renameTo(file(context))) { fresh.delete(); return false }
        custom = familyOf(file(context))
        set(AppFont.CUSTOM)
        return true
    }

    fun init(context: Context) {
        if (prefs != null) return
        custom = familyOf(file(context.applicationContext))
        val store = context.applicationContext.getSharedPreferences("font", Context.MODE_PRIVATE)
        prefs = store
        current = AppFont.entries.firstOrNull { it.name == store.getString("font", null) } ?: AppFont.POPPINS
    }

    fun set(font: AppFont) {
        current = font
        prefs?.edit()?.putString("font", font.name)?.apply()
    }
}

/** The app's typeface: whatever was picked in Settings. */
val Inter: FontFamily get() = FontSettings.current.family

private fun Typography.withFamily(f: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = f, letterSpacing = (-1.5).sp),
    displayMedium = displayMedium.copy(fontFamily = f, letterSpacing = (-1).sp),
    displaySmall = displaySmall.copy(fontFamily = f, letterSpacing = (-0.8).sp),
    headlineLarge = headlineLarge.copy(fontFamily = f, letterSpacing = (-0.8).sp),
    headlineMedium = headlineMedium.copy(fontFamily = f, letterSpacing = (-0.5).sp),
    headlineSmall = headlineSmall.copy(fontFamily = f, letterSpacing = (-0.3).sp),
    titleLarge = titleLarge.copy(fontFamily = f, letterSpacing = (-0.3).sp),
    titleMedium = titleMedium.copy(fontFamily = f),
    titleSmall = titleSmall.copy(fontFamily = f),
    bodyLarge = bodyLarge.copy(fontFamily = f),
    bodyMedium = bodyMedium.copy(fontFamily = f),
    bodySmall = bodySmall.copy(fontFamily = f),
    labelLarge = labelLarge.copy(fontFamily = f),
    labelMedium = labelMedium.copy(fontFamily = f),
    labelSmall = labelSmall.copy(fontFamily = f),
)

private val Scheme = darkColorScheme(
    primary = Color(0xFFDF2531),
    onPrimary = Color.White,
    background = Color.Black,
    onBackground = Color(0xFFF4F4F4),
    surface = Color(0xFF0D0D0D),
    onSurface = Color(0xFFF4F4F4),
    surfaceVariant = Color(0xFF151515),
    onSurfaceVariant = Color(0xFFABABAB),
    outline = Color(0xFF292929),
)

/** App-wide theme: Inter everywhere (every material3 Text inherits it) + pitch-black surfaces. */
@Composable
fun CrescendoTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    remember { FontSettings.init(context) }
    val family = Inter
    val typography = remember(family) { Typography().withFamily(family) }
    MaterialTheme(
        colorScheme = Scheme,
        typography = typography,
        content = content,
    )
}

/** Base text style for non-material text (BasicTextField etc.). */
val InterText: TextStyle get() = TextStyle(fontFamily = Inter)
