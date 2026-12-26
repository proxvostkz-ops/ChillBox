package com.chill.box.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfanityFilterTest {

    @Test
    fun blocksRussianEnglishTranslitAndLeetspeak() {
        val bad = listOf(
            "хуй", "ХУЙНЯ", "х.у.й", "х у й", "пизда", "Блядь", "ебать", "сука",
            "пидор", "мудак", "гандон", "шлюха", "долбоеб", "ублюдок", "тварь",
            "huy", "pizda", "blyat", "suka", "pidor", "mudak", "gandon", "ebat", "nahuy",
            "fuck", "F U C K", "f.u.c.k", "f4ck", "sh1t", "b1tch", "asshole", "cunt",
            "motherfucker", "whore", "nigger", "faggot", "hitler", "nazi",
            "факинг", "битч", "ниггер", "гитлер", "блллять", "fuuuuck"
        )
        for (sample in bad) {
            assertTrue("Expected blocked: $sample", ProfanityFilter.containsProfanity(sample))
            assertEquals(
                "Expected PROFANITY error for: $sample",
                ProfanityFilter.NameValidationError.PROFANITY,
                ProfanityFilter.validateCityName(sample)
            )
        }
    }

    @Test
    fun allowsNormalRussianKazakhAndEnglishCityNames() {
        val good = listOf(
            "ChillTown", "Алматы", "Караганда", "Корабельный", "Лебединое озеро",
            "Хлебный край", "Зелёный квартал", "Небесный город", "Солнечный берег",
            "Classic City", "Glassworks", "Green Grass", "Sweet Honey", "Titan Valley",
            "Астана-Сити", "Саяхат", "Каменское плато", "Bakery Bay"
        )
        for (sample in good) {
            assertFalse("False positive on: $sample", ProfanityFilter.containsProfanity(sample))
            assertEquals(
                "Expected NONE for: $sample",
                ProfanityFilter.NameValidationError.NONE,
                ProfanityFilter.validateCityName(sample)
            )
        }
        assertEquals(ProfanityFilter.NameValidationError.NONE, ProfanityFilter.validatePlayerName("Fox_Almaty"))
        assertEquals(ProfanityFilter.NameValidationError.PROFANITY, ProfanityFilter.validatePlayerName("blyat_123"))
        assertEquals(ProfanityFilter.NameValidationError.PROFANITY, ProfanityFilter.validatePlayerName("хуйня"))
        assertEquals(ProfanityFilter.NameValidationError.TOO_SHORT, ProfanityFilter.validatePlayerName("A"))
    }
}
