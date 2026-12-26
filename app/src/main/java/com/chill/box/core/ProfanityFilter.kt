package com.chill.box.core

/**
 * Bilingual profanity & explicit insult filter for user-entered names
 * (ChillTown city names, multiplayer player names, and duel room names).
 *
 * Catches:
 * - Russian profanity & insults in Cyrillic
 * - Russian profanity & insults written in Latin transliteration (e.g. huy, blyat, pizda, suka, pidor)
 * - English profanity, slurs & explicit insults in Latin
 * - English profanity written in Cyrillic (e.g. фак, шит, битч, дик, ниггер)
 * - Bypass attempts using mixed scripts, leetspeak (0/1/3/4/5/6/7/@/$), punctuation, or repeated letters
 */
object ProfanityFilter {

    // Cyrillic substring roots (unambiguous stems)
    val RUSSIAN_ROOTS: List<String> = listOf(
        "хуй", "хуя", "хуе", "хуё", "хуи", "хую", "наху", "поху", "охуе", "охуи", "ахуе", "ахуи",
        "пизд", "пздц", "пиздец", "распизд",
        "бляд", "блять", "блят", "блядь", "блядин", "бляц", "еблан", "ебл",
        "ебат", "ебан", "ебал", "ебаш", "ебуч", "ебук", "ебыр", "ебну", "ебн", "ебск",
        "заеб", "наеб", "поеб", "проеб", "разъеб", "разеб", "отъеб", "отеб", "уеб", "уёб", "въеб", "съеб", "доеб", "выёб", "выеб", "долбоеб", "долбаеб", "мудоеб",
        "мудак", "мудил", "мудозв", "мудень",
        "пидор", "пидар", "пидр", "педик", "педераст",
        "гандон", "гондон",
        "шлюх", "шлюш", "шалав", "проститут",
        "залуп", "манд", "елдак", "дроч", "сперм", "конч", "минет", "анал", "оргазм", "порн", "сиськ", "титьк", "жоп", "перд", "срат", "сран", "обоср", "заср", "говн", "дерьм",
        "сучар", "сучк", "сукин",
        "ублюд", "вырод", "мраз", "тварь", "твар", "гнид", "падл", "паскуд", "подон", "скотин", "сволоч", "урод", "чмош", "чмыр", "лошар", "дебил", "даун", "имбецил", "кретин", "придур", "идиот", "тупиц", "долбан",
        "чурк", "хач", "жид", "хохол", "кацап", "москал", "ниггер", "нигер", "негр",
        "гитлер", "нацист", "фашист", "свастик"
    )

    // Short Russian exact-token words (checked per word to avoid false positives inside innocent words)
    val RUSSIAN_EXACT_WORDS: Set<String> = setOf(
        "бля", "блд", "хуи", "хуй", "еб", "ёб", "епт", "ёпт", "нах", "пох", "пнх", "хз",
        "сука", "суки", "суку", "суке", "сукой", "сук",
        "лох", "лохи", "лоха", "чмо", "дурак", "дура", "тупой", "тупая", "козел", "козёл", "баран", "осел", "осёл", "свинья", "пес", "пёс", "шавка",
        "фак", "факи", "факин", "шит", "битч", "кант", "дик", "кок", "хор", "слат"
    )

    // English & Latin-translit substring roots (checked on Latin-normalized text)
    val LATIN_ROOTS: List<String> = listOf(
        // English profanity, slurs & insults
        "fuck", "fack", "fak", "fuk", "fck", "phuck", "motherfuck", "mofo",
        "shit", "shyt", "bullshit", "dipshit",
        "bitch", "biatch", "btch",
        "cunt", "kunt",
        "dickhead", "cocksuck", "blowjob", "handjob", "rimjob",
        "asshole", "arsehole", "dumbass", "jackass", "smartass", "fatass", "bastard",
        "whore", "slut", "skank", "tramp",
        "pussy", "dildo", "vibrator", "masturbat", "wank", "jerkoff", "jizz", "semen", "sperm", "porn", "hentai", "boobs", "titties", "penis", "vagina", "clitoris", "scrotum", "testicle", "rectum", "anal",
        "nigger", "nigga", "niga", "chink", "spic", "kike", "wetback", "raghead", "towelhead",
        "faggot", "fagot", "dyke", "tranny", "retard", "moron", "imbecile", "idiot", "scumbag", "douchebag", "douche", "loser", "freak",
        "hitler", "nazi", "fascist", "swastika", "terrorist", "jihad", "isis",
        // Russian profanity & insults in Latin transliteration
        "khuy", "khui", "khuya", "khue", "huy", "hui", "huya", "hue", "nahuy", "nahui", "pohuy", "pohui", "ohue", "ahue",
        "pizd", "pzdc", "pizdec", "pizdets",
        "blyad", "blyat", "bliad", "bliat", "bljat", "bljad", "eblan",
        "ebat", "eban", "ebal", "ebash", "ebuch", "ebnu", "zaeb", "naeb", "poeb", "proeb", "razeb", "oteb", "ueb", "vyeb", "dolboeb", "dolbaeb", "yebat", "yeban", "yebal",
        "mudak", "mudil",
        "pidor", "pidar", "pidr", "pedik", "pederast",
        "gandon", "gondon",
        "shluha", "shlyuha", "shlyuh", "shalava",
        "zalupa", "droch", "govno", "dermo", "zhopa",
        "suchara", "suchka", "sukin",
        "ublyud", "vyrod", "mraz", "tvar", "gnida", "padla", "paskud", "podonok", "svoloch", "urod", "chmosh", "loshara", "debil", "kretin", "pridurok",
        "churka", "hohol", "khokhol", "katsap", "moskal"
    )

    // Short English / Latin-translit exact-token words
    val LATIN_EXACT_WORDS: Set<String> = setOf(
        "ass", "arse", "cum", "fag", "hoe", "ho", "tit", "tits", "dick", "cock", "piss", "crap", "twat", "prick", "cuck", "simp", "thot", "milf", "sex", "xxx",
        "blya", "blja", "suka", "syka", "cyka", "loh", "lokh", "chmo", "nah", "poh", "pnh", "yob", "eb", "durak", "dura", "tupoy", "kozel", "svinya", "gitler"
    )

    // Legitimate words that may contain a substring matching a short root
    private val SAFE_CYRILLIC_EXCEPTIONS: List<String> = listOf(
        "корабл", "сабл", "ансамбл", "дубл", "стебл", "хлеб", "ребен", "ребят",
        "тебе", "себе", "небо", "небес", "дебет", "мебел", "лебед", "гребен",
        "потребл", "употребл", "оскорбл", "истребл", "расслабл", "колебл", "любл", "рубл", "яблок", "облож", "облак", "област",
        "страхов", "подстрах", "скипидар", "мандарин", "командир", "шлюз", "сукно", "сукон", "кончик", "оконч", "законч", "бесконеч",
        "анализ", "канал", "пенал", "финал", "сигнал", "журнал", "арсенал", "трибунал",
        "учеб", "колебан", "требу", "небывал", "небольш", "вебин", "дебат", "кебаб",
        "поджог", "крыжов", "мажо", "пижон", "перл", "супер", "опер", "эксперт", "соперн"
    )

    private val SAFE_LATIN_EXCEPTIONS: List<String> = listOf(
        "class", "classic", "pass", "passage", "compass", "grass", "glass", "glassworks", "mass", "bass", "brass", "assistant", "asset", "assess", "embassy",
        "title", "titan", "stitch", "pitch", "switch", "kitchen", "ditch", "hitch", "witch", "watch", "match",
        "cockpit", "cocktail", "peacock", "hancock", "hitchcock", "dickens", "predict", "verdict", "addict", "dictat",
        "analysis", "analyst", "canal", "banal", "final", "signal", "journal", "arsenal", "seasonal", "personal", "regional", "national",
        "hello", "shell", "shelter", "shine", "shirt", "shift", "ship", "shop", "shot", "show", "shuttle",
        "grape", "scrap", "scrape", "creek", "document", "circum", "accumulate", "cucumber", "succulent",
        "scunthorpe", "penistone", "therapist", "skyscraper", "button", "butter", "butterfly",
        "hometown", "homeland", "honey", "hotel", "house", "hover", "hour", "hope", "horse", "shore", "chore", "whole", "whose",
        "fake", "faker", "fakir", "bakery", "baked", "lake", "make", "take", "wake", "cake"
    )

    enum class NameValidationError {
        NONE,
        TOO_SHORT,
        TOO_LONG,
        INVALID_CHARS,
        PROFANITY
    }

    fun sanitizeName(raw: String, maxLen: Int = 24): String =
        raw.replace(Regex("[\\r\\n\\t|]+"), " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
            .take(maxLen)

    fun validateCityName(raw: String): NameValidationError {
        val cleaned = sanitizeName(raw, 24)
        if (cleaned.length < 2) return NameValidationError.TOO_SHORT
        if (cleaned.length > 24) return NameValidationError.TOO_LONG
        val allowed = cleaned.all { ch ->
            ch.isLetterOrDigit() || ch == ' ' || ch == '-' || ch == '\'' || ch == '’' || ch == '.' || ch == '«' || ch == '»'
        }
        if (!allowed) return NameValidationError.INVALID_CHARS
        if (containsProfanity(cleaned)) return NameValidationError.PROFANITY
        return NameValidationError.NONE
    }

    fun validatePlayerName(raw: String): NameValidationError {
        val cleaned = sanitizeName(raw, 16)
        if (cleaned.length < 2) return NameValidationError.TOO_SHORT
        if (cleaned.length > 16) return NameValidationError.TOO_LONG
        val allowed = cleaned.all { ch ->
            ch.isLetterOrDigit() || ch == ' ' || ch == '-' || ch == '_' || ch == '.'
        }
        if (!allowed) return NameValidationError.INVALID_CHARS
        if (containsProfanity(cleaned)) return NameValidationError.PROFANITY
        return NameValidationError.NONE
    }

    fun containsProfanity(raw: String): Boolean {
        if (raw.isBlank()) return false
        val lower = raw.lowercase()

        // Tokenize on whitespace & separators before aggressive stripping
        val rawTokens = lower.split(Regex("[^\\p{L}\\p{N}@$!]+")).filter { it.isNotBlank() }

        // 1. Check each individual token (catches exact words & rooted words while honoring safe exceptions)
        for (tok in rawTokens) {
            val cyrTok = toCyrillicNormalized(tok)
            val latTok = toLatinNormalized(tok)
            val cyrCol = collapseRepeats(cyrTok)
            val latCol = collapseRepeats(latTok)

            val safeCyr = isSafeWord(cyrTok, SAFE_CYRILLIC_EXCEPTIONS) || isSafeWord(cyrCol, SAFE_CYRILLIC_EXCEPTIONS)
            val safeLat = isSafeWord(latTok, SAFE_LATIN_EXCEPTIONS) || isSafeWord(latCol, SAFE_LATIN_EXCEPTIONS)

            if (!safeCyr) {
                if (cyrTok in RUSSIAN_EXACT_WORDS || cyrCol in RUSSIAN_EXACT_WORDS) return true
                if (matchesAnyRoot(cyrTok, RUSSIAN_ROOTS) || matchesAnyRoot(cyrCol, RUSSIAN_ROOTS)) return true
            }
            if (!safeLat) {
                if (latTok in LATIN_EXACT_WORDS || latCol in LATIN_EXACT_WORDS) return true
                if (matchesAnyRoot(latTok, LATIN_ROOTS) || matchesAnyRoot(latCol, LATIN_ROOTS)) return true
            }
        }

        // 2. Check joined (space/punctuation-stripped) string to catch "х у й", "f.u.c.k", "б-л-я-т-ь"
        val filteredJoined = rawTokens.filter { tok ->
            val cyrTok = toCyrillicNormalized(tok)
            val latTok = toLatinNormalized(tok)
            !isSafeWord(cyrTok, SAFE_CYRILLIC_EXCEPTIONS) && !isSafeWord(latTok, SAFE_LATIN_EXCEPTIONS)
        }.joinToString("")

        if (filteredJoined.length >= 3) {
            val cyrAll = toCyrillicNormalized(filteredJoined)
            val latAll = toLatinNormalized(filteredJoined)
            val cyrAllCol = collapseRepeats(cyrAll)
            val latAllCol = collapseRepeats(latAll)

            if (cyrAll in RUSSIAN_EXACT_WORDS || cyrAllCol in RUSSIAN_EXACT_WORDS) return true
            if (latAll in LATIN_EXACT_WORDS || latAllCol in LATIN_EXACT_WORDS) return true

            val strictCyrRoots = RUSSIAN_ROOTS.filter { it.length >= 4 || it in setOf("хуй", "хуя", "хуе", "хуи", "хую", "ебл", "ебн", "уеб", "бля") }
            val strictLatRoots = LATIN_ROOTS.filter { it.length >= 4 || it in setOf("huy", "hui", "fuk", "fck", "hue") }
            if (matchesAnyRoot(cyrAll, strictCyrRoots) || matchesAnyRoot(cyrAllCol, strictCyrRoots)) return true
            if (matchesAnyRoot(latAll, strictLatRoots) || matchesAnyRoot(latAllCol, strictLatRoots)) return true
        }

        return false
    }

    private fun isSafeWord(token: String, exceptions: List<String>): Boolean {
        if (token.isEmpty()) return true
        return exceptions.any { ex -> token == ex || token.startsWith(ex) || (ex.length >= 5 && token.contains(ex)) }
    }

    private fun matchesAnyRoot(text: String, roots: List<String>): Boolean {
        if (text.length < 3) return false
        return roots.any { root -> text.contains(root) }
    }

    private fun collapseRepeats(text: String): String {
        if (text.length <= 1) return text
        val sb = StringBuilder(text.length)
        var prev: Char? = null
        for (ch in text) {
            if (ch != prev) {
                sb.append(ch)
                prev = ch
            }
        }
        return sb.toString()
    }

    /**
     * Converts mixed Cyrillic/Latin/Leetspeak text into normalized lowercase Cyrillic.
     */
    private fun toCyrillicNormalized(input: String): String {
        val cleaned = input.lowercase().replace('ё', 'е')
        val sb = StringBuilder(cleaned.length)
        var i = 0
        while (i < cleaned.length) {
            if (i + 3 < cleaned.length && cleaned.startsWith("shch", i)) {
                sb.append('щ'); i += 4; continue
            }
            if (i + 1 < cleaned.length) {
                when (cleaned.substring(i, i + 2)) {
                    "sh" -> { sb.append('ш'); i += 2; continue }
                    "ch" -> { sb.append('ч'); i += 2; continue }
                    "zh" -> { sb.append('ж'); i += 2; continue }
                    "kh" -> { sb.append('х'); i += 2; continue }
                    "ts" -> { sb.append('ц'); i += 2; continue }
                    "yu" -> { sb.append('ю'); i += 2; continue }
                    "ya" -> { sb.append('я'); i += 2; continue }
                    "yo" -> { sb.append('е'); i += 2; continue }
                    "ye" -> { sb.append('е'); i += 2; continue }
                }
            }
            val mapped = when (val c = cleaned[i]) {
                'a', '@', '4' -> 'а'
                'b', '6' -> 'б'
                'v', 'w' -> 'в'
                'g' -> 'г'
                'd' -> 'д'
                'e', '3' -> 'е'
                'z' -> 'з'
                'i', '!', '1', 'j' -> 'и'
                'k' -> 'к'
                'l' -> 'л'
                'm' -> 'м'
                'n' -> 'н'
                'o', '0' -> 'о'
                'p' -> 'п'
                'r' -> 'р'
                'c', 's', '$' -> 'с'
                't', '7' -> 'т'
                'u', 'y' -> 'у'
                'f' -> 'ф'
                'x', 'h' -> 'х'
                '9' -> 'я'
                'қ' -> 'к'
                'ғ' -> 'г'
                'ң' -> 'н'
                'ү', 'ұ' -> 'у'
                'ә' -> 'а'
                'ө' -> 'о'
                'һ' -> 'х'
                'і' -> 'и'
                in 'а'..'я' -> c
                else -> null
            }
            if (mapped != null) sb.append(mapped)
            i++
        }
        return sb.toString()
    }

    /**
     * Converts mixed Latin/Cyrillic/Leetspeak text into normalized lowercase Latin.
     */
    private fun toLatinNormalized(input: String): String {
        val cleaned = input.lowercase().replace('ё', 'e')
        val sb = StringBuilder(cleaned.length)
        for (c in cleaned) {
            when (c) {
                in 'a'..'z' -> sb.append(c)
                '0' -> sb.append('o')
                '1', '!' -> sb.append('i')
                '3' -> sb.append('e')
                '4', '@' -> sb.append('a')
                '5', '$' -> sb.append('s')
                '6' -> sb.append('b')
                '7' -> sb.append('t')
                '8' -> sb.append('b')
                'а', 'ә' -> sb.append('a')
                'б' -> sb.append('b')
                'в' -> sb.append('v')
                'г', 'ғ' -> sb.append('g')
                'д' -> sb.append('d')
                'е', 'э' -> sb.append('e')
                'ж' -> sb.append("zh")
                'з' -> sb.append('z')
                'и', 'й', 'і' -> sb.append('i')
                'к', 'қ' -> sb.append('k')
                'л' -> sb.append('l')
                'м' -> sb.append('m')
                'н', 'ң' -> sb.append('n')
                'о', 'ө' -> sb.append('o')
                'п' -> sb.append('p')
                'р' -> sb.append('r')
                'с' -> sb.append('s')
                'т' -> sb.append('t')
                'у', 'ү', 'ұ' -> sb.append('u')
                'ф' -> sb.append('f')
                'х', 'һ' -> sb.append('h')
                'ц' -> sb.append("ts")
                'ч' -> sb.append("ch")
                'ш' -> sb.append("sh")
                'щ' -> sb.append("shch")
                'ы' -> sb.append('y')
                'ю' -> sb.append("yu")
                'я' -> sb.append("ya")
            }
        }
        return sb.toString()
    }
}
