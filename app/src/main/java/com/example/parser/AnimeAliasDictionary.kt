package com.example.parser

import kotlin.math.max
import kotlin.math.min

/**
 * Provides canonical title normalization, built-in romaji/English/acronym anime aliases,
 * and fuzzy matching against existing series folders inside the user's collective Anime directory.
 */
object AnimeAliasDictionary {

    /** Keys are normalized (lowercase alphanumeric). Values are canonical folder-friendly display titles. */
    private val builtinAliases: Map<String, String> = mapOf(
        // Popular modern & classic romaji / acronyms -> canonical titles
        "sousounofrieren" to "Frieren - Beyond Journey's End",
        "frieren" to "Frieren - Beyond Journey's End",
        "frierenbeyondjourneysend" to "Frieren - Beyond Journey's End",
        "shingekinokyojin" to "Attack on Titan",
        "snk" to "Attack on Titan",
        "aot" to "Attack on Titan",
        "attackontitan" to "Attack on Titan",
        "kimetsunoyaiba" to "Demon Slayer",
        "kny" to "Demon Slayer",
        "demonslayer" to "Demon Slayer",
        "demonslayerkimetsunoyaiba" to "Demon Slayer",
        "bokunoheroacademia" to "My Hero Academia",
        "bnha" to "My Hero Academia",
        "mha" to "My Hero Academia",
        "myheroacademia" to "My Hero Academia",
        "jujutsukaisen" to "Jujutsu Kaisen",
        "jjk" to "Jujutsu Kaisen",
        "kusuriyanohitorigoto" to "The Apothecary Diaries",
        "apothecarydiaries" to "The Apothecary Diaries",
        "dungeonmeshi" to "Delicious in Dungeon",
        "deliciousindungeon" to "Delicious in Dungeon",
        "oredakelevelupnaken" to "Solo Leveling",
        "sololeveling" to "Solo Leveling",
        "kiminonawa" to "Your Name",
        "yourname" to "Your Name",
        "koenokatachi" to "A Silent Voice",
        "asilentvoice" to "A Silent Voice",
        "tenkinoko" to "Weathering With You",
        "sentochihironokamikakushi" to "Spirited Away",
        "shigatsuwakiminouso" to "Your Lie in April",
        "mushokutensei" to "Mushoku Tensei - Jobless Reincarnation",
        "mushokutenseiisekaiittarahonkidausu" to "Mushoku Tensei - Jobless Reincarnation",
        "mushokutenseijoblessreincarnation" to "Mushoku Tensei - Jobless Reincarnation",
        "tengentoppagurrenlagann" to "Gurren Lagann",
        "ttgl" to "Gurren Lagann",
        "kaguyasamawakokurasetai" to "Kaguya-sama - Love Is War",
        "kaguyasamaloveiswar" to "Kaguya-sama - Love Is War",
        "spyxfamily" to "SPY x FAMILY",
        "sxf" to "SPY x FAMILY",
        "fullmetalalchemistbrotherhood" to "Fullmetal Alchemist - Brotherhood",
        "fmab" to "Fullmetal Alchemist - Brotherhood",
        "hagaren" to "Fullmetal Alchemist - Brotherhood",
        "hunterxhunter" to "Hunter x Hunter",
        "hxh" to "Hunter x Hunter",
        "rezero" to "Re Zero - Starting Life in Another World",
        "rezerokarahajimeruisekaiseikatsu" to "Re Zero - Starting Life in Another World",
        "steinsgate" to "Steins;Gate",
        "steinsgate0" to "Steins;Gate 0",
        "chainsawman" to "Chainsaw Man",
        "csm" to "Chainsaw Man",
        "bocchitherock" to "Bocchi the Rock!",
        "oshinoko" to "Oshi no Ko",
        "dandadan" to "DAN DA DAN",
        "aonohako" to "Blue Box",
        "bluebox" to "Blue Box",
        "bluelock" to "Blue Lock",
        "onepiece" to "One Piece",
        "narutoshippuden" to "Naruto Shippuden",
        "narutoshippuuden" to "Naruto Shippuden",
        "bleach" to "Bleach",
        "bleachsennenkessenhen" to "Bleach - Thousand-Year Blood War",
        "bleachthousandyearbloodwar" to "Bleach - Thousand-Year Blood War",
        "bleachtybw" to "Bleach - Thousand-Year Blood War",
        "mobpsycho100" to "Mob Psycho 100",
        "86" to "86 - Eighty-Six",
        "eightysix" to "86 - Eighty-Six",
        "86eightysix" to "86 - Eighty-Six",
        "vinlandsaga" to "Vinland Saga",
        "drstone" to "Dr. STONE",
        "cyberpunkedgerunners" to "Cyberpunk - Edgerunners",
        "enennoshouboutai" to "Fire Force",
        "fireforce" to "Fire Force",
        "monogatari" to "Monogatari Series",
        "bakemonogatari" to "Bakemonogatari",
        "kon" to "K-On!",
        "nogamenolife" to "No Game No Life",
        "ngnl" to "No Game No Life",
        "oregairu" to "My Teen Romantic Comedy SNAFU",
        "yahariorenoseishunlovecomedy" to "My Teen Romantic Comedy SNAFU",
        "darlinginthefranxx" to "DARLING in the FRANXX",
        "ditf" to "DARLING in the FRANXX",
        "tokyoghoul" to "Tokyo Ghoul",
        "tokyorevengers" to "Tokyo Revengers",
        "deathnote" to "Death Note",
        "codegeass" to "Code Geass",
        "cowboybebop" to "Cowboy Bebop",
        "evangelion" to "Neon Genesis Evangelion",
        "neongenesisevangelion" to "Neon Genesis Evangelion",
        "shinseikievangelion" to "Neon Genesis Evangelion",
        "kaijuno8" to "Kaiju No. 8",
        "kaiju8gou" to "Kaiju No. 8",
        "windbreaker" to "Wind Breaker",
        "tensura" to "That Time I Got Reincarnated as a Slime",
        "tenseishitaraslimedattaken" to "That Time I Got Reincarnated as a Slime",
        "overlord" to "Overlord",
        "konosuba" to "KONOSUBA - God's Blessing on This Wonderful World!",
        "konosubarashiisekainishukufukuwo" to "KONOSUBA - God's Blessing on This Wonderful World!",
        "violetvergarden" to "Violet Evergarden",
        "violetevergarden" to "Violet Evergarden",
        "madeinabyss" to "Made in Abyss",
        "horimiya" to "Horimiya",
        "toradora" to "Toradora!",
        "haikyuu" to "Haikyuu!!",
        "haikyu" to "Haikyuu!!"
    )

    /** Known story-arc suffixes mapped to base season numbers when absent from filename. */
    val knownArcSeasons: List<Pair<String, Int>> = listOf(
        "entertainment district arc" to 2,
        "yukaku hen" to 2,
        "yuukaku hen" to 2,
        "swordsmith village arc" to 3,
        "katanakaji no sato hen" to 3,
        "hashira training arc" to 4,
        "hashira geiko hen" to 4,
        "mugen train arc" to 2,
        "shibuya incident" to 2,
        "hidden inventory" to 2,
        "premature death" to 2,
        "the final season" to 4,
        "final season" to 4,
        "thousand year blood war" to 2,
        "sennen kessen hen" to 2,
        "the rumbling" to 4,
        "chunin exams" to 2,
        "culling game" to 3
    )

    /** Numeric anime titles where trailing numbers are part of the title, NOT episode numbers. */
    val numericProtectedTitles: Set<String> = setOf(
        "86",
        "91 days",
        "mob psycho 100",
        "steins gate 0",
        "steins;gate 0",
        "22 7",
        "area 88",
        "no 6",
        "no.6",
        "7 seeds",
        "99",
        "100 girlfriends",
        "kaiju no 8",
        "kaiju no. 8",
        "re:zero",
        "cyberpunk 2077",
        "tokyo ghoul",
        "eureka seven",
        "slam dunk",
        "psycho pass",
        "psycho-pass"
    )

    fun normalizeKey(raw: String): String =
        raw.lowercase()
            .replace("'", "")
            .replace("’", "")
            .replace("×", "x")
            .replace(Regex("[^a-z0-9]"), "")

    fun normalizeTokens(raw: String): Set<String> {
        val stopWords = setOf("the", "a", "an", "of", "no", "wa", "ga", "ni", "to", "in", "on", "arc", "season")
        return raw.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length > 1 && it !in stopWords }
            .toSet()
    }

    data class ResolvedTitle(
        val title: String,
        val matchSource: MatchSource,
        val boostConfidence: Int
    )

    /**
     * Resolves a cleaned candidate series title against:
     * 1. User-defined alias rules (exact key, then contained alias).
     * 2. Existing folders inside the user's collective Anime library (exact, then fuzzy >= 0.80).
     * 3. Built-in anime alias dictionary (exact normalized key).
     */
    fun resolve(
        candidateTitle: String,
        userAliases: Map<String, String>,
        existingFolders: List<String>
    ): ResolvedTitle {
        val clean = candidateTitle.trim()
        val key = normalizeKey(clean)
        if (key.isBlank()) {
            return ResolvedTitle(clean, MatchSource.PARSED, 0)
        }

        // 1. User alias rules (highest priority)
        val normalizedUser = userAliases.entries.associate { normalizeKey(it.key) to it.value }
        normalizedUser[key]?.let {
            return ResolvedTitle(it, MatchSource.USER_ALIAS, 18)
        }
        // Prefix match for user alias when candidate has an extra subtitle/arc
        val userPrefixHit = normalizedUser.entries
            .filter { it.key.length >= 4 && key.startsWith(it.key) }
            .maxByOrNull { it.key.length }
        if (userPrefixHit != null) {
            return ResolvedTitle(userPrefixHit.value, MatchSource.USER_ALIAS, 14)
        }

        // 2. Built-in alias lookup first so canonical name can match existing folder too
        val builtinHit = builtinAliases[key]

        // 3. Existing folders inside destination Anime folder (exact normalized match)
        val folderByKey = existingFolders.associateBy { normalizeKey(it) }
        folderByKey[key]?.let {
            return ResolvedTitle(it, MatchSource.EXISTING_FOLDER, 16)
        }
        if (builtinHit != null) {
            folderByKey[normalizeKey(builtinHit)]?.let {
                return ResolvedTitle(it, MatchSource.EXISTING_FOLDER, 16)
            }
        }

        // 4. Fuzzy match against existing library folders
        var bestFolder: String? = null
        var bestScore = 0.0
        val candidateTokens = normalizeTokens(clean)
        for (folder in existingFolders) {
            val fKey = normalizeKey(folder)
            if (fKey.length < 3) continue
            val lev = levenshteinSimilarity(key, fKey)
            val fTokens = normalizeTokens(folder)
            val jaccard = if (candidateTokens.isNotEmpty() && fTokens.isNotEmpty()) {
                val inter = candidateTokens.intersect(fTokens).size.toDouble()
                val union = candidateTokens.union(fTokens).size.toDouble()
                inter / union
            } else 0.0
            val combined = max(lev, jaccard * 0.95)
            if (combined > bestScore) {
                bestScore = combined
                bestFolder = folder
            }
        }
        if (bestFolder != null && bestScore >= 0.80) {
            return ResolvedTitle(bestFolder, MatchSource.EXISTING_FOLDER, 12)
        }

        // 5. Return built-in alias canonical title
        if (builtinHit != null) {
            return ResolvedTitle(builtinHit, MatchSource.BUILTIN_ALIAS, 14)
        }

        // 6. Check dash-separated base title (e.g., "Solo Leveling - Arise from the Shadow" -> "Solo Leveling")
        if (clean.contains(" - ")) {
            val baseKey = normalizeKey(clean.substringBefore(" - "))
            val baseBuiltin = builtinAliases[baseKey]
            val baseFolder = folderByKey[baseKey] ?: baseBuiltin?.let { folderByKey[normalizeKey(it)] }
            if (baseFolder != null) {
                return ResolvedTitle(baseFolder, MatchSource.EXISTING_FOLDER, 12)
            }
            if (baseBuiltin != null) {
                return ResolvedTitle(baseBuiltin, MatchSource.BUILTIN_ALIAS, 12)
            }
        }

        // 7. Check built-in prefix when candidate contains an arc subtitle (e.g., "Kimetsu no Yaiba Entertainment District")
        val builtinPrefixHit = builtinAliases.entries
            .filter { it.key.length >= 10 && key.startsWith(it.key) }
            .maxByOrNull { it.key.length }
        if (builtinPrefixHit != null) {
            val target = builtinPrefixHit.value
            val matchingFolder = folderByKey[normalizeKey(target)]
            return if (matchingFolder != null) {
                ResolvedTitle(matchingFolder, MatchSource.EXISTING_FOLDER, 12)
            } else {
                ResolvedTitle(target, MatchSource.BUILTIN_ALIAS, 10)
            }
        }

        return ResolvedTitle(clean, MatchSource.PARSED, 0)
    }

    fun levenshteinSimilarity(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 1.0
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                prev = temp
            }
        }
        return 1.0 - (dp[b.length].toDouble() / maxLen.toDouble())
    }
}
