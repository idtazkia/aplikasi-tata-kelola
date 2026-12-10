package id.ac.tazkia.tatakelola.keputusan;

import id.ac.tazkia.tatakelola.bersama.FormatTanggal;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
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

/**
 * Decrees: drafting, setting and signing through Tawqi, outcomes, external decrees (DEC-01 to
 * DEC-40; design sections 1 to 7). Every refusal is a {@link PerubahanDitolak} with its rule.
 * Calls to Tawqi happen outside the database transaction that allocated the number (design
 * section 2), so Tawqi never holds a document whose number was rolled back.
 */
@Service
public class LayananKeputusan {

    private static final Logger LOG = LoggerFactory.getLogger(LayananKeputusan.class);

    /** The header of a draft. {@code tanggalBerlaku} is required: there is no default effective date. */
    public record Draf(String penerbit, String klas, String tentang, String tempat, LocalDate tanggalBerlaku,
                       LocalDate berlakuSampai) {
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
    private final PenyusunNaskah penyusun;
    private final FormatTanggal tgl;
    private final PengaturanKeputusan.Tawqi pengaturanTawqi;

    LayananKeputusan(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, PenyimpananBerkas berkas,
                     LayananRegister register, LayananAgenda agenda, LayananPerubahan perubahan,
                     LayananPersetujuan persetujuan, KlienTawqi tawqi, PenyusunNaskah penyusun, FormatTanggal tgl,
                     PengaturanKeputusan.Tawqi pengaturanTawqi) {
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
        this.penyusun = penyusun;
        this.tgl = tgl;
        this.pengaturanTawqi = pengaturanTawqi;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- Drafting (DEC-01 to DEC-03)

    public UUID buatDraf(Draf d) {
        return jalankan(() -> {
            periksaDraf(d);
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into keputusan (id, asal, status, penerbit, klas, tentang, tempat, tanggal_berlaku, berlaku_sampai)
                    values (?, 'diterbitkan', 'draf', ?, ?, ?, ?, ?, ?)""")
                .params(id, d.penerbit(), d.klas(), d.tentang().strip(), d.tempat().strip(), d.tanggalBerlaku(),
                    d.berlakuSampai()).update();
            jejak.catat("draf_keputusan", Peran.ADMIN_ORGANISASI, "keputusan", id, "Menyusun draf keputusan " + d.tentang().strip());
            return id;
        });
    }

    public void ubahDraf(UUID id, Draf d) {
        jalankan(() -> {
            Baris k = wajibDraf(id);
            periksaDraf(d);
            if (k.perubahanId() != null && !d.tanggalBerlaku().equals(perubahan.baca(k.perubahanId()).tanggalBerlaku())) {
                throw tanggalBeda();
            }
            db.sql("""
                    update keputusan set penerbit = ?, klas = ?, tentang = ?, tempat = ?, tanggal_berlaku = ?, berlaku_sampai = ?
                    where id = ?""")
                .params(d.penerbit(), d.klas(), d.tentang().strip(), d.tempat().strip(), d.tanggalBerlaku(),
                    d.berlakuSampai(), id).update();
            jejak.catat("ubah_draf_keputusan", Peran.ADMIN_ORGANISASI, "keputusan", id, "Mengubah draf " + d.tentang().strip());
            return null;
        });
    }

    private void periksaDraf(Draf d) {
        wajib(d.penerbit(), "penerbit_wajib", "Pilih penerbit.");
        wajib(d.klas(), "kode_wajib", "Pilih klasifikasi.");
        wajib(d.tentang(), "tentang_wajib", "Isi tentang apa keputusan ini.");
        wajib(d.tempat(), "tempat_wajib", "Isi tempat penetapan.");
        if (d.tanggalBerlaku() == null) {
            throw new PerubahanDitolak("tanggal_berlaku_wajib", "Isi tanggal mulai berlaku.");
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
            if (ada.size() > LABEL.size()) {
                throw new PerubahanDitolak("diktum_terlalu_banyak", "Diktum paling banyak " + LABEL.size() + ".");
            }
            db.sql("delete from diktum where keputusan_id = ?").param(id).update();
            for (int i = 0; i < ada.size(); i++) {
                db.sql("insert into diktum (id, keputusan_id, urutan, teks) values (?, ?, ?, ?)")
                    .params(Uuid7.baru(), id, i + 1, ada.get(i)).update();
            }
            return null;
        });
    }

    public void tambahLampiran(UUID id, String judul, String nama, byte[] isi) {
        wajib(judul, "judul_wajib", "Isi judul lampiran.");
        wajibPdf(nama, isi);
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
            db.sql("update keputusan set perubahan_id = ? where id = ?").params(perubahanId, id).update();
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
                db.sql("update keputusan set perubahan_id = null where id = ?").param(id).update();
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
            Baris k = baris(id);
            if (k.status().equals("draf")) {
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

    /** The PDF as it would be rendered today, marked as a draft, with no number. */
    public byte[] pratinjau(UUID id) {
        Baris k = baris(id);
        LocalDate t = hariIni();
        Optional<Pelaksana> p = pelaksana(k.penerbit(), t).stream().findFirst();
        return penyusun.susun(data(k, t, "…", "…", p.map(Pelaksana::sebutan).orElse(namaJabatanPenerbit(k.penerbit(), t)),
            p.map(Pelaksana::namaLengkap).orElse("…")), true).pdf();
    }

    // --- Setting and signing (DEC-10 to DEC-16)

    /**
     * Sets the decree and sends it to Tawqi (DEC-10): checks, number, PDF, submission round in one
     * transaction; the call to Tawqi after it commits.
     */
    public Kiriman ajukan(UUID id) {
        UUID pengajuan = jalankan(() -> {
            if (!baris(id).asal().equals("diterbitkan")) {
                throw new PerubahanDitolak("keputusan_bukan_terbitan", "Keputusan pihak luar dicatat, tidak diajukan.");
            }
            Baris k = wajibDraf(id);
            int diktum = db.sql("select count(*) from diktum where keputusan_id = ?").param(id).query(Integer.class).single();
            if (diktum == 0) {
                throw new PerubahanDitolak("diktum_wajib", "Keputusan belum memiliki diktum.");
            }
            int pembaca = db.sql("select count(*) from pembaca_keputusan where keputusan_id = ?").param(id)
                .query(Integer.class).single();
            if (pembaca == 0) {
                throw new PerubahanDitolak("pembaca_wajib", "Pilih siapa yang dapat membaca keputusan ini.");
            }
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
            Penandatangan ttd = periksaPenandatangan(k.penerbit(), t);
            UUID nomor = register.alokasi(new LayananRegister.Permintaan("SK", k.penerbit(), k.klas(), null, t,
                k.tentang(), "keputusan:" + id, null));
            String teks = register.nomor(nomor).teks();
            PenyusunNaskah.Hasil h = susun(k, teks, t, ttd);
            db.sql("""
                    update keputusan set status = 'menunggu_tanda_tangan', nomor_id = ?, nomor_teks = ?, tanggal_ditetapkan = ?,
                        penandatangan_orang_id = ?, penandatangan_nama = ?, penandatangan_sebutan = ?,
                        draf_sha256 = ?, alasan_kembali = null
                    where id = ?""")
                .params(nomor, teks, t, ttd.orangId(), ttd.namaLengkap(), ttd.sebutan(), berkas.simpan(h.pdf()), id)
                .update();
            UUID p = sisipkanPengajuan(id, ttd, h);
            jejak.catat("ajukan_keputusan", Peran.ADMIN_ORGANISASI, "keputusan", id,
                "Menetapkan " + teks + " tentang " + k.tentang() + " untuk ditandatangani " + ttd.namaLengkap());
            return p;
        });
        return kirim(pengajuan);
    }

    /** Sends a prepared or failed round again (DEC-15): the same external reference, so a repeat is safe. */
    public Kiriman kirimUlang(UUID id) {
        UUID pengajuan = db.sql("""
                select id from pengajuan_tawqi where keputusan_id = ? and status = 'gagal_kirim'
                order by putaran desc limit 1""").param(id).query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("tidak_ada_kiriman_gagal", "Tidak ada pengiriman yang gagal."));
        return kirim(pengajuan);
    }

    /** Withdraws a round Tawqi never accepted: the number is cancelled and the decree is a draft again (DEC-15). */
    public void tarik(UUID id) {
        jalankan(() -> {
            Baris k = baris(id);
            UUID pengajuan = db.sql("""
                    select id from pengajuan_tawqi where keputusan_id = ? and status = 'gagal_kirim'
                    order by putaran desc limit 1""").param(id).query(UUID.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("tidak_ada_kiriman_gagal",
                    "Hanya pengiriman yang gagal yang dapat ditarik."));
            register.batalkan(k.nomorId(), "pengiriman ke Tawqi gagal");
            db.sql("update pengajuan_tawqi set status = 'ditarik', selesai_pada = ? where id = ?")
                .params(OffsetDateTime.now(jam), pengajuan).update();
            kembaliKeDraf(id, null);
            jejak.catat("tarik_keputusan", Peran.ADMIN_ORGANISASI, "keputusan", id,
                "Menarik " + k.nomorTeks() + " setelah pengiriman ke Tawqi gagal; nomor dibatalkan");
            return null;
        });
    }

    private record Pengajuan(UUID id, UUID keputusanId, int putaran, String referensi, String kodeJabatan,
                             int kotakHalaman, double kotakX, double kotakY, double kotakLebar, double kotakTinggi,
                             String status) {
    }

    private Kiriman kirim(UUID pengajuanId) {
        Pengajuan p = db.sql("""
                select id, keputusan_id, putaran, referensi, kode_jabatan, kotak_halaman, kotak_x, kotak_y,
                       kotak_lebar, kotak_tinggi, status
                from pengajuan_tawqi where id = ?""").param(pengajuanId).query(Pengajuan.class).single();
        Baris k = baris(p.keputusanId());
        if (!p.status().equals("disiapkan") && !p.status().equals("gagal_kirim")) {
            throw new PerubahanDitolak("pengajuan_sudah_dikirim", "Pengajuan ini sudah dikirim.");
        }
        try {
            KlienTawqi.Dokumen d = tawqi.ajukan(berkas.baca(k.drafSha256()), p.referensi(),
                "Keputusan " + k.nomorTeks() + " tentang " + k.tentang(), k.tanggalDitetapkan(), p.kodeJabatan(),
                new KlienTawqi.Kotak(p.kotakHalaman(), p.kotakX(), p.kotakY(), p.kotakLebar(), p.kotakTinggi()));
            jalankan(() -> {
                db.sql("""
                        update pengajuan_tawqi set status = 'menunggu', dokumen_tawqi_id = ?, kode_dokumen = ?, galat = null,
                            dikirim_pada = ? where id = ?""")
                    .params(d.id(), d.documentCode(), OffsetDateTime.now(jam), p.id()).update();
                jejak.catat("kirim_tawqi", Peran.ADMIN_ORGANISASI, "keputusan", k.id(),
                    "Mengirim " + k.nomorTeks() + " ke Tawqi (" + d.documentCode() + ")");
                return null;
            });
            return new Kiriman(k.nomorTeks(), true, null);
        } catch (KlienTawqi.TawqiGagal e) {
            LOG.error("Pengiriman {} ke Tawqi gagal: {}", k.nomorTeks(), e.getMessage());
            jalankan(() -> {
                db.sql("update pengajuan_tawqi set status = 'gagal_kirim', galat = ? where id = ?")
                    .params(e.getMessage(), p.id()).update();
                jejak.catat("kirim_tawqi_gagal", Peran.ADMIN_ORGANISASI, "keputusan", k.id(),
                    "Pengiriman " + k.nomorTeks() + " ke Tawqi gagal: " + e.getMessage());
                return null;
            });
            return new Kiriman(k.nomorTeks(), false, e.getMessage());
        }
    }

    /** The decree as it goes to its signer: number, date set, signer's name. */
    private PenyusunNaskah.Hasil susun(Baris k, String nomor, LocalDate ditetapkan, Penandatangan ttd) {
        return penyusun.susun(data(k, ditetapkan, nomor, tgl.hari(ditetapkan), ttd.sebutan(), ttd.namaLengkap()), false);
    }

    /** A submission round (design section 2); a new round has a new external reference (Tawqi developer guide). */
    private UUID sisipkanPengajuan(UUID id, Penandatangan ttd, PenyusunNaskah.Hasil h) {
        int putaran = db.sql("select coalesce(max(putaran), 0) + 1 from pengajuan_tawqi where keputusan_id = ?")
            .param(id).query(Integer.class).single();
        UUID p = Uuid7.baru();
        db.sql("""
                insert into pengajuan_tawqi (id, keputusan_id, putaran, referensi, kode_jabatan, kotak_halaman, kotak_x,
                    kotak_y, kotak_lebar, kotak_tinggi, status)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'disiapkan')""")
            .params(p, id, putaran, "tatakelola:keputusan:" + id + ":" + putaran, ttd.kodeTawqi(), h.kotak().page(),
                h.kotak().x(), h.kotak().y(), h.kotak().width(), h.kotak().height()).update();
        return p;
    }

    /**
     * Acts on Tawqi's status of a submitted document (DEC-14), from the webhook or the poll. The
     * status is read from Tawqi, never taken from the webhook's body. Runs as the actor on this
     * thread, the Tawqi system account. {@code sumber}: the webhook's delivery ID, or the poll, for
     * the audit trail (TK-70).
     */
    public void tangani(String dokumenTawqiId, String sumber) {
        Optional<Pengajuan> ada = db.sql("""
                select id, keputusan_id, putaran, referensi, kode_jabatan, kotak_halaman, kotak_x, kotak_y,
                       kotak_lebar, kotak_tinggi, status
                from pengajuan_tawqi where dokumen_tawqi_id = ?""").param(dokumenTawqiId).query(Pengajuan.class).optional();
        if (ada.isEmpty() || !ada.get().status().equals("menunggu")) {
            return;
        }
        Pengajuan p = ada.get();
        KlienTawqi.Dokumen d = tawqi.dokumen(dokumenTawqiId);
        switch (d.status()) {
            case "SIGNED" -> ditandatangani(p, d, tawqi.unduh(dokumenTawqiId), sumber);
            case "REJECTED" -> ditolak(p, d, sumber);
            default -> {
                // PENDING: nothing yet. REVOKED: this application asked for it (DEC-16).
            }
        }
    }

    private void ditandatangani(Pengajuan p, KlienTawqi.Dokumen d, byte[] pdf, String sumber) {
        List<String> dicabut = jalankan(() -> {
            Baris k = baris(p.keputusanId());
            String nama = k.nomorTeks().replace('/', '-') + ".pdf";
            register.lampirkan(k.nomorId(), nama, pdf);
            db.sql("""
                    update keputusan set status = 'ditetapkan', berkas_sha256 = ?, berkas_nama = ? where id = ?""")
                .params(berkas.simpan(pdf), nama, k.id()).update();
            db.sql("update pengajuan_tawqi set status = 'ditandatangani', kode_dokumen = ?, selesai_pada = ? where id = ?")
                .params(d.documentCode(), OffsetDateTime.now(jam), p.id()).update();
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
            jejak.catat("keputusan_ditetapkan", "tawqi", "keputusan", k.id(),
                k.nomorTeks() + " ditandatangani " + k.penandatanganNama() + " (" + d.documentCode() + "; " + sumber + ")");
            return db.sql("""
                    select pt.dokumen_tawqi_id from relasi_keputusan r
                    join pengajuan_tawqi pt on pt.keputusan_id = r.terhadap_id and pt.status = 'ditandatangani'
                    where r.keputusan_id = ? and r.jenis = 'mencabut' and r.diktum is null""")
                .param(k.id()).query(String.class).list();
        });
        // DEC-16: the revoked decree's verify page says so. A failure is reported, not retried.
        Baris k = baris(p.keputusanId());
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

    private void ditolak(Pengajuan p, KlienTawqi.Dokumen d, String sumber) {
        KlienTawqi.Penanda s = d.signers().getFirst();
        String jenis = s.rejectionKind();
        String alasan = s.rejectionReason() == null || s.rejectionReason().isBlank() ? jenis : s.rejectionReason();
        if ("HOLDER_ENDED".equals(jenis) || "TERM_ENDED".equals(jenis)) {
            UUID baru = jalankan(() -> {
                Baris k = baris(p.keputusanId());
                db.sql("update pengajuan_tawqi set status = 'berakhir', alasan = ?, selesai_pada = ? where id = ?")
                    .params(alasan, OffsetDateTime.now(jam), p.id()).update();
                Penandatangan ttd = periksaPenandatangan(k.penerbit(), hariIni());
                PenyusunNaskah.Hasil h = susun(k, k.nomorTeks(), k.tanggalDitetapkan(), ttd);
                db.sql("""
                        update keputusan set penandatangan_orang_id = ?, penandatangan_nama = ?, penandatangan_sebutan = ?,
                            draf_sha256 = ?
                        where id = ?""")
                    .params(ttd.orangId(), ttd.namaLengkap(), ttd.sebutan(), berkas.simpan(h.pdf()), k.id()).update();
                UUID x = sisipkanPengajuan(k.id(), ttd, h);
                jejak.catat("ajukan_ulang_keputusan", "tawqi", "keputusan", k.id(),
                    k.nomorTeks() + " diajukan ulang kepada " + ttd.namaLengkap() + ": masa jabatan penanda tangan berakhir (" + sumber + ")");
                return x;
            });
            kirim(baru);
            return;
        }
        jalankan(() -> {
            Baris k = baris(p.keputusanId());
            register.batalkan(k.nomorId(), "Ditolak penanda tangan: " + alasan);
            db.sql("update pengajuan_tawqi set status = 'ditolak', alasan = ?, selesai_pada = ? where id = ?")
                .params(alasan, OffsetDateTime.now(jam), p.id()).update();
            if (k.perubahanId() != null) {
                persetujuan.kembalikanLewatTandaTangan(k.perubahanId(), k.penandatanganOrangId(), alasan,
                    d.documentCode());
            }
            kembaliKeDraf(k.id(), alasan);
            jejak.catat("keputusan_ditolak", "tawqi", "keputusan", k.id(),
                k.nomorTeks() + " ditolak " + k.penandatanganNama() + ": " + alasan + "; nomor dibatalkan (" + sumber + ")");
            return null;
        });
    }

    /** Submissions waiting longer than the configured time, checked with Tawqi (DEC-14). */
    public void periksaTertunda() {
        OffsetDateTime batas = OffsetDateTime.now(jam).minus(pengaturanTawqi.periksaSetelah());
        for (String id : db.sql("""
                select dokumen_tawqi_id from pengajuan_tawqi where status = 'menunggu' and dikirim_pada < ?""")
                .param(batas).query(String.class).list()) {
            try {
                tangani(id, "pemeriksaan berkala");
            } catch (RuntimeException e) {
                LOG.error("Pemeriksaan dokumen Tawqi {} gagal: {}", id, e.getMessage(), e);
            }
        }
    }

    private void kembaliKeDraf(UUID id, String alasan) {
        db.sql("""
                update keputusan set status = 'draf', nomor_id = null, nomor_teks = null, tanggal_ditetapkan = null,
                    penandatangan_orang_id = null, penandatangan_nama = null, penandatangan_sebutan = null,
                    draf_sha256 = null, alasan_kembali = ?
                where id = ?""").params(alasan, id).update();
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
                    insert into keputusan (id, asal, status, penerbit_luar, tentang, tanggal_berlaku, berlaku_sampai)
                    values (?, 'eksternal', 'draf', ?, ?, ?, ?)""")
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
                db.sql("update keputusan set perubahan_id = ? where id = ?").params(e.perubahanId(), id).update();
                perubahan.berlakukan(e.perubahanId());
            }
            String noAgenda = agenda.catatMasuk(new LayananAgenda.Masuk(e.nomor().strip(), e.penerbitLuar().strip(),
                e.tanggal(), e.diterima(), e.tentang().strip(), "keputusan:" + id));
            db.sql("""
                    update keputusan set status = 'dicatat', nomor_teks = ?, tanggal_ditetapkan = ?, agenda = ?,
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
                 String tempat, LocalDate tanggalBerlaku, LocalDate berlakuSampai, UUID nomorId, String nomorTeks,
                 LocalDate tanggalDitetapkan, UUID penandatanganOrangId, String penandatanganNama,
                 String penandatanganSebutan, UUID perubahanId, String drafSha256, String berkasSha256,
                 String berkasNama, String alasanKembali, String agenda) {
    }

    Baris baris(UUID id) {
        return db.sql("""
                select id, asal, status, penerbit, penerbit_luar, klas, tentang, tempat, tanggal_berlaku, berlaku_sampai,
                       nomor_id, nomor_teks, tanggal_ditetapkan, penandatangan_orang_id, penandatangan_nama,
                       penandatangan_sebutan, perubahan_id, draf_sha256, berkas_sha256, berkas_nama, alasan_kembali, agenda
                from keputusan where id = ?""").param(id).query(Baris.class).optional()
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

    private Baris wajibDraf(UUID id) {
        Baris k = baris(id);
        if (!k.status().equals("draf")) {
            throw new PerubahanDitolak("keputusan_bukan_draf", "Keputusan ini sudah diajukan; isinya tidak dapat diubah.");
        }
        return k;
    }

    // --- Signer (DEC-11, DEC-12)

    record Pelaksana(UUID orangId, String status, String sebutan, String namaLengkap) {
    }

    private record Penandatangan(UUID orangId, String sebutan, String namaLengkap, String kodeTawqi) {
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
    private Penandatangan periksaPenandatangan(String penerbit, LocalDate t) {
        UUID jabatan = jabatanPenerbit(penerbit, t);
        String kode = db.sql("select kode_tawqi from jabatan where id = ?").param(jabatan)
            .query((rs, i) -> rs.getString(1)).list().getFirst();
        String namaJabatan = namaJabatanPenerbit(penerbit, t);
        if (kode == null) {
            throw new PerubahanDitolak("penerbit_tanpa_kode_tawqi",
                "Jabatan " + namaJabatan + " belum memiliki kode Tawqi; keputusannya tidak dapat ditandatangani.");
        }
        List<Pelaksana> semua = pelaksana(penerbit, t);
        if (semua.isEmpty()) {
            throw new PerubahanDitolak("penerbit_tanpa_pelaksana", "Tidak ada yang menjalankan jabatan " + namaJabatan + " hari ini.");
        }
        Pelaksana x = semua.getFirst();
        if (x.status().equals("plh")) {
            String absen = db.sql("""
                    select string_agg(o.nama || ' (tidak hadir sampai ' || upper(k.berlaku) - 1 || ')', ', ')
                    from pemegang_jabatan p join orang o on o.id = p.orang_id
                    join ketidakhadiran k on k.pemegang_jabatan_id = p.id and k.berlaku @> ?::date
                    where p.jabatan_id = ? and p.status <> 'plh' and p.berlaku @> ?::date""")
                .params(t, jabatan, t).query(String.class).single();
            throw new PerubahanDitolak("plh_tidak_menandatangani_keputusan",
                "%s menjalankan jabatan %s sebagai Plh; Plh tidak menandatangani keputusan. Tunggu %s."
                    .formatted(x.namaLengkap(), namaJabatan, absen));
        }
        KlienTawqi.Posisi posisi;
        try {
            posisi = tawqi.posisi(kode).orElseThrow(() -> new PerubahanDitolak("tawqi_tanpa_pemegang",
                "Tawqi tidak mencatat pemegang jabatan " + kode + " hari ini."));
        } catch (KlienTawqi.TawqiGagal e) {
            throw new PerubahanDitolak("tawqi_gagal", "Tawqi tidak dapat diperiksa: " + e.getMessage());
        }
        String email = db.sql("select email from orang where id = ?").param(x.orangId()).query(String.class).single();
        if (!email.equalsIgnoreCase(posisi.holder().email())) {
            throw new PerubahanDitolak("tawqi_pemegang_beda",
                "Tawqi mencatat %s sebagai pemegang %s, di sini %s.".formatted(posisi.holder().name(), kode, x.namaLengkap()));
        }
        if (!posisi.holder().activated()) {
            throw new PerubahanDitolak("tawqi_belum_aktivasi",
                x.namaLengkap() + " belum mengaktifkan tanda tangan di Tawqi.");
        }
        return new Penandatangan(x.orangId(), x.sebutan(), x.namaLengkap(), kode);
    }

    // --- Rendering data (design section 3)

    private Map<String, Object> data(Baris k, LocalDate pada, String nomor, String tanggal, String sebutan,
                                     String penandatangan) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("jabatan", namaJabatanPenerbit(k.penerbit(), pada));
        d.put("nomor", nomor);
        d.put("tentang", k.tentang());
        for (String jenis : List.of("menimbang", "mengingat", "memperhatikan", "tembusan")) {
            d.put(jenis, db.sql("select teks from keputusan_bagian where keputusan_id = ? and jenis = ? order by urutan")
                .params(k.id(), jenis).query(String.class).list());
        }
        List<String> diktum = db.sql("select teks from diktum where keputusan_id = ? order by urutan").param(k.id())
            .query(String.class).list();
        List<Map<String, String>> dk = new ArrayList<>();
        for (int i = 0; i < diktum.size(); i++) {
            dk.add(Map.of("label", LABEL.get(i), "teks", diktum.get(i)));
        }
        d.put("diktum", dk);
        d.put("lampiran", db.sql("select judul from lampiran_keputusan where keputusan_id = ? order by urutan")
            .param(k.id()).query(String.class).list());
        d.put("tempat", k.tempat());
        d.put("tanggal", tanggal);
        d.put("sebutan", sebutan);
        d.put("penandatangan", penandatangan);
        return d;
    }

    // --- Helpers

    private static PerubahanDitolak tanggalBeda() {
        return new PerubahanDitolak("tanggal_berlaku_beda",
            "Tanggal berlaku keputusan dan perubahan yang dibawanya harus sama.");
    }

    private static void wajib(String s, String aturan, String pesan) {
        if (s == null || s.isBlank()) {
            throw new PerubahanDitolak(aturan, pesan);
        }
    }

    private static void wajibPdf(String nama, byte[] isi) {
        if (isi == null || isi.length < TANDA_PDF.length || !Arrays.equals(Arrays.copyOf(isi, TANDA_PDF.length), TANDA_PDF)) {
            throw new PerubahanDitolak("berkas_bukan_pdf", "Berkas " + nama + " bukan PDF.");
        }
    }

    private static String kosong(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(tx -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
