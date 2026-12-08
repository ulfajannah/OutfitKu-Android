package com.ulfa.outfitku.ui.buat

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.doOnNextLayout
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.ulfa.outfitku.R
import com.ulfa.outfitku.data.local.entity.Clothing
import com.ulfa.outfitku.data.local.entity.outfit.Outfit
import com.ulfa.outfitku.data.local.repository.ClothingRepository
import com.ulfa.outfitku.data.local.repository.OutfitRepository
import com.ulfa.outfitku.databinding.FragmentBuatBinding
import com.ulfa.outfitku.domain.ColorUtils
import kotlinx.coroutines.launch

/*
    FILE: BuatFragment.kt (FINAL - bersih, tanpa duplikat)
    FUNGSI: Otak Generator Outfit dengan logika kombinatorik + skor realita fashion.

    FITUR:
    1. Sinonim acara (Kasual=Santai=Kampus, dst.)
    2. Fallback ke koleksi umum jika tidak ada yang cocok acara
    3. Bug HIJAB diperbaiki (cek ACCESSORY + nama mengandung "hijab")
    4. Auto-scroll konsisten ke hasil (pakai doOnNextLayout)
    5. Skor realita fashion (0-99) dengan HSL granular, bukan nama warna
    6. Footer urutan filter (Sangat Cocok / Cocok / Cukup / Kurang Cocok)
    7. PERBAIKAN: Skor dasar (30.0) dan bonus dari skorJumlahWarna.
    8. PERBAIKAN: Alasan (buatAlasan) dinamis berdasarkan skor dan warna netral.
    9. PERBAIKAN: Cek kategori kosong memakai daftarPakaian secara keseluruhan agar tidak false alarm.
*/
class BuatFragment : Fragment() {

    private var _binding: FragmentBuatBinding? = null
    private val binding get() = _binding!!

    private lateinit var clothingRepo: ClothingRepository
    private lateinit var outfitRepo: OutfitRepository
    private var userId: String = ""
    private var daftarPakaian: List<Clothing> = emptyList()

    private lateinit var adapter: KombinasiAdapter

    private var semuaKombinasi: List<Kombinasi> = emptyList()
    private var filterKategori: String = "Semua"
    private var pakaiFallback = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBuatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        clothingRepo = ClothingRepository.dapatkan(requireContext())
        outfitRepo = OutfitRepository.dapatkan(requireContext())

        adapter = KombinasiAdapter(
            onKlikPakai = { kombinasi -> pakaiKombinasi(kombinasi) },
            onKlikSimpan = { kombinasi -> simpanKombinasi(kombinasi) }
        )
        binding.rvKombinasi.layoutManager = LinearLayoutManager(requireContext())
        binding.rvKombinasi.adapter = adapter

        muatDataPakaian()

        binding.btnGenerate.setOnClickListener { racikOutfit() }

        binding.chipGroupUrutan.setOnCheckedStateChangeListener { _, idTerpilih ->
            if (idTerpilih.isEmpty()) return@setOnCheckedStateChangeListener
            val chip = binding.root.findViewById<Chip>(idTerpilih.first())
            filterKategori = chip.text.toString()
            tampilkanHasilDenganFilter()
        }
    }

    private fun muatDataPakaian() {
        viewLifecycleOwner.lifecycleScope.launch {
            clothingRepo.ambilSemua(userId).collect { daftar ->
                daftarPakaian = daftar
            }
        }
    }

    private fun getAcaraTerpilih(): String {
        val selectedId = binding.chipGroupAcara.checkedChipId
        val chip = binding.root.findViewById<Chip>(selectedId)
        return chip?.text?.toString() ?: "Kasual"
    }

    private fun getModeTerpilih(): Int {
        return binding.radioGroupMode.checkedRadioButtonId
    }

    private fun cocokAcara(p: Clothing, acara: String): Boolean {
        val tags = p.occasions.split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
        if (tags.isEmpty()) return true

        val target = acara.trim().lowercase()
        if (target in tags) return true

        val sinonim = mapOf(
            "kasual" to setOf("santai", "kasual", "kampus"),
            "santai" to setOf("santai", "kasual", "kampus"),
            "kampus" to setOf("kampus", "santai", "kasual"),
            "kencan" to setOf("formal", "kencan", "kerja"),
            "kerja" to setOf("formal", "kerja", "kencan"),
            "formal" to setOf("kerja", "formal", "kencan"),
            "olahraga" to setOf("olahraga", "sport")
        )
        val kelompok = sinonim[target] ?: setOf(target)
        return tags.any { it in kelompok }
    }

    private fun adaUntukKategori(kandidat: List<Clothing>, kategori: String): Boolean {
        return if (kategori == "HIJAB") {
            kandidat.any {
                it.category == "ACCESSORY" && it.name.lowercase().contains("hijab")
            }
        } else {
            kandidat.any { it.category == kategori }
        }
    }

    private fun racikOutfit() {
        val acara = getAcaraTerpilih()
        val mode = getModeTerpilih()
        val kategoriDibutuhkan = kategoriUntukMode(mode)

        // 1. Filter acara dengan sinonim
        val kandidatAcara = daftarPakaian.filter { cocokAcara(it, acara) }

        // 2. Fallback ke koleksi umum jika tidak ada yang cocok acara
        pakaiFallback = kandidatAcara.isEmpty()
        val kandidat = if (pakaiFallback) daftarPakaian else kandidatAcara

        // 3. Cek kategori yang dibutuhkan (A4: pakai daftarPakaian agar pesan tidak bohong)
        val kategoriKosong = kategoriDibutuhkan.filter { !adaUntukKategori(daftarPakaian, it) }

        if (kategoriKosong.isNotEmpty()) {
            val nama = kategoriKosong.joinToString(", ") { namaKategori(it) }
            val pesan = "Lemari kamu belum punya $nama.\n\n" +
                    "Tambahkan minimal 1 pakaian kategori tersebut dulu ya!"
            binding.layoutKosong.visibility = View.VISIBLE
            binding.tvKosongPesan.text = pesan
            binding.rvKombinasi.visibility = View.GONE
            binding.tvInfoKombinasi.visibility = View.GONE
            binding.tvLabelUrutan.visibility = View.GONE
            binding.chipGroupUrutan.visibility = View.GONE
            return
        }

        // 4. Generate kombinasi cartesian (pakai kandidat yang SAMA)
        semuaKombinasi = generateBerdasarkanMode(mode, kandidat, acara)

        // 5. FILTER: buang kombinasi yang item-nya tidak cocok acara (jika tidak fallback)
        if (!pakaiFallback) {
            semuaKombinasi = semuaKombinasi.filter { kombinasi ->
                kombinasi.items.all { cocokAcara(it, acara) }
            }
        }

        // 6. Cek apakah ada kombinasi yang valid
        if (semuaKombinasi.isEmpty()) {
            binding.layoutKosong.visibility = View.VISIBLE
            binding.tvKosongPesan.text =
                "Tidak ada kombinasi yang cocok untuk acara $acara.\n\nCoba pilih acara lain atau mode berbeda."
            binding.rvKombinasi.visibility = View.GONE
            binding.tvInfoKombinasi.visibility = View.GONE
            binding.tvLabelUrutan.visibility = View.GONE
            binding.chipGroupUrutan.visibility = View.GONE
            return
        }

        // 7. Urutkan skor tertinggi dulu
        semuaKombinasi = semuaKombinasi.sortedByDescending { it.skor }

        // 8. Reset filter footer ke Semua
        filterKategori = "Semua"
        binding.chipUrutanSemua.isChecked = true

        // 9. Tampilkan + auto scroll
        tampilkanHasilDenganFilter()
        autoScrollKeHasil()
    }

    private fun autoScrollKeHasil() {
        val sv = binding.root as? android.widget.ScrollView ?: return
        binding.rvKombinasi.doOnNextLayout {
            val offset = (resources.displayMetrics.density * 8).toInt()
            val target = (binding.rvKombinasi.top - offset).coerceAtLeast(0)
            sv.smoothScrollTo(0, target)
        }
    }

    private fun tampilkanHasilDenganFilter() {
        val hasil = when (filterKategori) {
            "Sangat Cocok" -> semuaKombinasi.filter { it.skor >= 80 }
            "Cocok" -> semuaKombinasi.filter { it.skor in 60..79 }
            "Cukup" -> semuaKombinasi.filter { it.skor in 40..59 }
            "Kurang Cocok" -> semuaKombinasi.filter { it.skor < 40 }
            else -> semuaKombinasi
        }

        if (hasil.isEmpty()) {
            binding.layoutKosong.visibility = View.VISIBLE
            binding.tvKosongPesan.text =
                "Tidak ada kombinasi dengan kategori $filterKategori"
            binding.rvKombinasi.visibility = View.GONE
            binding.chipGroupUrutan.visibility = View.VISIBLE
            binding.tvLabelUrutan.visibility = View.VISIBLE
        } else {
            binding.layoutKosong.visibility = View.GONE
            binding.rvKombinasi.visibility = View.VISIBLE
            binding.tvInfoKombinasi.visibility = View.VISIBLE
            binding.tvLabelUrutan.visibility = View.VISIBLE
            binding.chipGroupUrutan.visibility = View.VISIBLE

            val acara = getAcaraTerpilih()
            val catatan = if (pakaiFallback)
                " (dipilih dari koleksi umum lemarimu)"
            else ""
            binding.tvInfoKombinasi.text =
                "Ditemukan ${semuaKombinasi.size} kombinasi untuk acara $acara$catatan"

            adapter.submitList(hasil)
        }
    }

    private fun kategoriUntukMode(mode: Int): List<String> {
        return when (mode) {
            R.id.radio_atasan_bawahan -> listOf("TOP", "BOTTOM")
            R.id.radio_atasan_bawahan_sepatu -> listOf("TOP", "BOTTOM", "SHOES")
            R.id.radio_atasan_bawahan_outer -> listOf("TOP", "BOTTOM", "OUTERWEAR")
            R.id.radio_atasan_bawahan_sepatu_outer -> listOf("TOP", "BOTTOM", "SHOES", "OUTERWEAR")
            R.id.radio_atasan_bawahan_hijab -> listOf("TOP", "BOTTOM", "HIJAB")
            R.id.radio_atasan_bawahan_sepatu_hijab -> listOf("TOP", "BOTTOM", "SHOES", "HIJAB")
            R.id.radio_dress -> listOf("DRESS")
            R.id.radio_dress_sepatu -> listOf("DRESS", "SHOES")
            R.id.radio_dress_outer -> listOf("DRESS", "OUTERWEAR")
            else -> listOf("TOP", "BOTTOM")
        }
    }

    private fun namaKategori(kode: String): String = when (kode) {
        "TOP" -> "Atasan"
        "BOTTOM" -> "Bawahan"
        "SHOES" -> "Sepatu"
        "OUTERWEAR" -> "Outer"
        "HIJAB" -> "Hijab"
        "DRESS" -> "Dress"
        else -> kode
    }

    private fun generateBerdasarkanMode(
        mode: Int,
        kandidat: List<Clothing>,
        acara: String
    ): List<Kombinasi> {
        return when (mode) {
            R.id.radio_atasan_bawahan -> generateAtasanBawahan(kandidat, acara)
            R.id.radio_atasan_bawahan_sepatu -> generateAtasanBawahanSepatu(kandidat, acara)
            R.id.radio_atasan_bawahan_outer -> generateAtasanBawahanOuter(kandidat, acara)
            R.id.radio_atasan_bawahan_sepatu_outer -> generateAtasanBawahanSepatuOuter(kandidat, acara)
            R.id.radio_atasan_bawahan_hijab -> generateAtasanBawahanHijab(kandidat, acara)
            R.id.radio_atasan_bawahan_sepatu_hijab -> generateAtasanBawahanSepatuHijab(kandidat, acara)
            R.id.radio_dress -> generateDress(kandidat, acara)
            R.id.radio_dress_sepatu -> generateDressSepatu(kandidat, acara)
            R.id.radio_dress_outer -> generateDressOuter(kandidat, acara)
            else -> emptyList()
        }
    }

    private fun generateAtasanBawahan(kandidat: List<Clothing>, acara: String): List<Kombinasi> {
        val atasan = kandidat.filter { it.category == "TOP" }
        val bawahan = kandidat.filter { it.category == "BOTTOM" }
        val hasil = mutableListOf<Kombinasi>()
        for (a in atasan) for (b in bawahan) {
            val items = listOf(a, b)
            hasil.add(Kombinasi(items, hitungSkor(items, acara), buatAlasan(items, acara)))
        }
        return hasil
    }

    private fun generateAtasanBawahanSepatu(kandidat: List<Clothing>, acara: String): List<Kombinasi> {
        val atasan = kandidat.filter { it.category == "TOP" }
        val bawahan = kandidat.filter { it.category == "BOTTOM" }
        val sepatu = kandidat.filter { it.category == "SHOES" }
        val hasil = mutableListOf<Kombinasi>()
        for (a in atasan) for (b in bawahan) for (s in sepatu) {
            val items = listOf(a, b, s)
            hasil.add(Kombinasi(items, hitungSkor(items, acara), buatAlasan(items, acara)))
        }
        return hasil
    }

    private fun generateAtasanBawahanOuter(kandidat: List<Clothing>, acara: String): List<Kombinasi> {
        val atasan = kandidat.filter { it.category == "TOP" }
        val bawahan = kandidat.filter { it.category == "BOTTOM" }
        val outer = kandidat.filter { it.category == "OUTERWEAR" }
        val hasil = mutableListOf<Kombinasi>()
        for (a in atasan) for (b in bawahan) for (o in outer) {
            val items = listOf(a, b, o)
            hasil.add(Kombinasi(items, hitungSkor(items, acara), buatAlasan(items, acara)))
        }
        return hasil
    }

    private fun generateAtasanBawahanSepatuOuter(kandidat: List<Clothing>, acara: String): List<Kombinasi> {
        val atasan = kandidat.filter { it.category == "TOP" }
        val bawahan = kandidat.filter { it.category == "BOTTOM" }
        val sepatu = kandidat.filter { it.category == "SHOES" }
        val outer = kandidat.filter { it.category == "OUTERWEAR" }
        val hasil = mutableListOf<Kombinasi>()
        for (a in atasan) for (b in bawahan) for (s in sepatu) for (o in outer) {
            val items = listOf(a, b, s, o)
            hasil.add(Kombinasi(items, hitungSkor(items, acara), buatAlasan(items, acara)))
        }
        return hasil
    }

    private fun generateAtasanBawahanHijab(kandidat: List<Clothing>, acara: String): List<Kombinasi> {
        val atasan = kandidat.filter { it.category == "TOP" }
        val bawahan = kandidat.filter { it.category == "BOTTOM" }
        val hijab = kandidat.filter {
            it.category == "ACCESSORY" && it.name.lowercase().contains("hijab")
        }
        val hasil = mutableListOf<Kombinasi>()
        for (a in atasan) for (b in bawahan) for (h in hijab) {
            val items = listOf(a, b, h)
            hasil.add(Kombinasi(items, hitungSkor(items, acara), buatAlasan(items, acara)))
        }
        return hasil
    }

    private fun generateAtasanBawahanSepatuHijab(kandidat: List<Clothing>, acara: String): List<Kombinasi> {
        val atasan = kandidat.filter { it.category == "TOP" }
        val bawahan = kandidat.filter { it.category == "BOTTOM" }
        val sepatu = kandidat.filter { it.category == "SHOES" }
        val hijab = kandidat.filter {
            it.category == "ACCESSORY" && it.name.lowercase().contains("hijab")
        }
        val hasil = mutableListOf<Kombinasi>()
        for (a in atasan) for (b in bawahan) for (s in sepatu) for (h in hijab) {
            val items = listOf(a, b, s, h)
            hasil.add(Kombinasi(items, hitungSkor(items, acara), buatAlasan(items, acara)))
        }
        return hasil
    }

    private fun generateDress(kandidat: List<Clothing>, acara: String): List<Kombinasi> {
        val dress = kandidat.filter { it.category == "DRESS" }
        return dress.map { d ->
            val items = listOf(d)
            Kombinasi(items, hitungSkor(items, acara), buatAlasan(items, acara))
        }
    }

    private fun generateDressSepatu(kandidat: List<Clothing>, acara: String): List<Kombinasi> {
        val dress = kandidat.filter { it.category == "DRESS" }
        val sepatu = kandidat.filter { it.category == "SHOES" }
        val hasil = mutableListOf<Kombinasi>()
        for (d in dress) for (s in sepatu) {
            val items = listOf(d, s)
            hasil.add(Kombinasi(items, hitungSkor(items, acara), buatAlasan(items, acara)))
        }
        return hasil
    }

    private fun generateDressOuter(kandidat: List<Clothing>, acara: String): List<Kombinasi> {
        val dress = kandidat.filter { it.category == "DRESS" }
        val outer = kandidat.filter { it.category == "OUTERWEAR" }
        val hasil = mutableListOf<Kombinasi>()
        for (d in dress) for (o in outer) {
            val items = listOf(d, o)
            hasil.add(Kombinasi(items, hitungSkor(items, acara), buatAlasan(items, acara)))
        }
        return hasil
    }

    // ===== SKOR REALITA FASHION =====

    private fun hsl(c: Int): FloatArray {
        val a = FloatArray(3)
        androidx.core.graphics.ColorUtils.colorToHSL(c, a)
        return a
    }

    private fun hitungSkor(items: List<Clothing>, acara: String): Int {
        val warnaInt = items.map { ColorUtils.parseHexColor(it.colorHex) }
        var skor = 30.0  // KALIBRASI: dari 20 -> 30

        skor += skorWarna(warnaInt)
        skor += skorKontras(warnaInt)
        skor += skorKeseimbangan(warnaInt)
        skor += skorJumlahWarna(warnaInt)
        skor += skorMonokrom(items, warnaInt)

        val cocok = items.count { cocokAcara(it, acara) }
        skor += cocok * 15.0 / items.size

        val now = System.currentTimeMillis()
        val idleRata = items.map { item ->
            item.lastWornAt?.let { t -> (now - t) / 86_400_000.0 } ?: 30.0
        }.average().coerceIn(0.0, 30.0)
        skor += idleRata * 10.0 / 30.0

        if (items.any { it.isFavorite }) skor += 4.0

        return skor.coerceIn(5.0, 99.0).toInt()
    }

    private fun skorWarna(warnaInt: List<Int>): Double {
        if (warnaInt.size < 2) return 10.0
        var total = 0.0
        var n = 0
        for (i in warnaInt.indices) {
            for (j in i + 1 until warnaInt.size) {
                val hi = hsl(warnaInt[i])
                val hj = hsl(warnaInt[j])
                val netralI = hi[1] < 0.12f || hi[2] < 0.12f || hi[2] > 0.9f
                val netralJ = hj[1] < 0.12f || hj[2] < 0.12f || hj[2] > 0.9f
                var hd = Math.abs(hi[0] - hj[0])
                if (hd > 180) hd = 360 - hd
                val h = when {
                    netralI || netralJ -> 12.0
                    hd <= 30 -> 8.0
                    hd >= 150 -> 4.0
                    hd in 60f..120f -> -4.0
                    else -> -8.0
                }
                total += h
                n++
            }
        }
        return if (n == 0) 0.0 else total / n
    }

    private fun skorKontras(warnaInt: List<Int>): Double {
        if (warnaInt.size < 2) return 0.0
        val ls = warnaInt.map { hsl(it)[2] }
        var total = 0.0
        var n = 0
        for (i in ls.indices) for (j in i + 1 until ls.size) {
            total += Math.abs(ls[i] - ls[j]); n++
        }
        val kontras = total / n
        return when {
            kontras > 0.35 -> 8.0
            kontras > 0.20 -> 4.0
            kontras < 0.10 -> -6.0
            else -> 0.0
        }
    }

    private fun skorKeseimbangan(warnaInt: List<Int>): Double {
        val netral = warnaInt.count {
            val a = hsl(it); a[1] < 0.12f || a[2] < 0.12f || a[2] > 0.9f
        }
        val cerah = warnaInt.size - netral
        return when {
            netral >= 1 && cerah >= 1 -> 10.0
            netral == warnaInt.size -> 4.0
            else -> -8.0
        }
    }

    private fun skorJumlahWarna(warnaInt: List<Int>): Double {
        val hues = warnaInt
            .map { hsl(it) }
            .filter { it[1] >= 0.12f && it[2] >= 0.12f && it[2] <= 0.9f }
            .map { it[0] }
            .sorted()

        if (hues.isEmpty()) return 0.0 // semua netral -> handled by keseimbangan
        var cluster = 1
        for (i in 1 until hues.size) {
            if (hues[i] - hues[i - 1] > 40f) cluster++
        }

        return when {
            cluster > 3 -> -10.0 // terlalu banyak warna aksen
            cluster > 2 -> 6.0    // 2-3 aksen -> kayak tapi masih rule of 3
            else -> 0.0           // 1 aksen (aksen tunggal, aman)
        }
    }

    private fun skorMonokrom(items: List<Clothing>, warnaInt: List<Int>): Double {
        if (items.size < 2 || items.first().category == "DRESS") return 0.0
        val a = warnaInt.map { hsl(it) }
        val hueMirip = a.all { Math.abs(it[0] - a[0][0]) < 25f }
        val lightMirip = a.map { it[2] }.max() - a.map { it[2] }.min() < 0.12f
        return if (hueMirip && lightMirip) -6.0 else 0.0
    }

    private fun buatAlasan(items: List<Clothing>, acara: String): String {
        val s = hitungSkor(items, acara)
        val namaItem = items.joinToString(", ") { it.name }
        val warnaItem = items.joinToString(", ") { it.colorName }

        val tingkat = when {
            s >= 80 -> "padu dan aman"
            s >= 60 -> "cocok"
            s >= 40 -> "masih bisa dipakai"
            else -> "kurang serasi"
        }

        val netralCount = items.count {
            ColorUtils.isNeutral(ColorUtils.parseHexColor(it.colorHex))
        }

        val catatanWarna = when {
            netralCount == items.size -> "Semua warna netral: rapi tapi kalem."
            netralCount >= 1 && netralCount < items.size -> "Ada netral yang menyelamatkan."
            else -> "Semua warna cerah: berani, butuh percaya diri."
        }

        return "Kombinasi $namaItem ($warnaItem) tingkat untuk acara $acara. $catatanWarna"
    }

    private fun pakaiKombinasi(kombinasi: Kombinasi) {
        viewLifecycleOwner.lifecycleScope.launch {
            for (item in kombinasi.items) {
                clothingRepo.catatPemakaian(item.id, userId)
            }
            Snackbar.make(
                binding.root,
                "${kombinasi.items.size} pakaian dicatat dipakai!",
                Snackbar.LENGTH_SHORT
            ).show()
        }
    }

    private fun simpanKombinasi(kombinasi: Kombinasi) {
        val acara = getAcaraTerpilih()
        val outfitBaru = Outfit(
            userId = userId,
            name = "Look ${kombinasi.skor}% - $acara",
            occasion = acara,
            reason = kombinasi.alasan,
            rating = 0,
            note = ""
        )
        val itemIds = kombinasi.items.map { it.id }

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                outfitRepo.simpanOutfitDenganItem(outfitBaru, itemIds)
                Snackbar.make(
                    binding.root,
                    "Look ${kombinasi.skor}% disimpan!",
                    Snackbar.LENGTH_SHORT
                ).show()
            } catch (e: Exception) {
                Snackbar.make(
                    binding.root,
                    "Gagal menyimpan: ${e.message}",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}