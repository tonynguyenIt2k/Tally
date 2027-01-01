package com.monii.moneycalendar.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.monii.moneycalendar.presentation.theme.AppThemeMode

/**
 * Switches the Android home-screen launcher icon to match the selected [AppThemeMode]
 * by toggling manifest `<activity-alias>` components.
 *
 * Uses explicit namespace class names (`com.monii.moneycalendar.*`) paired with
 * `context.packageName` because `applicationId` (`com.tally.moneycalendar`) differs
 * from the Gradle `namespace`.
 */
object AppIconManager {
    private const val ALIAS_LIGHT = "com.monii.moneycalendar.MainActivityAliasLight"
    private const val ALIAS_PINK = "com.monii.moneycalendar.MainActivityAliasPink"
    private const val ALIAS_DARK = "com.monii.moneycalendar.MainActivityAliasDark"

    private data class AliasSpec(
        val mode: AppThemeMode,
        val className: String,
        val enabledByDefault: Boolean
    )

    private val aliases = listOf(
        AliasSpec(AppThemeMode.LIGHT, ALIAS_LIGHT, enabledByDefault = true),
        AliasSpec(AppThemeMode.PINK, ALIAS_PINK, enabledByDefault = false),
        AliasSpec(AppThemeMode.DARK, ALIAS_DARK, enabledByDefault = false)
    )

    fun applyThemeIcon(context: Context, mode: AppThemeMode) {
        runCatching {
            val pm = context.packageManager
            val pkg = context.packageName

            val targetSpec = aliases.first { it.mode == mode }
            val otherSpecs = aliases.filter { it.mode != mode }

            val alreadySynced = aliases.all { spec ->
                val state = pm.getComponentEnabledSetting(ComponentName(pkg, spec.className))
                val effectiveEnabled = when (state) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
                    else -> spec.enabledByDefault
                }
                effectiveEnabled == (spec.mode == mode)
            }
            if (alreadySynced) return@runCatching

            // Always enable target alias FIRST so the launcher never sees zero enabled icons.
            pm.setComponentEnabledSetting(
                ComponentName(pkg, targetSpec.className),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )

            otherSpecs.forEach { spec ->
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, spec.className),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
