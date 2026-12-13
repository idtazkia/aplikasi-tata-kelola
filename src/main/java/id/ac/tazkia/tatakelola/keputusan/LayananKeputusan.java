package id.ac.tazkia.tatakelola.keputusan;

import id.ac.tazkia.tatakelola.bersama.FormatTanggal;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.naskah.KlienTawqi;
import id.ac.tazkia.tatakelola.naskah.LayananPengajuan;
import id.ac.tazkia.tatakelola.naskah.PemilikPengajuan;
import id.ac.tazkia.tatakelola.naskah.PengaturanNaskah;
import id.ac.tazkia.tatakelola.naskah.PenggabungLampiran;
import id.ac.tazkia.tatakelola.naskah.PenyusunNaskah;
import id.ac.tazkia.tatakelola.organisasi.LayananPersetujuan;
import id.ac.tazkia.tatakelola.organisasi.LayananPerubahan;
import id.ac.tazkia.tatakelola.organisasi.Perubahan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.register.LayananAgenda;
import id.ac.tazkia.tatakelola.register.LayananRegister;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.unit.DataSize;

/**
 * Decrees: drafting, setting and signing through Tawqi, outcomes, external decrees (DEC-01 to
 * DEC-40; design sections 1 to 7). Every refusal is a {@link PerubahanDitolak} with its rule.
 * Calls to Tawqi happen outside the database transaction that allocated the number (design
 * section 2), so Tawqi never holds a document whose number was rolled back.
 */
@Service
public class LayananKeputusan implements PemilikPengajuan {

    private static final Logger LOG = LoggerFactory.getLogger(LayananKeputusan.class);

    /**
     * The header of a draft. It states either {@code tanggalBerlaku} or {@code sejakDitetapkan} (the
     * decree takes effect on the date it is set, INT-52); there is no default effective date.
     */
    public record Draf(String penerbit, String klas, String tentang, String tempat, LocalDate tanggalBerlaku,
                       boolean sejakDitetapkan, LocalDate berlakuSampai) {

        /** A decree that takes effect on a stated date. */
        public Draf(String penerbit, String klas, String tentang, String tempat, LocalDate tanggalBerlaku, LocalDate berlakuSampai) {
            this(penerbit, klas, tentang, tempat, tanggalBerlaku, false, berlakuSampai);
        }
    }

    /** An attachment of a decree that is previewed without a draft. */
    public record LampiranPdf(String judul, byte[] pdf) {
    }

    /** A consideration, legal basis, matter noted, or copy; {@code merujuk}: a decree here (DEC-21). */
    public record Bagian(String teks, UUID merujuk) {
    }

    /** A reader: {@code jenis} semua_pegawai, jabatan, unit, orang; {@code sasaran} null for all employees. */
    public record Pembaca(String jenis, UUID sasaran) {
    }

    /** A decree received from outside (DEC-40). */
    public record Eksternal(String penerbitLuar, String nomor, LocalDate tanggal, LocalDate diterima,
                            LocalDate tanggalBerlaku, LocalDate berlakuSampai, String tentang, UUID perubahanId,
                            List<Pembaca> pembaca, String berkasNama, byte[] berkas) {
    }

    /** The outcome of sending to Tawqi: the number, and the failure when Tawqi refused or was unreachable. */
    public record Kiriman(String nomor, boolean terkirim, String galat) {
    }

    static final List<String> LABEL = List.of("KESATU", "KEDUA", "KETIGA", "KEEMPAT", "KELIMA", "KEENAM",
        "KETUJUH", "KEDELAPAN", "KESEMBILAN", "KESEPULUH", "KESEBELAS", "KEDUA BELAS", "KETIGA BELAS",
        "KEEMPAT BELAS", "KELIMA BELAS", "KEENAM BELAS", "KETUJUH BELAS", "KEDELAPAN BELAS", "KESEMBILAN BELAS",
        "KEDUA PULUH");

    private static final byte[] TANDA_PDF = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final PenyimpananBerkas berkas;
    private final LayananRegister register;
    private final LayananAgenda agenda;
    private final LayananPerubahan perubahan;
    private final LayananPersetujuan persetujuan;
    private final KlienTawqi tawqi;
    private final LayananPengajuan pengajuan;
    private final PenyusunNaskah penyusun;
    private final PenggabungLampiran penggabung;
    private final DataSize ukuranMaks;
    private final FormatTanggal tgl;
    private final java.util.List<AkibatKeputusan> akibat;

    LayananKeputusan(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, PenyimpananBerkas berkas,
                     LayananRegister register, LayananAgenda agenda, LayananPerubahan perubahan,
                     LayananPersetujuan persetujuan, KlienTawqi tawqi, LayananPengajuan pengajuan,
                     PenyusunNaskah penyusun, PenggabungLampiran penggabung, PengaturanNaskah.Tawqi pengaturan,
                     FormatTanggal tgl, java.util.List<AkibatKeputusan> akibat) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.berkas = berkas;
        this.register = register;
        this.agenda = agenda;
        this.perubahan = perubahan;
        this.persetujuan = persetujuan;
        this.tawqi = tawqi;
        this.pengajuan = pengajuan;
        this.penyusun = penyusun;
        this.penggabung = penggabung;
        this.ukuranMaks = pengaturan.ukuranMaks();
        this.tgl = tgl;
        this.akibat = akibat;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- Drafting (DEC-01 to DEC-03)

    public UUID buatDraf(Draf d) {
        return buatDraf(d, Peran.ADMIN_ORGANISASI.kode());
    }

    /** {@code kapasitas}: as the audit trail names it; {@code aplikasi} for a draft another application sent. */
    public UUID buatDraf(Draf d, String kapasitas) {
        return buatDraf(d, kapasitas, null);
    }

    /** A draft of a unit (DEC-60); the caller has checked that the person drafts for it. */
    public UUID buatDrafUnit(Draf d, UUID unit) {
        return buatDraf(d, "penyusun", unit);
    }

    private UUID buatDraf(Draf d, String kapasitas, UUID unit) {
        return jalankan(() -> {
            periksaDraf(d);
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into keputusan (id, asal, status, penerbit, klas, tentang, tempat, tanggal_berlaku,
                                           berlaku_sejak_ditetapkan, berlaku_sampai, unit_penyusun_id)
                    values (?, 'diterbitkan', 'draf', ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(id, d.penerbit(), d.klas(), d.tentang().strip(), d.tempat().strip(), d.tanggalBerlaku(),
                    d.sejakDitetapkan(), d.berlakuSampai(), unit).update();
            jejak.catat("draf_keputusan", kapasitas, "keputusan", id, "Menyusun draf keputusan " + d.tentang().strip());
            return id;
        });
    }

    public void ubahDraf(UUID id, Draf d) {
        jalankan(() -> {
            Baris k = wajibDraf(id);
            periksaDraf(d);
            if (k.perubahanId() != null && !perubahan.baca(k.perubahanId()).tanggalBerlaku().equals(d.tanggalBerlaku())) {
                throw tanggalBeda();
            }
            db.sql("update keputusan set " + Pelaku.UBAH + """
                    , penerbit = ?, klas = ?, tentang = ?, tempat = ?, tanggal_berlaku = ?,
                        berlaku_sejak_ditetapkan = ?, berlaku_sampai = ?
                    where id = ?""")
                .params(d.penerbit(), d.klas(), d.tentang().strip(), d.tempat().strip(), d.tanggalBerlaku(),
                    d.sejakDitetapkan(), d.berlakuSampai(), id).update();
            jejak.catat("ubah_draf_keputusan", kapasitas(k), "keputusan", id, "Mengubah draf " + d.tentang().strip());
            return null;
        });
    }

    private void periksaDraf(Draf d) {
        wajib(d.penerbit(), "penerbit_wajib", "Pilih penerbit.");
        wajib(d.klas(), "kode_wajib", "Pilih klasifikasi.");
        wajib(d.tentang(), "tentang_wajib", "Isi tentang apa keputusan ini.");
        wajib(d.tempat(), "tempat_wajib", "Isi tempat penetapan.");
        LayananPengajuan.periksaPerihal(d.tentang());
        if (d.tanggalBerlaku() == null && !d.sejakDitetapkan()) {
            throw new PerubahanDitolak("tanggal_berlaku_wajib", "Isi tanggal mulai berlaku, atau pilih berlaku sejak tanggal ditetapkan.");
        }
        if (d.tanggalBerlaku() != null && d.sejakDitetapkan()) {
            throw new PerubahanDitolak("tanggal_berlaku_ganda",
                "Keputusan yang berlaku sejak tanggal ditetapkan tidak memakai tanggal mulai berlaku.");
        }
        if (d.tanggalBerlaku() != null && d.berlakuSampai() != null && d.berlakuSampai().isBefore(d.tanggalBerlaku())) {
            throw new PerubahanDitolak("keputusan_masa_berlaku", "Tanggal berakhir lebih awal dari tanggal mulai berlaku.");
        }
        register.periksaKode("SK", d.penerbit(), d.klas(), null, hariIni());
    }

    /** Replaces the items of one part, in the order given (design section 1). */
    public void simpanBagian(UUID id, String jenis, List<Bagian> isi) {
        jalankan(() -> {
            wajibDraf(id);
            db.sql("delete from keputusan_bagian where keputusan_id = ? and jenis = ?").params(id, jenis).update();
            int urutan = 0;
            for (Bagian b : isi) {
                if (b.teks() == null || b.teks().isBlank()) {
                    continue;
                }
                db.sql("""
                        insert into keputusan_bagian (id, keputusan_id, jenis, urutan, teks, merujuk_keputusan_id)
                        values (?, ?, ?, ?, ?, ?)""")
                    .params(Uuid7.baru(), id, jenis, ++urutan, b.teks().strip(), b.merujuk()).update();
            }
            return null;
        });
    }

    /** Replaces the clauses; their labels follow their order (design section 1). */
    public void simpanDiktum(UUID id, List<String> isi) {
        jalankan(() -> {
            wajibDraf(id);
            List<String> ada = isi.stream().filter(t -> t != null && !t.isBlank()).map(String::strip).toList();
            periksaJumlahDiktum(ada);
            db.sql("delete from diktum where keputusan_id = ?").param(id).update();
            for (int i = 0; i < ada.size(); i++) {
                db.sql("insert into diktum (id, keputusan_id, urutan, teks) values (?, ?, ?, ?)")
                    .params(Uuid7.baru(), id, i + 1, ada.get(i)).update();
            }
            return null;
        });
    }

    private static void periksaJumlahDiktum(List<String> diktum) {
        if (diktum.size() > LABEL.size()) {
            throw new PerubahanDitolak("diktum_terlalu_banyak", "Diktum paling banyak " + LABEL.size() + ".");
        }
    }

    public void tambahLampiran(UUID id, String judul, String nama, byte[] isi) {
        wajib(judul, "judul_wajib", "Isi judul lampiran.");
        wajibPdf(nama, isi);
        PenggabungLampiran.periksa(nama, isi);
        jalankan(() -> {
            wajibDraf(id);
            int urutan = db.sql("select coalesce(max(urutan), 0) + 1 from lampiran_keputusan where keputusan_id = ?")
                .param(id).query(Integer.class).single();
            db.sql("""
                    insert into lampiran_keputusan (id, keputusan_id, urutan, judul, berkas_sha256, berkas_nama)
                    values (?, ?, ?, ?, ?, ?)""")
                .params(Uuid7.baru(), id, urutan, judul.strip(), berkas.simpan(isi), nama).update();
            return null;
        });
    }

    public void hapusLampiran(UUID id, UUID lampiran) {
        jalankan(() -> {
            wajibDraf(id);
            db.sql("delete from lampiran_keputusan where id = ? and keputusan_id = ?").params(lampiran, id).update();
            return null;
        });
    }

    /**
     * Attaches a draft change set (design section 4): the decree becomes its basis, its effective
     * date must be the decree's, and the issuing position's signature completes its last step.
     */
    public void tautkanPerubahan(UUID id, UUID perubahanId) {
        jalankan(() -> {
            Baris k = wajibDraf(id);
            if (k.perubahanId() != null) {
                throw new PerubahanDitolak("keputusan_sudah_berperubahan", "Keputusan ini sudah membawa perubahan.");
            }
            Perubahan p = perubahan.baca(perubahanId);
            if (!p.rute().equals("persetujuan")) {
                throw new PerubahanDitolak("rute_bukan_persetujuan",
                    "Perubahan yang dibawa keputusan yang diterbitkan melalui rute persetujuan.");
            }
            if (!p.tanggalBerlaku().equals(k.tanggalBerlaku())) {
                throw tanggalBeda();
            }
            perubahan.tautkanKeputusan(perubahanId, id, jabatanPenerbit(k.penerbit(), hariIni()),
                "Keputusan tentang " + k.tentang());
            db.sql("update keputusan set " + Pelaku.UBAH + ", perubahan_id = ? where id = ?").params(perubahanId, id).update();
            jejak.catat("tautkan_perubahan", Peran.ADMIN_ORGANISASI, "keputusan", id,
                "Melampirkan perubahan " + p.judul() + " pada keputusan " + k.tentang());
            return null;
        });
    }

    public void lepasPerubahan(UUID id) {
        jalankan(() -> {
            Baris k = wajibDraf(id);
            if (k.perubahanId() != null) {
                perubahan.tautkanKeputusan(k.perubahanId(), null, null, null);
                db.sql("update keputusan set " + Pelaku.UBAH + ", perubahan_id = null where id = ?").param(id).update();
            }
            return null;
        });
    }

    /** Amends or revokes a decree already set (DEC-20). {@code diktum} null: the whole decree. */
    public void tambahRelasi(UUID id, UUID terhadap, String jenis, Integer diktum) {
        jalankan(() -> {
            wajibDraf(id);
            if (id.equals(terhadap)) {
                throw new PerubahanDitolak("relasi_bukan_diri", "Keputusan tidak dapat mengubah atau mencabut dirinya.");
            }
            Baris t = baris(terhadap);
            if (!t.status().equals("ditetapkan") && !t.status().equals("dicatat") || t.tanggalDitetapkan().isAfter(hariIni())) {
                throw new PerubahanDitolak("relasi_ke_keputusan_belum_ditetapkan",
                    "Keputusan yang diubah atau dicabut harus sudah ditetapkan, tidak bertanggal sesudah keputusan ini.");
            }
            db.sql("insert into relasi_keputusan (id, keputusan_id, terhadap_id, jenis, diktum) values (?, ?, ?, ?, ?)")
                .params(Uuid7.baru(), id, terhadap, jenis, diktum).update();
            return null;
        });
    }

    public void hapusRelasi(UUID id, UUID relasi) {
        jalankan(() -> {
            wajibDraf(id);
            db.sql("delete from relasi_keputusan where id = ? and keputusan_id = ?").params(relasi, id).update();
            return null;
        });
    }

    /** A controlled-document revision the decree adopts (design section 4). */
    public void tambahDokumen(UUID id, UUID dokumenTerkendali, String jenis, String klas, String judul) {
        jalankan(() -> {
            wajibDraf(id);
            db.sql("""
                    insert into keputusan_dokumen (id, keputusan_id, dokumen_terkendali_id, jenis_dokumen, klas, judul)
                    values (?, ?, ?, ?, ?, ?)""")
                .params(Uuid7.baru(), id, dokumenTerkendali, kosong(jenis), kosong(klas), kosong(judul)).update();
            return null;
        });
    }

    public void tambahPembaca(UUID id, Pembaca p) {
        jalankan(() -> {
            wajibDraf(id);
            sisipkanPembaca(id, p, null);
            return null;
        });
    }

    public void hapusPembaca(UUID id, UUID pembaca) {
        jalankan(() -> {
            wajibDraf(id);
            db.sql("delete from pembaca_keputusan where id = ? and keputusan_id = ?").params(pembaca, id).update();
            return null;
        });
    }

    /** Widens the readers after the draft, with a reason (DEC-53). Readers are never removed. */
    public void perlebarPembaca(UUID id, Pembaca p, String alasan) {
        wajib(alasan, "alasan_pembaca_wajib", "Isi alasan menambah pembaca.");
        jalankan(() -> {
            Baris k = kunci(id);
            if (k.disiapkan()) {
                throw new PerubahanDitolak("keputusan_masih_draf", "Pembaca draf diatur pada halaman draf.");
            }
            sisipkanPembaca(id, p, alasan.strip());
            jejak.catat("perlebar_pembaca", Peran.ADMIN_ORGANISASI, "keputusan", id,
                "Menambah pembaca keputusan " + k.tentang() + " (" + p.jenis() + "). Alasan: " + alasan.strip());
            return null;
        });
    }

    private void sisipkanPembaca(UUID id, Pembaca p, String alasan) {
        UUID jabatan = p.jenis().equals("jabatan") ? p.sasaran() : null;
        UUID unit = p.jenis().equals("unit") ? p.sasaran() : null;
        UUID orang = p.jenis().equals("orang") ? p.sasaran() : null;
        db.sql("""
                insert into pembaca_keputusan (id, keputusan_id, jenis, jabatan_id, unit_id, orang_id, alasan)
                values (?, ?, ?, ?, ?, ?, ?) on conflict on constraint pembaca_unik do nothing""")
            .params(Uuid7.baru(), id, p.jenis(), jabatan, unit, orang, alasan).update();
    }

    /** The PDF as it would be rendered today, attachments included, marked as a draft, with no number. */
    public byte[] pratinjau(UUID id) {
        Baris k = baris(id);
        LocalDate t = hariIni();
        Optional<Pelaksana> p = pelaksana(k.penerbit(), t).stream().findFirst();
        return susun(data(k, t, "…", "…", LayananPengajuan.Penandatangan.blok(
            p.map(Pelaksana::sebutan).orElse(namaJabatanPenerbit(k.penerbit(), t)),
            p.map(Pelaksana::namaLengkap).orElse("…"), "…")), k.id(), true).pdf();
    }

    /**
     * As {@link #pratinjau(UUID)}, for a decree nobody has drafted (INT-50): checked as a draft, and
     * nothing is written. {@code bagian}: the texts by part.
     */
    public byte[] pratinjau(Draf d, Map<String, List<String>> bagian, List<String> diktum, List<LampiranPdf> lampiran) {
        periksaDraf(d);
        periksaJumlahDiktum(diktum);
        String jabatan = namaJabatanPenerbit(d.penerbit(), hariIni());
        Map<String, Object> data = data(jabatan, d.tentang().strip(), d.tempat().strip(), bagian, diktum,
            lampiran.stream().map(LampiranPdf::judul).toList(), "…", "…", LayananPengajuan.Penandatangan.blok(jabatan, "…", "…"));
        return gabung(data, lampiran.stream().map(LampiranPdf::pdf).toList(), true).pdf();
    }

    // --- Setting and signing (DEC-10 to DEC-16)

    /**
     * Sets the decree and sends it to Tawqi (DEC-10): checks, number, PDF, submission round in one
     * transaction; the call to Tawqi after it commits. A reviewed decree takes no reason;
     * {@code alasanTanpaTelaah} is the administrator's for a draft of no unit sent without a review (DEC-65).
     */
    public Kiriman ajukan(UUID id, String alasanTanpaTelaah) {
        UUID round = jalankan(() -> {
            if (!baris(id).asal().equals("diterbitkan")) {
                throw new PerubahanDitolak("keputusan_bukan_terbitan", "Keputusan pihak luar dicatat, tidak diajukan.");
            }
            Baris k = kunci(id);
            periksaTelaah(k, alasanTanpaTelaah);
            periksaLengkap(k);
            if (k.perubahanId() != null) {
                if (!persetujuan.siapDitandatangani(k.perubahanId())) {
                    throw new PerubahanDitolak("perubahan_belum_disetujui",
                        "Perubahan yang dibawa keputusan ini belum disetujui pada rute persetujuannya.");
                }
                if (!perubahan.baca(k.perubahanId()).tanggalBerlaku().equals(k.tanggalBerlaku())) {
                    throw tanggalBeda();
                }
            }
            LocalDate t = hariIni();
            LayananPengajuan.Penandatangan ttd = periksaPenandatangan(k.penerbit(), t);
            UUID nomor = register.alokasi(new LayananRegister.Permintaan("SK", k.penerbit(), k.klas(), null, t,
                k.tentang(), "keputusan:" + id, null, false));
            String teks = register.nomor(nomor).teks();
            PenyusunNaskah.Hasil h = susun(k, teks, t, ttd);
            db.sql("update keputusan set " + Pelaku.UBAH + """
                    , status = 'menunggu_tanda_tangan', nomor_id = ?, nomor_teks = ?, tanggal_ditetapkan = ?,
                        tanggal_berlaku = case when berlaku_sejak_ditetapkan then ? else tanggal_berlaku end,
                        penandatangan_orang_id = ?, penandatangan_nama = ?, penandatangan_sebutan = ?,
                        draf_sha256 = ?, alasan_kembali = null, dikembalikan_oleh = null, alasan_tanpa_telaah = ?
                    where id = ?""")
                .params(nomor, teks, t, t, ttd.orangId(), ttd.namaLengkap(), ttd.sebutan(), berkas.simpan(h.pdf()),
                    kosong(alasanTanpaTelaah), id)
                .update();
            UUID p = pengajuan.siapkan("keputusan", id, List.of(ttd), LayananPengajuan.kotak(h, 1));
            jejak.catat("ajukan_keputusan", Peran.ADMIN_ORGANISASI, "keputusan", id,
                "Menetapkan " + teks + " tentang " + k.tentang() + " untuk ditandatangani " + ttd.namaLengkap()
                    + (k.status().equals("draf") ? ". Tanpa telaah: " + alasanTanpaTelaah.strip() : ""));
            return p;
        });
        return kirim(round);
    }

    private void periksaTelaah(Baris k, String alasan) {
        switch (k.status()) {
            case "disetujui" -> {
                if (kosong(alasan) != null) {
                    throw new PerubahanDitolak("telaah_sudah_selesai", "Keputusan ini sudah ditelaah; alasan tanpa telaah tidak diisi.");
                }
            }
            case "ditelaah" -> throw new PerubahanDitolak("telaah_belum_selesai", "Keputusan ini masih ditelaah.");
            case "draf" -> {
                if (k.unitPenyusunId() != null) {
                    throw new PerubahanDitolak("telaah_wajib", "Draf yang disusun unit ditetapkan setelah ditelaah.");
                }
                wajib(alasan, "alasan_tanpa_telaah_wajib", "Kirim keputusan ini untuk ditelaah, atau isi alasan menetapkannya tanpa telaah.");
            }
            default -> throw bukanDraf();
        }
    }

    /** What a decree needs before anyone else reads it, reviewer or signer. */
    void periksaLengkap(Baris k) {
        int diktum = db.sql("select count(*) from diktum where keputusan_id = ?").param(k.id()).query(Integer.class).single();
        if (diktum == 0) {
            throw new PerubahanDitolak("diktum_wajib", "Keputusan belum memiliki diktum.");
        }
        int pembaca = db.sql("select count(*) from pembaca_keputusan where keputusan_id = ?").param(k.id())
            .query(Integer.class).single();
        if (pembaca == 0) {
            throw new PerubahanDitolak("pembaca_wajib", "Pilih siapa yang dapat membaca keputusan ini.");
        }
        for (AkibatKeputusan a : akibat) {
            a.periksaSebelumAjukan(k.id());
        }
    }

    /** As the audit trail names who works on a draft: its unit's drafter, or the administrator. */
    String kapasitas(Baris k) {
        boolean penyusun = k.unitPenyusunId() != null && db.sql("""
                select not exists (select 1 from akun a join peran_orang p on p.orang_id = a.orang_id
                                   where a.id = ? and p.peran = ? and p.dicabut_pada is null)""")
            .params(Pelaku.wajib(), Peran.ADMIN_ORGANISASI.kode()).query(Boolean.class).single();
        return penyusun ? "penyusun" : Peran.ADMIN_ORGANISASI.kode();
    }

    /** Sends a prepared or failed round again (DEC-15): the same external reference, so a repeat is safe. */
    public Kiriman kirimUlang(UUID id) {
        UUID round = pengajuan.gagalTerakhir("keputusan", id)
            .orElseThrow(() -> new PerubahanDitolak("tidak_ada_kiriman_gagal", "Tidak ada pengiriman yang gagal."));
        return kirim(round);
    }

    /** Withdraws a round Tawqi never accepted: the number is cancelled and the decree is a draft again (DEC-15). */
    public void tarik(UUID id) {
        jalankan(() -> {
            Baris k = wajibMenunggu(id);
            UUID round = pengajuan.gagalTerakhir("keputusan", id)
                .orElseThrow(() -> new PerubahanDitolak("tidak_ada_kiriman_gagal",
                    "Hanya pengiriman yang gagal yang dapat ditarik."));
            register.batalkan(k.nomorId(), "pengiriman ke Tawqi gagal");
            pengajuan.selesai(round, "ditarik", null, null);
            kembaliKeDraf(id, null, null);
            jejak.catat("tarik_keputusan", Peran.ADMIN_ORGANISASI, "keputusan", id,
                "Menarik " + k.nomorTeks() + " setelah pengiriman ke Tawqi gagal; nomor dibatalkan");
            return null;
        });
    }

    private Kiriman kirim(UUID round) {
        UUID id = pengajuan.pengajuan(round).pemilikId();
        Baris k = baris(id);
        LayananPengajuan.Kiriman x = pengajuan.kirim(round, berkas.baca(k.drafSha256()),
            "Keputusan " + k.nomorTeks() + " tentang " + k.tentang(), KlienTawqi.Subjek.naskah(k.nomorTeks()),
            k.tanggalDitetapkan(), "keputusan",
            new LayananPengajuan.Konteks("keputusan", k.id(), k.nomorTeks(), Peran.ADMIN_ORGANISASI.kode()));
        return new Kiriman(k.nomorTeks(), x.terkirim(), x.galat());
    }

    /** The decree as it goes to its signer: number, date set, signer's name. */
    private PenyusunNaskah.Hasil susun(Baris k, String nomor, LocalDate ditetapkan, LayananPengajuan.Penandatangan ttd) {
        PenyusunNaskah.Hasil h = susun(data(k, ditetapkan, nomor, tgl.hari(ditetapkan), ttd.cetak()),
            k.id(), false);
        if (h.pdf().length > ukuranMaks.toBytes()) {
            throw new PerubahanDitolak("naskah_terlalu_besar", ("Naskah beserta lampirannya berukuran %.1f MB; Tawqi menerima "
                + "paling besar %d MB. Perkecil berkas lampirannya.").formatted(h.pdf().length / 1048576.0, ukuranMaks.toMegabytes()));
        }
        return h;
    }

    /** The decree and its attachments as one file, so one signature covers both (DEC-18). */
    private PenyusunNaskah.Hasil susun(Map<String, Object> data, UUID id, boolean draf) {
        return gabung(data, db.sql("select berkas_sha256 from lampiran_keputusan where keputusan_id = ? order by urutan")
            .param(id).query(String.class).list().stream().map(berkas::baca).toList(), draf);
    }

    private PenyusunNaskah.Hasil gabung(Map<String, Object> data, List<byte[]> lampiran, boolean draf) {
        PenyusunNaskah.Hasil h = penyusun.susun("keputusan", data, draf);
        return new PenyusunNaskah.Hasil(penggabung.gabung(h.pdf(), lampiran, "Keputusan " + data.get("jabatan"),
            (String) data.get("nomor"), (String) data.get("tanggal"), draf), h.kotak());
    }

    @Override
    public String pemilik() {
        return "keputusan";
    }

    /** Submissions waiting longer than the configured time, checked with Tawqi (DEC-14). */
    public void periksaTertunda() {
        pengajuan.periksaTertunda();
    }

    @Override
    public void ditandatangani(LayananPengajuan.Pengajuan p, KlienTawqi.Dokumen d, byte[] pdf, String sumber) {
        List<String> dicabut = jalankan(() -> {
            Baris k = wajibMenunggu(p.pemilikId());
            String nama = k.nomorTeks().replace('/', '-') + ".pdf";
            register.lampirkan(k.nomorId(), nama, pdf);
            db.sql("update keputusan set " + Pelaku.UBAH + """
                    , status = 'ditetapkan', berkas_sha256 = ?, berkas_nama = ? where id = ?""")
                .params(berkas.simpan(pdf), nama, k.id()).update();
            pengajuan.selesai(p.id(), "ditandatangani", d.documentCode(), null);
            if (k.perubahanId() != null) {
                persetujuan.putuskanLewatTandaTangan(k.perubahanId(), k.penandatanganOrangId(), d.documentCode());
            }
            for (DokumenDiberlakukan x : db.sql("""
                    select dokumen_terkendali_id, jenis_dokumen, klas, judul from keputusan_dokumen where keputusan_id = ?""")
                    .param(k.id()).query(DokumenDiberlakukan.class).list()) {
                if (x.dokumenTerkendaliId() != null) {
                    agenda.revisi(x.dokumenTerkendaliId(), k.nomorId());
                } else {
                    agenda.dokumenBaru(x.jenisDokumen(), x.klas(), x.judul(), k.nomorId());
                }
            }
            for (AkibatKeputusan a : akibat) {
                a.ditetapkan(k.id());
            }
            jejak.catat("keputusan_ditetapkan", "tawqi", "keputusan", k.id(),
                k.nomorTeks() + " ditandatangani " + k.penandatanganNama() + " (" + d.documentCode() + "; " + sumber + ")");
            return db.sql("""
                    select pt.dokumen_tawqi_id from relasi_keputusan r
                    join pengajuan_tawqi pt on pt.keputusan_id = r.terhadap_id and pt.status = 'ditandatangani'
                    where r.keputusan_id = ? and r.jenis = 'mencabut' and r.diktum is null""")
                .param(k.id()).query(String.class).list();
        });
        // DEC-16: the revoked decree's verify page says so. A failure is reported, not retried.
        Baris k = baris(p.pemilikId());
        for (String id : dicabut) {
            try {
                tawqi.cabut(id, "Dicabut dengan Keputusan " + k.nomorTeks());
                jejak.catat("cabut_dokumen_tawqi", "tawqi", "keputusan", k.id(),
                    "Dokumen Tawqi " + id + " dicabut dengan " + k.nomorTeks());
            } catch (KlienTawqi.TawqiGagal e) {
                LOG.error("Pencabutan dokumen Tawqi {} oleh {} gagal: {}", id, k.nomorTeks(), e.getMessage());
                jejak.catat("cabut_dokumen_tawqi_gagal", "tawqi", "keputusan", k.id(),
                    "Pencabutan dokumen Tawqi " + id + " gagal: " + e.getMessage());
            }
        }
    }

    private record DokumenDiberlakukan(UUID dokumenTerkendaliId, String jenisDokumen, String klas, String judul) {
    }

    /** The signer's term ended while it waited: a new round to the next holder, same number (DEC-14). */
    @Override
    public void berakhir(LayananPengajuan.Pengajuan p, KlienTawqi.Dokumen d, String alasan, String sumber) {
        jalankan(() -> {
            Baris k = wajibMenunggu(p.pemilikId());
            pengajuan.selesai(p.id(), "berakhir", null, alasan);
            jejak.catat("keputusan_menunggu_penanda", "tawqi", "keputusan", k.id(),
                k.nomorTeks() + " menunggu penanda tangan baru: " + alasan + " (" + sumber + ")");
            return null;
        });
    }

    /** Resubmits after the signer's holding ended (DEC-14): checked again, same number, re-rendered. */
    @Override
    public LayananPengajuan.Kiriman ajukanUlang(UUID id) {
        UUID baru = jalankan(() -> {
            Baris k = wajibMenunggu(id);
            LayananPengajuan.Penandatangan ttd = periksaPenandatangan(k.penerbit(), hariIni());
            PenyusunNaskah.Hasil h = susun(k, k.nomorTeks(), k.tanggalDitetapkan(), ttd);
            db.sql("update keputusan set " + Pelaku.UBAH + """
                    , penandatangan_orang_id = ?, penandatangan_nama = ?, penandatangan_sebutan = ?,
                        draf_sha256 = ?
                    where id = ?""")
                .params(ttd.orangId(), ttd.namaLengkap(), ttd.sebutan(), berkas.simpan(h.pdf()), k.id()).update();
            UUID x = pengajuan.siapkan("keputusan", k.id(), List.of(ttd), LayananPengajuan.kotak(h, 1));
            jejak.catat("ajukan_ulang_keputusan", "tawqi", "keputusan", k.id(),
                k.nomorTeks() + " diajukan ulang kepada " + ttd.namaLengkap() + " sesudah masa jabatan penanda tangan berakhir");
            return x;
        });
        Kiriman k = kirim(baru);
        return new LayananPengajuan.Kiriman(k.terkirim(), k.galat());
    }

    @Override
    public String label(UUID id) {
        Baris k = baris(id);
        return "Keputusan " + k.nomorTeks() + " tentang " + k.tentang();
    }

    @Override
    public String rujukan(UUID id) {
        return "keputusan:" + id;
    }

    /** The signer rejected: the number is cancelled and the decree is a draft again (DEC-14, R2). */
    @Override
    public void ditolak(LayananPengajuan.Pengajuan p, KlienTawqi.Dokumen d, String alasan, String sumber) {
        jalankan(() -> {
            Baris k = wajibMenunggu(p.pemilikId());
            register.batalkan(k.nomorId(), "Ditolak penanda tangan: " + alasan);
            pengajuan.selesai(p.id(), "ditolak", null, alasan);
            if (k.perubahanId() != null) {
                persetujuan.kembalikanLewatTandaTangan(k.perubahanId(), k.penandatanganOrangId(), alasan,
                    d.documentCode());
            }
            kembaliKeDraf(k.id(), alasan, "penanda tangan");
            jejak.catat("keputusan_ditolak", "tawqi", "keputusan", k.id(),
                k.nomorTeks() + " ditolak " + k.penandatanganNama() + ": " + alasan + "; nomor dibatalkan (" + sumber + ")");
            return null;
        });
    }

    /** {@code oleh}: who returned it, as a page shows it; null with a null reason. */
    void kembaliKeDraf(UUID id, String alasan, String oleh) {
        db.sql("update keputusan set " + Pelaku.UBAH + """
                , status = 'draf', nomor_id = null, nomor_teks = null, tanggal_ditetapkan = null,
                    tanggal_berlaku = case when berlaku_sejak_ditetapkan then null else tanggal_berlaku end,
                    penandatangan_orang_id = null, penandatangan_nama = null, penandatangan_sebutan = null,
                    draf_sha256 = null, alasan_tanpa_telaah = null, alasan_kembali = ?, dikembalikan_oleh = ?
                where id = ?""").params(alasan, oleh, id).update();
    }

    // --- External decrees (DEC-40)

    public UUID catatEksternal(Eksternal e) {
        wajib(e.penerbitLuar(), "penerbit_wajib", "Isi penerbit keputusan.");
        wajib(e.nomor(), "nomor_wajib", "Isi nomor keputusan sebagaimana tercetak.");
        wajib(e.tentang(), "tentang_wajib", "Isi tentang apa keputusan ini.");
        if (e.tanggal() == null || e.tanggalBerlaku() == null || e.diterima() == null) {
            throw new PerubahanDitolak("tanggal_wajib", "Isi tanggal penetapan, tanggal berlaku, dan tanggal diterima.");
        }
        if (e.pembaca().isEmpty()) {
            throw new PerubahanDitolak("pembaca_wajib", "Pilih siapa yang dapat membaca keputusan ini.");
        }
        wajibPdf(e.berkasNama(), e.berkas());
        return jalankan(() -> {
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into keputusan (id, asal, status, penerbit_luar, tentang, tanggal_berlaku,
                        berlaku_sejak_ditetapkan, berlaku_sampai)
                    values (?, 'eksternal', 'draf', ?, ?, ?, false, ?)""")
                .params(id, e.penerbitLuar().strip(), e.tentang().strip(), e.tanggalBerlaku(), e.berlakuSampai()).update();
            for (Pembaca p : e.pembaca()) {
                sisipkanPembaca(id, p, null);
            }
            if (e.perubahanId() != null) {
                Perubahan p = perubahan.baca(e.perubahanId());
                if (!p.rute().equals("catat_saja")) {
                    throw new PerubahanDitolak("rute_bukan_catat_saja",
                        "Perubahan dari keputusan pihak luar dicatat melalui rute catat saja.");
                }
                if (!p.tanggalBerlaku().equals(e.tanggalBerlaku())) {
                    throw tanggalBeda();
                }
                perubahan.tautkanKeputusan(e.perubahanId(), id, null,
                    "Keputusan " + e.penerbitLuar().strip() + " Nomor " + e.nomor().strip());
                db.sql("update keputusan set " + Pelaku.UBAH + ", perubahan_id = ? where id = ?").params(e.perubahanId(), id).update();
                perubahan.berlakukan(e.perubahanId());
            }
            String noAgenda = agenda.catatMasuk(new LayananAgenda.Masuk(e.nomor().strip(), e.penerbitLuar().strip(),
                e.tanggal(), e.diterima(), e.tentang().strip(), "keputusan:" + id));
            db.sql("update keputusan set " + Pelaku.UBAH + """
                    , status = 'dicatat', nomor_teks = ?, tanggal_ditetapkan = ?, agenda = ?,
                        berkas_sha256 = ?, berkas_nama = ?
                    where id = ?""")
                .params(e.nomor().strip(), e.tanggal(), noAgenda, berkas.simpan(e.berkas()), e.berkasNama(), id).update();
            jejak.catat("catat_keputusan_eksternal", Peran.ADMIN_ORGANISASI, "keputusan", id,
                "Mencatat keputusan " + e.penerbitLuar().strip() + " " + e.nomor().strip() + " (" + noAgenda + ")");
            return id;
        });
    }

    // --- Reading for other classes of this module

    record Baris(UUID id, String asal, String status, String penerbit, String penerbitLuar, String klas, String tentang,
                 String tempat, LocalDate tanggalBerlaku, boolean berlakuSejakDitetapkan, LocalDate berlakuSampai, UUID nomorId, String nomorTeks,
                 LocalDate tanggalDitetapkan, UUID penandatanganOrangId, String penandatanganNama,
                 String penandatanganSebutan, UUID perubahanId, String drafSha256, String berkasSha256,
                 String berkasNama, String alasanKembali, String agenda, UUID unitPenyusunId,
                 UUID telaahDiajukanOleh, String alasanTanpaTelaah, String dikembalikanOleh) {

        /** Not yet sent to its signer: no number, and read only by those who work on it (DEC-68). */
        public boolean disiapkan() {
            return DISIAPKAN.contains(status);
        }
    }

    static final List<String> DISIAPKAN = List.of("draf", "ditelaah", "disetujui");

    static final String KOLOM_BARIS = """
            select id, asal, status, penerbit, penerbit_luar, klas, tentang, tempat, tanggal_berlaku,
                   berlaku_sejak_ditetapkan, berlaku_sampai, nomor_id, nomor_teks, tanggal_ditetapkan, penandatangan_orang_id, penandatangan_nama,
                   penandatangan_sebutan, perubahan_id, draf_sha256, berkas_sha256, berkas_nama, alasan_kembali, agenda,
                   unit_penyusun_id, telaah_diajukan_oleh, alasan_tanpa_telaah, dikembalikan_oleh
            from keputusan where id = ?""";

    Baris baris(UUID id) {
        return db.sql(KOLOM_BARIS).param(id).query(Baris.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("keputusan_tidak_ada", "Keputusan tidak ada."));
    }

    /** The signed file, or the recorded scan. */
    public byte[] berkas(UUID id) {
        Baris k = baris(id);
        if (k.berkasSha256() == null) {
            throw new PerubahanDitolak("keputusan_tanpa_berkas", "Keputusan ini belum ditandatangani.");
        }
        return berkas.baca(k.berkasSha256());
    }

    public byte[] berkasLampiran(UUID id, UUID lampiran) {
        String hash = db.sql("select berkas_sha256 from lampiran_keputusan where id = ? and keputusan_id = ?")
            .params(lampiran, id).query(String.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("lampiran_tidak_ada", "Lampiran tidak ada."));
        return berkas.baca(hash);
    }

    /**
     * The decree, locked until the transaction ends. Every change to a decree or its parts starts
     * here: an edit and a submission at the same time follow each other, and the second one sees
     * the status the first one left.
     */
    Baris kunci(UUID id) {
        db.sql("select id from keputusan where id = ? for update").param(id).query(UUID.class).optional();
        return baris(id);
    }

    Baris wajibDraf(UUID id) {
        Baris k = kunci(id);
        if (!k.status().equals("draf")) {
            throw bukanDraf();
        }
        return k;
    }

    private static PerubahanDitolak bukanDraf() {
        return new PerubahanDitolak("keputusan_bukan_draf", "Keputusan ini sudah dikirim; isinya tidak dapat diubah.");
    }

    /** A decree out for signature: the only one an outcome from Tawqi may change. */
    private Baris wajibMenunggu(UUID id) {
        Baris k = kunci(id);
        if (!k.status().equals("menunggu_tanda_tangan")) {
            throw new PerubahanDitolak("keputusan_tetap",
                "Keputusan %s berstatus %s, tidak menunggu tanda tangan.".formatted(id, k.status()));
        }
        return k;
    }

    // --- Signer (DEC-11, DEC-12)

    record Pelaksana(UUID orangId, String status, String sebutan, String namaLengkap) {
    }

    private List<Pelaksana> pelaksana(String penerbit, LocalDate t) {
        return db.sql("""
                select x.orang_id, x.status, x.sebutan_jabatan as sebutan,
                       concat_ws(', ', concat_ws(' ', g.gelar_depan, o.nama), nullif(g.gelar_belakang, '')) as nama_lengkap
                from penerbit pn
                cross join lateral pelaksana_jabatan(pn.jabatan_id, ?) x
                join orang o on o.id = x.orang_id
                left join orang_gelar g on g.orang_id = o.id and g.berlaku @> ?::date
                where pn.kode = ? and pn.berlaku @> ?::date""").params(t, t, penerbit, t).query(Pelaksana.class).list();
    }

    private UUID jabatanPenerbit(String penerbit, LocalDate t) {
        return db.sql("select jabatan_id from penerbit where kode = ? and berlaku @> ?::date").params(penerbit, t)
            .query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("kode_tidak_berlaku", "Penerbit " + penerbit + " tidak berlaku."));
    }

    private String namaJabatanPenerbit(String penerbit, LocalDate t) {
        return db.sql("select nama from nama_jabatan_pada(?, ?)").params(jabatanPenerbit(penerbit, t), t)
            .query(String.class).single();
    }

    /** Whether the person exercising the issuing position may sign today, here and in Tawqi (DEC-11, DEC-12). */
    private LayananPengajuan.Penandatangan periksaPenandatangan(String penerbit, LocalDate t) {
        return pengajuan.periksaPenanda(jabatanPenerbit(penerbit, t), t, "plh_tidak_menandatangani_keputusan",
            "keputusan");
    }

    // --- Rendering data (design section 3)

    private Map<String, Object> data(Baris k, LocalDate pada, String nomor, String tanggal,
                                     Map<String, Object> penanda) {
        Map<String, List<String>> bagian = new LinkedHashMap<>();
        for (String jenis : BAGIAN) {
            bagian.put(jenis, db.sql("select teks from keputusan_bagian where keputusan_id = ? and jenis = ? order by urutan")
                .params(k.id(), jenis).query(String.class).list());
        }
        return data(namaJabatanPenerbit(k.penerbit(), pada), k.tentang(), k.tempat(), bagian,
            db.sql("select teks from diktum where keputusan_id = ? order by urutan").param(k.id()).query(String.class).list(),
            db.sql("select judul from lampiran_keputusan where keputusan_id = ? order by urutan").param(k.id())
                .query(String.class).list(), nomor, tanggal, penanda);
    }

    /** The parts printed as lists, in the order of {@code keputusan_bagian.jenis}. */
    private static final List<String> BAGIAN = List.of("menimbang", "mengingat", "memperhatikan", "tembusan");

    /** What {@code naskah/keputusan.typ} reads. */
    private static Map<String, Object> data(String jabatan, String tentang, String tempat, Map<String, List<String>> bagian,
                                            List<String> diktum, List<String> lampiran, String nomor, String tanggal,
                                            Map<String, Object> penanda) {
        if (!bagian.keySet().containsAll(BAGIAN)) {
            throw new IllegalArgumentException("bagian keputusan tidak lengkap: " + bagian.keySet());
        }
        Map<String, Object> d = new LinkedHashMap<>(bagian);
        d.put("jabatan", jabatan);
        d.put("nomor", nomor);
        d.put("tentang", tentang);
        List<Map<String, String>> dk = new ArrayList<>();
        for (int i = 0; i < diktum.size(); i++) {
            dk.add(Map.of("label", LABEL.get(i), "teks", diktum.get(i)));
        }
        d.put("diktum", dk);
        d.put("lampiran", lampiran);
        d.put("tempat", tempat);
        d.put("tanggal", tanggal);
        d.put("penanda", penanda);
        return d;
    }

    // --- Helpers

    private static PerubahanDitolak tanggalBeda() {
        return new PerubahanDitolak("tanggal_berlaku_beda",
            "Tanggal berlaku keputusan dan perubahan yang dibawanya harus sama.");
    }

    static void wajib(String s, String aturan, String pesan) {
        if (s == null || s.isBlank()) {
            throw new PerubahanDitolak(aturan, pesan);
        }
    }

    private static void wajibPdf(String nama, byte[] isi) {
        if (isi == null || isi.length < TANDA_PDF.length || !Arrays.equals(Arrays.copyOf(isi, TANDA_PDF.length), TANDA_PDF)) {
            throw new PerubahanDitolak("berkas_bukan_pdf", "Berkas " + nama + " bukan PDF.");
        }
    }

    static String kosong(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(tx -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
