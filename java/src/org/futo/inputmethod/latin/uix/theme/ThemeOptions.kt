package org.futo.inputmethod.latin.uix.theme

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.annotation.StringRes
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.KeyboardColorScheme
import org.futo.inputmethod.latin.uix.SYSTEM_DARK_THEME_KEY
import org.futo.inputmethod.latin.uix.SYSTEM_LIGHT_THEME_KEY
import org.futo.inputmethod.latin.uix.THEME_KEY
import org.futo.inputmethod.latin.uix.dataStore
import org.futo.inputmethod.latin.uix.getSettingBlocking
import org.futo.inputmethod.latin.uix.actions.BugInfo
import org.futo.inputmethod.latin.uix.actions.BugViewerState
import org.futo.inputmethod.latin.uix.theme.presets.AMOLEDDarkPurple
import org.futo.inputmethod.latin.uix.theme.presets.CatppuccinMocha
import org.futo.inputmethod.latin.uix.theme.presets.ClassicMaterialDark
import org.futo.inputmethod.latin.uix.theme.presets.ClassicMaterialLight
import org.futo.inputmethod.latin.uix.theme.presets.CottonCandy
import org.futo.inputmethod.latin.uix.theme.presets.DeepSeaDark
import org.futo.inputmethod.latin.uix.theme.presets.DeepSeaLight
import org.futo.inputmethod.latin.uix.theme.presets.DefaultDarkScheme
import org.futo.inputmethod.latin.uix.theme.presets.DefaultLightScheme
import org.futo.inputmethod.latin.uix.theme.presets.DynamicDarkTheme
import org.futo.inputmethod.latin.uix.theme.presets.DynamicLightTheme
import org.futo.inputmethod.latin.uix.theme.presets.DynamicSystemTheme
import org.futo.inputmethod.latin.uix.theme.presets.Emerald
import org.futo.inputmethod.latin.uix.theme.presets.Gradient1
import org.futo.inputmethod.latin.uix.theme.presets.HotDog
import org.futo.inputmethod.latin.uix.theme.presets.Snowfall
import org.futo.inputmethod.latin.uix.theme.presets.SteelGray
import org.futo.inputmethod.latin.uix.theme.presets.Sunflower
import org.futo.inputmethod.latin.uix.theme.presets.VoiceInputTheme
import org.futo.inputmethod.latin.uix.theme.presets.DevTheme
import org.futo.inputmethod.latin.uix.theme.presets.HighContrastYellow
import java.io.File

data class ThemeOption(
    val dynamic: Boolean,
    val key: String,
    @StringRes val name: Int,
    val available: (Context) -> Boolean,
    val obtainColors: (Context) -> KeyboardColorScheme,
)

val ThemeOptions = mapOf(
    DefaultDarkScheme.key to DefaultDarkScheme,
    DefaultLightScheme.key to DefaultLightScheme,

    DynamicSystemTheme.key to DynamicSystemTheme,
    DynamicDarkTheme.key to DynamicDarkTheme,
    DynamicLightTheme.key to DynamicLightTheme,

    ClassicMaterialDark.key to ClassicMaterialDark,
    ClassicMaterialLight.key to ClassicMaterialLight,
    AMOLEDDarkPurple.key to AMOLEDDarkPurple,

    Sunflower.key to Sunflower,
    Snowfall.key to Snowfall,
    SteelGray.key to SteelGray,
    Emerald.key to Emerald,
    CottonCandy.key to CottonCandy,

    DeepSeaLight.key to DeepSeaLight,
    DeepSeaDark.key to DeepSeaDark,

    Gradient1.key to Gradient1,
    VoiceInputTheme.key to VoiceInputTheme,
    HotDog.key to HotDog,
    DevTheme.key to DevTheme,
    HighContrastYellow.key to HighContrastYellow,
    CatppuccinMocha.key to CatppuccinMocha,
)

val ThemeOptionKeys = ThemeOptions.keys

fun defaultThemeOption(context: Context): ThemeOption =
    if(context.resources.getBoolean(R.bool.use_dev_styling)) {
        DevTheme
    } else {
        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            DynamicSystemTheme
        } else {
            DefaultDarkScheme
        }
    }

data class ThemeSelection(val key: String, val lightKey: String, val darkKey: String) {
    fun resolve(context: Context, configuration: Configuration = context.resources.configuration): ThemeOption {
        val theme = getThemeOption(key).orDefault(context)
        if (theme != DynamicSystemTheme) return theme

        val light = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_NO
        val overrideKey = if (light) lightKey else darkKey
        return getThemeOption(overrideKey, fallback = DynamicSystemTheme)
            ?.takeIf { it != DynamicSystemTheme && it.available(context) }
            ?: DynamicSystemTheme
    }
}

fun Context.getThemeSelection() = ThemeSelection(
    getSettingBlocking(THEME_KEY),
    getSettingBlocking(SYSTEM_LIGHT_THEME_KEY),
    getSettingBlocking(SYSTEM_DARK_THEME_KEY)
)

fun Context.getThemeSelectionFlow() = dataStore.data.map { preferences ->
    ThemeSelection(
        preferences[THEME_KEY.key] ?: THEME_KEY.default,
        preferences[SYSTEM_LIGHT_THEME_KEY.key] ?: SYSTEM_LIGHT_THEME_KEY.default,
        preferences[SYSTEM_DARK_THEME_KEY.key] ?: SYSTEM_DARK_THEME_KEY.default
    )
}.distinctUntilChanged()

fun getThemeOption(key: String, fallback: ThemeOption? = null): ThemeOption? {
    return ThemeOptions[key] ?: run {
        return ZipThemes.ThemeFileName.fromSetting(key)?.let { name ->
            ThemeOption(
                dynamic = false,
                key = key,
                name = 0,
                available = {
                    name.location != ZipThemes.ThemeLocation.Custom ||
                            File(ZipThemes.customThemesDir(it), "${name.name}.zip").isFile
                },
                obtainColors = {
                    try {
                        ZipThemes.loadScheme(it, name)
                    } catch(e: Exception) {
                        BugViewerState.pushBug(BugInfo(
                            name = "Theme $name",
                            details = e.toString(),
                        ))
                        (fallback ?: defaultThemeOption(it)).obtainColors(it)
                    }
                }
            )
        }
    }
}

fun ThemeOption?.orDefault(context: Context): ThemeOption {
    val themeOptionFromSettings = this
    val themeOption = when {
        themeOptionFromSettings == null -> defaultThemeOption(context)
        !themeOptionFromSettings.available(context) -> defaultThemeOption(context)
        else -> themeOptionFromSettings
    }

    return themeOption
}
