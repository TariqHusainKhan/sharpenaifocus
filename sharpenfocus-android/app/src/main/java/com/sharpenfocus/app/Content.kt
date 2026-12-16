package com.sharpenfocus.app

data class Quote(val text: String, val author: String, val source: String)

/** Quotes chosen for having a reliable source. Commonly misattributed quotes are left out on purpose. */
val QUOTES = listOf(
    Quote("Education is the passport to the future, for tomorrow belongs to those who prepare for it today.", "Malcolm X", "Speech at the founding rally of the OAAU, 1964"),
    Quote("Education is the most powerful weapon which you can use to change the world.", "Nelson Mandela", "Speech in Johannesburg, 2003"),
    Quote("After climbing a great hill, one only finds that there are many more hills to climb.", "Nelson Mandela", "Long Walk to Freedom"),
    Quote("I can accept failure, everyone fails at something. But I can't accept not trying.", "Michael Jordan", "I Can't Accept Not Trying, 1994"),
    Quote("You are in danger of living a life so comfortable and soft, that you will die without ever realizing your true potential.", "David Goggins", "Can't Hurt Me, 2018"),
    Quote("The most important conversations you'll ever have are the ones you'll have with yourself.", "David Goggins", "Can't Hurt Me, 2018"),
    Quote("Be so good they can't ignore you.", "Steve Martin", "Interview on The Charlie Rose Show"),
    Quote("Genius is one per cent inspiration and ninety-nine per cent perspiration.", "Thomas Edison", "Quoted in Harper's Monthly, 1932"),
    Quote("Dream, dream, dream. Dreams transform into thoughts and thoughts result in action.", "A. P. J. Abdul Kalam", "Ignited Minds, 2002"),
    Quote("Arise, awake, and stop not till the goal is reached.", "Swami Vivekananda", "Lectures from Colombo to Almora"),
)

fun randomQuote(minLength: Int = 0): Quote = QUOTES.filter { it.text.length >= minLength }.random()

/** Loose comparison so a typed quote matches regardless of case, punctuation and spacing. */
fun sameText(a: String, b: String): Boolean {
    fun n(s: String) = s.lowercase().replace(Regex("[’']"), "").replace(Regex("[^a-z0-9]+"), " ").trim()
    return n(a).isNotEmpty() && n(a) == n(b)
}

const val PHRASE = "I AM INDISTRACTABLE"
const val PHRASE_TIMES = 10
fun countPhrase(v: String) = Regex("i am indistractable").findAll(v.lowercase().replace(Regex("[^a-z]+"), " ")).count()

const val AFFIRMATION = "I am extremely and completely focused on finishing my current task, then it's impossible for me to pay attention to anyone or anything on this planet."

fun normalizeDomain(input: String): String? {
    var s = input.trim().lowercase()
    if (s.isEmpty()) return null
    s = s.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
    s = s.removePrefix("www.").removePrefix("m.")
    if (!s.contains('.') || !Regex("^[a-z0-9.-]+$").matches(s)) return null
    return s
}

fun hostMatches(host: String, domain: String) = host == domain || host.endsWith(".$domain")

/** Small starter list for the adult content filter. The keyword list below catches most of the rest. */
val ADULT_DOMAINS = listOf(
    "pornhub.com", "xvideos.com", "xnxx.com", "xhamster.com", "redtube.com", "youporn.com", "onlyfans.com",
    "chaturbate.com", "stripchat.com", "spankbang.com", "brazzers.com", "eporner.com", "tube8.com",
    "rule34.xxx", "e-hentai.org", "nhentai.net", "fapello.com", "motherless.com", "livejasmin.com", "bongacams.com",
)
val ADULT_WORDS = listOf("porn", "xxx", "hentai", "nsfw", "nude", "nudes", "sex video", "camgirl", "onlyfans", "milf", "rule34")

val SUGGESTED_SITES = listOf("youtube.com", "instagram.com", "facebook.com", "x.com", "reddit.com", "netflix.com", "tiktok.com", "snapchat.com")

/** Largest single text change accepted in no-paste fields: one keyboard suggestion such as "INDISTRACTABLE ", but not a pasted phrase. */
const val MAX_TYPED_JUMP = 16
