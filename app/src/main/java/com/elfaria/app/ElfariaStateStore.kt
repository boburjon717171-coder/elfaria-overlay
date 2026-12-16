package com.elfaria.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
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
        "Matndan nusxa olish va o'zbekcha, ruscha, inglizcha oflayn tarjima qo'shildi."
    )

    init {
        if (!prefs.contains("state_json")) {
            saveState(
                hunger = 85,
                mood = "xursand",
                currentOutfit = defaultOutfits.first(),
                outfits = defaultOutfits,
                notes = defaultNotes,
                lastMessage = "Assalomu alaykum! Bugun sizga qanday yordam bera olaman?",
                langMode = "UZ->EN"
            )
        }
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
        lastMessage: String,
        langMode: String
    ) {
        val obj = JSONObject()
        obj.put("hunger", hunger.coerceIn(0, 100))
        obj.put("mood", mood)
        obj.put("currentOutfit", currentOutfit)
        obj.put("outfits", JSONArray(outfits))
        obj.put("notes", JSONArray(notes))
        obj.put("lastMessage", lastMessage)
        obj.put("langMode", langMode)
        prefs.edit().putString("state_json", obj.toString()).apply()
    }

    fun getHunger(): Int = readState().optInt("hunger", 85)

    fun getMood(): String = readState().optString("mood", "xursand")

    fun getCurrentOutfit(): String = readState().optString("currentOutfit", "Oq-oltin libos")

    fun getLastMessage(): String =
        readState().optString("lastMessage", "Assalomu alaykum! Bugun sizga qanday yordam bera olaman?")

    fun setLastMessage(msg: String) {
        val s = readState()
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = s.optString("currentOutfit", "Oq-oltin libos"),
            outfits = getOutfits(),
            notes = getNotes(),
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
            currentOutfit = s.optString("currentOutfit", "Oq-oltin libos"),
            outfits = getOutfits(),
            notes = getNotes(),
            lastMessage = "Tarjima yo'nalishi: $next",
            langMode = next
        )
        return next
    }

    fun getOutfits(): List<String> {
        val arr = readState().optJSONArray("outfits") ?: return defaultOutfits
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            list.add(arr.optString(i))
        }
        return if (list.isEmpty()) defaultOutfits else list
    }

    fun getNotes(): List<String> {
        val arr = readState().optJSONArray("notes") ?: return defaultNotes
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            list.add(arr.optString(i))
        }
        return list
    }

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
            lastMessage = msg,
            langMode = getLangMode()
        )
        return next
    }

    fun addNote(note: String): String {
        val s = readState()
        val notes = getNotes().toMutableList()
        notes.add(0, note)
        saveState(
            hunger = s.optInt("hunger", 85),
            mood = s.optString("mood", "xursand"),
            currentOutfit = getCurrentOutfit(),
            outfits = getOutfits(),
            notes = notes.take(50),
            lastMessage = "Yozuv saqlandi: $note",
            langMode = getLangMode()
        )
        return "Yozuv saqlandi: $note"
    }

    fun translateOffline(text: String, mode: String = getLangMode()): String {
        val clean = text.trim()
        if (clean.isEmpty()) return "Tarjima qilish uchun matn kiriting yoki nusxa oling."

        val phraseMap = mapOf(
            "UZ->EN:salom" to "Hello!",
            "UZ->EN:assalomu alaykum" to "Peace be upon you! Hello!",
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
            "UZ->RU:salom" to "Привет! Здравствуйте!",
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
            return "[$mode] $exact"
        }

        val tokens = normalized.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return "Matn topilmadi."

        val translatedTokens = tokens.map { tok ->
            wordMap["$mode:$tok"] ?: tok
        }
        val knownCount = tokens.count { tok -> wordMap.containsKey("$mode:$tok") }
        val resultText = translatedTokens.joinToString(" ")

        return if (knownCount > 0) {
            "[$mode] $resultText ($knownCount/${tokens.size} so'z oflayn lug'atdan)"
        } else {
            "[$mode] \"$clean\" uchun oflayn lug'atda yangi so'zlar bor."
        }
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
                translateOffline(target, langMode)
            }
            lower.startsWith("kiyim qo'sh:") || lower.startsWith("kiym qo'sh:") -> {
                val item = input.substringAfter(":").trim()
                if (item.isEmpty()) "Kiyim nomini yozing."
                else {
                    if (!outfits.contains(item)) outfits.add(item)
                    currentOutfit = item
                    mood = "xursand"
                    "Yangi libos qo'shildi va kiydim: $item"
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
            lower.startsWith("saqla:") || lower.startsWith("qayd:") -> {
                val note = input.substringAfter(":").trim()
                if (note.isEmpty()) "Saqlash uchun matn yozing."
                else {
                    notes.add(0, note)
                    "Yozuv saqlandi: $note"
                }
            }
            lower == "holat" || lower == "status" -> {
                "Elfaria | Libos: $currentOutfit | Quvvat: $hunger% | Kayfiyat: $mood | Tarjima: $langMode"
            }
            else -> {
                notes.add(0, input)
                "Xabaringizni oldim: \"$input\". Sizga qanday yordam bera olaman?"
            }
        }

        saveState(
            hunger = hunger,
            mood = mood,
            currentOutfit = currentOutfit,
            outfits = outfits,
            notes = notes.take(50),
            lastMessage = reply,
            langMode = langMode
        )
        return reply
    }
}
