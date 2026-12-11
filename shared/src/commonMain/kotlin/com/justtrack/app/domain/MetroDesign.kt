package com.justtrack.app.domain

import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind

/**
 * How a metro card looks in the app. [words] spot the card from its name, and the first few also go into the
 * notes that offer to deduct from it: receipts name the operator, not the metro.
 */
enum class MetroDesign(val label: String, val city: String, private val names: String, val noteWords: String = "metro") {
    BHARAT_YATRA("Bharat Yatra", "Any city", "bharat yatra, yatra card"),
    NAMMA("Namma Metro", "Bengaluru", "namma, bengaluru, bangalore, bmrcl", "metro, bmrcl"),
    DELHI("Delhi Metro", "Delhi NCR", "delhi, dmrc", "metro, dmrc"),
    MUMBAI("Mumbai Metro", "Mumbai", "mumbai, mmrda, mmrc", "metro, mumbai one"),
    CHENNAI("Singara Chennai", "Chennai", "chennai, singara, cmrl", "metro, cmrl"),
    HYDERABAD("Hyderabad Metro", "Hyderabad", "hyderabad, hmrl", "metro, hmrl"),
    KOLKATA("Kolkata Metro", "Kolkata", "kolkata, calcutta"),
    KOCHI("Kochi1", "Kochi", "kochi, kochi1, kmrl", "metro, kmrl"),
    PUNE("Pune Metro", "Pune", "pune"),
    AHMEDABAD("Gujarat Metro", "Ahmedabad", "ahmedabad, gujarat, gandhinagar, gmrc", "metro, gmrc"),
    NAGPUR("Maha Card", "Nagpur", "nagpur, maha card, maha metro"),
    JAIPUR("Jaipur Metro", "Jaipur", "jaipur, jmrc", "metro, jmrc"),
    UP("GoSmart", "Lucknow, Kanpur, Agra", "lucknow, kanpur, agra, gosmart, go smart, upmrc", "metro, upmrc"),
    NOIDA("Aqua Line", "Noida", "noida, aqua line, city1, nmrc", "metro, nmrc"),
    BHOPAL("Bhopal and Indore", "Madhya Pradesh", "bhopal, indore, bhoj, mpmrcl", "metro, mpmrcl"),
    NAMO_BHARAT("Namo Bharat", "Delhi to Meerut", "namo bharat, rrts, rapidx, meerut", "metro, namo bharat, rrts"),
    PLAIN("Metro card", "Any other", ""),
    ;

    companion object {
        /** The design picked for [card], or the one its name gives away. Null for cards that aren't for a metro. */
        fun of(card: CardEntity): MetroDesign? =
            if (card.kind != CardKind.METRO) null else entries.firstOrNull { it.name == card.design } ?: fromName(card.name)

        fun fromName(name: String): MetroDesign = entries.firstOrNull { WordMatch.mentionsAny(name, it.names) } ?: PLAIN
    }
}
