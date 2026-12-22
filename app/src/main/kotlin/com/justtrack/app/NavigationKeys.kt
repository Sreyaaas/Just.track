package com.justtrack.app

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object Main : NavKey

@Serializable data object Settings : NavKey

@Serializable data object Investments : NavKey

@Serializable data object SettleUp : NavKey

@Serializable data object Analytics : NavKey

@Serializable data object Trips : NavKey

@Serializable data object Wishlist : NavKey

@Serializable data object SavedChats : NavKey

@Serializable data object Subscriptions : NavKey

@Serializable data object CardsAndCoupons : NavKey

@Serializable data object PlacesPage : NavKey
@Serializable data object ListsPage : NavKey

@Serializable data object SideIncome : NavKey

@Serializable data object WatchlistPage : NavKey
@Serializable data object TicketsPage : NavKey
@Serializable data object OnMePage : NavKey
/** A city's metro (empty: the one you ride in); with both stations, the route between them (stations as Metro.stopKey gives them). */
@Serializable data class MetroPage(val city: String, val from: String? = null, val to: String? = null, val line: String? = null) : NavKey

@Serializable
data class TripDetail(
    val tripName: String,
    val initialCategory: String? = null,
    val initialTab: Int = 0,
) : NavKey
@Serializable data class AccountHistory(val accountId: Long? = null) : NavKey
