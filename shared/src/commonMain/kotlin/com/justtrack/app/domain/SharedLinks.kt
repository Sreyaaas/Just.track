package com.justtrack.app.domain

import com.justtrack.app.data.local.PlaceKind
import com.justtrack.app.data.local.WatchKind

/** What another app shared: the link, and whatever words came with it. Nothing is looked up online. */
data class SharedThing(
    val title: String,
    val url: String = "",
    val city: String = "",
    val note: String = "",
    val placeKind: PlaceKind? = null,
    val watchKind: WatchKind? = null,
    /** The service the link belongs to, such as "Netflix". */
    val service: String = "",
)

object SharedLinks {
    enum class Goes { PLACES, WATCHLIST }

    private class Site(val goes: Goes, val name: String, val kind: WatchKind?, vararg val hosts: String)

    private val sites = listOf(
        Site(Goes.PLACES, "Instagram", null, "instagram.com", "instagr.am"),
        Site(Goes.PLACES, "Google Maps", null, "maps.app.goo.gl", "maps.google.com", "goo.gl/maps", "google.com/maps", "google.co.in/maps"),
        Site(Goes.PLACES, "Zomato", null, "zomato.com", "zoma.to"),
        Site(Goes.PLACES, "Tripadvisor", null, "tripadvisor.com", "tripadvisor.in"),
        Site(Goes.PLACES, "Airbnb", null, "airbnb.com", "airbnb.co.in"),
        Site(Goes.PLACES, "Booking.com", null, "booking.com"),
        Site(Goes.WATCHLIST, "Netflix", null, "netflix.com", "netflix.app.link", "nflx.it", "nflx.link"),
        Site(Goes.WATCHLIST, "Prime Video", null, "primevideo.com", "amazon.in/gp/video", "amazon.com/gp/video", "amazon.in/prime-video", "app.primevideo.com"),
        Site(Goes.WATCHLIST, "JioHotstar", null, "hotstar.com", "jiohotstar.com", "jiocinema.com"),
        Site(Goes.WATCHLIST, "MX Player", null, "mxplayer.in"),
        Site(Goes.WATCHLIST, "aha", null, "aha.video"),
        Site(Goes.WATCHLIST, "Sun NXT", null, "sunnxt.com"),
        Site(Goes.WATCHLIST, "MUBI", WatchKind.MOVIE, "mubi.com"),
        Site(Goes.WATCHLIST, "BookMyShow", WatchKind.MOVIE, "in.bookmyshow.com/movies", "bookmyshow.com/movies", "bookmyshow.com/buytickets"),
        Site(Goes.WATCHLIST, "SonyLIV", null, "sonyliv.com"),
        Site(Goes.WATCHLIST, "ZEE5", null, "zee5.com"),
        Site(Goes.WATCHLIST, "Apple TV", null, "tv.apple.com"),
        Site(Goes.WATCHLIST, "Crunchyroll", WatchKind.SERIES, "crunchyroll.com"),
        Site(Goes.WATCHLIST, "", WatchKind.MOVIE, "letterboxd.com", "boxd.it"),
        Site(Goes.WATCHLIST, "", null, "imdb.com", "imdb.to", "themoviedb.org", "justwatch.com", "rottentomatoes.com", "trakt.tv", "tvtime.com"),
        Site(Goes.WATCHLIST, "", WatchKind.BOOK, "goodreads.com", "books.google.com", "thestorygraph.com"),
        Site(Goes.WATCHLIST, "Steam", WatchKind.GAME, "store.steampowered.com", "s.team"),
        Site(Goes.WATCHLIST, "PlayStation", WatchKind.GAME, "store.playstation.com"),
        Site(Goes.WATCHLIST, "Xbox", WatchKind.GAME, "xbox.com"),
    )

    private val link = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private val quoted = Regex("""["“‘']([^"”’']{2,100})["”’']""")
    private val filler = listOf(
        Regex("""^(?:hey[,!]?\s+)?(?:check out|check this out|take a look at|have a look at|look at|watch|i(?:'|’)?m (?:watching|reading|playing)|see|here(?:'|’)?s)\b(?:\s+(?:this|the|a)\s+(?:reel|post|video|photo|story|place|movie|film|show|series|book|game)\b)?(?:\s+by\s+@?\S+)?\s*[:!-]*\s*""", RegexOption.IGNORE_CASE),
        Regex("""\s*(?:[-|·–—]\s*)?\b(?:(?:now\s+)?(?:streaming|available)\s+)?(?:on|via|from)\s+(?:instagram|google maps|zomato|tripadvisor|airbnb|booking\.com|netflix|prime video|amazon prime video|(?:jio)?hotstar|jiohotstar|sonyliv|zee5|apple tv\+?|letterboxd|imdb|goodreads|steam|crunchyroll)\b\W*$""", RegexOption.IGNORE_CASE),
        Regex("""\s*[-|·–—•]\s*(?:instagram|google maps|google search|google|netflix(?: official site)?|prime video|(?:jio)?hotstar|imdb|letterboxd|goodreads|steam|wikipedia|youtube|rotten tomatoes)\W*$""", RegexOption.IGNORE_CASE),
        Regex("""\s*[-|:]?\s*(?:official )?trailer\b.*$""", RegexOption.IGNORE_CASE),
        Regex("""^watch\s+""", RegexOption.IGNORE_CASE),
    )
    private val season = Regex("""\b(?:season|episode|series|tv show)\b|\bS\d{1,2}\b""", RegexOption.IGNORE_CASE)
    private val year = Regex("""\s*\((?:19|20)\d{2}\)\s*$""")

    private fun siteOf(url: String): Site? {
        val bare = url.substringAfter("://").removePrefix("www.").removePrefix("m.").removePrefix("in.").lowercase()
        return sites.firstOrNull { site ->
            site.hosts.any { host -> if ('/' in host) bare.startsWith(host) else bare.substringBefore('/').substringBefore('?').let { it == host || it.endsWith(".$host") } }
        }
    }

    /** The section a shared link belongs in, or null when it says nothing about that. */
    fun sectionFor(text: String): Goes? {
        val links = link.findAll(text).map { it.value }.toList()
        links.firstNotNullOfOrNull { siteOf(it)?.goes }?.let { return it }
        // Google, YouTube and plain messages say nothing by their link, so go by the words that came with it.
        val open = links.isEmpty() || links.all { url -> openHosts.any { host -> hostOf(url).let { it == host || it.endsWith(".$host") } } }
        return Goes.WATCHLIST.takeIf { open && aboutAScreen.containsMatchIn(text) }
    }

    private fun hostOf(url: String) = url.substringAfter("://").removePrefix("www.").removePrefix("m.").substringBefore('/').substringBefore('?').lowercase()

    /** Links that could be about anything. */
    private val openHosts = listOf("google.com", "google.co.in", "share.google", "g.co", "goo.gl", "youtube.com", "youtu.be", "bing.com", "wikipedia.org")

    private val aboutAScreen = Regex(
        """\b(?:movie|movies|film|films|web ?series|tv series|tv show|season \d+|trailer|anime|documentary|netflix|prime video|jio ?hotstar|hotstar|sonyliv|zee5|apple tv|crunchyroll|imdb|rotten tomatoes|streaming on|now streaming|ott)\b|\((?:19|20)\d{2}(?: film| movie| tv series)?\)""",
        RegexOption.IGNORE_CASE,
    )

    fun read(text: String, subject: String? = null): SharedThing {
        val url = link.find(text)?.value?.trimEnd('.', ',', ')', ']', '!').orEmpty()
        val site = siteOf(url)
        val lines = text.replace(url.ifEmpty { "\u0000" }, "\n").lines().map(::clean).filter { it.length > 1 && link.find(it) == null }
        val subjectLine = subject?.let(::clean)?.takeIf { it.length > 1 && link.find(it) == null }
        val isPlace = site?.goes == Goes.PLACES
        // Film apps tend to put the title in quotes inside a sentence.
        val inQuotes = if (isPlace) null else quoted.find(text)?.groupValues?.get(1)?.trim()
        val title = (inQuotes ?: lines.firstOrNull() ?: subjectLine ?: nameInMapsLink(url) ?: nameInPath(url, site)).orEmpty()
        // Maps sends the address on the lines under the name.
        val address = if (isPlace && site.name != "Instagram") lines.drop(1).firstOrNull { it.contains(',') }.orEmpty() else ""
        return SharedThing(
            title = title.replace(year, "").take(120).trim(),
            url = url,
            city = cityIn(address),
            note = address.take(200),
            placeKind = when (site?.name) {
                "Zomato" -> PlaceKind.FOOD
                "Airbnb", "Booking.com" -> PlaceKind.STAY
                else -> null
            },
            watchKind = site?.kind ?: WatchKind.SERIES.takeIf { season.containsMatchIn(text) } ?: WatchKind.MOVIE.takeIf { filmWords.containsMatchIn(text) },
            service = site?.takeIf { it.goes == Goes.WATCHLIST }?.name?.ifEmpty { null } ?: serviceIn(text),
        )
    }

    private val filmWords = Regex("""\b(?:movie|film)\b""", RegexOption.IGNORE_CASE)

    private val serviceNames = listOf(
        "Netflix" to "netflix", "Prime Video" to "prime video", "JioHotstar" to "hotstar", "SonyLIV" to "sonyliv", "ZEE5" to "zee5",
        "Apple TV" to "apple tv", "Crunchyroll" to "crunchyroll", "MUBI" to "mubi", "aha" to "aha video", "Sun NXT" to "sun nxt",
    )

    /** "Streaming on Netflix" in the words that came with a Google link. */
    private fun serviceIn(text: String): String = text.lowercase().let { lower -> serviceNames.firstOrNull { it.second in lower }?.first.orEmpty() }

    private fun clean(line: String): String {
        var text = line.trim()
        filler.forEach { text = text.replace(it, "").trim() }
        return text.trim('"', '“', '”', '\'', '*', '-', '|', ':', '·', ' ')
    }

    /** "…, Indiranagar, Bengaluru, Karnataka 560038" is in Bengaluru: the part before the state and PIN. */
    private fun cityIn(address: String): String {
        val parts = address.split(',').map { it.trim() }.filter { it.isNotEmpty() && !it.equals("India", ignoreCase = true) }
        val pin = parts.indexOfLast { Regex("""\b\d{3}\s?\d{3}\b""").containsMatchIn(it) }
        return if (pin >= 1) parts[pin - 1].takeIf { part -> part.none(Char::isDigit) }.orEmpty() else ""
    }

    private fun nameInMapsLink(url: String): String? =
        Regex("""/maps/place/([^/@?]+)""").find(url)?.groupValues?.get(1)?.let { decode(it.replace('+', ' ')) }?.trim()?.takeIf { it.isNotEmpty() }

    /** "letterboxd.com/film/past-lives" is still worth something when nothing else came along. */
    private fun nameInPath(url: String, site: Site?): String? {
        if (site == null || site.goes == Goes.PLACES) return null
        return url.substringAfter("://").substringBefore('?').substringBefore('#').split('/').drop(1)
            .map { decode(it).replace(Regex("""^\d+[.\-_]"""), "") }
            .lastOrNull { part -> part.length > 3 && part.count(Char::isLetter) > part.length * 2 / 3 && part.lowercase() !in pathWords }
            ?.replace(Regex("[-_]+"), " ")?.trim()?.replaceFirstChar { it.uppercase() }
    }

    private val pathWords = setOf("title", "film", "detail", "movies", "shows", "book", "show", "watch", "browse", "tv-shows", "movie")

    private fun decode(text: String): String {
        if ('%' !in text) return text
        val bytes = ArrayList<Byte>()
        var i = 0
        while (i < text.length) {
            val code = if (text[i] == '%' && i + 2 < text.length) text.substring(i + 1, i + 3).toIntOrNull(16) else null
            if (code != null) {
                bytes += code.toByte()
                i += 3
            } else {
                text[i].toString().encodeToByteArray().forEach { bytes += it }
                i++
            }
        }
        return bytes.toByteArray().decodeToString()
    }
}
