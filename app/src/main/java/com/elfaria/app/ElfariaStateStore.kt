package com.elfaria.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ElfariaStateStore(context: Context) {

    private val prefs = context.getSharedPreferences("elfaria_prefs", Context.MODE_PRIVATE)

    private val defaultOutfits = listOf(
        "Oq-oltin libos",
        "Kundalik libos",
        "Tungi pijama"
    )

    private val defaultNotes = listOf(
        "Assalomu alaykum! Elfaria sizga hamrohlik qilishga tayyor.",
        "Bu yerda kunlik yozuvlaringiz va qaydlar saqlanadi."
    )

    private val defaultLinks = listOf(
        "https://github.com/boburjon717171-coder/elfaria-overlay"
    )

    init {
        if (!prefs.contains("state_json")) {
            saveState(
                hunger = 85,
                mood = "xursand",
                currentOutfit = defaultOutfits.first(),
                outfits = defaultOutfits,
                notes = defaultNotes,
                links = defaultLinks,
                avatarPath = "",
                lastMessage = "Assalomu alaykum! Bugun sizga qanday yordam bera olaman?",
                langMode = "UZ->EN"
            )
        }
    }

    private fun nowStamp(): String {
        return SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date())
    }

    private fun jsonArrayToList(arr: JSONArray?, fallback: List<String>): List<String> {
        if (arr == null) return fallback
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val item = arr.optString(i)
            if (item.isNotBlank()) list.add(item)
        }
        return if (list.isEmpty()) fallback else list
    }

    private fun readState(): JSONObject {
        val raw = prefs.getString("state_json", null)
        return if (raw != null) JSONObject(raw) else JSONObject()
    }

    private fun saveState(
        hunger: Int,
        mood: String,
        currentOutfit: String,
        outfits: List<String>,
        notes: List<String>,
        links: List<String>,
        avatarPath: String,
        lastMessage: String,
        langMode: String
    ) {
        val obj = JSONObject()
        obj.put("hunger", hunger.coerceIn(0, 100))
        obj.put("mood", mood)
        obj.put("currentOutfit", currentOutfit)
        obj.put("outfits", JSONArray(outfits))
        obj.put("notes", JSONArray(notes))
        obj.put("links", JSONArray(links))
        obj.put("avatarPath", avatarPath)
        obj.put("lastMessage", lastMessage)
        obj.put("langMode", langMode)
        prefs.edit().putString("state_json", obj.toString()).apply()
    }

    fun getHunger(): Int = readState().optInt("hunger", 85)

    fun getMood(): String = readState().optString("mood", "xursand")

    fun getCurrentOutfit(): String = readState().optString("currentOutfit", "Oq-oltin libos")

    fun getAvatarPath(): String = readState().optString("avatarPath", "")

    fun setAvatarPath(path: String) {
        val s = readState()
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = "xursand",
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = getLinks(),
            avatarPath = path,
            lastMessage = "Sizning sevimli ko'rinishingiz yangilandi!",
            langMode = getLangMode()
        )
    }

    fun getLastMessage(): String =
        readState().optString("lastMessage", "Assalomu alaykum! Bugun sizga qanday yordam bera olaman?")

    fun setLastMessage(msg: String) {
        val s = readState()
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = msg,
            langMode = getLangMode()
        )
    }

    fun getLangMode(): String = readState().optString("langMode", "UZ->EN")

    fun setLangMode(mode: String): String {
        val valid = listOf("UZ->EN", "EN->UZ", "UZ->RU", "RU->UZ", "EN->RU", "RU->EN")
        val target = if (mode.uppercase(Locale.ROOT) in valid) mode.uppercase(Locale.ROOT) else cycleLangMode()
        val s = readState()
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = "Tarjima yo'nalishi: $target",
            langMode = target
        )
        return target
    }

    fun cycleLangMode(): String {
        val modes = listOf("UZ->EN", "EN->UZ", "UZ->RU", "RU->UZ", "EN->RU", "RU->EN")
        val cur = getLangMode()
        val next = modes[(modes.indexOf(cur) + 1).mod(modes.size)]
        val s = readState()
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = "Tarjima yo'nalishi: $next",
            langMode = next
        )
        return next
    }

    fun getOutfits(): List<String> = jsonArrayToList(readState().optJSONArray("outfits"), defaultOutfits)

    fun getNotes(): List<String> = jsonArrayToList(readState().optJSONArray("notes"), defaultNotes)

    fun getLinks(): List<String> = jsonArrayToList(readState().optJSONArray("links"), defaultLinks)

    fun emotionEmoji(): String {
        return when (getMood().lowercase(Locale.ROOT)) {
            "xursand", "baxtli" -> "✨"
            "uxlayotgan", "charchagan" -> "🌙"
            "o'ychan", "xayolchan" -> "💫"
            "e'tiborli", "himoyachi" -> "💎"
            else -> "🌸"
        }
    }

    fun feed(amount: Int = 20): String {
        val s = readState()
        val newHunger = (s.optInt("hunger", 85) + amount).coerceIn(0, 100)
        val newMood = if (newHunger >= 70) "xursand" else "e'tiborli"
        val msg = "Quvvatingiz $newHunger% bo'ldi. Men yanada tetikman, sizga xizmat qilishga tayyorman!"
        saveState(
            hunger = newHunger,
            mood = newMood,
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = msg,
            langMode = getLangMode()
        )
        return msg
    }

    fun cycleOutfit(): String {
        val outfits = getOutfits()
        val cur = getCurrentOutfit()
        val idx = outfits.indexOf(cur)
        val next = outfits[(idx + 1).mod(outfits.size)]
        val s = readState()
        val msg = "Siz uchun \"$next\" libosini kiydim. Qanday ko'rinyapman?"
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = "xursand",
            currentOutfit = next,
            outfits = outfits,
            notes = getNotes(),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = msg,
            langMode = getLangMode()
        )
        return next
    }

    fun addNote(note: String): String {
        val clean = note.trim()
        if (clean.isEmpty()) return "Bo'sh yozuv saqlanmaydi."
        val s = readState()
        val notes = getNotes().toMutableList()
        val entry = "[${nowStamp()}] $clean"
        notes.add(0, entry)
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = notes.take(80),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = "Kunlik yozuv saqlandi: $clean",
            langMode = getLangMode()
        )
        return "Kunlik yozuv saqlandi: $entry"
    }

    fun addLink(rawLink: String): String {
        val clean = rawLink.trim()
        if (clean.isEmpty()) return "Saqlash uchun havola kiriting."
        val s = readState()
        val links = getLinks().toMutableList()
        val entry = "[${nowStamp()}] $clean"
        if (!links.any { it.endsWith(clean) }) {
            links.add(0, entry)
        }
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = links.take(60),
            avatarPath = getAvatarPath(),
            lastMessage = "Havola saqlandi: $clean",
            langMode = getLangMode()
        )
        return "Havola saqlandi: $entry"
    }

    fun translateOffline(text: String, mode: String = getLangMode()): String {
        val clean = text.trim()
        if (clean.isEmpty()) return "Tarjima qilish uchun matn kiriting yoki buferga nusxa oling."

        val phraseMap = mapOf(
            "UZ->EN:salom" to "Hello!",
            "UZ->EN:assalomu alaykum" to "Hello! Peace be upon you.",
            "UZ->EN:qalaysiz" to "How are you?",
            "UZ->EN:rahmat" to "Thank you!",
            "UZ->EN:kattakon rahmat" to "Thank you very much!",
            "UZ->EN:yordam bering" to "Please help me.",
            "UZ->EN:men sizga yordam beraman" to "I will help you.",
            "UZ->EN:bugun nima qilamiz" to "What shall we do today?",
            "EN->UZ:hello" to "Salom!",
            "EN->UZ:hi" to "Salom!",
            "EN->UZ:how are you" to "Qalaysiz?",
            "EN->UZ:thank you" to "Rahmat!",
            "EN->UZ:thanks" to "Rahmat!",
            "EN->UZ:good morning" to "Xayrli tong!",
            "EN->UZ:good night" to "Xayrli tun!",
            "EN->UZ:help me" to "Menga yordam bering.",
            "UZ->RU:salom" to "Привет!",
            "UZ->RU:assalomu alaykum" to "Здравствуйте!",
            "UZ->RU:qalaysiz" to "Как ваши дела?",
            "UZ->RU:rahmat" to "Спасибо!",
            "UZ->RU:kattakon rahmat" to "Большое спасибо!",
            "UZ->RU:yordam bering" to "Помогите, пожалуйста.",
            "UZ->RU:men sizga yordam beraman" to "Я помогу вам.",
            "RU->UZ:привет" to "Salom!",
            "RU->UZ:здравствуйте" to "Assalomu alaykum!",
            "RU->UZ:как дела" to "Ishlaringiz qalay?",
            "RU->UZ:спасибо" to "Rahmat!",
            "RU->UZ:помогите" to "Yordam bering.",
            "RU->UZ:доброе утро" to "Xayrli tong!",
            "RU->UZ:спокойной ночи" to "Xayrli tun!",
            "EN->RU:hello" to "Привет!",
            "EN->RU:how are you" to "Как дела?",
            "EN->RU:thank you" to "Спасибо!",
            "EN->RU:good morning" to "Доброе утро!",
            "EN->RU:good night" to "Спокойной ночи!",
            "RU->EN:привет" to "Hello!",
            "RU->EN:спасибо" to "Thank you!",
            "RU->EN:как дела" to "How are you?"
        )

        val wordMap = mapOf(
            "UZ->EN:salom" to "hello", "UZ->EN:men" to "I", "UZ->EN:siz" to "you",
            "UZ->EN:biz" to "we", "UZ->EN:va" to "and", "UZ->EN:yoki" to "or",
            "UZ->EN:ha" to "yes", "UZ->EN:yo'q" to "no", "UZ->EN:yaxshi" to "good",
            "UZ->EN:zo'r" to "great", "UZ->EN:rahmat" to "thanks", "UZ->EN:yordam" to "help",
            "UZ->EN:kitob" to "book", "UZ->EN:matn" to "text", "UZ->EN:so'z" to "word",
            "UZ->EN:til" to "language", "UZ->EN:ekran" to "screen", "UZ->EN:telefon" to "phone",
            "UZ->EN:bugun" to "today", "UZ->EN:ertaga" to "tomorrow", "UZ->EN:kecha" to "yesterday",
            "UZ->EN:sevgi" to "love", "UZ->EN:do'st" to "friend", "UZ->EN:vaqt" to "time",
            "UZ->EN:go'zal" to "beautiful", "UZ->EN:yangi" to "new", "UZ->EN:katta" to "big",
            "EN->UZ:hello" to "salom", "EN->UZ:hi" to "salom", "EN->UZ:i" to "men",
            "EN->UZ:you" to "siz", "EN->UZ:we" to "biz", "EN->UZ:and" to "va",
            "EN->UZ:or" to "yoki", "EN->UZ:yes" to "ha", "EN->UZ:no" to "yo'q",
            "EN->UZ:good" to "yaxshi", "EN->UZ:great" to "zo'r", "EN->UZ:thanks" to "rahmat",
            "EN->UZ:thank" to "rahmat", "EN->UZ:help" to "yordam", "EN->UZ:book" to "kitob",
            "EN->UZ:text" to "matn", "EN->UZ:word" to "so'z", "EN->UZ:language" to "til",
            "EN->UZ:screen" to "ekran", "EN->UZ:phone" to "telefon", "EN->UZ:today" to "bugun",
            "EN->UZ:tomorrow" to "ertaga", "EN->UZ:yesterday" to "kecha", "EN->UZ:love" to "sevgi",
            "EN->UZ:friend" to "do'st", "EN->UZ:time" to "vaqt", "EN->UZ:beautiful" to "go'zal",
            "UZ->RU:salom" to "привет", "UZ->RU:men" to "я", "UZ->RU:siz" to "вы",
            "UZ->RU:biz" to "мы", "UZ->RU:va" to "и", "UZ->RU:ha" to "да",
            "UZ->RU:yo'q" to "нет", "UZ->RU:yaxshi" to "хорошо", "UZ->RU:rahmat" to "спасибо",
            "UZ->RU:yordam" to "помощь", "UZ->RU:kitob" to "книга", "UZ->RU:matn" to "текст",
            "UZ->RU:so'z" to "слово", "UZ->RU:til" to "язык", "UZ->RU:ekran" to "экран",
            "UZ->RU:telefon" to "телефон", "UZ->RU:bugun" to "сегодня", "UZ->RU:ertaga" to "завтра",
            "UZ->RU:do'st" to "друг", "UZ->RU:vaqt" to "время", "UZ->RU:go'zal" to "красивый",
            "RU->UZ:привет" to "salom", "RU->UZ:здравствуйте" to "assalomu alaykum",
            "RU->UZ:я" to "men", "RU->UZ:вы" to "siz", "RU->UZ:мы" to "biz",
            "RU->UZ:и" to "va", "RU->UZ:да" to "ha", "RU->UZ:нет" to "yo'q",
            "RU->UZ:хорошо" to "yaxshi", "RU->UZ:спасибо" to "rahmat",
            "RU->UZ:помощь" to "yordam", "RU->UZ:книга" to "kitob", "RU->UZ:текст" to "matn",
            "RU->UZ:слово" to "so'z", "RU->UZ:язык" to "til", "RU->UZ:экран" to "ekran",
            "RU->UZ:телефон" to "telefon", "RU->UZ:сегодня" to "bugun", "RU->UZ:завтра" to "ertaga",
            "RU->UZ:друг" to "do'st", "RU->UZ:время" to "vaqt", "RU->UZ:красивый" to "go'zal",
            "EN->RU:hello" to "привет", "EN->RU:hi" to "привет", "EN->RU:yes" to "да",
            "EN->RU:no" to "нет", "EN->RU:good" to "хорошо", "EN->RU:thanks" to "спасибо",
            "EN->RU:help" to "помощь", "EN->RU:book" to "книга", "EN->RU:text" to "текст",
            "EN->RU:friend" to "друг", "EN->RU:time" to "время", "EN->RU:love" to "любовь",
            "RU->EN:привет" to "hello", "RU->EN:да" to "yes", "RU->EN:нет" to "no",
            "RU->EN:хорошо" to "good", "RU->EN:спасибо" to "thanks", "RU->EN:помощь" to "help",
            "RU->EN:книга" to "book", "RU->EN:текст" to "text", "RU->EN:друг" to "friend",
            "RU->EN:время" to "time", "RU->EN:любовь" to "love"
        )

        val normalized = clean.lowercase(Locale.ROOT)
            .replace(Regex("[.,!?;:\"'()\\[\\]]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        phraseMap["$mode:$normalized"]?.let { exact ->
            return exact
        }

        val tokens = normalized.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return clean

        val translatedTokens = tokens.map { tok ->
            wordMap["$mode:$tok"] ?: tok
        }
        return translatedTokens.joinToString(" ")
    }

    fun runCommand(rawInput: String): String {
        val input = rawInput.trim()
        if (input.isEmpty()) return "Bo'sh buyruq kiritildi."

        val lower = input.lowercase(Locale.ROOT)
        val s = readState()
        var hunger = s.optInt("hunger", 85)
        var mood = s.optString("mood", "xursand")
        var currentOutfit = s.optString("currentOutfit", "Oq-oltin libos")
        val outfits = getOutfits().toMutableList()
        val notes = getNotes().toMutableList()
        val links = getLinks().toMutableList()
        var langMode = getLangMode()

        val reply = when {
            lower == "til" || lower.startsWith("til:") -> {
                val arg = if (lower.startsWith("til:")) input.substringAfter(":").trim().uppercase(Locale.ROOT) else ""
                val valid = listOf("UZ->EN", "EN->UZ", "UZ->RU", "RU->UZ", "EN->RU", "RU->EN")
                langMode = if (arg in valid) arg else cycleLangMode()
                "Tarjima yo'nalishi $langMode etib belgilandi."
            }
            lower.startsWith("tarjima:") -> {
                val target = input.substringAfter(":").trim()
                val tr = translateOffline(target, langMode)
                "[$langMode] $tr"
            }
            lower.startsWith("havola:") || lower.startsWith("link:") -> {
                val link = input.substringAfter(":").trim()
                if (link.isEmpty()) "Saqlash uchun havola kiriting."
                else {
                    val entry = "[${nowStamp()}] $link"
                    links.add(0, entry)
                    "Havola saqlandi: $link"
                }
            }
            lower.startsWith("kiyim qo'sh:") || lower.startsWith("kiym qo'sh:") -> {
                val item = input.substringAfter(":").trim()
                if (item.isEmpty()) "Kiyim nomini yozing."
                else {
                    if (!outfits.contains(item)) outfits.add(item)
                    currentOutfit = item
                    mood = "xursand"
                    "Yangi libos qo'shildi va siz uchun kiydim: $item"
                }
            }
            lower.startsWith("kiyim:") || lower.startsWith("kiym:") -> {
                val item = input.substringAfter(":").trim()
                val found = outfits.firstOrNull { it.equals(item, ignoreCase = true) }
                if (found != null) {
                    currentOutfit = found
                    mood = "xursand"
                    "Libos \"$found\" ga almashtirildi."
                } else {
                    "\"$item\" nomli libos topilmadi. Mavjudlari: ${outfits.joinToString(", ")}"
                }
            }
            lower.startsWith("ovqat:") || lower == "ovqat" -> {
                val arg = if (lower.contains(":")) input.substringAfter(":").trim() else "20"
                val addVal = arg.toIntOrNull() ?: 20
                hunger = (hunger + addVal).coerceIn(0, 100)
                mood = if (hunger >= 70) "xursand" else "e'tiborli"
                "Quvvatingiz $hunger% ga yetdi. Rahmat, siz bilan ishlash menga yoqadi!"
            }
            lower.startsWith("kayfiyat:") -> {
                val m = input.substringAfter(":").trim()
                if (m.isEmpty()) "Kayfiyat nomini kiriting."
                else {
                    mood = m
                    "Kayfiyatim \"$m\" holatiga o'tdi."
                }
            }
            lower.startsWith("saqla:") || lower.startsWith("qayd:") || lower.startsWith("kunlik:") -> {
                val note = input.substringAfter(":").trim()
                if (note.isEmpty()) "Saqlash uchun matn yozing."
                else {
                    notes.add(0, "[${nowStamp()}] $note")
                    "Kunlik yozuv saqlandi: $note"
                }
            }
            lower.contains("http://") || lower.contains("https://") || lower.contains("t.me/") || lower.contains("youtu") -> {
                links.add(0, "[${nowStamp()}] $input")
                "Havola saqlandi: $input"
            }
            lower == "holat" || lower == "status" -> {
                "Elfaria | Libos: $currentOutfit | Quvvat: $hunger% | Kayfiyat: $mood | Tarjima: $langMode"
            }
            else -> {
                notes.add(0, "[${nowStamp()}] $input")
                "Kunlik yozuvga qo'shdim: \"$input\". Sizga yana qanday yordam bera olaman?"
            }
        }

        saveState(
      cd ~/elfaria-app
cat << 'EOF' > app/src/main/java/com/elfaria/app/ElfariaStateStore.kt
package com.elfaria.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ElfariaStateStore(context: Context) {

    private val prefs = context.getSharedPreferences("elfaria_prefs", Context.MODE_PRIVATE)

    private val defaultOutfits = listOf(
        "Oq-oltin libos",
        "Kundalik libos",
        "Tungi pijama"
    )

    private val defaultNotes = listOf(
        "Assalomu alaykum! Elfaria sizga hamrohlik qilishga tayyor.",
        "Bu yerda kunlik yozuvlaringiz va qaydlar saqlanadi."
    )

    private val defaultLinks = listOf(
        "https://github.com/boburjon717171-coder/elfaria-overlay"
    )

    init {
        if (!prefs.contains("state_json")) {
            saveState(
                hunger = 85,
                mood = "xursand",
                currentOutfit = defaultOutfits.first(),
                outfits = defaultOutfits,
                notes = defaultNotes,
                links = defaultLinks,
                avatarPath = "",
                lastMessage = "Assalomu alaykum! Bugun sizga qanday yordam bera olaman?",
                langMode = "UZ->EN"
            )
        }
    }

    private fun nowStamp(): String {
        return SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date())
    }

    private fun jsonArrayToList(arr: JSONArray?, fallback: List<String>): List<String> {
        if (arr == null) return fallback
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val item = arr.optString(i)
            if (item.isNotBlank()) list.add(item)
        }
        return if (list.isEmpty()) fallback else list
    }

    private fun readState(): JSONObject {
        val raw = prefs.getString("state_json", null)
        return if (raw != null) JSONObject(raw) else JSONObject()
    }

    private fun saveState(
        hunger: Int,
        mood: String,
        currentOutfit: String,
        outfits: List<String>,
        notes: List<String>,
        links: List<String>,
        avatarPath: String,
        lastMessage: String,
        langMode: String
    ) {
        val obj = JSONObject()
        obj.put("hunger", hunger.coerceIn(0, 100))
        obj.put("mood", mood)
        obj.put("currentOutfit", currentOutfit)
        obj.put("outfits", JSONArray(outfits))
        obj.put("notes", JSONArray(notes))
        obj.put("links", JSONArray(links))
        obj.put("avatarPath", avatarPath)
        obj.put("lastMessage", lastMessage)
        obj.put("langMode", langMode)
        prefs.edit().putString("state_json", obj.toString()).apply()
    }

    fun getHunger(): Int = readState().optInt("hunger", 85)

    fun getMood(): String = readState().optString("mood", "xursand")

    fun getCurrentOutfit(): String = readState().optString("currentOutfit", "Oq-oltin libos")

    fun getAvatarPath(): String = readState().optString("avatarPath", "")

    fun setAvatarPath(path: String) {
        val s = readState()
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = "xursand",
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = getLinks(),
            avatarPath = path,
            lastMessage = "Sizning sevimli ko'rinishingiz yangilandi!",
            langMode = getLangMode()
        )
    }

    fun getLastMessage(): String =
        readState().optString("lastMessage", "Assalomu alaykum! Bugun sizga qanday yordam bera olaman?")

    fun setLastMessage(msg: String) {
        val s = readState()
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = msg,
            langMode = getLangMode()
        )
    }

    fun getLangMode(): String = readState().optString("langMode", "UZ->EN")

    fun setLangMode(mode: String): String {
        val valid = listOf("UZ->EN", "EN->UZ", "UZ->RU", "RU->UZ", "EN->RU", "RU->EN")
        val target = if (mode.uppercase(Locale.ROOT) in valid) mode.uppercase(Locale.ROOT) else cycleLangMode()
        val s = readState()
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = "Tarjima yo'nalishi: $target",
            langMode = target
        )
        return target
    }

    fun cycleLangMode(): String {
        val modes = listOf("UZ->EN", "EN->UZ", "UZ->RU", "RU->UZ", "EN->RU", "RU->EN")
        val cur = getLangMode()
        val next = modes[(modes.indexOf(cur) + 1).mod(modes.size)]
        val s = readState()
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = "Tarjima yo'nalishi: $next",
            langMode = next
        )
        return next
    }

    fun getOutfits(): List<String> = jsonArrayToList(readState().optJSONArray("outfits"), defaultOutfits)

    fun getNotes(): List<String> = jsonArrayToList(readState().optJSONArray("notes"), defaultNotes)

    fun getLinks(): List<String> = jsonArrayToList(readState().optJSONArray("links"), defaultLinks)

    fun emotionEmoji(): String {
        return when (getMood().lowercase(Locale.ROOT)) {
            "xursand", "baxtli" -> "✨"
            "uxlayotgan", "charchagan" -> "🌙"
            "o'ychan", "xayolchan" -> "💫"
            "e'tiborli", "himoyachi" -> "💎"
            else -> "🌸"
        }
    }

    fun feed(amount: Int = 20): String {
        val s = readState()
        val newHunger = (s.optInt("hunger", 85) + amount).coerceIn(0, 100)
        val newMood = if (newHunger >= 70) "xursand" else "e'tiborli"
        val msg = "Quvvatingiz $newHunger% bo'ldi. Men yanada tetikman, sizga xizmat qilishga tayyorman!"
        saveState(
            hunger = newHunger,
            mood = newMood,
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = msg,
            langMode = getLangMode()
        )
        return msg
    }

    fun cycleOutfit(): String {
        val outfits = getOutfits()
        val cur = getCurrentOutfit()
        val idx = outfits.indexOf(cur)
        val next = outfits[(idx + 1).mod(outfits.size)]
        val s = readState()
        val msg = "Siz uchun \"$next\" libosini kiydim. Qanday ko'rinyapman?"
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = "xursand",
            currentOutfit = next,
            outfits = outfits,
            notes = getNotes(),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = msg,
            langMode = getLangMode()
        )
        return next
    }

    fun addNote(note: String): String {
        val clean = note.trim()
        if (clean.isEmpty()) return "Bo'sh yozuv saqlanmaydi."
        val s = readState()
        val notes = getNotes().toMutableList()
        val entry = "[${nowStamp()}] $clean"
        notes.add(0, entry)
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = notes.take(80),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = "Kunlik yozuv saqlandi: $clean",
            langMode = getLangMode()
        )
        return "Kunlik yozuv saqlandi: $entry"
    }

    fun addLink(rawLink: String): String {
        val clean = rawLink.trim()
        if (clean.isEmpty()) return "Saqlash uchun havola kiriting."
        val s = readState()
        val links = getLinks().toMutableList()
        val entry = "[${nowStamp()}] $clean"
        if (!links.any { it.endsWith(clean) }) {
            links.add(0, entry)
        }
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = links.take(60),
            avatarPath = getAvatarPath(),
            lastMessage = "Havola saqlandi: $clean",
            langMode = getLangMode()
        )
        return "Havola saqlandi: $entry"
    }

    fun translateOffline(text: String, mode: String = getLangMode()): String {
        val clean = text.trim()
        if (clean.isEmpty()) return "Tarjima qilish uchun matn kiriting yoki buferga nusxa oling."

        val phraseMap = mapOf(
            "UZ->EN:salom" to "Hello!",
            "UZ->EN:assalomu alaykum" to "Hello! Peace be upon you.",
            "UZ->EN:qalaysiz" to "How are you?",
            "UZ->EN:rahmat" to "Thank you!",
            "UZ->EN:kattakon rahmat" to "Thank you very much!",
            "UZ->EN:yordam bering" to "Please help me.",
            "UZ->EN:men sizga yordam beraman" to "I will help you.",
            "UZ->EN:bugun nima qilamiz" to "What shall we do today?",
            "EN->UZ:hello" to "Salom!",
            "EN->UZ:hi" to "Salom!",
            "EN->UZ:how are you" to "Qalaysiz?",
            "EN->UZ:thank you" to "Rahmat!",
            "EN->UZ:thanks" to "Rahmat!",
            "EN->UZ:good morning" to "Xayrli tong!",
            "EN->UZ:good night" to "Xayrli tun!",
            "EN->UZ:help me" to "Menga yordam bering.",
            "UZ->RU:salom" to "Привет!",
            "UZ->RU:assalomu alaykum" to "Здравствуйте!",
            "UZ->RU:qalaysiz" to "Как ваши дела?",
            "UZ->RU:rahmat" to "Спасибо!",
            "UZ->RU:kattakon rahmat" to "Большое спасибо!",
            "UZ->RU:yordam bering" to "Помогите, пожалуйста.",
            "UZ->RU:men sizga yordam beraman" to "Я помогу вам.",
            "RU->UZ:привет" to "Salom!",
            "RU->UZ:здравствуйте" to "Assalomu alaykum!",
            "RU->UZ:как дела" to "Ishlaringiz qalay?",
            "RU->UZ:спасибо" to "Rahmat!",
            "RU->UZ:помогите" to "Yordam bering.",
            "RU->UZ:доброе утро" to "Xayrli tong!",
            "RU->UZ:спокойной ночи" to "Xayrli tun!",
            "EN->RU:hello" to "Привет!",
            "EN->RU:how are you" to "Как дела?",
            "EN->RU:thank you" to "Спасибо!",
            "EN->RU:good morning" to "Доброе утро!",
            "EN->RU:good night" to "Спокойной ночи!",
            "RU->EN:привет" to "Hello!",
            "RU->EN:спасибо" to "Thank you!",
            "RU->EN:как дела" to "How are you?"
        )

        val wordMap = mapOf(
            "UZ->EN:salom" to "hello", "UZ->EN:men" to "I", "UZ->EN:siz" to "you",
            "UZ->EN:biz" to "we", "UZ->EN:va" to "and", "UZ->EN:yoki" to "or",
            "UZ->EN:ha" to "yes", "UZ->EN:yo'q" to "no", "UZ->EN:yaxshi" to "good",
            "UZ->EN:zo'r" to "great", "UZ->EN:rahmat" to "thanks", "UZ->EN:yordam" to "help",
            "UZ->EN:kitob" to "book", "UZ->EN:matn" to "text", "UZ->EN:so'z" to "word",
            "UZ->EN:til" to "language", "UZ->EN:ekran" to "screen", "UZ->EN:telefon" to "phone",
            "UZ->EN:bugun" to "today", "UZ->EN:ertaga" to "tomorrow", "UZ->EN:kecha" to "yesterday",
            "UZ->EN:sevgi" to "love", "UZ->EN:do'st" to "friend", "UZ->EN:vaqt" to "time",
            "UZ->EN:go'zal" to "beautiful", "UZ->EN:yangi" to "new", "UZ->EN:katta" to "big",
            "EN->UZ:hello" to "salom", "EN->UZ:hi" to "salom", "EN->UZ:i" to "men",
            "EN->UZ:you" to "siz", "EN->UZ:we" to "biz", "EN->UZ:and" to "va",
            "EN->UZ:or" to "yoki", "EN->UZ:yes" to "ha", "EN->UZ:no" to "yo'q",
            "EN->UZ:good" to "yaxshi", "EN->UZ:great" to "zo'r", "EN->UZ:thanks" to "rahmat",
            "EN->UZ:thank" to "rahmat", "EN->UZ:help" to "yordam", "EN->UZ:book" to "kitob",
            "EN->UZ:text" to "matn", "EN->UZ:word" to "so'z", "EN->UZ:language" to "til",
            "EN->UZ:screen" to "ekran", "EN->UZ:phone" to "telefon", "EN->UZ:today" to "bugun",
            "EN->UZ:tomorrow" to "ertaga", "EN->UZ:yesterday" to "kecha", "EN->UZ:love" to "sevgi",
            "EN->UZ:friend" to "do'st", "EN->UZ:time" to "vaqt", "EN->UZ:beautiful" to "go'zal",
            "UZ->RU:salom" to "привет", "UZ->RU:men" to "я", "UZ->RU:siz" to "вы",
            "UZ->RU:biz" to "мы", "UZ->RU:va" to "и", "UZ->RU:ha" to "да",
            "UZ->RU:yo'q" to "нет", "UZ->RU:yaxshi" to "хорошо", "UZ->RU:rahmat" to "спасибо",
            "UZ->RU:yordam" to "помощь", "UZ->RU:kitob" to "книга", "UZ->RU:matn" to "текст",
            "UZ->RU:so'z" to "слово", "UZ->RU:til" to "язык", "UZ->RU:ekran" to "экран",
            "UZ->RU:telefon" to "телефон", "UZ->RU:bugun" to "сегодня", "UZ->RU:ertaga" to "завтра",
            "UZ->RU:do'st" to "друг", "UZ->RU:vaqt" to "время", "UZ->RU:go'zal" to "красивый",
            "RU->UZ:привет" to "salom", "RU->UZ:здравствуйте" to "assalomu alaykum",
            "RU->UZ:я" to "men", "RU->UZ:вы" to "siz", "RU->UZ:мы" to "biz",
            "RU->UZ:и" to "va", "RU->UZ:да" to "ha", "RU->UZ:нет" to "yo'q",
            "RU->UZ:хорошо" to "yaxshi", "RU->UZ:спасибо" to "rahmat",
            "RU->UZ:помощь" to "yordam", "RU->UZ:книга" to "kitob", "RU->UZ:текст" to "matn",
            "RU->UZ:слово" to "so'z", "RU->UZ:язык" to "til", "RU->UZ:экран" to "ekran",
            "RU->UZ:телефон" to "telefon", "RU->UZ:сегодня" to "bugun", "RU->UZ:завтра" to "ertaga",
            "RU->UZ:друг" to "do'st", "RU->UZ:время" to "vaqt", "RU->UZ:красивый" to "go'zal",
            "EN->RU:hello" to "привет", "EN->RU:hi" to "привет", "EN->RU:yes" to "да",
            "EN->RU:no" to "нет", "EN->RU:good" to "хорошо", "EN->RU:thanks" to "спасибо",
            "EN->RU:help" to "помощь", "EN->RU:book" to "книга", "EN->RU:text" to "текст",
            "EN->RU:friend" to "друг", "EN->RU:time" to "время", "EN->RU:love" to "любовь",
            "RU->EN:привет" to "hello", "RU->EN:да" to "yes", "RU->EN:нет" to "no",
            "RU->EN:хорошо" to "good", "RU->EN:спасибо" to "thanks", "RU->EN:помощь" to "help",
            "RU->EN:книга" to "book", "RU->EN:текст" to "text", "RU->EN:друг" to "friend",
            "RU->EN:время" to "time", "RU->EN:любовь" to "love"
        )

        val normalized = clean.lowercase(Locale.ROOT)
            .replace(Regex("[.,!?;:\"'()\\[\\]]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        phraseMap["$mode:$normalized"]?.let { exact ->
            return exact
        }

        val tokens = normalized.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return clean

        val translatedTokens = tokens.map { tok ->
            wordMap["$mode:$tok"] ?: tok
        }
        return translatedTokens.joinToString(" ")
    }

    fun runCommand(rawInput: String): String {
        val input = rawInput.trim()
        if (input.isEmpty()) return "Bo'sh buyruq kiritildi."

        val lower = input.lowercase(Locale.ROOT)
        val s = readState()
        var hunger = s.optInt("hunger", 85)
        var mood = s.optString("mood", "xursand")
        var currentOutfit = s.optString("currentOutfit", "Oq-oltin libos")
        val outfits = getOutfits().toMutableList()
        val notes = getNotes().toMutableList()
        val links = getLinks().toMutableList()
        var langMode = getLangMode()

        val reply = when {
            lower == "til" || lower.startsWith("til:") -> {
                val arg = if (lower.startsWith("til:")) input.substringAfter(":").trim().uppercase(Locale.ROOT) else ""
                val valid = listOf("UZ->EN", "EN->UZ", "UZ->RU", "RU->UZ", "EN->RU", "RU->EN")
                langMode = if (arg in valid) arg else cycleLangMode()
                "Tarjima yo'nalishi $langMode etib belgilandi."
            }
            lower.startsWith("tarjima:") -> {
                val target = input.substringAfter(":").trim()
                val tr = translateOffline(target, langMode)
                "[$langMode] $tr"
            }
            lower.startsWith("havola:") || lower.startsWith("link:") -> {
                val link = input.substringAfter(":").trim()
                if (link.isEmpty()) "Saqlash uchun havola kiriting."
                else {
                    val entry = "[${nowStamp()}] $link"
                    links.add(0, entry)
                    "Havola saqlandi: $link"
                }
            }
            lower.startsWith("kiyim qo'sh:") || lower.startsWith("kiym qo'sh:") -> {
                val item = input.substringAfter(":").trim()
                if (item.isEmpty()) "Kiyim nomini yozing."
                else {
                    if (!outfits.contains(item)) outfits.add(item)
                    currentOutfit = item
                    mood = "xursand"
                    "Yangi libos qo'shildi va siz uchun kiydim: $item"
                }
            }
            lower.startsWith("kiyim:") || lower.startsWith("kiym:") -> {
                val item = input.substringAfter(":").trim()
                val found = outfits.firstOrNull { it.equals(item, ignoreCase = true) }
                if (found != null) {
                    currentOutfit = found
                    mood = "xursand"
                    "Libos \"$found\" ga almashtirildi."
                } else {
                    "\"$item\" nomli libos topilmadi. Mavjudlari: ${outfits.joinToString(", ")}"
                }
            }
            lower.startsWith("ovqat:") || lower == "ovqat" -> {
                val arg = if (lower.contains(":")) input.substringAfter(":").trim() else "20"
                val addVal = arg.toIntOrNull() ?: 20
                hunger = (hunger + addVal).coerceIn(0, 100)
                mood = if (hunger >= 70) "xursand" else "e'tiborli"
                "Quvvatingiz $hunger% ga yetdi. Rahmat, siz bilan ishlash menga yoqadi!"
            }
            lower.startsWith("kayfiyat:") -> {
                val m = input.substringAfter(":").trim()
                if (m.isEmpty()) "Kayfiyat nomini kiriting."
                else {
                    mood = m
                    "Kayfiyatim \"$m\" holatiga o'tdi."
                }
            }
            lower.startsWith("saqla:") || lower.startsWith("qayd:") || lower.startsWith("kunlik:") -> {
                val note = input.substringAfter(":").trim()
                if (note.isEmpty()) "Saqlash uchun matn yozing."
                else {
                    notes.add(0, "[${nowStamp()}] $note")
                    "Kunlik yozuv saqlandi: $note"
                }
            }
            lower.contains("http://") || lower.contains("https://") || lower.contains("t.me/") || lower.contains("youtu") -> {
                links.add(0, "[${nowStamp()}] $input")
                "Havola saqlandi: $input"
            }
            lower == "holat" || lower == "status" -> {
                "Elfaria | Libos: $currentOutfit | Quvvat: $hunger% | Kayfiyat: $mood | Tarjima: $langMode"
            }
            else -> {
                notes.add(0, "[${nowStamp()}] $input")
                "Kunlik yozuvga qo'shdim: \"$input\". Sizga yana qanday yordam bera olaman?"
            }
        }

        saveState(
      cd ~/elfaria-app
cat << 'EOF' > app/src/main/java/com/elfaria/app/ElfariaStateStore.kt
package com.elfaria.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ElfariaStateStore(context: Context) {

    private val prefs = context.getSharedPreferences("elfaria_prefs", Context.MODE_PRIVATE)

    private val defaultOutfits = listOf(
        "Oq-oltin libos",
        "Kundalik libos",
        "Tungi pijama"
    )

    private val defaultNotes = listOf(
        "Assalomu alaykum! Elfaria sizga hamrohlik qilishga tayyor.",
        "Bu yerda kunlik yozuvlaringiz va qaydlar saqlanadi."
    )

    private val defaultLinks = listOf(
        "https://github.com/boburjon717171-coder/elfaria-overlay"
    )

    init {
        if (!prefs.contains("state_json")) {
            saveState(
                hunger = 85,
                mood = "xursand",
                currentOutfit = defaultOutfits.first(),
                outfits = defaultOutfits,
                notes = defaultNotes,
                links = defaultLinks,
                avatarPath = "",
                lastMessage = "Assalomu alaykum! Bugun sizga qanday yordam bera olaman?",
                langMode = "UZ->EN"
            )
        }
    }

    private fun nowStamp(): String {
        return SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date())
    }

    private fun jsonArrayToList(arr: JSONArray?, fallback: List<String>): List<String> {
        if (arr == null) return fallback
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val item = arr.optString(i)
            if (item.isNotBlank()) list.add(item)
        }
        return if (list.isEmpty()) fallback else list
    }

    private fun readState(): JSONObject {
        val raw = prefs.getString("state_json", null)
        return if (raw != null) JSONObject(raw) else JSONObject()
    }

    private fun saveState(
        hunger: Int,
        mood: String,
        currentOutfit: String,
        outfits: List<String>,
        notes: List<String>,
        links: List<String>,
        avatarPath: String,
        lastMessage: String,
        langMode: String
    ) {
        val obj = JSONObject()
        obj.put("hunger", hunger.coerceIn(0, 100))
        obj.put("mood", mood)
        obj.put("currentOutfit", currentOutfit)
        obj.put("outfits", JSONArray(outfits))
        obj.put("notes", JSONArray(notes))
        obj.put("links", JSONArray(links))
        obj.put("avatarPath", avatarPath)
        obj.put("lastMessage", lastMessage)
        obj.put("langMode", langMode)
        prefs.edit().putString("state_json", obj.toString()).apply()
    }

    fun getHunger(): Int = readState().optInt("hunger", 85)
    fun getMood(): String = readState().optString("mood", "xursand")
    fun getCurrentOutfit(): String = readState().optString("currentOutfit", "Oq-oltin libos")
    fun getAvatarPath(): String = readState().optString("avatarPath", "")

    fun setAvatarPath(path: String) {
        val s = readState()
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = "xursand",
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = getLinks(),
            avatarPath = path,
            lastMessage = "Sizning sevimli ko'rinishingiz yangilandi!",
            langMode = getLangMode()
        )
    }

    fun getLastMessage(): String =
        readState().optString("lastMessage", "Assalomu alaykum! Bugun sizga qanday yordam bera olaman?")

    fun setLastMessage(msg: String) {
        val s = readState()
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = msg,
            langMode = getLangMode()
        )
    }

    fun getLangMode(): String = readState().optString("langMode", "UZ->EN")

    fun cycleLangMode(): String {
        val modes = listOf("UZ->EN", "EN->UZ", "UZ->RU", "RU->UZ", "EN->RU", "RU->EN")
        val cur = getLangMode()
        val next = modes[(modes.indexOf(cur) + 1).mod(modes.size)]
        val s = readState()
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = "Tarjima yo'nalishi: $next",
            langMode = next
        )
        return next
    }

    fun getOutfits(): List<String> = jsonArrayToList(readState().optJSONArray("outfits"), defaultOutfits)
    fun getNotes(): List<String> = jsonArrayToList(readState().optJSONArray("notes"), defaultNotes)
    fun getLinks(): List<String> = jsonArrayToList(readState().optJSONArray("links"), defaultLinks)

    fun emotionEmoji(): String {
        return when (getMood().lowercase(Locale.ROOT)) {
            "xursand", "baxtli" -> "✨"
            "uxlayotgan", "charchagan" -> "🌙"
            "o'ychan", "xayolchan" -> "💫"
            "e'tiborli", "himoyachi" -> "💎"
            else -> "🌸"
        }
    }

    fun feed(amount: Int = 20): String {
        val s = readState()
        val newHunger = (s.optInt("hunger", 85) + amount).coerceIn(0, 100)
        val newMood = if (newHunger >= 70) "xursand" else "e'tiborli"
        val msg = "Quvvatingiz $newHunger% bo'ldi. Men yanada tetikman, sizga xizmat qilishga tayyorman!"
        saveState(
            hunger = newHunger,
            mood = newMood,
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = msg,
            langMode = getLangMode()
        )
        return msg
    }

    fun cycleOutfit(): String {
        val outfits = getOutfits()
        val cur = getCurrentOutfit()
        val idx = outfits.indexOf(cur)
        val next = outfits[(idx + 1).mod(outfits.size)]
        val s = readState()
        val msg = "Siz uchun \"$next\" libosini kiydim. Qanday ko'rinyapman?"
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = "xursand",
            currentOutfit = next,
            outfits = outfits,
            notes = getNotes(),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = msg,
            langMode = getLangMode()
        )
        return next
    }

    fun addNote(note: String): String {
        val clean = note.trim()
        if (clean.isEmpty()) return "Bo'sh yozuv saqlanmaydi."
        val s = readState()
        val notes = getNotes().toMutableList()
        val entry = "[${nowStamp()}] $clean"
        notes.add(0, entry)
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = notes.take(80),
            links = getLinks(),
            avatarPath = getAvatarPath(),
            lastMessage = "Kunlik yozuv saqlandi: $clean",
            langMode = getLangMode()
        )
        return "Kunlik yozuv saqlandi: $entry"
    }

    fun addLink(rawLink: String): String {
        val clean = rawLink.trim()
        if (clean.isEmpty()) return "Saqlash uchun havola kiriting."
        val s = readState()
        val links = getLinks().toMutableList()
        val entry = "[${nowStamp()}] $clean"
        if (!links.any { it.endsWith(clean) }) {
            links.add(0, entry)
        }
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = getNotes(),
            links = links.take(60),
            avatarPath = getAvatarPath(),
            lastMessage = "Havola saqlandi: $clean",
            langMode = getLangMode()
        )
        return "Havola saqlandi: $entry"
    }

    fun translateOffline(text: String, mode: String = getLangMode()): String {
        val clean = text.trim()
        if (clean.isEmpty()) return "Tarjima qilish uchun matn kiriting yoki buferga nusxa oling."

        val dict = mapOf(
            "UZ->EN:salom" to "Hello", "UZ->EN:assalomu alaykum" to "Hello, peace be upon you",
            "UZ->EN:qalaysiz" to "How are you", "UZ->EN:rahmat" to "Thank you",
            "UZ->EN:men" to "I", "UZ->EN:siz" to "you", "UZ->EN:yordam" to "help",
            "UZ->EN:kitob" to "book", "UZ->EN:matn" to "text", "UZ->EN:bugun" to "today",
            "EN->UZ:hello" to "Salom", "EN->UZ:hi" to "Salom", "EN->UZ:how are you" to "Qalaysiz",
            "EN->UZ:thank you" to "Rahmat", "EN->UZ:thanks" to "Rahmat", "EN->UZ:i" to "men",
            "EN->UZ:you" to "siz", "EN->UZ:help" to "yordam", "EN->UZ:book" to "kitob",
            "EN->UZ:text" to "matn", "EN->UZ:today" to "bugun",
            "UZ->RU:salom" to "привет", "UZ->RU:assalomu alaykum" to "здравствуйте",
            "UZ->RU:qalaysiz" to "как ваши дела", "UZ->RU:rahmat" to "спасибо",
            "UZ->RU:men" to "я", "UZ->RU:siz" to "вы", "UZ->RU:yordam" to "помощь",
            "UZ->RU:kitob" to "книга", "UZ->RU:matn" to "текст", "UZ->RU:bugun" to "сегодня",
            "RU->UZ:привет" to "Salom", "RU->UZ:здравствуйте" to "Assalomu alaykum",
            "RU->UZ:как дела" to "Ishlaringiz qalay", "RU->UZ:спасибо" to "Rahmat",
            "RU->UZ:я" to "men", "RU->UZ:вы" to "siz", "RU->UZ:помощь" to "yordam",
            "RU->UZ:книга" to "kitob", "RU->UZ:текст" to "matn", "RU->UZ:сегодня" to "bugun",
            "EN->RU:hello" to "привет", "EN->RU:thank you" to "спасибо", "EN->RU:help" to "помощь",
            "RU->EN:привет" to "hello", "RU->EN:спасибо" to "thank you", "RU->EN:помощь" to "help"
        )

        val norm = clean.lowercase(Locale.ROOT)
            .replace(Regex("[.,!?;:\"'()\\[\\]]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        dict["$mode:$norm"]?.let { return it }

        val words = norm.split(" ").filter { it.isNotBlank() }
        if (words.isEmpty()) return clean
        return words.joinToString(" ") { w -> dict["$mode:$w"] ?: w }
    
    fun runCommand(rawInput: String): String {
        val input = rawInput.trim()
        if (input.isEmpty()) return "Bo'sh buyruq kiritildi."

        val lower = input.lowercase(Locale.ROOT)
        val s = readState()
        var hunger = s.optInt("hunger", 85)
        var mood = s.optString("mood", "xursand")
        var currentOutfit = s.optString("currentOutfit", "Oq-oltin libos")
        val outfits = getOutfits().toMutableList()
        val notes = getNotes().toMutableList()
        val links = getLinks().toMutableList()
        var langMode = getLangMode()

        val reply = when {
            lower == "til" || lower.startsWith("til:") -> {
                langMode = cycleLangMode()
                "Tarjima yo'nalishi $langMode etib belgilandi."
            }
            lower.startsWith("tarjima:") -> {
                val target = input.substringAfter(":").trim()
                val tr = translateOffline(target, langMode)
                "[$langMode] $tr"
            }
            lower.startsWith("havola:") || lower.startsWith("link:") -> {
                val link = input.substringAfter(":").trim()
                if (link.isEmpty()) "Saqlash uchun havola kiriting."
                else {
                    links.add(0, "[${nowStamp()}] $link")
                    "Havola saqlandi: $link"
                }
            }
            lower.startsWith("kiyim:") || lower.startsWith("kiym:") -> {
                val item = input.substringAfter(":").trim()
                if (item.isEmpty()) "Libos nomini yozing."
                else {
                    if (!outfits.contains(item)) outfits.add(item)
                    currentOutfit = item
                    mood = "xursand"
                    "Siz uchun \"$item\" libosini kiydim."
                }
            }
            lower.startsWith("ovqat:") || lower == "ovqat" -> {
                val arg = if (lower.contains(":")) input.substringAfter(":").trim() else "20"
                val addVal = arg.toIntOrNull() ?: 20
                hunger = (hunger + addVal).coerceIn(0, 100)
                mood = if (hunger >= 70) "xursand" else "e'tiborli"
                "Quvvatingiz $hunger% bo'ldi. Sizga yordam berishga tayyorman!"
            }
            lower.contains("http://") || lower.contains("https://") || lower.contains("t.me/") || lower.contains("youtu") -> {
                links.add(0, "[${nowStamp()}] $input")
                "Havola saqlandi: $input"
            }
            else -> {
                notes.add(0, "[${nowStamp()}] $input")
                "Kunlik yozuvga saqladim: \"$input\". Sizga yana qanday yordam bera olaman?"
            }
        }

        saveState(
            hunger = hunger,
            mood = mood,
            currentOutfit = currentOutfit,
            outfits = outfits,
            notes = notes.take(80),
            links = links.take(60),
            avatarPath = getAvatarPath(),
            lastMessage = reply,
            langMode = langMode
        )
        return reply
    }
}
