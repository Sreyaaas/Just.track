package com.justtrack.app

/**
 * Finished, but kept out of the public build for now so an update doesn't bring everything at once: Prompts (2.2),
 * Sort out anything (2.2), the deep dive in Spend analysis (2.3) and the Your city background (2.3).
 * Turn one on here when its version comes.
 */
object ComingLater {
    val PROMPTS: Boolean get() = Experiments.PERSONAL
    val SORT_ANYTHING: Boolean get() = Experiments.PERSONAL
    val DEEP_DIVE: Boolean get() = Experiments.PERSONAL
    val CITY: Boolean get() = Experiments.PERSONAL
}
