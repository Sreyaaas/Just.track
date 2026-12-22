package com.justtrack.app

import com.justtrack.app.data.local.Feature

/**
 * [ON]: features once tried out on the personal build, now in every build.
 *
 * [PERSONAL]: sections kept to the owner's own phone for now (Lists, Places, Side income). Off on
 * main, on in the personal branch. Their data is the same either way, so turning one on later loses
 * nothing.
 */
object Experiments {
    val ON: Boolean = true
    val PERSONAL: Boolean = true
    /** A metro ride's stations, and each city's metro map. Personal build only for now (see docs/metro.md). */
    val METRO_ROUTES: Boolean get() = PERSONAL
    val PERSONAL_ONLY: Set<Feature> = setOf(Feature.LISTS, Feature.PLACES, Feature.SIDE_INCOME, Feature.TICKETS, Feature.ON_ME, Feature.METRO)
}

/** Whether this build has [this] section at all. */
val Feature.onThisBuild: Boolean get() = Experiments.PERSONAL || this !in Experiments.PERSONAL_ONLY
