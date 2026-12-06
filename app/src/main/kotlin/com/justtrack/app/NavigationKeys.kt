package com.justtrack.app

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object Main : NavKey

@Serializable data object Settings : NavKey

@Serializable data object Investments : NavKey

@Serializable data object SettleUp : NavKey

@Serializable data object Analytics : NavKey

@Serializable data object Trips : NavKey
