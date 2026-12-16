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
