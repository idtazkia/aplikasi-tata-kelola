package id.ac.tazkia.tatakelola.register;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Allocation and life of numbers (REG-10 to REG-23; design sections 1 to 4). The same methods
 * serve the administrator's pages now, and the Decrees module and the integration phase's API
 * later (design, section 6). Every refusal is a {@link PerubahanDitolak} with the rule's name.
 */
@Service
public class LayananRegister {

    /** A number for a document being set (REG-12). {@code subjenis} only for letters (S). */
    public record Permintaan(String jenis, String penerbit, String klas, String subjenis, LocalDate tanggal,
                             String perihal, String rujukanDokumen, UUID merujukNomorId) {
    }

    /** An inserted number after an ordinary one (REG-14). */
    public record Sisipan(UUID setelahNomorId, String klas, String subjenis, LocalDate tanggal, String perihal,
                          String rujukanDokumen, String alasan) {
    }

    /** A number another manager issued, recorded here (REG-05, design section 3). */
    public record Catatan(String jenis, String penerbit, String klas, String subjenis, int urut, String sisipan,
                          LocalDate tanggal, String perihal, String rujukanDokumen) {
    }

    /** What an allocation would give, without giving it. */
    public record Pratinjau(String teks, String penandatangan, String sebagai) {
    }

    record Penandatangan(UUID jabatanId, UUID orangId, String nama, String sebagai) {
    }

    /** One sequence (REG-02). */
    record Register(UUID id, String jenis, String penerbit, int tahun, String format) {
    }

    private static final byte[] TANDA_PDF = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final PengaturanRegister pengaturan;
    private final PenyimpananBerkas berkas;

    LayananRegister(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak,
                    PengaturanRegister pengaturan, PenyimpananBerkas berkas) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.pengaturan = pengaturan;
        this.berkas = berkas;
    }

    public UUID alokasi(Permintaan p) {
        return jalankan(() -> {
            UUID id = alokasiDalam(p);
            Nomor n = nomor(id);
            jejak.catat("alokasi_nomor", Peran.ADMIN_ORGANISASI, "nomor", id, n.teks() + " — " + n.perihal());
            return id;
        });
    }

    /** Runs the allocation and rolls it back: same rules, same number as an allocation now. */
    public Pratinjau pratinjau(Permintaan p) {
        try {
            return transaksi.execute(tx -> {
                tx.setRollbackOnly();
                Nomor n = nomor(alokasiDalam(p));
                return new Pratinjau(n.teks(), n.penandatangan(), n.penandatanganSebagai());
            });
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }

    private UUID alokasiDalam(Permintaan p) {
        wajibIsi(p.perihal(), "perihal_wajib", "Isi perihal naskah.");
        periksaKode(p.jenis(), p.penerbit(), p.klas(), p.subjenis(), p.tanggal());
        if (!pengelola(p.jenis(), p.penerbit(), p.tanggal()).equals("aplikasi")) {
            throw new PerubahanDitolak("register_dikelola_silincah",
                "Register %s-%s dikelola SILINCAH; nomornya dicatat, tidak dialokasikan di sini.".formatted(p.jenis(), p.penerbit()));
        }
        if (p.tanggal().isAfter(LocalDate.now(jam))) {
            throw new PerubahanDitolak("tanggal_masa_depan",
                "Tanggal %s belum tiba; nomor diberikan pada hari penandatanganan.".formatted(p.tanggal()));
        }
        Register r = kunciRegister(p.jenis(), p.penerbit(), p.tanggal().getYear(), true);
        wajibKlas(r, p.klas());
        terakhir(r).ifPresent(t -> {
            if (p.tanggal().isBefore(t.tanggal())) {
                throw new PerubahanDitolak("tanggal_mundur", "Tanggal %s lebih awal dari nomor terakhir register ini, %s bertanggal %s."
                    .formatted(p.tanggal(), t.teks(), t.tanggal()));
            }
        });
        int urut = db.sql("select coalesce(max(urut), 0) + 1 from nomor where register_id = ?").param(r.id())
            .query(Integer.class).single();
        Penandatangan ttd = penandatangan(r.penerbit(), p.tanggal())
            .orElseThrow(() -> new PerubahanDitolak("penerbit_tanpa_pelaksana",
                "Tidak ada yang menjalankan jabatan penerbit %s pada %s.".formatted(r.penerbit(), p.tanggal())));
        return sisipkanBaris(r, urut, null, p.klas(), p.subjenis(), p.tanggal(), p.perihal(), ttd, "dicadangkan",
            p.rujukanDokumen(), p.merujukNomorId(), "dialokasikan", null);
    }

    public UUID sisipkan(Sisipan s) {
        return jalankan(() -> {
            Nomor setelah = nomor(s.setelahNomorId());
            Register r = kunciRegister(setelah.registerId());
            wajibIsi(s.perihal(), "perihal_wajib", "Isi perihal naskah.");
            wajibIsi(s.alasan(), "sisipan_tanpa_alasan", "Nomor sisipan wajib disertai alasan.");
            periksaKode(r.jenis(), r.penerbit(), s.klas(), s.subjenis(), s.tanggal());
            if (!pengelola(r.jenis(), r.penerbit(), s.tanggal()).equals("aplikasi")) {
                throw new PerubahanDitolak("register_dikelola_silincah", "Register ini dikelola SILINCAH.");
            }
            wajibKlas(r, s.klas());
            if (setelah.sisipan() != null) {
                throw new PerubahanDitolak("sisipan_setelah_sisipan", "Nomor sisipan diberikan sesudah nomor biasa, bukan sesudah " + setelah.teks() + ".");
            }
            Nomor berikut = db.sql("select id from nomor where register_id = ? and urut = ? and sisipan is null")
                .params(r.id(), setelah.urut() + 1).query(UUID.class).optional().map(this::nomor)
                .orElseThrow(() -> new PerubahanDitolak("sisipan_tanpa_pengganti",
                    "Belum ada nomor sesudah %s; gunakan nomor biasa.".formatted(setelah.teks())));
            if (s.tanggal().isBefore(setelah.tanggal()) || s.tanggal().isAfter(berikut.tanggal())) {
                throw new PerubahanDitolak("sisipan_di_luar_tanggal", "Tanggal nomor sisipan harus di antara %s (%s) dan %s (%s)."
                    .formatted(setelah.teks(), setelah.tanggal(), berikut.teks(), berikut.tanggal()));
            }
            String huruf = db.sql("select max(sisipan) from nomor where register_id = ? and urut = ?")
                .params(r.id(), setelah.urut()).query(String.class).optional()
                .map(h -> String.valueOf((char) (h.charAt(0) + 1))).orElse("A");
            if (huruf.charAt(0) > 'Z') {
                throw new PerubahanDitolak("sisipan_habis", "Huruf sisipan sesudah " + setelah.teks() + " sudah habis.");
            }
            Penandatangan ttd = penandatangan(r.penerbit(), s.tanggal())
                .orElseThrow(() -> new PerubahanDitolak("penerbit_tanpa_pelaksana",
                    "Tidak ada yang menjalankan jabatan penerbit %s pada %s.".formatted(r.penerbit(), s.tanggal())));
            UUID id = sisipkanBaris(r, setelah.urut(), huruf, s.klas(), s.subjenis(), s.tanggal(), s.perihal(), ttd,
                "dicadangkan", s.rujukanDokumen(), null, "dialokasikan", s.alasan());
            Nomor n = nomor(id);
            jejak.catat("alokasi_nomor", Peran.ADMIN_ORGANISASI, "nomor", id,
                n.teks() + " — " + n.perihal() + ". Sisipan: " + s.alasan());
            return id;
        });
    }

    public UUID catat(Catatan c) {
        return jalankan(() -> {
            wajibIsi(c.perihal(), "perihal_wajib", "Isi perihal naskah.");
            periksaKode(c.jenis(), c.penerbit(), c.klas(), c.subjenis(), c.tanggal());
            if (!pengelola(c.jenis(), c.penerbit(), c.tanggal()).equals("silincah")) {
                throw new PerubahanDitolak("register_dikelola_aplikasi",
                    "Register %s-%s dikelola aplikasi ini; nomornya dialokasikan, bukan dicatat.".formatted(c.jenis(), c.penerbit()));
            }
            Register r = kunciRegister(c.jenis(), c.penerbit(), c.tanggal().getYear(), true);
            wajibKlas(r, c.klas());
            UUID id = sisipkanBaris(r, c.urut(), c.sisipan(), c.klas(), c.subjenis(), c.tanggal(), c.perihal(),
                penandatangan(r.penerbit(), c.tanggal()).orElse(null), "dicadangkan", c.rujukanDokumen(), null,
                "dicatat", null);
            Nomor n = nomor(id);
            jejak.catat("catat_nomor", Peran.ADMIN_ORGANISASI, "nomor", id, n.teks() + " (SILINCAH) — " + n.perihal());
            return id;
        });
    }

    /** Stores the signed PDF and sets the number (REG-20). */
    public void lampirkan(UUID id, String nama, byte[] isi) {
        if (isi.length < TANDA_PDF.length || !Arrays.equals(Arrays.copyOf(isi, TANDA_PDF.length), TANDA_PDF)) {
            throw new PerubahanDitolak("berkas_bukan_pdf", "Berkas " + nama + " bukan PDF.");
        }
        jalankan(() -> {
            Nomor n = nomor(id);
            if (!n.status().equals("dicadangkan")) {
                throw new PerubahanDitolak("nomor_status_final", "Nomor %s sudah %s.".formatted(n.teks(), n.status()));
            }
            String hash = berkas.simpan(isi);
            db.sql("""
                    update nomor set status = 'ditetapkan', berkas_sha256 = ?, berkas_nama = ?, berkas_pada = ?
                    where id = ?""").params(hash, nama, OffsetDateTime.now(jam), id).update();
            jejak.catat("lampirkan_berkas", Peran.ADMIN_ORGANISASI, "nomor", id, n.teks() + ": " + nama + " (" + hash + ")");
            return null;
        });
    }

    public byte[] berkas(UUID id) {
        Nomor n = nomor(id);
        if (n.berkasSha256() == null) {
            throw new PerubahanDitolak("nomor_tanpa_berkas", "Nomor " + n.teks() + " belum memiliki berkas.");
        }
        return berkas.baca(n.berkasSha256());
    }

    /** A number that will not be signed; it stays in the register (REG-20). */
    public void batalkan(UUID id, String alasan) {
        wajibIsi(alasan, "alasan_batal_wajib", "Isi alasan pembatalan.");
        jalankan(() -> {
            Nomor n = nomor(id);
            db.sql("update nomor set status = 'batal', alasan_batal = ? where id = ?").params(alasan, id).update();
            jejak.catat("batalkan_nomor", Peran.ADMIN_ORGANISASI, "nomor", id, n.teks() + ". Alasan: " + alasan);
            return null;
        });
    }

    /** Corrects the classification; the sequence and date stay (REG-16). */
    public void koreksiKlas(UUID id, String klas, String alasan) {
        wajibIsi(alasan, "koreksi_alasan_isi", "Isi alasan koreksi.");
        jalankan(() -> {
            Nomor n = nomor(id);
            Register r = kunciRegister(n.registerId());
            periksaKlas(klas, n.tanggal());
            String teks = FormatNomor.susun(r.format(), n.urut(), n.sisipan(), r.jenis(), r.penerbit(), klas, n.tanggal());
            OffsetDateTime kini = OffsetDateTime.now(jam);
            for (String[] k : List.of(new String[] {"klas", n.klas(), klas}, new String[] {"teks", n.teks(), teks})) {
                db.sql("""
                        insert into koreksi (id, tabel, baris_id, kolom, nilai_lama, nilai_baru, alasan, waktu)
                        values (?, 'nomor', ?, ?, ?, ?, ?, ?)""")
                    .params(Uuid7.baru(), id, k[0], k[1], k[2], alasan, kini).update();
            }
            db.sql("update nomor set klas = ?, teks = ? where id = ?").params(klas, teks, id).update();
            jejak.catat("koreksi", Peran.ADMIN_ORGANISASI, "nomor", id,
                "Mengoreksi %s menjadi %s. Alasan: %s".formatted(n.teks(), teks, alasan));
            return null;
        });
    }

    public Nomor nomor(UUID id) {
        return db.sql("""
                select n.*, o.nama as penandatangan
                from nomor n left join orang o on o.id = n.penandatangan_orang_id
                where n.id = ?""").param(id).query(Nomor.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("nomor_tidak_ada", "Nomor " + id + " tidak ada."));
    }

    // --- rules shared by allocation, insertion and recording

    public void periksaKode(String jenis, String penerbit, String klas, String subjenis, LocalDate tanggal) {
        if (tanggal == null) {
            throw new PerubahanDitolak("tanggal_wajib", "Isi tanggal naskah.");
        }
        berlaku("jenis_naskah", jenis, tanggal, "Jenis naskah");
        berlaku("penerbit", penerbit, tanggal, "Penerbit");
        boolean semua = db.sql("select semua_penerbit from jenis_naskah where kode = ?").param(jenis)
            .query(Boolean.class).single();
        if (!semua && db.sql("select count(*) from izin_penerbit where jenis = ? and penerbit = ?")
                .params(jenis, penerbit).query(Integer.class).single() == 0) {
            List<String> boleh = db.sql("select penerbit from izin_penerbit where jenis = ? order by penerbit")
                .param(jenis).query(String.class).list();
            throw new PerubahanDitolak("penerbit_tidak_berwenang", "Naskah %s hanya diterbitkan oleh %s, bukan %s."
                .formatted(jenis, String.join(", ", boleh), penerbit));
        }
        if (klas != null) {
            periksaKlas(klas, tanggal);
        }
        if (subjenis != null && !jenis.equals("S")) {
            throw new PerubahanDitolak("subjenis_hanya_surat", "Subjenis hanya untuk surat dinas (S).");
        }
        if (jenis.equals("S")) {
            if (subjenis == null) {
                throw new PerubahanDitolak("subjenis_wajib", "Pilih subjenis surat dinas.");
            }
            berlaku("subjenis_surat", subjenis, tanggal, "Subjenis surat");
        }
    }

    private void periksaKlas(String klas, LocalDate tanggal) {
        berlaku("klasifikasi", klas, tanggal, "Klasifikasi");
    }

    private void berlaku(String tabel, String kode, LocalDate tanggal, String nama) {
        if (kode == null || kode.isBlank()) {
            throw new PerubahanDitolak("kode_wajib", nama + " wajib diisi.");
        }
        Boolean ada = db.sql("select berlaku @> ?::date from " + tabel + " where kode = ?").params(tanggal, kode)
            .query(Boolean.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("kode_tidak_dikenal", "%s %s tidak dikenal.".formatted(nama, kode)));
        if (!ada) {
            throw new PerubahanDitolak("kode_tidak_berlaku", "%s %s tidak berlaku pada %s.".formatted(nama, kode, tanggal));
        }
    }

    /** The manager in force: a row naming the issuer before the row for every issuer (design A1). */
    String pengelola(String jenis, String penerbit, LocalDate tanggal) {
        return db.sql("""
                select pengelola from pengelola_register
                where jenis = ? and berlaku @> ?::date and (penerbit = ? or penerbit is null)
                order by penerbit nulls last limit 1""").params(jenis, tanggal, penerbit)
            .query(String.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("pengelola_tidak_ditetapkan",
                "Pengelola register %s-%s belum ditetapkan.".formatted(jenis, penerbit)));
    }

    /** Whoever exercises the issuer's position on the date (REG-04): one person, Plh included. */
    Optional<Penandatangan> penandatangan(String penerbit, LocalDate tanggal) {
        List<Penandatangan> semua = db.sql("""
                select pj.jabatan_id, p.orang_id, o.nama, p.sebutan_jabatan as sebagai
                from penerbit pj
                cross join lateral pelaksana_jabatan(pj.jabatan_id, ?) p
                join orang o on o.id = p.orang_id
                where pj.kode = ?""").params(tanggal, penerbit).query(Penandatangan.class).list();
        if (semua.size() > 1) {
            throw new IllegalStateException("Lebih dari satu pelaksana jabatan penerbit %s pada %s: %s"
                .formatted(penerbit, tanggal, semua));
        }
        return semua.stream().findFirst();
    }

    private void wajibKlas(Register r, String klas) {
        if (FormatNomor.memuatKlas(r.format()) && klas == null) {
            throw new PerubahanDitolak("kode_wajib", "Klasifikasi wajib diisi.");
        }
    }

    private record Terakhir(String teks, LocalDate tanggal) {
    }

    private Optional<Terakhir> terakhir(Register r) {
        return db.sql("""
                select teks, tanggal from nomor where register_id = ? and sisipan is null
                order by tanggal desc, urut desc limit 1""").param(r.id()).query(Terakhir.class).optional();
    }

    /** The register of a year, created on first use with the configured format, then locked. */
    private Register kunciRegister(String jenis, String penerbit, int tahun, boolean buat) {
        Optional<UUID> ada = db.sql("select id from register where jenis = ? and penerbit = ? and tahun = ?")
            .params(jenis, penerbit, tahun).query(UUID.class).optional();
        if (ada.isEmpty()) {
            if (!buat || tahun < pengaturan.tahunAwal()) {
                throw new PerubahanDitolak("register_tidak_ada", "Register %s-%s tahun %d tidak ada; register sebelum tahun %d hanya ada melalui impor."
                    .formatted(jenis, penerbit, tahun, pengaturan.tahunAwal()));
            }
            db.sql("""
                    insert into register (id, jenis, penerbit, tahun, format) values (?, ?, ?, ?, ?)
                    on conflict (jenis, penerbit, tahun) do nothing""")
                .params(Uuid7.baru(), jenis, penerbit, tahun, pengaturan.format()).update();
        }
        UUID id = db.sql("select id from register where jenis = ? and penerbit = ? and tahun = ?")
            .params(jenis, penerbit, tahun).query(UUID.class).single();
        return kunciRegister(id);
    }

    /** Two allocations in one register wait for each other here; other registers do not. */
    private Register kunciRegister(UUID id) {
        return db.sql("select id, jenis, penerbit, tahun, format from register where id = ? for update").param(id)
            .query(Register.class).single();
    }

    /** For the import: the register, created with the given format when missing, and locked. */
    Register registerUntukImpor(String jenis, String penerbit, int tahun, String format) {
        Optional<Register> ada = db.sql("""
                select id, jenis, penerbit, tahun, format from register where jenis = ? and penerbit = ? and tahun = ?
                for update""").params(jenis, penerbit, tahun).query(Register.class).optional();
        if (ada.isPresent()) {
            return ada.get();
        }
        UUID id = Uuid7.baru();
        db.sql("insert into register (id, jenis, penerbit, tahun, format) values (?, ?, ?, ?, ?)")
            .params(id, jenis, penerbit, tahun, format).update();
        return new Register(id, jenis, penerbit, tahun, format);
    }

    String formatBaku() {
        return pengaturan.format();
    }

    UUID sisipkanBaris(Register r, int urut, String sisipan, String klas, String subjenis, LocalDate tanggal,
                               String perihal, Penandatangan ttd, String status, String rujukan, UUID merujuk,
                               String asal, String alasanSisipan) {
        UUID id = Uuid7.baru();
        String teks = FormatNomor.susun(r.format(), urut, sisipan, r.jenis(), r.penerbit(), klas, tanggal);
        db.sql("""
                insert into nomor (id, register_id, urut, sisipan, klas, subjenis, tanggal, perihal, teks,
                                   penandatangan_jabatan_id, penandatangan_orang_id, penandatangan_sebagai, status,
                                   rujukan_dokumen, merujuk_nomor_id, asal, alasan_sisipan)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
            .params(id, r.id(), urut, sisipan, klas, subjenis, tanggal, perihal.strip(), teks,
                ttd == null ? null : ttd.jabatanId(), ttd == null ? null : ttd.orangId(),
                ttd == null ? null : ttd.sebagai(), status, blankNull(rujukan), merujuk, asal, alasanSisipan)
            .update();
        return id;
    }

    private static String blankNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private static void wajibIsi(String nilai, String aturan, String pesan) {
        if (nilai == null || nilai.isBlank()) {
            throw new PerubahanDitolak(aturan, pesan);
        }
    }

    private <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(tx -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
