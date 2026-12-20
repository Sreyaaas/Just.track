package com.justtrack.app.ui.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.justtrack.app.R

/** Home-screen icons the user can switch between. [CLASSIC] stays the default. */
internal enum class AppIconOption(
    val aliasName: String,
    val label: String,
    val backgroundRes: Int,
    val foregroundRes: Int,
) {
    CLASSIC(
        aliasName = "com.justtrack.app.LauncherDefault",
        label = "Classic",
        backgroundRes = R.drawable.ic_launcher_background,
        foregroundRes = R.drawable.ic_launcher_foreground,
    ),
    PAPER(
        aliasName = "com.justtrack.app.LauncherPaper",
        label = "Paper",
        backgroundRes = R.drawable.ic_launcher_paper_background,
        foregroundRes = R.drawable.ic_launcher_paper_foreground,
    ),
    CHART(
        aliasName = "com.justtrack.app.LauncherChart",
        label = "Chart",
        backgroundRes = R.drawable.ic_launcher_chart_background,
        foregroundRes = R.drawable.ic_launcher_chart_foreground,
    );

    companion object {
        fun current(context: Context): AppIconOption {
            val pm = context.packageManager
            return entries.firstOrNull { option ->
                val state = pm.getComponentEnabledSetting(ComponentName(context, option.aliasName))
                state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                    (option == CLASSIC && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            } ?: CLASSIC
        }

        /**
         * Enables the chosen launcher alias first, then disables the others with DONT_KILL_APP,
         * so there is always a valid launcher icon and MainActivity itself stays enabled for
         * deep links, widgets, notifications and share intents.
         */
        fun apply(context: Context, chosen: AppIconOption) {
            val pm = context.packageManager
            pm.setComponentEnabledSetting(
                ComponentName(context, chosen.aliasName),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            entries.filter { it != chosen }.forEach { other ->
                pm.setComponentEnabledSetting(
                    ComponentName(context, other.aliasName),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}
