package com.mayaai.assistant.commands

/**
 * Deterministic, rule-based command recogniser for English, Hinglish (Roman Hindi), Hindi and Bangla.
 *
 * It is intentionally strict: a phrase is only treated as a device command when it clearly matches a
 * supported pattern. Everything else becomes CHAT and goes to Gemini. Nothing here executes anything;
 * [CommandExecutor] validates and runs the result, and asks for confirmation on sensitive actions.
 *
 * Pure Kotlin (no Android dependencies) so it is unit tested on the JVM.
 */
object CommandParser {

    private class Tok(val orig: String, val low: String)

    private val PUNCT = Regex("[^\\p{L}\\p{M}\\p{N}\\s'-]")
    private val SPACES = Regex("\\s+")

    private val GREETINGS = setOf("hey", "hi", "hello", "ok", "okay")
    private val WAKE_WORDS = setOf("maya", "maaya", "mayaa", "maia", "माया", "মায়া")
    private val AI_WORDS = setOf("ai", "एआई", "এআই")

    private val FILLER = setOf(
        "karo", "kar", "kardo", "do", "de", "dena", "dijiye", "kijiye", "kijiyega", "please", "plz", "pls",
        "na", "zara", "jara", "ek", "mujhe", "lagao", "laga", "lgao",
        "करो", "कर", "दो", "दीजिए", "कीजिए", "प्लीज", "लगाओ",
        "করো", "করুন", "দাও", "দিন", "একটু",
    )
    private val ACTION_VERBS = setOf("karo", "kar", "kardo", "lagao", "laga", "lgao", "करो", "कर", "लगाओ", "করো", "করুন")

    private val OPEN_VERBS = setOf(
        "kholo", "khol", "kholiye", "kholna", "open", "launch", "chalu", "chalao",
        "ओपन", "खोलो", "खोल", "खोलिए", "चालू", "चलाओ",
        "খোলো", "খুলো", "খুলুন", "ওপেন", "চালু",
    )

    private val KO = setOf("ko", "को", "কে")
    private val TO = setOf("to", "for")

    private val YT_WORDS = setOf("youtube", "youtub", "you-tube", "यूट्यूब", "यूटयूब", "ইউটিউব", "ইউটিউবে")
    private val YT_NOISE = setOf(
        "par", "pe", "on", "me", "mein", "in", "पर", "पे", "में",
        "search", "khojo", "dhundo", "dhundho", "dhoondo", "find", "play", "dekho", "dikhao", "sunao", "bajao", "baja",
        "सर्च", "खोजो", "ढूंढो", "देखो", "दिखाओ", "सुनाओ", "बजाओ",
        "সার্চ", "খোঁজো", "খোজো", "দেখাও", "শোনাও", "বাজাও",
        "for", "the", "to", "ka", "ke", "ki", "ko", "का", "के", "की", "को", "এর",
        "aur", "and", "then", "phir",
    )

    private val STOP_WORDS = setOf(
        "stop", "bye", "goodbye", "alvida", "band", "bas", "exit", "quit",
        "बंद", "बस", "अलविदा", "বন্ধ", "থামো", "থামুন",
    )
    private val STOP_NOISE = setOf(
        "conversation", "listening", "session", "baat", "chit", "baatein", "sunna", "sun", "ab", "maya", "ai",
        "it", "this", "talking", "bolna", "voice", "assistant", "now", "ji",
    )

    private val CALL_STRONG = setOf("call", "dial", "कॉल", "कौल", "কল")
    private val CALL_WEAK = setOf("phone", "fone", "फोन", "फ़ोन", "ফোন")

    private val WHATSAPP = setOf(
        "whatsapp", "whatsap", "whatsaap", "व्हाट्सएप", "व्हाट्सऐप", "वॉट्सऐप", "হোয়াটসঅ্যাপ", "হোয়াটসঅ্যাপে",
    )
    private val SMS_WORDS = setOf("sms", "एसएमएस", "এসএমএস")
    private val MSG_WORDS = setOf("message", "msg", "मैसेज", "मेसेज", "संदेश", "মেসেজ", "বার্তা") + SMS_WORDS
    private val SEND_VERBS = setOf(
        "bhejo", "bhej", "bhejna", "send", "likho", "likh", "text",
        "भेजो", "भेज", "लिखो", "पाठाओ", "পাঠাও", "পাঠান", "পাঠিয়ে", "লিখো", "লিখুন",
    )
    private val TEXT_MARKERS = setOf("ki", "that", "saying", "say", "की", "যে")
    private val MSG_NOISE = MSG_WORDS + WHATSAPP + SEND_VERBS +
        setOf("a", "the", "new", "on", "par", "pe", "my", "meri", "mera", "mere", "apne", "please", "पर", "पे", "में", "mein")

    private val NAME_NOISE = setOf("my", "meri", "mera", "mere", "apni", "apna", "to", "the", "a", "please", "number")
    private val NAME_REJECT = setOf(
        "kya", "kaun", "kyu", "kyun", "kaise", "how", "what", "why", "who", "when", "is", "are", "was", "did",
        "does", "can", "hai", "hain", "क्या", "कौन",
    )

    private val REMEMBER_EN = setOf("remember")
    private val REMEMBER_HI = setOf("yaad", "याद")
    private val REMEMBER_CUES = setOf(
        "yaad", "rakho", "rakhna", "rakhiye", "rakh", "याद", "रखो", "रखना", "रखिए", "মনে", "রাখো", "রাখুন",
    )
    private val REMEMBER_LEADERS = setOf("ki", "ye", "yeh", "ise", "that", "this")

    private val WIFI = setOf("wifi", "wi-fi", "वाईफाई", "वाइफाई", "ওয়াইফাই", "ওয়াইফাই")
    private val BLUETOOTH = setOf("bluetooth", "ब्लूटूथ", "ব্লুটুথ")
    private val LOCATION = setOf("location", "gps", "लोकेशन", "লোকেশন")
    private val SOUND = setOf("sound", "volume", "वॉल्यूम", "साउंड", "ভলিউম")
    private val DISPLAY = setOf("display", "brightness", "ब्राइटनेस", "ডিসপ্লে", "ব্রাইটনেস")
    private val SETTINGS_WORDS = setOf("settings", "setting", "सेटिंग", "सेटिंग्स", "সেটিংস", "সেটিং")

    private val MEMORY_WORDS = setOf("memory", "मेमोरी", "মেমোরি")
    private val HISTORY_WORDS = setOf("history", "हिस्ट्री", "হিস্ট্রি", "ইতিহাস")
    private val SHOW_WORDS = setOf("show", "dikhao", "dekho", "दिखाओ", "देखो", "দেখাও", "দেখো")

    private val CAMERA_WORDS = setOf("camera", "कैमरा", "ক্যামেরা")
    private val VISION_WORDS = setOf("vision", "विज़न", "ভিশন")
    private val IMAGE_WORDS = setOf("photo", "image", "picture", "gallery", "फोटो", "इमेज", "तस्वीर", "ছবি", "ফটো", "গ্যালারি")
    private val ANALYSIS_WORDS = setOf(
        "analyze", "analyse", "analysis", "describe", "dekho", "check", "vishleshan",
        "विश्लेषण", "देखो", "बताओ", "বিশ্লেষণ", "দেখো",
    )

    private val LEADING_APP_NOISE = setOf("the", "a", "an", "my", "mera", "meri", "app", "ऐप", "অ্যাপ")

    fun parse(input: String): ParsedCommand {
        val toks = stripWake(tokenize(input))
        val raw = toks.joinToString(" ") { it.orig }
        if (toks.isEmpty()) return ParsedCommand(CommandType.CHAT, raw = "")
        val content = toks.filter { it.low !in FILLER }
        if (content.isEmpty()) return chat(raw)

        return parseStop(content, raw)
            ?: parseRemember(toks, raw)
            ?: parseYoutube(toks, raw)
            ?: parseMessage(content, raw)
            ?: parseCall(toks, content, raw)
            ?: parseSystemSettings(content, raw)
            ?: parseMemoryNavigation(content, raw)
            ?: parseSettings(content, raw)
            ?: parseCamera(content, raw)
            ?: parseImage(content, raw)
            ?: parseOpenApp(content, raw)
            ?: chat(raw)
    }

    // ---- individual recognisers (each returns null when the utterance is not that command) ----

    private fun parseStop(content: List<Tok>, raw: String): ParsedCommand? {
        val hasStop = content.any { it.low in STOP_WORDS }
        if (!hasStop) return null
        val onlyNoise = content.all { it.low in STOP_WORDS || it.low in STOP_NOISE }
        if (!onlyNoise) return null
        return ParsedCommand(CommandType.SYSTEM_ACTION, raw, systemAction = SystemAction.STOP_CONVERSATION)
    }

    private fun parseRemember(toks: List<Tok>, raw: String): ParsedCommand? {
        val enIdx = toks.indexOfFirst { it.low in REMEMBER_EN }
        val hasHindi = toks.any { it.low in REMEMBER_HI }
        val hasBangla = toks.any { it.low == "মনে" } && toks.any { it.low == "রাখো" || it.low == "রাখুন" }
        if (enIdx < 0 && !hasHindi && !hasBangla) return null

        val factToks: List<Tok> = if (enIdx >= 0) {
            toks.drop(enIdx + 1)
        } else {
            toks.filter { it.low !in REMEMBER_CUES }
        }
        val trimmed = factToks.dropWhile { it.low in REMEMBER_LEADERS }
        val fact = trimmed.joinToString(" ") { it.orig }.trim()
        return ParsedCommand(
            CommandType.MEMORY, raw,
            target = fact.ifEmpty { null },
            memoryOp = MemoryOp.REMEMBER,
        )
    }

    private fun parseYoutube(toks: List<Tok>, raw: String): ParsedCommand? {
        if (toks.none { it.low in YT_WORDS }) return null
        val query = toks
            .filter { it.low !in FILLER && it.low !in YT_NOISE && it.low !in YT_WORDS && it.low !in OPEN_VERBS }
            .joinToString(" ") { it.orig }
            .trim()
        return if (query.isEmpty()) {
            ParsedCommand(CommandType.OPEN_APP, raw, target = "YouTube")
        } else {
            ParsedCommand(CommandType.PLAY_YOUTUBE, raw, target = query)
        }
    }

    private fun parseMessage(content: List<Tok>, raw: String): ParsedCommand? {
        val hasMsgWord = content.any { it.low in MSG_WORDS }
        val hasWhatsApp = content.any { it.low in WHATSAPP }
        val hasSend = content.any { it.low in SEND_VERBS }
        val hasKo = content.any { it.low in KO }
        val hasTo = content.any { it.low in TO }
        val triggered = (hasMsgWord && (hasSend || hasKo || hasTo)) || (hasWhatsApp && hasSend)
        if (!triggered) return null

        val app = if (content.any { it.low in SMS_WORDS } && !hasWhatsApp) MessageApp.SMS else MessageApp.WHATSAPP

        val markerIdx = content.indexOfFirst { it.low in TEXT_MARKERS }
        var body: String? = null
        val head: List<Tok>
        if (markerIdx >= 0) {
            body = content.drop(markerIdx + 1).joinToString(" ") { it.orig }.trim().ifEmpty { null }
            head = content.take(markerIdx)
        } else {
            head = content
        }

        val koIdx = head.indexOfFirst { it.low in KO }
        val toIdx = head.indexOfFirst { it.low in TO }
        val nameToks: List<Tok> = when {
            koIdx > 0 -> head.take(koIdx)
            koIdx == 0 -> head.drop(1)
            toIdx >= 0 -> head.drop(toIdx + 1)
            else -> head
        }.filter { it.low !in MSG_NOISE && it.low !in NAME_NOISE }

        if (body == null && koIdx >= 0) {
            body = head.drop(koIdx + 1).dropWhile { it.low in MSG_NOISE }
                .joinToString(" ") { it.orig }.trim().ifEmpty { null }
        }
        if (body == null && toIdx > 0 && koIdx < 0) {
            body = head.take(toIdx).filter { it.low !in MSG_NOISE }
                .joinToString(" ") { it.orig }.trim().ifEmpty { null }
        }

        if (nameToks.size > 3 || nameToks.any { it.low in NAME_REJECT }) return null
        val name = nameToks.joinToString(" ") { it.orig }.trim().ifEmpty { null }
        return ParsedCommand(CommandType.SEND_MESSAGE, raw, target = name, body = body, messageApp = app)
    }

    private fun parseCall(toks: List<Tok>, content: List<Tok>, raw: String): ParsedCommand? {
        val idx = content.indexOfFirst { it.low in CALL_STRONG || it.low in CALL_WEAK }
        if (idx < 0) return null
        val koIdx = content.indexOfFirst { it.low in KO }
        val strong = content[idx].low in CALL_STRONG
        val hasActionVerb = toks.any { it.low in ACTION_VERBS }
        if (!strong && koIdx < 0 && !hasActionVerb) return null

        val nameToks: List<Tok> = when {
            koIdx in 1 until idx -> content.subList(0, koIdx)
            koIdx > idx -> content.subList(idx + 1, koIdx)
            else -> content.drop(idx + 1)
        }.filter { it.low !in NAME_NOISE }

        if (nameToks.size > 3 || nameToks.any { it.low in NAME_REJECT }) return null
        val name = nameToks.joinToString(" ") { it.orig }.trim().ifEmpty { null }
        return ParsedCommand(CommandType.CALL_CONTACT, raw, target = name)
    }

    private fun parseSystemSettings(content: List<Tok>, raw: String): ParsedCommand? {
        val wantsOpen = content.any { it.low in SETTINGS_WORDS || it.low in OPEN_VERBS }
        if (!wantsOpen) return null
        val action = when {
            content.any { it.low in WIFI } -> SystemAction.WIFI_SETTINGS
            content.any { it.low in BLUETOOTH } -> SystemAction.BLUETOOTH_SETTINGS
            content.any { it.low in LOCATION } -> SystemAction.LOCATION_SETTINGS
            content.any { it.low in SOUND } -> SystemAction.SOUND_SETTINGS
            content.any { it.low in DISPLAY } -> SystemAction.DISPLAY_SETTINGS
            else -> return null
        }
        return ParsedCommand(CommandType.SYSTEM_ACTION, raw, systemAction = action)
    }

    private fun parseMemoryNavigation(content: List<Tok>, raw: String): ParsedCommand? {
        val wantsOpen = content.any { it.low in OPEN_VERBS || it.low in SHOW_WORDS }
        if (!wantsOpen) return null
        return when {
            content.any { it.low in MEMORY_WORDS } ->
                ParsedCommand(CommandType.MEMORY, raw, memoryOp = MemoryOp.OPEN_MEMORY)
            content.any { it.low in HISTORY_WORDS } ->
                ParsedCommand(CommandType.MEMORY, raw, memoryOp = MemoryOp.OPEN_HISTORY)
            else -> null
        }
    }

    private fun parseSettings(content: List<Tok>, raw: String): ParsedCommand? {
        val hasSettings = content.any { it.low in SETTINGS_WORDS }
        val wantsOpen = content.any { it.low in OPEN_VERBS || it.low in SHOW_WORDS || it.low == "api" }
        return if (hasSettings && wantsOpen) ParsedCommand(CommandType.SETTINGS, raw) else null
    }

    private fun parseCamera(content: List<Tok>, raw: String): ParsedCommand? {
        if (content.none { it.low in CAMERA_WORDS }) return null
        val wantsOpen = content.any { it.low in OPEN_VERBS || it.low in VISION_WORDS }
        return if (wantsOpen) ParsedCommand(CommandType.CAMERA, raw) else null
    }

    private fun parseImage(content: List<Tok>, raw: String): ParsedCommand? {
        val hasImage = content.any { it.low in IMAGE_WORDS }
        val hasAnalysis = content.any { it.low in ANALYSIS_WORDS }
        return if (hasImage && hasAnalysis) ParsedCommand(CommandType.IMAGE_ANALYSIS, raw) else null
    }

    private fun parseOpenApp(content: List<Tok>, raw: String): ParsedCommand? {
        val verbIdx = content.indexOfFirst { it.low in OPEN_VERBS }
        if (verbIdx < 0) return null
        if (verbIdx != 0 && verbIdx != content.lastIndex) return null // verb must start or end the phrase
        val appToks = content.filter { it.low !in OPEN_VERBS }.dropWhile { it.low in LEADING_APP_NOISE }
        if (appToks.isEmpty() || appToks.size > 3) return null
        return ParsedCommand(CommandType.OPEN_APP, raw, target = appToks.joinToString(" ") { it.orig })
    }

    // ---- helpers ----

    private fun chat(raw: String) = ParsedCommand(CommandType.CHAT, raw = raw)

    private fun tokenize(input: String): List<Tok> =
        input.replace(PUNCT, " ").trim().split(SPACES)
            .filter { it.isNotEmpty() }
            .map { Tok(it, it.lowercase()) }

    /** Removes a leading "(hey|ok) MAYA (AI)" wake phrase if present. */
    private fun stripWake(all: List<Tok>): List<Tok> {
        var i = 0
        if (i + 1 < all.size && all[i].low in GREETINGS && all[i + 1].low in WAKE_WORDS) i++
        if (i < all.size && all[i].low in WAKE_WORDS) {
            i++
            if (i < all.size && all[i].low in AI_WORDS) {
                i++
            } else if (i + 1 < all.size && all[i].low == "a" && all[i + 1].low == "i") {
                i += 2
            }
            return all.drop(i)
        }
        return all
    }
}
