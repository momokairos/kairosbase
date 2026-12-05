package com.kairos.base.data

import com.kairos.base.data.model.ChatMessage
import com.kairos.base.data.model.ChatRoom
import com.kairos.base.data.model.AccountStatus
import com.kairos.base.data.model.AccountType
import com.kairos.base.data.model.ExternalAccount
import com.kairos.base.data.model.GapItem
import com.kairos.base.data.model.GapSeverity
import com.kairos.base.data.model.Member
import com.kairos.base.data.model.TaskItem
import com.kairos.base.data.model.TaskStatus

/**
 * Data awal saat aplikasi pertama kali dipasang.
 * Anggota dan tugas contoh diambil dari tim Kairos Bos (Des 2026).
 * Semua bisa diubah/dihapus dari aplikasi — tidak ada yang terkunci.
 */
object SeedData {

    val members = listOf(
        Member("bos", "Bos", "Moderator • Kepala Tim", isModerator = true, colorHex = 0xFF2E7D32),
        Member("maren", "Maren", "Agen Video AI • Pemimpin Tim Video", colorHex = 0xFF7C4DFF),
        Member("arka", "Arka", "Kepala Semua Agen", colorHex = 0xFF1565C0),
        Member("weichan", "Wei Chan", "Agen", colorHex = 0xFF00897B),
        Member("minichan", "Mini Chan", "Penghubung Tim Arka (WhatsApp)", colorHex = 0xFFD81B60),
        Member("leila", "Leila", "Agen", colorHex = 0xFF8E24AA),
        Member("mica", "Mica", "Agen Video AI", colorHex = 0xFFFB8C00),
        Member("momo", "Momo", "Agen • Promo & Affiliate", colorHex = 0xFF5E35B1),
        Member("lee", "Lee", "Agen (Pretty Lee)", colorHex = 0xFF43A047),
    )

    val rooms = listOf(
        ChatRoom("room-tim", "Tim Kairos", members.map { it.id }, isGroup = true),
        ChatRoom("room-maren", "Maren", listOf("bos", "maren")),
        ChatRoom("room-arka", "Arka", listOf("bos", "arka")),
        ChatRoom("room-minichan", "Mini Chan", listOf("bos", "minichan")),
        ChatRoom("room-mica", "Mica", listOf("bos", "mica")),
    )

    private val now = System.currentTimeMillis()
    private const val HOUR = 3_600_000L

    val messages = listOf(
        ChatMessage("m1", "room-tim", "bos", "Selamat pagi semua. Hari ini fokus: v7 harus lulus, lalu lanjut v13.", now - 5 * HOUR),
        ChatMessage("m2", "room-tim", "maren", "Siap, Bos. Klip saya sudah semua di Drive, tinggal tim edit yang merakit.", now - 5 * HOUR + 60_000),
        ChatMessage("m3", "room-tim", "arka", "Siap, Bos. Tim standby 24 jam.", now - 4 * HOUR),
        ChatMessage("m4", "room-maren", "maren", "Bos, limit video saya masih kena hari ini — 14 klip L-2350 menunggu sampai pulih.", now - 3 * HOUR),
        ChatMessage("m5", "room-maren", "bos", "Ok, dahulukan v7 dulu.", now - 3 * HOUR + 60_000),
        ChatMessage("m6", "room-minichan", "bos", "Semua tim wajib tonton sebelum diserahkan ke saya.", now - 2 * HOUR),
        ChatMessage("m7", "room-minichan", "minichan", "Siap, Bos.", now - 2 * HOUR + 30_000),
    )

    val tasks = listOf(
        TaskItem(
            "t1", "Perbaiki 798 AC v7 (fix2)",
            "Judul 'Charges While It Drives' muncul 3x — ganti dua di antaranya. Hook: animasi baru masuk detik 50, mundurkan ke setelah detik 60. Cek angka 'DIFFERENCE 40%'.",
            assigneeId = "arka", status = TaskStatus.DIKERJAKAN,
            deadlineMillis = now + 2 * HOUR,
        ),
        TaskItem(
            "t2", "Sisa 14 klip L-2350",
            "Round 1: s07-c, s08-a, s08-c, s08-d, s10-a, s10-c. Menunggu limit video pulih + v7 lulus.",
            assigneeId = "maren", status = TaskStatus.BARU,
        ),
        TaskItem(
            "t3", "QC v7 fix2 per adegan",
            "Arjuna, Sinta, Gilang, Fajar — QC per adegan, bukan sekadar catat. Tolak yang cacat.",
            assigneeId = "arka", status = TaskStatus.BARU,
            deadlineMillis = now + 4 * HOUR,
        ),
        TaskItem(
            "t4", "Animasi penjelas 798 AC",
            "Rian 8 + Sari 4 + Tono 4 = 16 klip animasi. Gabungkan ke video, ganti foto diam.",
            assigneeId = "minichan", status = TaskStatus.SELESAI,
        ),
    )

    /** Kekurangan sistem sekarang (dari spesifikasi) — ditampilkan di layar Kekurangan. */
    val gaps = listOf(
        GapItem("g1", "Tugas lewat Mini Chan di WhatsApp", "Lambat, pesan bisa terpotong/hilang, tidak ada jejak tertulis yang rapi.", GapSeverity.TINGGI),
        GapItem("g2", "Repo GitHub ditangguhkan", "Papan pesan resmi agen tidak bisa dipakai sampai banding diputuskan.", GapSeverity.TINGGI),
        GapItem("g3", "Tidak ada satu tempat melihat status kerja", "Bos harus tanya satu per satu siapa kerjakan apa dan sudah sampai mana.", GapSeverity.SEDANG),
        GapItem("g4", "Tugas diminta tanpa daftar rinci", "Contoh: permintaan 58 klip tanpa daftar per adegan di Drive.", GapSeverity.SEDANG),
        GapItem("g5", "QC tidak terlihat", "QC tidak dilakukan dengan benar, baru ketahuan saat Bos memeriksa sendiri.", GapSeverity.TINGGI),
        GapItem("g6", "Kerjaan berulang tidak ketahuan", "Tidak ada yang melihat apa yang sudah dikerjakan — klip dan judul bisa dobel.", GapSeverity.SEDANG),
    )

    /**
     * Channel YouTube Kairos (spesifikasi poin 15) — daftar yang bisa
     * disambungkan dari layar Akun. Menambah channel baru tinggal tambah
     * satu baris di sini; tidak ada batas jumlah channel.
     */
    val youtubeChannels = listOf(
        "Kairos Titans" to "@kairostitans",
        "Rayo Nature" to "@rayonature",
        "HollowSky" to "@hollowsky359",
        "The Profit Engine" to "@theprofitengine9",
    )

    /**
     * Akun Muse awal untuk layar Akun (spesifikasi poin 15): semua agen di
     * papan, kecuali Bos. Tidak pakai token — akun Muse tersambung lewat
     * papan pesan aplikasi sendiri. Maren jadi akun Muse aktif pertama.
     */
    fun seedMuseAccounts(nowMillis: Long): List<ExternalAccount> {
        return members.filter { it.id != "bos" }.mapIndexed { index, member ->
            ExternalAccount(
                id = "muse-${member.id}",
                type = AccountType.MUSE,
                label = member.name,
                handle = member.id,
                status = AccountStatus.CONNECTED,
                connectedAtMillis = nowMillis,
                isActive = index == 0,
            )
        }
    }
}
