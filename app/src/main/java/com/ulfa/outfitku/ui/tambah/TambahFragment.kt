package com.ulfa.outfitku.ui.tambah

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import coil.load
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.ulfa.outfitku.R
import com.ulfa.outfitku.data.local.entity.Clothing
import com.ulfa.outfitku.data.local.repository.ClothingRepository
import com.ulfa.outfitku.data.local.util.ImageUtils
import com.ulfa.outfitku.databinding.FragmentTambahBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File

/*
    FILE: TambahFragment.kt (REVISI - satu form dua mode)
    FUNGSI: Form tambah ATAU edit pakaian, tergantung argumen clothingId.

    CARA MENENTUKAN MODE:
    - clothingId = -1 (default)  -> MODE TAMBAH: form kosong, simpan = insert.
    - clothingId >= 0            -> MODE EDIT: muat data lama, simpan = update.

    URUTAN PENTING SAAT MODE EDIT (agar kolom Bahan tidak kosong):
    1. etKategori.setText(kategoriLama, false)   -> tampilkan kategori
    2. setAdapterBahan(kategoriLama)              -> isi dropdown bahan sesuai kategori
    3. etBahan.setText(bahanLama, false)          -> baru tampilkan bahan lama
    Kalau langkah 2 & 3 dibalik, bahan lama akan hilang karena adapter masih default.

    FOTO & WARNA:
    - Mode tambah: wajib pilih foto, warna terdeteksi otomatis.
    - Mode edit: foto lama tampil; kalau tidak diganti, warna lama dipakai (tidak
      re-detect). Kalau diganti, warna re-detect via ImageUtils.
*/
class TambahFragment : Fragment() {

    private var _binding: FragmentTambahBinding? = null
    private val binding get() = _binding!!

    private lateinit var repo: ClothingRepository
    private var userId: String = ""

    // clothingId = -1 berarti mode TAMBAH; >= 0 berarti mode EDIT
    private var clothingId: Long = -1L
    private val isModeEdit get() = clothingId >= 0L

    // Data lama (dipakai saat mode edit agar wearCount/favorit/createdAt tidak hilang)
    private var pakaianLama: Clothing? = null

    private var pathFoto: String? = null
    private var kodeWarna: Int = 0
    private var namaWarna: String = ""

    // ===== MAP BAHAN PER KATEGORI (sesuai permintaan) =====
    private val bahanPerKategori = mapOf(
        "Atasan" to listOf("Katun", "Linen", "Sifon", "Sutra", "Rajut", "Poliester", "Denim"),
        "Bawahan" to listOf("Katun", "Linen", "Denim", "Sutra", "Poliester", "Spandex"),
        "Outer" to listOf("Wol", "Kulit", "Denim", "Parasut", "Rajut", "Kanvas"),
        "Dress" to listOf("Katun", "Linen", "Sifon", "Sutra", "Rajut"),
        "Sepatu" to listOf("Kulit", "Kanvas", "Sintetis", "Karet"),
        "Aksesoris" to listOf("Kulit", "Logam", "Kain", "Plastik"),
        "Hijab" to listOf("Voal", "Sifon", "Paris", "Katun", "Sutra", "Jersey"),
        "Olahraga" to listOf("Dry-fit", "Spandex", "Poliester", "Nylon"),
        "Lainnya" to listOf("Lainnya")
    )

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTambahBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        if (userId.isEmpty()) {
            findNavController().navigateUp()
            return
        }
        repo = ClothingRepository.dapatkan(requireContext())

        // 1. Baca clothingId dari argumen (default -1 = mode tambah)
        clothingId = arguments?.getLong("clothingId", -1L) ?: -1L

        // 2. Atur judul & teks tombol sesuai mode
        if (isModeEdit) {
            binding.tvJudul.text = getString(R.string.title_edit_pakaian)
            binding.btnSimpan.text = getString(R.string.btn_simpan_perubahan)
        } else {
            binding.tvJudul.text = getString(R.string.title_tambah)
            binding.btnSimpan.text = getString(R.string.btn_simpan)
        }

        // 3. Tombol back
        binding.btnBack.setOnClickListener { findNavController().navigateUp() }

        // 4. Setup dropdown kategori & bahan
        setupKategori()
        setupBahan()

        // 5. Tombol pilih foto
        binding.btnPilihFoto.setOnClickListener { pilihSumberFoto() }

        // 6. Tombol simpan
        binding.btnSimpan.setOnClickListener { simpanPakaian() }

        // 7. Kalau mode edit, muat data lama
        if (isModeEdit) muatDataLama()
    }

    /*
        SETUP KATEGORI:
        Isi AutoCompleteTextView kategori dari string-array.
        Saat user pilih kategori -> perbarui adapter bahan + kosongkan bahan.
    */
    private fun setupKategori() {
        val daftarKategori = resources.getStringArray(R.array.kategori_pakaian)
        val adapterKategori = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_dropdown_item_1line,
            daftarKategori
        )
        binding.etKategori.setAdapter(adapterKategori)

        binding.etKategori.setOnItemClickListener { parent, _, position, _ ->
            val kategoriTerpilih = parent.getItemAtPosition(position).toString()
            setAdapterBahan(kategoriTerpilih)
            // Kosongkan bahan agar user pilih ulang (false = dropdown tidak auto-buka)
            binding.etBahan.setText("", false)
        }
    }

    /*
        SETUP BAHAN:
        Default = gabungan semua bahan (sebelum kategori dipilih).
        InputType NONE + klik -> showDropDown agar hanya bisa pilih dari list.
    */
    private fun setupBahan() {
        val semuaBahan = bahanPerKategori.values.flatten().distinct()
        val adapterBahan = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_dropdown_item_1line,
            semuaBahan
        )
        binding.etBahan.setAdapter(adapterBahan)
        binding.etBahan.inputType = android.text.InputType.TYPE_NULL
        binding.etBahan.setOnClickListener { binding.etBahan.showDropDown() }
    }

    /*
        SET ADAPTER BAHAN:
        Mengganti isi dropdown bahan sesuai kategori yang dipilih.
    */
    private fun setAdapterBahan(kategori: String) {
        val daftarBahan = bahanPerKategori[kategori] ?: listOf("Lainnya")
        val adapterBahan = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_dropdown_item_1line,
            daftarBahan
        )
        binding.etBahan.setAdapter(adapterBahan)
    }

    /*
        MUAT DATA LAMA (mode edit):
        URUTAN WAJIB: kategori -> adapter bahan -> bahan.
    */
    private fun muatDataLama() {
        viewLifecycleOwner.lifecycleScope.launch {
            repo.ambilSatu(clothingId, userId).collectLatest { data ->
                if (data == null) {
                    findNavController().navigateUp()
                    return@collectLatest
                }
                pakaianLama = data
                pathFoto = data.photoPath
                kodeWarna = android.graphics.Color.parseColor(data.colorHex)
                namaWarna = data.colorName

                // Foto lama
                binding.ivFoto.load(File(data.photoPath)) {
                    placeholder(R.drawable.bg_hanger)
                    error(R.drawable.bg_hanger)
                    crossfade(true)
                }
                // Nama
                binding.etNama.setText(data.name)

                // ===== URUTAN PENTING AGAR BAHAN TIDAK KOSONG =====
                // 1. Set kategori dulu (false agar dropdown tidak auto-buka)
                val kategoriLama = ubahKeNama(data.category)
                binding.etKategori.setText(kategoriLama, false)

                // 2. Set adapter bahan sesuai kategori
                setAdapterBahan(kategoriLama)

                // 3. Baru set bahan lama
                binding.etBahan.setText(data.fabric ?: "", false)
                // =================================================

                // Warna lama
                binding.viewWarna.setBackgroundColor(kodeWarna)
                binding.tvNamaWarna.text = namaWarna

                // Centang chip acara sesuai data lama
                binding.chipKampus.isChecked = data.occasions.contains("Kampus")
                binding.chipKerja.isChecked = data.occasions.contains("Kerja")
                binding.chipSantai.isChecked = data.occasions.contains("Santai")
                binding.chipFormal.isChecked = data.occasions.contains("Formal")
                binding.chipOlahraga.isChecked = data.occasions.contains("Olahraga")
            }
        }
    }

    /*
        PILIH SUMBER FOTO: dialog kamera/galeri (sama seperti sebelumnya).
    */
    private fun pilihSumberFoto() {
        val sumber = arrayOf("Kamera", "Galeri")
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Pilih Sumber Foto")
            .setItems(sumber) { _, which ->
                when (which) {
                    0 -> cekIzinDanAmbilDariKamera()
                    1 -> ambilDariGaleri.launch("image/*")
                }
            }
            .show()
    }

    // Launcher galeri (tanpa izin)
    private val ambilDariGaleri = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) prosesFoto(uri) }

    // Launcher kamera (butuh izin di Android lama)
    private val ambilDariKamera = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            val file = File(requireContext().cacheDir, "temp_camera.jpg")
            file.outputStream().use { out ->
                bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, out)
            }
            prosesFoto(android.net.Uri.fromFile(file))
        }
    }

    private val mintaIzinKamera = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) ambilDariKamera.launch(null)
        else {
            Snackbar.make(binding.root,
                getString(R.string.msg_izin_kamera_ditolak), Snackbar.LENGTH_LONG).show()
            ambilDariGaleri.launch("image/*")
        }
    }

    private fun cekIzinDanAmbilDariKamera() {
        val izin = androidx.core.content.ContextCompat.checkSelfPermission(
            requireContext(), android.Manifest.permission.CAMERA
        )
        if (izin == android.content.pm.PackageManager.PERMISSION_GRANTED)
            ambilDariKamera.launch(null)
        else
            mintaIzinKamera.launch(android.Manifest.permission.CAMERA)
    }

    /*
        PROSES FOTO: kompres + simpan + deteksi warna dominan (pakai ImageUtils).
    */
    private fun prosesFoto(uri: android.net.Uri) {
        binding.progressBar.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                pathFoto = ImageUtils.simpanFoto(requireContext(), uri, userId)
                val bitmap = android.graphics.BitmapFactory.decodeFile(pathFoto)
                if (bitmap != null) {
                    val hasil = ImageUtils.deteksiWarnaDominan(bitmap)
                    kodeWarna = hasil.first
                    namaWarna = hasil.second
                    binding.ivFoto.load(File(pathFoto!!)) {
                        crossfade(true)
                        placeholder(R.drawable.bg_hanger)
                    }
                    binding.viewWarna.setBackgroundColor(kodeWarna)
                    binding.tvNamaWarna.text = namaWarna
                }
                binding.progressBar.visibility = View.GONE
            } catch (e: Exception) {
                binding.progressBar.visibility = View.GONE
                Snackbar.make(binding.root, "Gagal memproses foto: ${e.message}",
                    Snackbar.LENGTH_LONG).show()
            }
        }
    }

    /*
        SIMPAN PAKAIAN: branch insert (tambah) vs update (edit).
    */
    private fun simpanPakaian() {
        val nama = binding.etNama.text.toString().trim()
        if (nama.isEmpty()) {
            binding.tilNama.error = getString(R.string.error_nama_kosong)
            return
        }
        binding.tilNama.error = null

        val kategoriNama = binding.etKategori.text.toString().trim()
        if (kategoriNama.isEmpty()) {
            Snackbar.make(binding.root, getString(R.string.error_kategori_kosong),
                Snackbar.LENGTH_SHORT).show()
            return
        }
        val kategoriKode = ubahKeKode(kategoriNama)
        val bahan = binding.etBahan.text.toString().trim()

        // Foto wajib (mode tambah) atau pakai foto lama (mode edit tanpa ganti)
        val fotoAkhir = pathFoto ?: pakaianLama?.photoPath ?: ""
        if (fotoAkhir.isEmpty()) {
            Snackbar.make(binding.root, getString(R.string.error_foto_kosong),
                Snackbar.LENGTH_SHORT).show()
            return
        }

        val acaraDipilih = mutableListOf<String>()
        if (binding.chipKampus.isChecked) acaraDipilih.add("Kampus")
        if (binding.chipKerja.isChecked) acaraDipilih.add("Kerja")
        if (binding.chipSantai.isChecked) acaraDipilih.add("Santai")
        if (binding.chipFormal.isChecked) acaraDipilih.add("Formal")
        if (binding.chipOlahraga.isChecked) acaraDipilih.add("Olahraga")
        val acaraCSV = acaraDipilih.joinToString(",")

        val hexWarna = String.format("#%06X", 0xFFFFFF and kodeWarna)

        val pakaian = Clothing(
            id = if (isModeEdit) clothingId else 0,
            userId = userId,
            name = nama,
            category = kategoriKode,
            colorHex = hexWarna,
            colorName = namaWarna,
            fabric = bahan,
            occasions = acaraCSV,
            photoPath = fotoAkhir,
            wearCount = pakaianLama?.wearCount ?: 0,
            lastWornAt = pakaianLama?.lastWornAt,
            isFavorite = pakaianLama?.isFavorite ?: false,
            createdAt = pakaianLama?.createdAt ?: System.currentTimeMillis()
        )

        binding.progressBar.visibility = View.VISIBLE
        binding.btnSimpan.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                if (isModeEdit) {
                    repo.editPakaian(pakaian)
                    Snackbar.make(binding.root, "Pakaian berhasil diperbarui!",
                        Snackbar.LENGTH_SHORT).show()
                } else {
                    repo.tambahPakaian(pakaian)
                    Snackbar.make(binding.root, getString(R.string.msg_berhasil_simpan),
                        Snackbar.LENGTH_SHORT).show()
                }
                binding.progressBar.visibility = View.GONE
                binding.btnSimpan.isEnabled = true
                findNavController().navigateUp()
            } catch (e: Exception) {
                binding.progressBar.visibility = View.GONE
                binding.btnSimpan.isEnabled = true
                Snackbar.make(binding.root, "Gagal menyimpan: ${e.message}",
                    Snackbar.LENGTH_LONG).show()
            }
        }
    }

    // ===== HELPER KODE <-> NAMA =====
    private fun ubahKeNama(kode: String): String = when (kode) {
        "TOP" -> "Atasan"; "BOTTOM" -> "Bawahan"; "OUTERWEAR" -> "Outer"
        "DRESS" -> "Dress"; "SHOES" -> "Sepatu"; "ACCESSORY" -> "Aksesoris"
        else -> kode
    }

    private fun ubahKeKode(nama: String): String = when (nama) {
        "Atasan" -> "TOP"; "Bawahan" -> "BOTTOM"; "Outer" -> "OUTERWEAR"
        "Dress" -> "DRESS"; "Sepatu" -> "SHOES"; "Aksesoris" -> "ACCESSORY"
        "Hijab" -> "ACCESSORY"; "Olahraga" -> "TOP"; "Lainnya" -> "ACCESSORY"
        else -> "TOP"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}