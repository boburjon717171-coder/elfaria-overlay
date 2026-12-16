package com.elfaria.app

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ElfariaStateStore(context: Context) {
    private val prefs = context.getSharedPreferences("elfaria_store", Context.MODE_PRIVATE)

    fun getOutfits(): List<String> {
        val raw = prefs.getString("outfits_list", null)
        if (raw.isNullOrBlank()) {
            val defaults = listOf("Oq-oltin libos", "Kundalik libos", "Tungi pijama")
            saveOutfits(defaults)
            return defaults
        }
        return raw.split("||").map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun saveOutfits(list: List<String>) {
        prefs.edit().putString("outfits_list", list.distinct().joinToString("||")).apply()
    }

    fun addOutfit(name: String): String {
        val clean = name.trim()
        if (clean.isEmpty()) return "Kiyim nomi bo'sh bo'lmasligi kerak."
        val updated = getOutfits().toMutableList()
        if (!updated.contains(clean)) {
            updated.add(clean)
            saveOutfits(updated)
        }
        setCurrentOutfit(clean)
        return "Garderobga '$clean' qo'shildi va kiyildi."
    }

    fun getCurrentOutfit(): String {
        val outfits = getOutfits()
        val saved = prefs.getString("current_outfit", null)
        return if (!saved.isNullOrBlank() && outfits.contains(saved)) saved else outfits.first()
    }

    fun setCurrentOutfit(outfit: String) {
        prefs.edit().putString("current_outfit", outfit).apply()
    }

    fun cycleOutfit(): String {
        val outfits = getOutfits()
        val idx = outfits.indexOf(getCurrentOutfit())
        val next = outfits[(idx + 1) % outfits.size]
        setCurrentOutfit(next)
        return next
    }

    fun getHunger(): Int = prefs.getInt("hunger", 85).coerceIn(0, 100)

    fun setHunger(value: Int) {
        prefs.edit().putInt("hunger", value.coerceIn(0, 100)).apply()
    }

    fun feed(amount: Int = 30): String {
        val next = (getHunger() + amount).coerceIn(0, 100)
        setHunger(next)
        setEmotion("xursand")
        return "Rahmat, jigar! Qornim to'ydi. Quvvat: $next%"
    }

    fun tickHungerAndTime(): String {
        val current = getHunger()
        val next = (current - 5).coerceIn(0, 100)
        setHunger(next)

        val hour = SimpleDateFormat("HH", Locale.getDefault()).format(Date()).toIntOrNull() ?: 12
        val autoOutfit = when {
            hour >= 22 || hour < 6 -> "Tungi pijama"
            hour in 6..11 -> "Kundalik libos"
            else -> getCurrentOutfit()
        }
        if (getOutfits().contains(autoOutfit) && prefs.getBoolean("auto_outfit", true)) {
            setCurrentOutfit(autoOutfit)
        }

        return when {
            next <= 25 -> {
                setEmotion("och")
                "Qornim ochib ketdi-ku... Biror nima yeb olaylikmi?"
            }
            next <= 50 -> {
                setEmotion("o'ychan")
                "Qalaysan? Kuning qanday o'tyapti? Biroz quvvatim kamayibdi."
            }
            else -> {
                setEmotion("xursand")
                val phrases = listOf(
                    "Qalaysan? Bugun kuning qanday o'tyapti?",
                    "Men shu yerdaman, xohlagan paytingda yozib qo'yaver.",
                    "Yangi g'oya yoki eslatma bormi? Tezda saqlab qo'yaman!",
                    "Ekranda yurib, seni kuzatib turibman ✨"
                )
                phrases[hour % phrases.size]
            }
        }
    }

    fun getEmotion(): String = prefs.getString("emotion", "xursand") ?: "xursand"

    fun setEmotion(emotion: String) {
        prefs.edit().putString("emotion", emotion.trim().lowercase(Locale.getDefault())).apply()
    }

    fun emotionEmoji(): String = when (getEmotion()) {
        "och" -> "🥺"
        "o'ychan" -> "🤔"
        "charchagan" -> "😴"
        "araz" -> "😤"
        else -> "✨"
    }

    fun addNote(note: String): String {
        val clean = note.trim()
        if (clean.isEmpty()) return "Saqlash uchun matn yozilmadi."
        val stamp = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date())
        val entry = "[$stamp] $clean"
        val existing = getNotes().toMutableList()
        existing.add(0, entry)
        val trimmed = existing.take(200)
        prefs.edit().putString("notes_list", trimmed.joinToString("||")).apply()
        return "Xotiraga saqlandi: $clean"
    }

    fun getNotes(): List<String> {
        val raw = prefs.getString("notes_list", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split("||").filter { it.isNotBlank() }
    }

    fun runCommand(input: String): String {
        val cmd = input.trim()
        if (cmd.isEmpty()) return "Buyruq kiritilmadi."
        val lower = cmd.lowercase(Locale.getDefault())

        return when {
            lower.startsWith("kiyim qo'sh:") || lower.startsWith("kiyim qosh:") -> {
                val name = cmd.substringAfter(":").trim()
                addOutfit(name)
            }
            lower.startsWith("kiyim:") -> {
                val name = cmd.substringAfter(":").trim()
                if (getOutfits().contains(name)) {
                    setCurrentOutfit(name)
                    "Kiyim '$name' ga almashtirildi."
                } else {
                    "Bunday kiyim topilmadi. Avval 'kiyim qo'sh: $name' deb qo'shing."
                }
            }
            lower == "kiyim" || lower == "kiyim almashtir" -> {
                val next = cycleOutfit()
                "Kiyim almashtirildi: $next"
            }
            lower == "ovqat" || lower == "ovqatlantir" -> feed(35)
            lower.startsWith("kayfiyat:") -> {
                val em = cmd.substringAfter(":").trim()
                setEmotion(em)
                "Kayfiyat o'zgartirildi: ${getEmotion()} ${emotionEmoji()}"
            }
            lower.startsWith("saqla:") -> {
                val text = cmd.substringAfter(":").trim()
                addNote(text)
            }
            lower == "holat" -> {
                "Ismi: Elfaria | Kiyim: ${getCurrentOutfit()} | Quvvat: ${getHunger()}% | Kayfiyat: ${getEmotion()} ${emotionEmoji()} | Qaydlar: ${getNotes().size} ta"
            }
            else -> {
                addNote(cmd)
            }
        }
    }
}
