package com.ulfa.outfitku.domain

import com.ulfa.outfitku.data.local.entity.Clothing
import kotlin.math.min
import kotlin.random.Random

/*
    FILE: OutfitGenerator.kt
    FUNGSI: Mesin peracik outfit berbasis aturan (rule-based) yang menganalisis
    kecocokan acara, harmoni warna, keseimbangan pemakaian, serta mendukung
    Item Utama (anchor) maupun kombinasi Dress atau Atasan + Bawahan.
*/
data class StylingGuide(
    val whyItWorks: String,
    val howToWear: String,
    val mirrorCheck: String
)

data class OutfitResult(
    val items: List<Clothing>,
    val occasion: String,
    val reason: String,
    val guide: StylingGuide,
    val score: Int
)

class OutfitGenerator(private val random: Random = Random.Default) {

    fun generate(
        wardrobe: List<Clothing>,
        occasion: String,
        anchorItem: Clothing? = null,
        avoidIds: Set<Long> = emptySet(),
        now: Long = System.currentTimeMillis()
    ): OutfitResult? {
        if (wardrobe.isEmpty()) return null

        val occasionCandidates = wardrobe.filter { matchesOccasion(it, occasion) }
        val pool = if (occasionCandidates.isNotEmpty()) occasionCandidates else wardrobe

        val anchor = anchorItem?.let { item ->
            wardrobe.firstOrNull { it.id == item.id } ?: item
        }

        val tops = pool.filter { it.category == "TOP" }.ifEmpty { wardrobe.filter { it.category == "TOP" } }
        val bottoms = pool.filter { it.category == "BOTTOM" }.ifEmpty { wardrobe.filter { it.category == "BOTTOM" } }
        val dresses = pool.filter { it.category == "DRESS" }.ifEmpty { wardrobe.filter { it.category == "DRESS" } }
        val outers = pool.filter { it.category == "OUTERWEAR" }.ifEmpty { wardrobe.filter { it.category == "OUTERWEAR" } }
        val shoes = pool.filter { it.category == "SHOES" }.ifEmpty { wardrobe.filter { it.category == "SHOES" } }
        val accessories = pool.filter { it.category == "ACCESSORY" }.ifEmpty { wardrobe.filter { it.category == "ACCESSORY" } }

        val canUseTwoPiece = tops.isNotEmpty() && bottoms.isNotEmpty()
        val canUseDress = dresses.isNotEmpty()

        // Validasi apakah anchor bisa dipadukan
        if (anchor?.category == "DRESS") {
            return buildSingleResult(
                items = listOfNotNull(
                    anchor,
                    pickBestPartner(anchor, outers, occasion, now, optionalChance = 0.5f),
                    pickBestPartner(anchor, shoes, occasion, now, optionalChance = 0.85f),
                    pickBestPartner(anchor, accessories, occasion, now, optionalChance = 0.55f)
                ),
                occasion = occasion,
                now = now,
                usedFallbackOccasion = occasionCandidates.isEmpty()
            )
        }

        if (!canUseTwoPiece && !canUseDress) return null

        val scoredResults = mutableListOf<OutfitResult>()
        val iterations = 160

        repeat(iterations) {
            val useDressMode = when {
                anchor != null && (anchor.category == "TOP" || anchor.category == "BOTTOM") -> false
                canUseDress && !canUseTwoPiece -> true
                canUseDress && canUseTwoPiece -> random.nextFloat() < 0.25f
                else -> false
            }

            val selectedItems = if (useDressMode) {
                val dress = dresses.random(random)
                val outer = if (outers.isNotEmpty() && random.nextFloat() < 0.45f) {
                    if (anchor?.category == "OUTERWEAR") anchor else outers.random(random)
                } else if (anchor?.category == "OUTERWEAR") anchor else null
                val shoe = if (shoes.isNotEmpty() && random.nextFloat() < 0.8f) {
                    if (anchor?.category == "SHOES") anchor else shoes.random(random)
                } else if (anchor?.category == "SHOES") anchor else null
                val acc = if (accessories.isNotEmpty() && random.nextFloat() < 0.5f) {
                    if (anchor?.category == "ACCESSORY") anchor else accessories.random(random)
                } else if (anchor?.category == "ACCESSORY") anchor else null
                listOfNotNull(dress, outer, shoe, acc)
            } else {
                val top = if (anchor?.category == "TOP") anchor else tops.random(random)
                val bottom = if (anchor?.category == "BOTTOM") anchor else bottoms.random(random)
                val outer = when {
                    anchor?.category == "OUTERWEAR" -> anchor
                    outers.isNotEmpty() && (occasion in listOf("Kerja", "Formal", "Kampus") || random.nextFloat() < 0.35f) -> outers.random(random)
                    else -> null
                }
                val shoe = when {
                    anchor?.category == "SHOES" -> anchor
                    shoes.isNotEmpty() -> shoes.random(random)
                    else -> null
                }
                val acc = when {
                    anchor?.category == "ACCESSORY" -> anchor
                    accessories.isNotEmpty() && random.nextFloat() < 0.45f -> accessories.random(random)
                    else -> null
                }
                listOfNotNull(top, bottom, outer, shoe, acc)
            }

            if (anchor != null && selectedItems.none { it.id == anchor.id }) {
                return@repeat
            }

            val result = scoreItems(
                items = selectedItems,
                occasion = occasion,
                avoidIds = avoidIds,
                now = now,
                usedFallbackOccasion = occasionCandidates.isEmpty()
            )
            scoredResults.add(result)
        }

        if (scoredResults.isEmpty()) return null

        val sorted = scoredResults
            .distinctBy { res -> res.items.map { it.id }.sorted() }
            .sortedByDescending { it.score }

        val topPoolSize = min(3, sorted.size)
        return sorted[random.nextInt(topPoolSize)]
    }

    private fun pickBestPartner(
        base: Clothing,
        candidates: List<Clothing>,
        occasion: String,
        now: Long,
        optionalChance: Float
    ): Clothing? {
        if (candidates.isEmpty() || random.nextFloat() > optionalChance) return null
        val baseColor = ColorUtils.parseHexColor(base.colorHex)
        return candidates.maxByOrNull { item ->
            var s = ColorUtils.harmonyScore(baseColor, ColorUtils.parseHexColor(item.colorHex)) * 4
            if (matchesOccasion(item, occasion)) s += 5
            val idleDays = item.lastWornAt?.let { ((now - it) / 86_400_000L).toInt() } ?: 20
            s += min(idleDays, 20) / 4
            s + random.nextInt(3)
        }
    }

    private fun buildSingleResult(
        items: List<Clothing>,
        occasion: String,
        now: Long,
        usedFallbackOccasion: Boolean
    ): OutfitResult {
        return scoreItems(items, occasion, emptySet(), now, usedFallbackOccasion)
    }

    fun buildManualResult(
        items: List<Clothing>,
        occasion: String = "Manual"
    ): OutfitResult {
        return scoreItems(items, occasion, emptySet(), System.currentTimeMillis(), false)
    }

    private fun scoreItems(
        items: List<Clothing>,
        occasion: String,
        avoidIds: Set<Long>,
        now: Long,
        usedFallbackOccasion: Boolean
    ): OutfitResult {
        var score = 0
        val primary = items.firstOrNull()
        val secondary = items.getOrNull(1)

        if (primary != null && secondary != null) {
            val c1 = ColorUtils.parseHexColor(primary.colorHex)
            val c2 = ColorUtils.parseHexColor(secondary.colorHex)
            score += ColorUtils.harmonyScore(c1, c2) * 12
        }

        // Harmoni item tambahan terhadap item utama
        for (i in 2 until items.size) {
            if (primary != null) {
                score += ColorUtils.harmonyScore(
                    ColorUtils.parseHexColor(primary.colorHex),
                    ColorUtils.parseHexColor(items[i].colorHex)
                ) * 4
            }
        }

        // Kecocokan acara, item menganggur, favorit, penalti pengulangan
        items.forEach { item ->
            if (matchesOccasion(item, occasion)) score += 10
            val idleDays = item.lastWornAt?.let { maxOf(0L, (now - it) / 86_400_000L).toInt() } ?: 30
            score += min(idleDays, 30) / 3
            if (item.isFavorite) score += 3
            if (item.id in avoidIds) score -= 18
        }

        val reason = buildReason(items, occasion, usedFallbackOccasion)
        val guide = buildStylingGuide(items, occasion)

        return OutfitResult(
            items = items,
            occasion = occasion,
            reason = reason,
            guide = guide,
            score = score
        )
    }

    private fun matchesOccasion(clothing: Clothing, occasion: String): Boolean {
        if (occasion.equals("Manual", ignoreCase = true)) return true
        val tags = clothing.occasions.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (tags.isEmpty()) return false
        val target = occasion.trim().lowercase()
        if (target in tags) return true
        // Anggap "Kasual" dan "Santai" saling cocok
        if ((target == "kasual" || target == "santai") && ("kasual" in tags || "santai" in tags)) {
            return true
        }
        return false
    }

    private fun buildReason(
        items: List<Clothing>,
        occasion: String,
        usedFallback: Boolean
    ): String {
        val topOrDress = items.firstOrNull { it.category == "TOP" || it.category == "DRESS" } ?: items.first()
        val bottom = items.firstOrNull { it.category == "BOTTOM" }
        val outer = items.firstOrNull { it.category == "OUTERWEAR" }

        val hasNeutral = items.any {
            ColorUtils.isNeutralName(it.colorName) || ColorUtils.isNeutral(ColorUtils.parseHexColor(it.colorHex))
        }

        val pairText = if (bottom != null) {
            "${topOrDress.name} (${topOrDress.colorName}) dengan ${bottom.name} (${bottom.colorName})"
        } else {
            "${topOrDress.name} (${topOrDress.colorName})"
        }

        val outerSuffix = if (outer != null) " dan dilapisi ${outer.name}" else ""
        val harmonyNote = if (hasNeutral) {
            "Perpaduan warna netralnya aman, rapi, dan nyaman dipandang untuk $occasion."
        } else {
            "Kontras warnanya memberi karakter segar yang serasi untuk $occasion."
        }
        val fallbackNote = if (usedFallback) " (Dipilih dari koleksi umum lemarimu agar tetap bervariasi.)" else ""

        return "$pairText$outerSuffix. $harmonyNote$fallbackNote"
    }

    private fun buildStylingGuide(items: List<Clothing>, occasion: String): StylingGuide {
        val main = items.first()
        val bottom = items.firstOrNull { it.category == "BOTTOM" }
        val outer = items.firstOrNull { it.category == "OUTERWEAR" }
        val shoes = items.firstOrNull { it.category == "SHOES" }

        val why = if (bottom != null) {
            "Warna ${main.colorName.lowercase()} pada ${main.name} diseimbangkan oleh ${bottom.colorName.lowercase()} dari ${bottom.name}, menghasilkan proporsi visual yang bersih untuk suasana $occasion."
        } else {
            "${main.name} bernuansa ${main.colorName.lowercase()} menjadi pusat perhatian utama tanpa terlihat berlebihan."
        }

        val how = buildString {
            when (occasion) {
                "Kerja", "Formal" -> append("Rapikan bagian atasan atau masukkan sedikit ke garis pinggang agar siluet lebih tegas.")
                "Kencan" -> append("Biarkan jatuh bahan terlihat natural; gulung lengan secukupnya agar tampak effortless.")
                "Kampus" -> append("Padukan dengan gaya santai dan fungsional agar tetap nyaman dipakai seharian.")
                "Olahraga" -> append("Pastikan potongan pakaian memberi ruang gerak penuh dan menyerap keringat dengan baik.")
                else -> append("Kenakan dengan siluet rileks; jaga tampilan tetap ringan dan tidak bertumpuk.")
            }
            if (outer != null) append(" Tambahkan ${outer.name} sebagai lapisan luar untuk dimensi gaya.")
            if (shoes != null) append(" Lengkapi pijakan dengan ${shoes.name}.")
        }

        val mirrorCheck = "Cek cermin: pastikan maksimal 1 warna aksen menonjol, panjang bawahan proporsional dengan alas kaki, dan bahan terasa nyaman dipakai."

        return StylingGuide(whyItWorks = why, howToWear = how, mirrorCheck = mirrorCheck)
    }
}
