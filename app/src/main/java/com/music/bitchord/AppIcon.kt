package com.music.bitchord

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Fork v11: the app-icon selector, done the safe way.
 *
 * Why v9 crashed and this does not: v9 rewrote alias enabled-states in
 * `Application.onCreate` on first launch, disabling the very component
 * the user had just tapped. Here the manifest defaults already are the
 * approved BitChord + icon ([PLUS] enabled, [ORIGINAL] disabled), so
 * installing or updating touches nothing, and states only ever change
 * when the user picks an icon in Settings. The chosen alias is enabled
 * *before* the other is disabled, with DONT_KILL_APP, so there is
 * always exactly one launcher entry and the running app is never
 * killed. MainActivity itself is never disabled.
 */
enum class AppIconChoice(val alias: String) {
    PLUS(".LauncherPlus"),
    ORIGINAL(".LauncherOriginal"),
    PLUS_BLACK(".LauncherPlusBlack"),
    PLUS_WHITE(".LauncherPlusWhite"),
    ORIGINAL_BLACK(".LauncherOriginalBlack"),
    ORIGINAL_WHITE(".LauncherOriginalWhite"),

    // Fork: every icon from the original BitChord too, after ours.
    // The original's Default is ORIGINAL above (same artwork), so it
    // is not repeated; the rest keep their upstream alias names.
    MONOCHROME(".LauncherMonochrome"),
    LIQUID_GLASS(".LauncherGlassLight"),
    LIQUID_GLASS_DARK(".LauncherGlassDark"),
    LIQUID_GLASS_CLEAR(".LauncherGlassClear"),
    LIQUID_GLASS_CLEAR_DARK(".LauncherGlassClearDark"),
    SAMSUNG_GLASS(".LauncherSamsungGlass"),
    SAMSUNG_GLASS_DARK(".LauncherSamsungGlassDark"),
    SAMSUNG_GLASS_CLEAR(".LauncherSamsungGlassClear"),
    SAMSUNG_GLASS_CLEAR_DARK(".LauncherSamsungGlassClearDark"),
    PIXEL_GLASS(".LauncherPixelGlass"),
    PIXEL_GLASS_DARK(".LauncherPixelGlassDark"),
    PIXEL_GLASS_CLEAR(".LauncherPixelGlassClear"),
    PIXEL_GLASS_CLEAR_DARK(".LauncherPixelGlassClearDark"),
    NEON_SILVER(".LauncherNeonSilver"),
    NEON_CYAN(".LauncherNeonCyan"),
    NEON_VIOLET(".LauncherNeonViolet"),
    SAMSUNG_NEON_SILVER(".LauncherSamsungNeonSilver"),
    SAMSUNG_NEON_CYAN(".LauncherSamsungNeonCyan"),
    SAMSUNG_NEON_VIOLET(".LauncherSamsungNeonViolet"),
    PIXEL_NEON_SILVER(".LauncherPixelNeonSilver"),
    PIXEL_NEON_CYAN(".LauncherPixelNeonCyan"),
    PIXEL_NEON_VIOLET(".LauncherPixelNeonViolet"),
}

object AppIcon {

    /**
     * Fork v1.0.0 (89): «cuando cambio el icono de la app en
     * ajustes, no cambia el icono del lanzador ni del cajon de
     * apps». The aliases live in the manifest package
     * (com.music.bitchord), but the fork's applicationId is
     * com.music.bitchord.karaoke, so packageName + alias named a
     * component that does not exist and every switch threw into
     * runCatching. The component is applicationId + manifest name.
     */
    private fun component(context: Context, choice: AppIconChoice) =
        ComponentName(context.packageName, "com.music.bitchord" + choice.alias)

    /** The icon currently shown in the launcher; manifest default if unset. */
    fun current(context: Context): AppIconChoice = runCatching {
        val pm = context.packageManager
        AppIconChoice.entries.firstOrNull { choice ->
            pm.getComponentEnabledSetting(
                component(context, choice),
            ) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: AppIconChoice.PLUS
    }.getOrDefault(AppIconChoice.PLUS)

    /**
     * Fork v11.5: the home-screen shortcut the user pinned before v11 points
     * at MainActivity, which stopped being the LAUNCHER component when
     * the aliases arrived — Pixel Launcher kept its cached old icon for
     * that shortcut while the drawer (reading LauncherPlus) showed the
     * new logo. MainActivity now declares the + icon explicitly, and
     * once per version the enabled alias is cycled off/on (DONT_KILL_APP,
     * MainActivity itself never disabled, so the old shortcut always
     * opens) to make the launcher re-read the package's icons. Skipped
     * when the user chose the original icon. Called delayed from
     * MainActivity, never during Application.onCreate (that was v9).
     */
    fun refreshDesktopIconOnce(context: Context) {
        runCatching {
            val prefs = context.getSharedPreferences("app_icon", Context.MODE_PRIVATE)
            val version = context.packageManager
                .getPackageInfo(context.packageName, 0).longVersionCode
            if (prefs.getLong("icon_refresh_version", 0L) >= version) return
            prefs.edit().putLong("icon_refresh_version", version).apply()
            if (current(context) != AppIconChoice.PLUS) return
            val pm = context.packageManager
            val plus = component(context, AppIconChoice.PLUS)
            pm.setComponentEnabledSetting(
                plus,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
            pm.setComponentEnabledSetting(
                plus,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }

    /** Switches the launcher icon. Only ever called from Settings. */
    fun select(context: Context, choice: AppIconChoice) {
        runCatching { selectInternal(context, choice) }
    }

    private fun selectInternal(context: Context, choice: AppIconChoice) {
        if (current(context) == choice) return
        val pm = context.packageManager
        val chosen = component(context, choice)
        // Enable first: at no instant is there zero launcher entries.
        pm.setComponentEnabledSetting(
            chosen,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        AppIconChoice.entries.filter { it != choice }.forEach { other ->
            pm.setComponentEnabledSetting(
                component(context, other),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
