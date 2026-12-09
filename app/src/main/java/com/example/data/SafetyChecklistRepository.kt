package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.GuideStep
import com.example.model.SafetyChecklistItem
import com.example.model.TroubleshootingItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.flasherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "b860h_flasher_prefs"
)

class SafetyChecklistRepository(private val context: Context) {

    private val darkThemeKey = booleanPreferencesKey("pref_dark_theme")

    val isDarkThemeFlow: Flow<Boolean?> = context.flasherDataStore.data.map { prefs ->
        if (prefs.contains(darkThemeKey)) prefs[darkThemeKey] else null
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.flasherDataStore.edit { prefs ->
            prefs[darkThemeKey] = enabled
        }
    }

    val checkedChecklistIdsFlow: Flow<Set<String>> = context.flasherDataStore.data.map { prefs ->
        defaultSafetyChecklist
            .map { it.id }
            .filter { id -> prefs[booleanPreferencesKey("check_$id")] == true }
            .toSet()
    }

    suspend fun toggleChecklistItem(id: String, checked: Boolean) {
        context.flasherDataStore.edit { prefs ->
            prefs[booleanPreferencesKey("check_$id")] = checked
        }
    }

    suspend fun resetChecklist() {
        context.flasherDataStore.edit { prefs ->
            defaultSafetyChecklist.forEach { item ->
                prefs[booleanPreferencesKey("check_${item.id}")] = false
            }
        }
    }

    companion object {
        val hardwareRequirements = listOf(
            "HP Android yang mendukung USB Host / OTG (Android 7.0+)",
            "Adapter OTG USB-C / Micro-USB berkualitas baik (tidak longgar)",
            "Kabel data USB-A Male-to-Male (4 jalur data penuh, panjang ideal ≤ 50 cm)",
            "STB ZTE B860H v5 (Chipset Amlogic S905X2 — cek stiker label bawah unit)",
            "Adaptor daya STB 12V / 1A original & stabil (hindari listrik berkedip)",
            "Tusuk gigi non-konduktif / pin jumper (hanya jika perlu masuk MaskROM / Reset)"
        )

        val connectionGuideSteps = listOf(
            GuideStep(
                stepNumber = 1,
                title = "Siapkan HP Android & Aktifkan USB OTG",
                description = "Pastikan baterai HP minimal 50%. Pada beberapa merek HP (OPPO, realme, vivo, Xiaomi), buka Pengaturan > Pengaturan Tambahan dan aktifkan 'Koneksi OTG' secara manual sebelum mencolok kabel.",
                hardwareTip = "Matikan mode hemat daya & atur layar agar tidak cepat terkunci selama proses flashing."
            ),
            GuideStep(
                stepNumber = 2,
                title = "Pasang Adapter OTG & Kabel USB Male-to-Male",
                description = "Colokkan adapter OTG ke port USB HP Android Anda, lalu sambungkan satu ujung kabel USB-A Male-to-Male ke adapter OTG tersebut. Belum perlu dicolok ke STB pada tahap ini.",
                hardwareTip = "Jangan gunakan kabel perpanjangan (USB extension) atau USB Hub pasif karena dapat menurunkan tegangan data."
            ),
            GuideStep(
                stepNumber = 3,
                title = "Identifikasi Port USB-1 (OTG) pada STB B860H v5",
                description = "Pada bagian belakang/samping STB B860H v5, terdapat 2 port USB. Gunakan port USB-1 (biasanya port yang paling dekat dengan port HDMI/LAN atau berlabel USB1), karena jalur data bootloader Amlogic S905X2 hanya aktif di port ini.",
                hardwareTip = "Port USB-2 hanya berfungsi sebagai host untuk flashdisk/mouse saat STB sudah menyala normal."
            ),
            GuideStep(
                stepNumber = 4,
                title = "Masuk Mode WorldCup / MaskROM atau Fastboot",
                description = "Dalam kondisi adaptor 12V STB terlepas: tekan dan tahan tombol Reset (di dalam lubang AV/belakang) atau tombol Power, sambil mencolokkan kabel USB dari HP ke Port USB-1 STB. Setelah 2 detik, pasang adaptor 12V STB jika perangkat belum terdeteksi oleh HP.",
                hardwareTip = "Jika berhasil, indikator aplikasi akan berubah menjadi 'Amlogic WorldCup (0x1B8E)' dan muncul dialog izin akses USB Android."
            ),
            GuideStep(
                stepNumber = 5,
                title = "Izinkan Akses USB & Lakukan Uji Handshake",
                description = "Saat pop-up sistem 'Izinkan B860H Flasher mengakses perangkat USB?' muncul, tekan OK. Lalu tekan tombol 'Uji Handshake' di tab Diagnosa atau Dashboard untuk memastikan endpoint Bulk IN/OUT siap 100% sebelum UBL atau Flash.",
                hardwareTip = "Jika indikator menunjukkan 'Masalah Hardware', jangan paksa flashing — cek pesan diagnosa terlebih dahulu."
            )
        )

        val defaultSafetyChecklist = listOf(
            SafetyChecklistItem(
                id = "verify_v5",
                title = "Konfirmasi Unit Adalah B860H v5 (S905X2)",
                detail = "Jangan gunakan ROM B860H v1/v2 (S905X) atau v2.1 karena partisi bootloader berbeda dan dapat menyebabkan hardbrick.",
                isCritical = true
            ),
            SafetyChecklistItem(
                id = "battery_50",
                title = "Baterai HP Android Minimal 50%",
                detail = "USB OTG menyuplai daya kontrol ke chip USB STB. Baterai lemah berisiko memutus koneksi di tengah penulisan eMMC.",
                isCritical = true
            ),
            SafetyChecklistItem(
                id = "cable_check",
                title = "Kabel Data Male-to-Male Terpasang Rapat",
                detail = "Pastikan konektor OTG dan USB-1 STB tidak goyang. Letakkan HP dan STB di meja datar selama proses berlangsung.",
                isCritical = true
            ),
            SafetyChecklistItem(
                id = "checksum_ok",
                title = "Verifikasi Ukuran & SHA-256 File ROM/UBL",
                detail = "Pastikan file .img atau .bin selesai diunduh utuh (tidak korup/0 KB) dan cocok dengan target ZTE B860H v5.",
                isCritical = false
            ),
            SafetyChecklistItem(
                id = "power_stable",
                title = "Sumber Listrik Adaptor 12V STB Stabil",
                detail = "Jika menggunakan power eksternal STB, pastikan adaptor 12V tidak kendor atau mati mendadak saat proses erase/flash.",
                isCritical = true
            ),
            SafetyChecklistItem(
                id = "ubl_backup",
                title = "Pahami Risiko Unlock Bootloader (Wipe Data)",
                detail = "Proses UBL akan menghapus seluruh data pengguna (userdata/cache) pada STB dan membuka akses flash partisi custom.",
                isCritical = false
            )
        )

        val troubleshootingItems = listOf(
            TroubleshootingItem(
                symptom = "STB tidak terdeteksi sama sekali di HP Android",
                cause = "Fitur OTG di HP belum aktif, kabel Male-to-Male tidak memiliki jalur data D+/D-, atau salah colok ke Port USB-2.",
                solution = "Aktifkan menu OTG di Pengaturan HP, pindahkan kabel ke Port USB-1 STB, lalu coba cabut adaptor 12V STB dan colok USB sambil menahan tombol Power/Reset."
            ),
            TroubleshootingItem(
                symptom = "Izin USB muncul berulang lalu koneksi terputus",
                cause = "Tegangan USB OTG HP tidak cukup kuat mengangkat board STB tanpa adaptor 12V, atau kabel terlalu panjang.",
                solution = "Pasang adaptor 12V STB 1 detik setelah kabel OTG terhubung, dan gunakan kabel data USB pendek (≤ 50 cm)."
            ),
            TroubleshootingItem(
                symptom = "Gagal handshake / Stuck saat inisialisasi UBL",
                cause = "Bootloader bawaan ISP masih mengunci akses USB Burning (password/secure boot aktif) pada varian firmware tertentu.",
                solution = "Gunakan metode short pin MaskROM (hubungkan titik CLK eMMC ke GND sejenak saat colok USB) agar STB masuk mode WorldCup murni sebelum UBL."
            ),
            TroubleshootingItem(
                symptom = "STB bootloop setelah flashing ROM selesai",
                cause = "Partisi userdata/cache lama belum di-wipe atau file ROM bukan untuk revisi board B860H v5 RAM 2GB.",
                solution = "Lakukan wipe data via recovery atau flash ulang menggunakan full image (.img) khusus B860H v5 dengan opsi Erase Flash aktif."
            )
        )
    }
}
