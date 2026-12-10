package com.justtrack.app.domain

/** The words that go with a payment request. They tease, but never shame. */
object PayMessages {
    enum class Tone(val label: String) { FUNNY("Funny"), NICE("Nice"), SHORT("Short"), POLITE("Polite") }

    val forFriends = listOf(Tone.FUNNY, Tone.NICE, Tone.SHORT)
    val forClients = listOf(Tone.POLITE, Tone.SHORT)

    private val funny: List<(friend: String, amount: String, what: String) -> String> = listOf(
        { f, a, w -> "Hi $f, this is your $a$w speaking. I've had a lovely time with you, but I want to go home now. 🥺" },
        { f, a, w -> "Breaking news: $f still has my $a$w. Our reporters found a QR code at the scene. 📰" },
        { f, a, w -> "Roses are red, UPI is free, $a$w, please send it to me. 🌹" },
        { f, a, w -> "$f, I would never bring up the $a$w. My app, however, has no shame. 😌" },
        { f, a, w -> "Missing: $a$w. Last seen with $f. The family just wants it back safe. 🙏" },
        { f, a, w -> "Scientists say people who send $a$w today sleep better tonight, $f. Who are we to argue with science? 🧪" },
        { f, a, w -> "Our friendship: priceless. The $a$w: very much priced. 😄 Over to you, $f." },
        { f, a, w -> "$f, you have been selected for an exclusive offer: send $a$w and get one (1) happy friend. ✨" },
        { f, a, w -> "Dear $f, my wallet asked about you today. It misses $a$w. 💔" },
        { f, a, w -> "Plot twist, $f: the chai is on me next time. The $a$w is on you this time. ☕" },
    )

    private val nice: List<(friend: String, amount: String, what: String) -> String> = listOf(
        { f, a, w -> "Hey $f! Whenever you get a minute, could you send $a$w? Thank you 😊" },
        { f, a, w -> "Hi $f, hope your day's going well! Just a small reminder about the $a$w. No rush 🙂" },
        { f, a, w -> "Hey $f, that was fun, let's do it again soon! Your part comes to $a$w." },
    )

    private val polite: List<(friend: String, amount: String, what: String) -> String> = listOf(
        { f, a, w -> "Hi $f, sharing the payment details for $a$w. Please let me know once it's done. Thank you!" },
        { f, a, w -> "Hi $f, a gentle reminder that $a$w is still pending. The details are below. Thanks!" },
        { f, a, w -> "Hi $f, it was great working with you. Here are the details to pay $a$w." },
    )

    fun count(tone: Tone): Int = when (tone) {
        Tone.FUNNY -> funny.size
        Tone.NICE -> nice.size
        Tone.SHORT -> 1
        Tone.POLITE -> polite.size
    }

    /** Message number [pick] in [tone], wrapping round, ending with [payLine] on its own line. */
    fun message(tone: Tone, pick: Int, friend: String, amount: String, note: String, payLine: String): String {
        val what = note.trim().takeIf { it.isNotEmpty() }?.let { " for $it" }.orEmpty()
        val name = friend.trim()
        val words = when (tone) {
            Tone.FUNNY -> funny[pick.mod(funny.size)](name, amount, what)
            Tone.NICE -> nice[pick.mod(nice.size)](name, amount, what)
            Tone.POLITE -> polite[pick.mod(polite.size)](name, amount, what)
            Tone.SHORT -> "$name, $amount$what."
        }
        return "$words\n\n$payLine"
    }
}
