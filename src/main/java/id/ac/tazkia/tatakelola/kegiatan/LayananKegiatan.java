package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Activities, their evidence, and follow-ups (ACT-01 to ACT-60; design sections 2 to 7). Every
 * write checks that the actor may record for the activity's unit today (R2, design section 3);
 * every refusal is a {@link PerubahanDitolak} with its rule.
 */
@Service
public class LayananKegiatan {

    /** An activity as registered or edited while planned (ACT-01, ACT-02). */
    public record Daftar(UUID unitId, String jenis, String judul, LocalDate mulai, LocalDate selesai, String tempat,
                         String moda, String uraian, UUID penanggungJawab, List<UUID> peserta, List<Dasar> dasar,
                         String alasanTerlambat, String asal, boolean rekonstruksi) {
    }

    /**
     * A source (ACT-02): an external one, {@code jenisLuar} hibah, regulasi, undangan, permintaan_mitra,
     * asesmen_eksternal; or a plan line of a Renop in force ({@code pernyataanId}, Module 8 STR-41),
     * whose text is the description when none is given.
     */
    public record Dasar(String jenisLuar, String keterangan, UUID naskahMasukId, UUID keputusanId, UUID pernyataanId) {

        public Dasar(String jenisLuar, String keterangan, UUID naskahMasukId, UUID keputusanId) {
            this(jenisLuar, keterangan, naskahMasukId, keputusanId, null);
        }

        public static Dasar renop(UUID pernyataanId) {
            return new Dasar(null, null, null, null, pernyataanId);
        }
    }

    /** What a document says, as read by the person marking it final (ACT-82). */
    public record Isi(LocalDate tanggal, String nomor, String penandatangan, String ringkasan) {
    }

    /** An uploaded file. */
    public record Berkas(String nama, String media, byte[] isi) {
    }

    private final JdbcClient db;
    private final HakAkses hak;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final PenyimpananBerkas penyimpanan;
    private final KueriKegiatan kueri;
    private final PengaturanKegiatan pengaturan;
    private final List<VerifikasiTindakLanjut> verifikasi;
    private final List<SyaratFinal> syaratFinal;

    LayananKegiatan(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, PenyimpananBerkas penyimpanan,
                    KueriKegiatan kueri, PengaturanKegiatan pengaturan, List<VerifikasiTindakLanjut> verifikasi,
                    List<SyaratFinal> syaratFinal, HakAkses hak) {
        this.hak = hak;
        this.verifikasi = verifikasi;
        this.syaratFinal = syaratFinal;
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.penyimpanan = penyimpanan;
        this.kueri = kueri;
        this.pengaturan = pengaturan;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- The activity (ACT-01 to ACT-05)

    public UUID daftarkan(Daftar d) {
        return jalankan(() -> {
            periksaDaftar(d);
            wajibPerekam(d.unitId());
            if (d.asal().equals("arsip")) {
                wajibAdmin("arsip_hanya_admin", "Hanya administrator data organisasi yang mencatat kegiatan arsip.");
            }
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into kegiatan (id, unit_id, jenis, judul, mulai, selesai, tempat, moda, uraian, penanggung_jawab,
                        didaftarkan_tanggal, alasan_terlambat, asal, rekonstruksi)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(id, d.unitId(), d.jenis(), d.judul().strip(), d.mulai(), d.selesai(), d.tempat().strip(), d.moda(),
                    kosong(d.uraian()), d.penanggungJawab(), hariIni(), kosong(d.alasanTerlambat()), d.asal(),
                    d.rekonstruksi())
                .update();
            salinArtefak(id, d.jenis(), d.mulai());
            simpanPeserta(id, d.peserta());
            simpanDasar(id, d.dasar());
            jejak.catat("daftarkan_kegiatan", kapasitas(), "kegiatan", id,
                "Mendaftarkan kegiatan " + d.judul().strip() + " (" + d.jenis() + ", " + d.mulai() + ")");
            return id;
        });
    }

    /**
     * Registers an activity on behalf of another module's decision (Module 9: the AMI activity of an
     * auditee, created when the Ketua approves the audit plan). The calling module has checked who acts.
     */
    public UUID daftarkanUntuk(Daftar d, String kapasitas) {
        return jalankan(() -> {
            periksaDaftar(d);
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into kegiatan (id, unit_id, jenis, judul, mulai, selesai, tempat, moda, uraian, penanggung_jawab,
                        didaftarkan_tanggal, alasan_terlambat, asal, rekonstruksi)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(id, d.unitId(), d.jenis(), d.judul().strip(), d.mulai(), d.selesai(), d.tempat().strip(), d.moda(),
                    kosong(d.uraian()), d.penanggungJawab(), hariIni(), kosong(d.alasanTerlambat()), d.asal(),
                    d.rekonstruksi())
                .update();
            salinArtefak(id, d.jenis(), d.mulai());
            simpanPeserta(id, d.peserta());
            simpanDasar(id, d.dasar());
            jejak.catat("daftarkan_kegiatan", kapasitas, "kegiatan", id,
                "Mendaftarkan kegiatan " + d.judul().strip() + " (" + d.jenis() + ", " + d.mulai() + ")");
            return id;
        });
    }

    /**
     * Registers an activity for an application account (Module 7 OBL-23): the daily job of
     * obligations registers the planned activity of an occurrence; no person stands behind it.
     */
    public UUID daftarkanSistem(Daftar d) {
        return jalankan(() -> {
            boolean sistem = db.sql("select sistem is not null from akun where id = ?").param(Pelaku.wajib())
                .query(Boolean.class).single();
            if (!sistem) {
                throw new PerubahanDitolak("bukan_akun_sistem", "Kegiatan terjadwal hanya didaftarkan akun sistem.");
            }
            periksaDaftar(d);
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into kegiatan (id, unit_id, jenis, judul, mulai, selesai, tempat, moda, uraian, penanggung_jawab,
                        didaftarkan_tanggal, alasan_terlambat, asal, rekonstruksi)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(id, d.unitId(), d.jenis(), d.judul().strip(), d.mulai(), d.selesai(), d.tempat().strip(), d.moda(),
                    kosong(d.uraian()), d.penanggungJawab(), hariIni(), kosong(d.alasanTerlambat()), d.asal(),
                    d.rekonstruksi())
                .update();
            salinArtefak(id, d.jenis(), d.mulai());
            simpanPeserta(id, d.peserta());
            simpanDasar(id, d.dasar());
            jejak.catat("daftarkan_kegiatan", "sistem", "kegiatan", id,
                "Mendaftarkan kegiatan terjadwal " + d.judul().strip() + " (" + d.jenis() + ", " + d.mulai() + ")");
            return id;
        });
    }

    /**
     * Moves a planned activity of an obligation to its recomputed due date (Module 7 design section
     * 4), by the daily job. Not earlier than its registration: the activity then keeps its date.
     */
    public void jadwalUlangSistem(UUID id, LocalDate tanggal) {
        jalankan(() -> {
            boolean sistem = db.sql("select sistem is not null from akun where id = ?").param(Pelaku.wajib())
                .query(Boolean.class).single();
            if (!sistem) {
                throw new PerubahanDitolak("bukan_akun_sistem", "Kegiatan terjadwal hanya dipindah akun sistem.");
            }
            int n = db.sql("update kegiatan set " + Pelaku.UBAH + ", mulai = ?, selesai = ? where id = ? and didaftarkan_tanggal <= ?")
                .params(tanggal, tanggal, id, tanggal).update();
            if (n == 1) {
                jejak.catat("jadwal_ulang_kegiatan", "sistem", "kegiatan", id, "Kegiatan terjadwal dipindah ke " + tanggal);
            }
            return null;
        });
    }

    /** Edits a planned activity (ACT-05): every field, the participants and the sources. */
    /** Refuses the form of {@link #ubah} to whoever could not save it (Module 13, UI-13). */
    public void periksaUbah(UUID id) {
        Baris k = baris(id);
        wajibPerekam(k);
        wajibDirencanakan(k);
    }

    public void ubah(UUID id, Daftar d) {
        jalankan(() -> {
            Baris k = baris(id);
            wajibPerekam(k);
            wajibDirencanakan(k);
            wajibPerekam(d.unitId());
            periksaDaftar(d);
            db.sql("update kegiatan set " + Pelaku.UBAH + """
                    , unit_id = ?, jenis = ?, judul = ?, mulai = ?, selesai = ?, tempat = ?, moda = ?,
                        uraian = ?, penanggung_jawab = ?, alasan_terlambat = ?
                    where id = ?""")
                .params(d.unitId(), d.jenis(), d.judul().strip(), d.mulai(), d.selesai(), d.tempat().strip(), d.moda(),
                    kosong(d.uraian()), d.penanggungJawab(), kosong(d.alasanTerlambat()), id)
                .update();
            if (!k.jenis().equals(d.jenis())) {
                if (db.sql("select count(*) from bukti where kegiatan_id = ?").param(id).query(Integer.class).single() > 0) {
                    throw new PerubahanDitolak("kegiatan_jenis_berbukti",
                        "Jenis kegiatan yang sudah memiliki bukti diubah lewat koreksi.");
                }
                db.sql("delete from artefak_kegiatan where kegiatan_id = ?").param(id).update();
                salinArtefak(id, d.jenis(), d.mulai());
            }
            db.sql("delete from peserta_kegiatan where kegiatan_id = ?").param(id).update();
            simpanPeserta(id, d.peserta());
            db.sql("delete from dasar_kegiatan where kegiatan_id = ?").param(id).update();
            simpanDasar(id, d.dasar());
            jejak.catat("ubah_kegiatan", kapasitas(), "kegiatan", id, "Mengubah kegiatan " + d.judul().strip());
            return null;
        });
    }

    /**
     * Corrects the unit, type or dates of an activity that has started (ACT-05). A change of type
     * keeps the artefact list: evidence already attached keeps its slot.
     */
    public void koreksi(UUID id, String kolom, String baru, String alasan) {
        jalankan(() -> {
            Baris k = baris(id);
            wajibPerekam(k);
            wajib(alasan, "koreksi_alasan_wajib", "Alasan koreksi wajib diisi.");
            if (!k.dibatalkan() && k.mulai().isAfter(hariIni())) {
                throw new PerubahanDitolak("kegiatan_belum_mulai",
                    "Kegiatan yang belum dimulai diubah langsung, tanpa koreksi.");
            }
            String lama = switch (kolom) {
                case "unit_id" -> {
                    UUID unit = UUID.fromString(baru);
                    wajibPerekam(unit);
                    db.sql("update kegiatan set " + Pelaku.UBAH + ", unit_id = ? where id = ?").params(unit, id).update();
                    yield k.unitId().toString();
                }
                case "jenis" -> {
                    db.sql("update kegiatan set " + Pelaku.UBAH + ", jenis = ? where id = ?").params(baru, id).update();
                    yield k.jenis();
                }
                case "mulai" -> {
                    db.sql("update kegiatan set " + Pelaku.UBAH + ", mulai = ? where id = ?").params(LocalDate.parse(baru), id).update();
                    yield k.mulai().toString();
                }
                case "selesai" -> {
                    db.sql("update kegiatan set " + Pelaku.UBAH + ", selesai = ? where id = ?").params(LocalDate.parse(baru), id).update();
                    yield k.selesai().toString();
                }
                default -> throw new PerubahanDitolak("koreksi_kolom_tidak_dikenal", "Kolom " + kolom + " tidak dapat dikoreksi.");
            };
            db.sql("insert into koreksi_kegiatan (id, kegiatan_id, kolom, lama, baru, alasan) values (?, ?, ?, ?, ?, ?)")
                .params(Uuid7.baru(), id, kolom, lama, baru, alasan.strip()).update();
            jejak.catat("koreksi_kegiatan", kapasitas(), "kegiatan", id,
                "Mengoreksi %s kegiatan %s dari %s menjadi %s: %s".formatted(kolom, k.judul(), lama, baru, alasan.strip()));
            return null;
        });
    }

    public void batalkan(UUID id, String alasan) {
        jalankan(() -> {
            Baris k = baris(id);
            wajibPerekam(k);
            wajib(alasan, "batal_alasan_wajib", "Alasan pembatalan wajib diisi.");
            if (k.dibatalkan()) {
                throw new PerubahanDitolak("kegiatan_sudah_batal", "Kegiatan ini sudah dibatalkan.");
            }
            db.sql("update kegiatan set " + Pelaku.UBAH + ", dibatalkan_pada = ?, alasan_batal = ? where id = ?")
                .params(OffsetDateTime.now(jam), alasan.strip(), id).update();
            jejak.catat("batalkan_kegiatan", kapasitas(), "kegiatan", id,
                "Membatalkan kegiatan " + k.judul() + ": " + alasan.strip());
            return null;
        });
    }

    /** Adds an optional artefact to one activity (design section 1); required rows are fixed. */
    public void tambahArtefak(UUID id, String jenisArtefak) {
        jalankan(() -> {
            Baris k = baris(id);
            wajibPerekam(k);
            db.sql("insert into artefak_kegiatan (kegiatan_id, jenis_artefak, wajib) values (?, ?, false)")
                .params(id, jenisArtefak).update();
            jejak.catat("tambah_artefak", kapasitas(), "kegiatan", id, "Menambah artefak " + jenisArtefak + " pada " + k.judul());
            return null;
        });
    }

    // --- Evidence (ACT-20 to ACT-23, ACT-82)

    /**
     * Attaches a file (ACT-20). {@code menggantikan}: the evidence it supersedes, or null. A photo
     * or recording is final at once; a document is final only with its content (ACT-21).
     */
    public UUID lampirkanBerkas(UUID kegiatan, String jenisArtefak, Berkas b, boolean akhir, Isi isi, UUID menggantikan) {
        if (b == null || b.isi() == null || b.isi().length == 0) {
            throw new PerubahanDitolak("berkas_kosong", "Pilih berkas yang dilampirkan.");
        }
        if (!pengaturan.mediaDiizinkan().contains(b.media())) {
            throw new PerubahanDitolak("berkas_jenis_ditolak", "Jenis berkas %s tidak diterima. Yang diterima: %s."
                .formatted(b.media(), String.join(", ", pengaturan.mediaDiizinkan())));
        }
        String hash = penyimpanan.simpan(b.isi());
        return jalankan(() -> {
            Baris k = baris(kegiatan);
            wajibPerekam(k);
            String berkasArtefak = artefak(jenisArtefak);
            String status = !berkasArtefak.equals("dokumen") || akhir ? "final" : "draf";
            if (status.equals("final")) {
                syaratFinal.forEach(x -> x.periksa(kegiatan, jenisArtefak));
            }
            Isi x = isi == null ? new Isi(null, null, null, null) : isi;
            if (berkasArtefak.equals("dokumen") && status.equals("final")) {
                wajibIsi(x);
            }
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into bukti (id, kegiatan_id, jenis_artefak, sumber, berkas_sha256, nama_asli, media, ukuran, status,
                        menggantikan_id, isi_tanggal, isi_nomor, isi_penandatangan, isi_ringkasan, final_tanggal)
                    values (?, ?, ?, 'berkas', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(id, kegiatan, jenisArtefak, hash, b.nama(), b.media(), (long) b.isi().length, status, menggantikan,
                    x.tanggal(), kosong(x.nomor()), kosong(x.penandatangan()), kosong(x.ringkasan()),
                    status.equals("final") ? hariIni() : null)
                .update();
            jejak.catat("lampirkan_bukti", kapasitas(), "kegiatan", kegiatan,
                "Melampirkan %s %s pada %s (%s)%s".formatted(jenisArtefak, b.nama(), k.judul(), status,
                    menggantikan == null ? "" : ", menggantikan versi sebelumnya"));
            return id;
        });
    }

    /**
     * Attaches a record of this application by reference (ACT-22): {@code sumber} nomor, keputusan,
     * or agenda. Its state follows the source and is read every time.
     */
    public UUID lampirkanRujukan(UUID kegiatan, String jenisArtefak, String sumber, UUID rujukan, UUID menggantikan) {
        String kolom = switch (sumber) {
            case "nomor" -> "nomor_id";
            case "keputusan" -> "keputusan_id";
            case "agenda" -> "naskah_masuk_id";
            default -> throw new PerubahanDitolak("bukti_sumber_tidak_dikenal", "Sumber bukti " + sumber + " tidak dikenal.");
        };
        return jalankan(() -> {
            Baris k = baris(kegiatan);
            wajibPerekam(k);
            artefak(jenisArtefak);
            // Evidence opens the file to whoever judges the activity, so only a reader of it may attach it (Module 15 L9).
            if (sumber.equals("nomor") && !kueri.bolehBaca(Pelaku.wajib(), Rujukan.dari(sumber, rujukan))) {
                throw new PerubahanDitolak("bukti_tertutup", "Naskah bernomor ini hanya dibaca penerimanya; Anda tidak dapat melampirkannya.");
            }
            UUID id = Uuid7.baru();
            db.sql("insert into bukti (id, kegiatan_id, jenis_artefak, sumber, " + kolom + ", status, menggantikan_id, final_tanggal)"
                    + " values (?, ?, ?, ?, ?, 'final', ?, ?)")
                .params(id, kegiatan, jenisArtefak, sumber, rujukan, menggantikan, hariIni()).update();
            jejak.catat("lampirkan_bukti", kapasitas(), "kegiatan", kegiatan,
                "Melampirkan %s pada %s dengan rujukan %s:%s".formatted(jenisArtefak, k.judul(), sumber, rujukan));
            return id;
        });
    }

    /** A document is final only with what it says (ACT-21). */
    private static void wajibIsi(Isi isi) {
        if (isi.tanggal() == null || kosong(isi.ringkasan()) == null) {
            throw new PerubahanDitolak("bukti_isi_wajib",
                "Tanggal dan ringkasan isi dokumen wajib diisi sebelum ditandai final.");
        }
    }

    /** Marks an uploaded document final with what it says (ACT-21, ACT-82). */
    public void tandaiFinal(UUID bukti, Isi isi) {
        jalankan(() -> {
            Map<String, Object> b = db.sql("select kegiatan_id, sumber, status, jenis_artefak from bukti where id = ? for update")
                .param(bukti).query().singleRow();
            Baris k = baris((UUID) b.get("kegiatan_id"));
            wajibPerekam(k);
            if (!b.get("sumber").equals("berkas") || !b.get("status").equals("draf")) {
                throw new PerubahanDitolak("bukti_bukan_draf", "Hanya berkas berstatus draf yang ditandai final.");
            }
            wajibIsi(isi);
            syaratFinal.forEach(x -> x.periksa(k.id(), (String) b.get("jenis_artefak")));
            db.sql("update bukti set " + Pelaku.UBAH + """
                    , status = 'final', isi_tanggal = ?, isi_nomor = ?, isi_penandatangan = ?, isi_ringkasan = ?,
                        final_tanggal = ?
                    where id = ?""")
                .params(isi.tanggal(), kosong(isi.nomor()), kosong(isi.penandatangan()), kosong(isi.ringkasan()), hariIni(),
                    bukti)
                .update();
            jejak.catat("bukti_final", kapasitas(), "kegiatan", k.id(),
                "Menandai final " + b.get("jenis_artefak") + " pada " + k.judul());
            return null;
        });
    }

    // --- Follow-ups (ACT-40 to ACT-43)

    public UUID catatTindakLanjut(UUID kegiatan, String uraian, UUID jabatan, LocalDate tenggat) {
        return jalankan(() -> {
            Baris k = baris(kegiatan);
            wajibPerekam(k);
            wajib(uraian, "tindak_lanjut_uraian_wajib", "Uraian tindak lanjut wajib diisi.");
            if (jabatan == null || tenggat == null) {
                throw new PerubahanDitolak("tindak_lanjut_lengkap", "Pemilik dan tenggat tindak lanjut wajib diisi.");
            }
            UUID id = Uuid7.baru();
            db.sql("insert into tindak_lanjut (id, kegiatan_id, uraian, jabatan_id, tenggat, status) values (?, ?, ?, ?, ?, 'terbuka')")
                .params(id, kegiatan, uraian.strip(), jabatan, tenggat).update();
            jejak.catat("catat_tindak_lanjut", kapasitas(), "tindak_lanjut", id,
                "Mencatat tindak lanjut " + uraian.strip() + " dari " + k.judul());
            return id;
        });
    }

    /** Closes a follow-up, citing what carried it out (ACT-41, ACT-43). */
    public void tutupTindakLanjut(UUID id, String catatan, String rujukan) {
        jalankan(() -> {
            KueriKegiatan.TindakLanjut t = kueri.tindakLanjut(id);
            String kap = wajibPemilik(t.jabatanId());
            wajib(catatan, "tindak_lanjut_catatan_wajib", "Catatan penutupan wajib diisi.");
            if (rujukan == null || rujukan.isBlank()) {
                throw new PerubahanDitolak("tindak_lanjut_rujukan_wajib",
                    "Sebutkan kegiatan, keputusan, atau revisi dokumen yang menjalankan tindak lanjut ini.");
            }
            KueriKegiatan.Status s = statusRujukan(rujukan.strip());
            if (!t.status().equals("terbuka")) {
                throw new PerubahanDitolak("tindak_lanjut_sudah_selesai", "Tindak lanjut ini sudah ditutup atau menunggu verifikasi.");
            }
            boolean diverifikasi = verifikasi.stream().anyMatch(v -> v.perlu(id));
            db.sql("update tindak_lanjut set " + Pelaku.UBAH + """
                    , status = ?, ditutup_pada = ?, catatan_tutup = ?, ditutup_dengan = ?
                    where id = ?""").params(diverifikasi ? "menunggu_verifikasi" : "selesai", OffsetDateTime.now(jam),
                catatan.strip(), rujukan.strip(), id).update();
            riwayat(id, diverifikasi ? "ajukan_tutup" : "tutup", catatan.strip(), rujukan.strip());
            jejak.catat("tutup_tindak_lanjut", kap, "tindak_lanjut", id,
                "Menutup tindak lanjut %s dengan %s: %s".formatted(t.uraian(), s.judul(), catatan.strip()));
            return null;
        });
    }

    /**
     * A follow-up recorded by another module on an activity it created (Module 9: an RTL, an RTM
     * decision, a monitoring action): the calling module has checked who may record it.
     * {@code menjawab} is what it answers (QC-51), or null.
     */
    public UUID catatTindakLanjutUntuk(UUID kegiatan, String uraian, UUID jabatan, LocalDate tenggat, String menjawab,
                                       String kapasitas) {
        return jalankan(() -> {
            Baris k = baris(kegiatan);
            wajib(uraian, "tindak_lanjut_uraian_wajib", "Uraian tindak lanjut wajib diisi.");
            if (jabatan == null || tenggat == null) {
                throw new PerubahanDitolak("tindak_lanjut_lengkap", "Pemilik dan tenggat tindak lanjut wajib diisi.");
            }
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into tindak_lanjut (id, kegiatan_id, uraian, jabatan_id, tenggat, status, menjawab)
                    values (?, ?, ?, ?, ?, 'terbuka', ?)""")
                .params(id, kegiatan, uraian.strip(), jabatan, tenggat, menjawab).update();
            jejak.catat("catat_tindak_lanjut", kapasitas, "tindak_lanjut", id,
                "Mencatat tindak lanjut " + uraian.strip() + " dari " + k.judul());
            return id;
        });
    }

    /**
     * Ends the wait of a closure (Module 9 B5): accepted, the follow-up is closed; returned, it is
     * open again with the reason. The calling module has checked who verifies.
     */
    public void putuskanVerifikasi(UUID id, boolean diterima, String catatan, String kapasitas) {
        jalankan(() -> {
            KueriKegiatan.TindakLanjut t = kueri.tindakLanjut(id);
            if (!t.status().equals("menunggu_verifikasi")) {
                throw new PerubahanDitolak("tindak_lanjut_tidak_menunggu", "Tindak lanjut ini tidak menunggu verifikasi.");
            }
            if (!diterima) {
                wajib(catatan, "verifikasi_kembali_beralasan", "Alasan pengembalian wajib diisi.");
            }
            if (diterima) {
                db.sql("update tindak_lanjut set " + Pelaku.UBAH + ", status = 'selesai' where id = ?").param(id).update();
            } else {
                db.sql("update tindak_lanjut set " + Pelaku.UBAH + """
                        , status = 'terbuka', ditutup_pada = null, catatan_tutup = null, ditutup_dengan = null
                        where id = ?""").param(id).update();
            }
            String teks = catatan == null || catatan.isBlank() ? "Diterima" : catatan.strip();
            riwayat(id, diterima ? "terima" : "kembalikan", teks, null);
            jejak.catat(diterima ? "terima_tindak_lanjut" : "kembalikan_tindak_lanjut", kapasitas, "tindak_lanjut", id,
                (diterima ? "Menerima penutupan " : "Mengembalikan penutupan ") + t.uraian() + ": " + teks);
            return null;
        });
    }

    /** A due date moved by a decision of another module (Module 9: an RTM extending a finding). */
    public void ubahTenggat(UUID id, LocalDate tenggat, String alasan, String rujukan, String kapasitas) {
        jalankan(() -> {
            KueriKegiatan.TindakLanjut t = kueri.tindakLanjut(id);
            db.sql("update tindak_lanjut set " + Pelaku.UBAH + ", tenggat = ? where id = ?").params(tenggat, id).update();
            riwayat(id, "perpanjang", alasan.strip(), rujukan);
            jejak.catat("perpanjang_tindak_lanjut", kapasitas, "tindak_lanjut", id,
                "Memindahkan tenggat " + t.uraian() + " ke " + tenggat + ": " + alasan.strip());
            return null;
        });
    }

    /** Reopens a follow-up closed in error (ACT-43). */
    public void bukaTindakLanjut(UUID id, String alasan) {
        jalankan(() -> {
            KueriKegiatan.TindakLanjut t = kueri.tindakLanjut(id);
            String kap = wajibPemilik(t.jabatanId());
            wajib(alasan, "tindak_lanjut_alasan_buka", "Alasan membuka kembali wajib diisi.");
            if (!t.status().equals("selesai")) {
                throw new PerubahanDitolak("tindak_lanjut_masih_terbuka", "Tindak lanjut ini masih terbuka.");
            }
            db.sql("update tindak_lanjut set " + Pelaku.UBAH + """
                    , status = 'terbuka', ditutup_pada = null, catatan_tutup = null, ditutup_dengan = null
                    where id = ?""").param(id).update();
            riwayat(id, "buka", alasan.strip(), null);
            jejak.catat("buka_tindak_lanjut", kap, "tindak_lanjut", id,
                "Membuka kembali tindak lanjut " + t.uraian() + ": " + alasan.strip());
            return null;
        });
    }

    private KueriKegiatan.Status statusRujukan(String rujukan) {
        try {
            return kueri.status(rujukan);
        } catch (IllegalArgumentException e) {
            throw new PerubahanDitolak("rujukan_tidak_dikenal", "Rujukan " + rujukan + " tidak dikenal.");
        }
    }

    private void riwayat(UUID id, String aksi, String catatan, String rujukan) {
        db.sql("insert into riwayat_tindak_lanjut (id, tindak_lanjut_id, aksi, catatan, rujukan, waktu) values (?, ?, ?, ?, ?, ?)")
            .params(Uuid7.baru(), id, aksi, catatan, rujukan, OffsetDateTime.now(jam)).update();
    }

    // --- Recorder grants (R2, design section 3)

    public UUID beriPerekam(UUID orang, UUID unit, String alasan) {
        return jalankan(() -> {
            wajibAdminSistem();
            wajib(alasan, "perekam_alasan_wajib", "Alasan pemberian wajib diisi.");
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into perekam_unit (id, orang_id, unit_id, diberikan_pada, diberikan_oleh, alasan_beri)
                    values (?, ?, ?, ?, ?, ?)""")
                .params(id, orang, unit, OffsetDateTime.now(jam), Pelaku.wajib(), alasan.strip()).update();
            jejak.catat("beri_perekam", "admin_sistem", "orang", orang,
                "Memberi hak perekam kegiatan unit " + namaUnit(unit) + ": " + alasan.strip());
            return id;
        });
    }

    public void cabutPerekam(UUID id, String alasan) {
        jalankan(() -> {
            wajibAdminSistem();
            wajib(alasan, "perekam_alasan_cabut_wajib", "Alasan pencabutan wajib diisi.");
            Map<String, Object> r = db.sql("select orang_id, unit_id from perekam_unit where id = ? and dicabut_pada is null")
                .param(id).query().listOfRows().stream().findFirst()
                .orElseThrow(() -> new PerubahanDitolak("perekam_tidak_aktif", "Hak perekam ini tidak aktif."));
            db.sql("update perekam_unit set " + Pelaku.UBAH + ", dicabut_pada = ?, dicabut_oleh = ?, alasan_cabut = ? where id = ?")
                .params(OffsetDateTime.now(jam), Pelaku.wajib(), alasan.strip(), id).update();
            jejak.catat("cabut_perekam", "admin_sistem", "orang", (UUID) r.get("orang_id"),
                "Mencabut hak perekam kegiatan unit " + namaUnit((UUID) r.get("unit_id")) + ": " + alasan.strip());
            return null;
        });
    }

    // --- Checks

    record Baris(UUID id, UUID unitId, String jenis, String judul, LocalDate mulai, LocalDate selesai, boolean dibatalkan) {
    }

    Baris baris(UUID id) {
        return db.sql("""
                select id, unit_id, jenis, judul, mulai, selesai, dibatalkan_pada is not null as dibatalkan
                from kegiatan where id = ?""").param(id).query(Baris.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("kegiatan_tidak_ada", "Kegiatan " + id + " tidak ada."));
    }

    private void wajibDirencanakan(Baris k) {
        if (k.dibatalkan()) {
            throw new PerubahanDitolak("kegiatan_sudah_batal", "Kegiatan ini sudah dibatalkan.");
        }
        if (!k.mulai().isAfter(hariIni())) {
            throw new PerubahanDitolak("kegiatan_sudah_mulai",
                "Kegiatan yang sudah dimulai hanya dikoreksi dengan alasan.");
        }
    }

    private void periksaDaftar(Daftar d) {
        if (d.unitId() == null || d.penanggungJawab() == null || d.mulai() == null || d.selesai() == null) {
            throw new PerubahanDitolak("kegiatan_lengkap", "Unit, penanggung jawab, dan tanggal kegiatan wajib diisi.");
        }
        wajib(d.jenis(), "kegiatan_lengkap", "Jenis kegiatan wajib dipilih.");
        wajib(d.judul(), "kegiatan_lengkap", "Judul kegiatan wajib diisi.");
        wajib(d.tempat(), "kegiatan_lengkap", "Tempat kegiatan wajib diisi.");
        wajib(d.moda(), "kegiatan_lengkap", "Moda kegiatan wajib dipilih.");
        if (d.asal() == null || !List.of("dicatat", "arsip").contains(d.asal())) {
            throw new PerubahanDitolak("kegiatan_asal_sah", "Asal kegiatan tidak dikenal: " + d.asal());
        }
        boolean berlaku = db.sql("select exists (select 1 from jenis_kegiatan where kode = ? and berlaku @> ?::date)")
            .params(d.jenis(), d.mulai()).query(Boolean.class).single();
        if (!berlaku) {
            throw new PerubahanDitolak("jenis_kegiatan_tidak_berlaku",
                "Jenis kegiatan " + d.jenis() + " tidak berlaku pada " + d.mulai() + ".");
        }
    }

    /** The type's artefact list on the start date, copied (ACT-11, design section 1). */
    private void salinArtefak(UUID id, String jenis, LocalDate mulai) {
        db.sql("""
                insert into artefak_kegiatan (kegiatan_id, jenis_artefak, wajib)
                select ?, a.jenis_artefak, a.wajib from artefak_jenis_kegiatan a
                where a.jenis_kegiatan = ? and a.berlaku @> ?::date""").params(id, jenis, mulai).update();
    }

    private void simpanPeserta(UUID id, List<UUID> peserta) {
        for (UUID o : peserta == null ? List.<UUID>of() : peserta.stream().distinct().toList()) {
            db.sql("insert into peserta_kegiatan (kegiatan_id, orang_id) values (?, ?)").params(id, o).update();
        }
    }

    /** An activity cites an operational plan's item in force on its start date, within the plan's year. */
    private void periksaButirRenop(UUID kegiatan, UUID pernyataan) {
        record Butir(boolean berlaku, boolean dalamTahun) {
        }
        Butir b = db.sql("""
                select p.jenis = 'butir' and v.status in ('berlaku', 'digantikan')
                           and coalesce(v.berlaku @> k.mulai, false) as berlaku,
                       coalesce(r.periode @> k.mulai, false) as dalam_tahun
                from kegiatan k, pernyataan p join versi_rencana v on v.id = p.versi_rencana_id
                join rencana r on r.id = v.rencana_id
                where k.id = ? and p.id = ?""").params(kegiatan, pernyataan).query(Butir.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("dasar_renop_tidak_ada", "Butir rencana " + pernyataan + " tidak ada."));
        if (!b.berlaku()) {
            throw new PerubahanDitolak("dasar_renop_berlaku",
                "Kegiatan hanya dapat merujuk butir rencana operasional yang berlaku pada tanggal mulainya.");
        }
        if (!b.dalamTahun()) {
            throw new PerubahanDitolak("dasar_renop_tahun", "Kegiatan dimulai di luar tahun rencana operasional butir itu.");
        }
    }

    private void simpanDasar(UUID id, List<Dasar> dasar) {
        for (Dasar x : dasar == null ? List.<Dasar>of() : dasar) {
            if (x.pernyataanId() != null) {
                periksaButirRenop(id, x.pernyataanId());
                db.sql("""
                        insert into dasar_kegiatan (id, kegiatan_id, jenis, keterangan, pernyataan_id)
                        select ?, ?, 'renop', coalesce(nullif(btrim(?), ''), p.kode || ' ' || p.teks), p.id
                        from pernyataan p where p.id = ?""")
                    .params(Uuid7.baru(), id, x.keterangan(), x.pernyataanId()).update();
                continue;
            }
            db.sql("""
                    insert into dasar_kegiatan (id, kegiatan_id, jenis, jenis_luar, keterangan, naskah_masuk_id, keputusan_id)
                    values (?, ?, 'eksternal', ?, ?, ?, ?)""")
                .params(Uuid7.baru(), id, x.jenisLuar(), x.keterangan() == null ? null : x.keterangan().strip(),
                    x.naskahMasukId(), x.keputusanId())
                .update();
        }
    }

    /** The artefact kind's file kind (dokumen, foto, rekaman); an unknown kind is refused. */
    private String artefak(String jenis) {
        return db.sql("select berkas from jenis_artefak where kode = ?").param(jenis).query(String.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("jenis_artefak_tidak_ada", "Jenis artefak " + jenis + " tidak ada."));
    }

    /** Refuses a write by someone who may not record for the unit today (R2). */
    /**
     * Who records for an existing activity: a recorder of its unit, or its person in charge
     * (Module 7 design section 4: an obligation's planned activity is held by the unit the duty
     * applies to, while its owner may sit elsewhere, as quality assurance does).
     */
    void wajibPerekam(Baris k) {
        if (!kueri.bolehCatatKegiatan(k.id(), Pelaku.wajib(), hariIni())) {
            throw new PerubahanDitolak("bukan_perekam_unit",
                "Anda tidak berhak mencatat kegiatan unit " + namaUnit(k.unitId()) + ".");
        }
    }

    void wajibPerekam(UUID unit) {
        if (!kueri.bolehCatat(unit, Pelaku.wajib(), hariIni())) {
            throw new PerubahanDitolak("bukan_perekam_unit",
                "Anda tidak berhak mencatat kegiatan unit " + namaUnit(unit) + ".");
        }
    }

    private void wajibAdmin(String aturan, String pesan) {
        if (!hak.boleh(Pelaku.wajib(), Izin.CATAT_KEGIATAN_SEMUA)) {
            throw new PerubahanDitolak(aturan, pesan);
        }
    }

    private void wajibAdminSistem() {
        if (!hak.boleh(Pelaku.wajib(), Izin.KELOLA_PEREKAM)) {
            throw new PerubahanDitolak("bukan_admin_sistem", "Hak perekam diberikan oleh administrator sistem.");
        }
    }

    /** The owner position's holder today, or the administrator (ACT-41); returns the capacity for the audit trail. */
    private String wajibPemilik(UUID jabatan) {
        UUID akun = Pelaku.wajib();
        if (hak.boleh(akun, Izin.TUTUP_TINDAK_LANJUT_SEMUA)) {
            return "admin_organisasi";
        }
        boolean pelaksana = db.sql("""
                select exists (select 1 from akun a join pelaksana_jabatan(?, ?) x on x.orang_id = a.orang_id where a.id = ?)""")
            .params(jabatan, hariIni(), akun).query(Boolean.class).single();
        if (!pelaksana) {
            throw new PerubahanDitolak("bukan_pemilik_tindak_lanjut",
                "Tindak lanjut ini ditutup oleh yang menjalankan jabatan pemiliknya atau administrator.");
        }
        return "jabatan";
    }

    private String kapasitas() {
        return hak.peran(Pelaku.wajib()).contains(Peran.ADMIN_ORGANISASI) ? "admin_organisasi" : "perekam";
    }

    private String namaUnit(UUID unit) {
        return db.sql("select nama from nama_unit_pada(?, ?)").params(unit, hariIni()).query(String.class).optional()
            .orElse(unit.toString());
    }

    private static void wajib(String s, String aturan, String pesan) {
        if (s == null || s.isBlank()) {
            throw new PerubahanDitolak(aturan, pesan);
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
