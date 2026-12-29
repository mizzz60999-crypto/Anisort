package com.example.parser

import java.util.Locale

data class TranslationResult(
    val title: String,
    val wasTranslated: Boolean,
    val replacements: List<Pair<String, String>> = emptyList()
)

/**
 * Offline deterministic Japanese-romaji to English folder-name translator.
 * Converts common anime title terms (e.g., "isekai" -> "Another World", "tensei" -> "Reincarnation",
 * "maou" -> "Demon Lord") after parsing and only when the title did not already match
 * a user rule, existing library folder, or canonical alias.
 */
object AnimeTitleTranslator {

    /** Multi-word romaji phrases replaced first (ordered longest-first). */
    private val phraseDictionary: List<Pair<String, String>> = listOf(
        "tensei shitara slime datta ken" to "That Time I Got Reincarnated as a Slime",
        "kara hajimeru isekai seikatsu" to "Starting Life in Another World",
        "isekai meikyuu de harem wo" to "Harem in the Labyrinth of Another World",
        "isekai nonbiri nouka" to "Farming Life in Another World",
        "isekai shokudou" to "Restaurant to Another World",
        "isekai oji san" to "Uncle from Another World",
        "isekai ojisan" to "Uncle from Another World",
        "isekai yakkyoku" to "Parallel World Pharmacy",
        "isekai maou" to "Demon Lord in Another World",
        "isekai wa smartphone" to "In Another World with My Smartphone",
        "isekai de cheat" to "in Another World Cheat",
        "maou gakuin no futekigousha" to "The Misfit of Demon King Academy",
        "isekai de" to "in Another World",
        "isekai ni" to "to Another World",
        "isekai no" to "of Another World",
        "isekai wa" to "in Another World",
        "tensei shitara" to "Reincarnated as a",
        "tensei oujo" to "Reincarnated Princess",
        "tensai ouji" to "Genius Prince",
        "mahou shoujo" to "Magical Girl",
        "mahou tsukai" to "Magic User",
        "mahouka koukou" to "Magic High School",
        "maou gakuin" to "Demon King Academy",
        "kuro shitsuji" to "Black Butler",
        "akuyaku reijou" to "Villainess",
        "yuusha no" to "of the Hero",
        "saikyou no" to "Strongest",
        "saikou no" to "Greatest",
        "saigo no" to "Last",
        "kami sama" to "God",
        "ore dake" to "Only I",
        "boku dake" to "Only I",
        "slime datta ken" to "About Being a Slime",
        "datta ken" to "That Time",
        "no tame ni" to "for",
        "no hanashi" to "Story",
        "no bouken" to "Adventure",
        "no sekai" to "World",
        "no mahou" to "Magic",
        "no kishi" to "Knight",
        "no hime" to "Princess",
        "no majo" to "Witch"
    ).sortedByDescending { it.first.length }

    /** Core Japanese romaji anime nouns/adjectives (safe to translate standalone). */
    private val wordDictionary: Map<String, String> = mapOf(
        // Isekai / Fantasy
        "isekai" to "Another World",
        "tensei" to "Reincarnation",
        "tenkaku" to "Transmigration",
        "shoukan" to "Summon",
        "shoukanshi" to "Summoner",
        "maou" to "Demon Lord",
        "yuusha" to "Hero",
        "mahou" to "Magic",
        "majo" to "Witch",
        "majutsu" to "Sorcery",
        "kenja" to "Sage",
        "kishi" to "Knight",
        "kenshi" to "Swordsman",
        "senshi" to "Warrior",
        "bouken" to "Adventure",
        "boukensha" to "Adventurer",
        "meikyuu" to "Dungeon",
        "makai" to "Demon Realm",
        "sekai" to "World",
        "seikatsu" to "Life",
        "renkinjutsushi" to "Alchemist",
        "jutsushi" to "Sorcerer",
        "ansatsusha" to "Assassin",
        "seijo" to "Saint",
        "shinigami" to "Soul Reaper",
        "akuma" to "Devil",
        "maougun" to "Demon Army",
        "tenshi" to "Angel",
        "kamisama" to "God",
        "kami" to "God",
        "megami" to "Goddess",
        "yousei" to "Fairy",
        "ryuu" to "Dragon",
        "mushoku" to "Jobless",
        "tsuihou" to "Banished",
        "saikyou" to "Strongest",
        "saikou" to "Greatest",
        "saigo" to "Last",
        "futekigousha" to "Misfit",
        "mujou" to "Ruthless",
        "hajimeru" to "Starting",
        "hajimari" to "Beginning",
        "owari" to "End",
        "densetsu" to "Legend",
        "senki" to "War Chronicles",
        "monogatari" to "Story",
        "nikki" to "Diary",
        "kaisen" to "Sorcery Fight",
        "kyojin" to "Titan",
        "nouka" to "Farmer",
        "shokudou" to "Restaurant",
        "shounin" to "Merchant",
        "kajiya" to "Blacksmith",
        "ryourinin" to "Chef",
        "yakkyoku" to "Pharmacy",
        "fukushuu" to "Revenge",
        "kyuuseishu" to "Savior",
        "ouji" to "Prince",
        "oujo" to "Princess",
        "hime" to "Princess",
        "koutei" to "Emperor",
        "shitsuji" to "Butler",
        "tantei" to "Detective",
        "onmyouji" to "Exorcist",
        "reijou" to "Noble Lady",
        "akuyaku" to "Villainess",
        "kizoku" to "Aristocrat",
        "yuurei" to "Ghost",
        "youkai" to "Spirit",
        "kaibutsu" to "Monster",
        "mamono" to "Monster",
        // School / Romance / Slice of Life
        "gakuen" to "Academy",
        "koukou" to "High School",
        "daigaku" to "University",
        "seishun" to "Youth",
        "tomodachi" to "Friends",
        "kazoku" to "Family",
        "kanojo" to "Girlfriend",
        "kareshi" to "Boyfriend",
        "imouto" to "Little Sister",
        "onee" to "Older Sister",
        "otouto" to "Little Brother",
        "onii" to "Older Brother",
        "shoujo" to "Girl",
        "shounen" to "Boy",
        "seinen" to "Youth",
        "shiawase" to "Happiness",
        "kokoro" to "Heart",
        "yume" to "Dream",
        "koi" to "Love",
        "kekkon" to "Marriage",
        "hanayome" to "Bride",
        "shigoto" to "Work",
        "nonbiri" to "Slow",
        "hitorigoto" to "Monologue",
        "ojisan" to "Uncle",
        "isekaijin" to "Otherworlder",
        "otaku" to "Otaku",
        // Nature / Colors / Weapons / Animals
        "neko" to "Cat",
        "inu" to "Dog",
        "kitsune" to "Fox",
        "ookami" to "Wolf",
        "kuma" to "Bear",
        "usagi" to "Rabbit",
        "tori" to "Bird",
        "karasu" to "Crow",
        "sakura" to "Cherry Blossom",
        "hana" to "Flower",
        "tsuki" to "Moon",
        "hoshi" to "Star",
        "sora" to "Sky",
        "kumo" to "Cloud",
        "ame" to "Rain",
        "yuki" to "Snow",
        "kaze" to "Wind",
        "mizu" to "Water",
        "honoo" to "Flame",
        "yami" to "Darkness",
        "hikari" to "Light",
        "kuro" to "Black",
        "shiro" to "White",
        "aka" to "Red",
        "midori" to "Green",
        "tetsu" to "Iron",
        "yaiba" to "Blade",
        "tate" to "Shield",
        "yumi" to "Bow",
        "oni" to "Demon",
        "shonen" to "Boy",
        "shojo" to "Girl"
    )

    /** Short / ambiguous words only translated when another romaji word in the title matched. */
    private val contextOnlyWords: Map<String, String> = mapOf(
        "no" to "of",
        "de" to "in",
        "ni" to "to",
        "kara" to "from",
        "made" to "until",
        "ao" to "Blue",
        "ou" to "King",
        "ken" to "Sword",
        "kin" to "Gold",
        "gin" to "Silver",
        "ane" to "Older Sister",
        "ani" to "Older Brother",
        "ore" to "My",
        "boku" to "My",
        "kimi" to "Your",
        "watashi" to "My"
    )

    private val minorTitleWords = setOf("of", "the", "a", "an", "in", "on", "to", "for", "and", "or", "with", "as", "from")

    fun translate(title: String): TranslationResult {
        val original = title.trim()
        if (original.isBlank()) return TranslationResult(original, false)

        val replacements = mutableListOf<Pair<String, String>>()
        var working = original
        var coreMatchCount = 0

        // 1. Multi-word phrase pass (longest first)
        for ((phrase, english) in phraseDictionary) {
            val regex = Regex("""(?<![a-zA-Z0-9])${Regex.escape(phrase)}(?![a-zA-Z0-9])""", RegexOption.IGNORE_CASE)
            if (regex.containsMatchIn(working)) {
                val matchedText = regex.find(working)?.value ?: phrase
                working = regex.replace(working, english)
                replacements += matchedText to english
                coreMatchCount++
            }
        }

        // 2. Single-word core romaji pass (skip words already introduced by phrase translations via simple tracking)
        val tokens = working.split(Regex("""(\s+)"""))
        val tokenParts = working.split(Regex("""\s+""")).toMutableList()

        // First scan whether any core word matches
        val coreHitIndices = mutableSetOf<Int>()
        for (i in tokenParts.indices) {
            val clean = stripEdgePunctuation(tokenParts[i]).lowercase(Locale.ROOT)
            if (clean in wordDictionary) {
                coreHitIndices += i
                coreMatchCount++
            }
        }

        if (coreMatchCount == 0) {
            return TranslationResult(original, false)
        }

        // Apply word-level replacements (and context-only particles only when coreMatchCount > 0)
        for (i in tokenParts.indices) {
            val rawTok = tokenParts[i]
            val prefix = rawTok.takeWhile { !it.isLetterOrDigit() }
            val suffix = rawTok.takeLastWhile { !it.isLetterOrDigit() }
            val core = if (prefix.length + suffix.length < rawTok.length) {
                rawTok.substring(prefix.length, rawTok.length - suffix.length)
            } else ""
            val key = core.lowercase(Locale.ROOT)
            val replacement = wordDictionary[key] ?: if (coreMatchCount > 0) contextOnlyWords[key] else null
            if (replacement != null) {
                // Skip replacing if we just matched the exact same English word
                if (!core.equals(replacement, ignoreCase = true)) {
                    tokenParts[i] = "$prefix$replacement$suffix"
                    replacements += core to replacement
                }
            }
        }

        // Clean duplicate consecutive prepositions ("in in", "of of", "to to") and normalize casing
        val joined = tokenParts.joinToString(" ")
            .replace(Regex("""\b(in|of|to|with|for)\s+\1\b""", RegexOption.IGNORE_CASE), "$1")
            .replace(Regex("""\bin\s+to\b""", RegexOption.IGNORE_CASE), "to")
            .replace(Regex("""\s+"""), " ")
            .trim()

        val cased = formatTitleCase(joined)
        val changed = !cased.equals(original, ignoreCase = false)
        return TranslationResult(
            title = cased,
            wasTranslated = changed && replacements.isNotEmpty(),
            replacements = replacements.distinctBy { "${it.first.lowercase()}:${it.second.lowercase()}" }
        )
    }

    private fun stripEdgePunctuation(word: String): String =
        word.trim { !it.isLetterOrDigit() }

    private fun formatTitleCase(text: String): String =
        text.split(" ").mapIndexed { idx, word ->
            if (word.isEmpty()) word
            else {
                val lower = word.lowercase(Locale.ROOT)
                if (idx > 0 && lower in minorTitleWords) lower
                else if (word.any { it.isUpperCase() } && word.any { it.isLowerCase() }) word
                else lower.replaceFirstChar { it.titlecase(Locale.ROOT) }
            }
        }.joinToString(" ")
}
