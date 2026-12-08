package com.ulfa.outfitku

import com.ulfa.outfitku.data.local.entity.Clothing
import com.ulfa.outfitku.domain.ColorUtils
import com.ulfa.outfitku.domain.OutfitGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class OutfitGeneratorTest {

    private fun sampleItem(
        id: Long,
        name: String,
        category: String,
        hex: String,
        colorName: String,
        occasions: String
    ) = Clothing(
        id = id,
        userId = "u1",
        name = name,
        category = category,
        colorHex = hex,
        colorName = colorName,
        fabric = "Katun",
        occasions = occasions,
        photoPath = "/tmp/$id.jpg"
    )

    @Test
    fun neutralAndAccentColorsHaveMaxHarmony() {
        val white = ColorUtils.parseHexColor("#F7F5F0")
        val navy = ColorUtils.parseHexColor("#1F2B44")
        val red = ColorUtils.parseHexColor("#B83A32")

        assertTrue(ColorUtils.isNeutral(white))
        assertEquals(3, ColorUtils.harmonyScore(white, red))
        assertEquals(3, ColorUtils.harmonyScore(navy, red))
    }

    @Test
    fun generatorReturnsNullWhenMissingRequiredCategories() {
        val generator = OutfitGenerator(Random(42))
        val onlyTops = listOf(
            sampleItem(1, "Kemeja Putih", "TOP", "#F7F5F0", "Putih", "Kasual,Kerja")
        )
        assertNull(generator.generate(onlyTops, "Kasual"))
    }

    @Test
    fun generatorSupportsTwoPieceAndMapsSantaiToKasual() {
        val generator = OutfitGenerator(Random(42))
        val closet = listOf(
            sampleItem(1, "Kaos Krem", "TOP", "#E6D7BE", "Krem", "Santai"),
            sampleItem(2, "Celana Chino", "BOTTOM", "#1F2B44", "Navy", "Kasual,Kerja"),
            sampleItem(3, "Sneakers Putih", "SHOES", "#F7F5F0", "Putih", "Kasual")
        )
        val result = generator.generate(closet, "Kasual")
        assertNotNull(result)
        assertTrue(result!!.items.any { it.category == "TOP" })
        assertTrue(result.items.any { it.category == "BOTTOM" })
    }

    @Test
    fun generatorSupportsDressAndAnchorItem() {
        val generator = OutfitGenerator(Random(7))
        val anchor = sampleItem(10, "Midi Dress Krem", "DRESS", "#E6D7BE", "Krem", "Kencan,Formal")
        val shoes = sampleItem(11, "Heels Hitam", "SHOES", "#1E1B18", "Hitam", "Kencan,Formal")

        val result = generator.generate(listOf(anchor, shoes), "Kencan", anchorItem = anchor)
        assertNotNull(result)
        assertTrue(result!!.items.any { it.id == 10L })
    }
}
