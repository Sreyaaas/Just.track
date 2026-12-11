package com.justtrack.app.domain

/** The words that go with a payment request. They tease, but never shame. */
object PayMessages {
    enum class Tone(val label: String) { FUNNY("Funny"), FILMY("Filmy"), DRAMA("Dramatic"), OFFICE("Office"), NICE("Nice"), POLITE("Polite"), SHORT("Short") }

    private val asks = listOf("Ask nicely", "Give a nudge", "Drop a hint", "Poke politely", "Ahem, ahem", "Blame the app", "Send the bill")

    /** What the button says for [friend]. It changes from one day to the next, but not while you look at it. */
    fun ask(friend: String, epochDay: Long): String = asks[(friend.trim().lowercase().hashCode() + epochDay).mod(asks.size)]

    val forFriends = Tone.entries - Tone.POLITE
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
        { f, a, w -> "$f, I checked under the sofa, in my old jeans and behind the fridge. Still short by $a$w. Any ideas? 🔍" },
        { f, a, w -> "Weather update for $f: cloudy, with a strong chance of sending me $a$w. ⛅" },
        { f, a, w -> "I asked my plants for $a$w, $f, but money really doesn't grow on them. You're next. 🪴" },
        { f, a, w -> "$f, level 1: send $a$w. Level 2: there is no level 2. Easiest game ever. 🎮" },
        { f, a, w -> "My bank balance and I had a talk, $f. Your name came up, and so did $a$w. 👀" },
        { f, a, w -> "Today's horoscope for $f: someone close to you is waiting for $a$w. Lucky colour: UPI green. 🔮" },
        { f, a, w -> "$f, this message will not self-destruct. Neither will the $a$w. 🕵️" },
        { f, a, w -> "Recipe for happiness: take one $f, add $a$w, press send. Serves two. 🍲" },
        { f, a, w -> "Knock knock, $f. Who's there? $a$w. It would like to come home. 🚪" },
        { f, a, w -> "$f, my calculator says you're a great friend, minus $a$w. Let's fix the minus. 🧮" },
    )

    private val filmy: List<(friend: String, amount: String, what: String) -> String> = listOf(
        { f, a, w -> "Interval. $f has the popcorn, I have the bill: $a$w. Will the hero pay before the climax? 🍿" },
        { f, a, w -> "Twenty years later, in the rain, $f finally returns my $a$w. Let's skip to that scene today. 🌧️" },
        { f, a, w -> "Background dancers are ready, $f. The song starts when $a$w lands. 🕺" },
        { f, a, w -> "In a world where friends split bills, one $f stood between me and $a$w. Coming soon to my account. 🎬" },
        { f, a, w -> "$f, every villain gets one chance to turn good. Yours costs $a$w. 😎" },
        { f, a, w -> "Slow motion. Wind in the hair. $f opens the UPI app and sends $a$w. The crowd goes wild. 🎉" },
        { f, a, w -> "The twins were separated at the mela, $f, and so were me and my $a$w. Please arrange the reunion. 🎡" },
    )

    private val drama: List<(friend: String, amount: String, what: String) -> String> = listOf(
        { f, a, w -> "Day 1 without my $a$w. The nights are long, $f. I have started naming my empty pockets. 🕯️" },
        { f, a, w -> "$f, I'm not crying. It's just $a$w in my eye. Or rather, not in my account. 😭" },
        { f, a, w -> "They will write songs about the day $f sent $a$w. Sad ones, if it isn't soon. 🎻" },
        { f, a, w -> "If I'm found fainted near a chai stall, tell them $f had my $a$w. 🫖" },
        { f, a, w -> "I told my wallet you'd come back with $a$w, $f. It still waits by the door every evening. 🚪" },
        { f, a, w -> "$f, history will remember us. Kindly make sure it doesn't remember the $a$w. 📜" },
    )

    private val office: List<(friend: String, amount: String, what: String) -> String> = listOf(
        { f, a, w -> "Hi $f, gently bumping this to the top of your inbox: $a$w. Happy to jump on a call that could've been a payment. 💼" },
        { f, a, w -> "Dear $f, please find attached one QR code for $a$w. Warm regards, Accounts. 📎" },
        { f, a, w -> "$f, quick sync on $a$w. Action item: you. Deadline: before my next coffee. ☕" },
        { f, a, w -> "Performance review for $f: excellent friend, great company. Area for improvement: $a$w. 📈" },
        { f, a, w -> "Circling back on $a$w, $f. Let's close this ticket before the sprint ends. ✅" },
    )

    private val nice: List<(friend: String, amount: String, what: String) -> String> = listOf(
        { f, a, w -> "Hey $f! Whenever you get a minute, could you send $a$w? Thank you 😊" },
        { f, a, w -> "Hi $f, hope your day's going well! Just a small reminder about the $a$w. No rush 🙂" },
        { f, a, w -> "Hey $f, that was fun, let's do it again soon! Your part comes to $a$w." },
        { f, a, w -> "Hi $f, just settling my accounts this week. Yours is $a$w. Thanks a lot 🙏" },
        { f, a, w -> "Hey $f, no hurry at all, but when you're next on your phone, could you send $a$w? 💛" },
    )

    private val polite: List<(friend: String, amount: String, what: String) -> String> = listOf(
        { f, a, w -> "Hi $f, sharing the payment details for $a$w. Please let me know once it's done. Thank you!" },
        { f, a, w -> "Hi $f, a gentle reminder that $a$w is still pending. The details are below. Thanks!" },
        { f, a, w -> "Hi $f, it was great working with you. Here are the details to pay $a$w." },
    )

    fun count(tone: Tone): Int = when (tone) {
        Tone.FUNNY -> funny.size
        Tone.FILMY -> filmy.size
        Tone.DRAMA -> drama.size
        Tone.OFFICE -> office.size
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
            Tone.FILMY -> filmy[pick.mod(filmy.size)](name, amount, what)
            Tone.DRAMA -> drama[pick.mod(drama.size)](name, amount, what)
            Tone.OFFICE -> office[pick.mod(office.size)](name, amount, what)
            Tone.NICE -> nice[pick.mod(nice.size)](name, amount, what)
            Tone.POLITE -> polite[pick.mod(polite.size)](name, amount, what)
            Tone.SHORT -> "$name, $amount$what."
        }
        return "$words\n\n$payLine"
    }
}
