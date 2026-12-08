package com.ulfa.outfitku.ui.pengingat

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.ulfa.outfitku.R
import com.ulfa.outfitku.databinding.FragmentPengingatBinding

/*
    FILE: PengingatFragment.kt
    FUNGSI: Otak halaman Pengingat / Notifikasi.
    Diakses dari ikon LONCENG di Home (bukan dari roda gigi).

    TUGAS:
    1. Toggle "Pengingat Outfit Harian" -> simpan status ke SharedPreferences
       memakai kunci yang SAMA dengan PengaturanFragment ("pengingat_enabled"),
       jadi statusnya sinkron antar halaman (matikan di sini = mati di sana).
    2. Tombol "Uji Notifikasi Sekarang" -> kirim notifikasi lokal langsung,
       untuk keperluan demo di depan dosen.
    3. Minta izin POST_NOTIFICATIONS saat runtime (Android 13+), sesuai poin 3.5.
       Jika izin ditolak, tampilkan pesan jelas (tidak crash).

    CATATAN JALUR NOTIFIKASI:
    - Notifikasi BERJADWAL (tiap pagi) sudah ditangani DailyReminderReceiver
      + NotificationHelper di paket util. Halaman ini TIDAK mengubah itu.
    - Tombol "Uji" memakai jalur MANDIRI (NotificationCompat langsung) supaya
      aman dan tidak bergantung pada signature NotificationHelper.
    - Channel dibuat dengan id "outfitku_reminder_channel" agar konsisten.

    CATATAN KOMPATIBILITAS:
    - HP realme RMX3760 (Android 15) butuh izin POST_NOTIFICATIONS untuk
      menampilkan notifikasi. Sudah ditangani di bawah.
*/
class PengingatFragment : Fragment() {

    private var _binding: FragmentPengingatBinding? = null
    private val binding get() = _binding!!

    private val PREFS = "outfitku_prefs"
    private val KEY_PENGINGAT = "pengingat_enabled"
    private val CHANNEL_ID = "outfitku_reminder_channel"
    private val NOTIF_ID = 1001

    // Launcher untuk minta izin notifikasi (Android 13+)
    private val mintaIzinNotif = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) kirimNotifikasiUji()
        else Snackbar.make(
            binding.root,
            getString(R.string.msg_izin_notif_ditolak),
            Snackbar.LENGTH_LONG
        ).show()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPengingatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 1. Tombol back
        binding.btnBack.setOnClickListener { findNavController().navigateUp() }

        // 2. Muat status toggle dari SharedPreferences
        val aktif = requireContext()
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_PENGINGAT, false)
        binding.switchPengingat.isChecked = aktif

        // 3. Simpan status saat toggle diubah
        binding.switchPengingat.setOnCheckedChangeListener { _, isChecked ->
            requireContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_PENGINGAT, isChecked)
                .apply()
            val pesan = if (isChecked)
                getString(R.string.msg_pengingat_aktif)
            else
                getString(R.string.msg_pengingat_nonaktif)
            Snackbar.make(binding.root, pesan, Snackbar.LENGTH_SHORT).show()
        }

        // 4. Tombol uji notifikasi
        binding.btnUjiNotifikasi.setOnClickListener { cekIzinDanKirimNotifikasi() }
    }

    /*
        CEK IZIN DAN KIRIM NOTIFIKASI:
        Android 13+ (API 33) butuh izin POST_NOTIFICATIONS.
        Jika sudah diizinkan -> kirim langsung. Jika belum -> minta izin.
    */
    private fun cekIzinDanKirimNotifikasi() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val diizinkan = ContextCompat.checkSelfPermission(
                requireContext(), Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (diizinkan) kirimNotifikasiUji()
            else mintaIzinNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // Android lama: tidak perlu izin runtime
            kirimNotifikasiUji()
        }
    }

    /*
        KIRIM NOTIFIKASI UJI:
        Buat channel (sekali) lalu kirim notifikasi lokal.
        Judul & isi memakai teks dari strings.xml.
    */
    private fun kirimNotifikasiUji() {
        buatChannel()

        val notif = NotificationCompat.Builder(requireContext(), CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(getString(R.string.notif_uji_judul))
            .setContentText(getString(R.string.notif_uji_isi))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(requireContext()).notify(NOTIF_ID, notif)
            Snackbar.make(
                binding.root,
                getString(R.string.msg_notif_terkirim),
                Snackbar.LENGTH_SHORT
            ).show()
        } catch (e: SecurityException) {
            Snackbar.make(
                binding.root,
                getString(R.string.msg_izin_notif_ditolak),
                Snackbar.LENGTH_LONG
            ).show()
        }
    }

    /*
        BUAT CHANNEL:
        Wajib di Android 8.0+ agar notifikasi bisa tampil.
        Dipanggil berulang kali itu aman (sistem mengabaikan duplikat).
    */
    private fun buatChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.channel_pengingat),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.channel_pengingat_desc)
            }
            val manager = requireContext()
                .getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}