package id.ac.tazkia.tatakelola.prodi;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Label;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.TanggalBerpresisi;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import id.ac.tazkia.tatakelola.organisasi.AturanOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Study programs from proposal to closure (PRG-01 to PRG-41; design sections 1 to 5). Every write
 * is the administrator of organization data's (R1); the dossier's documents are attached through
 * Module 5 by its recorders. A refusal is a {@link PerubahanDitolak} with its rule, most of them
 * from the database (A1 order, document per stage, unit in step).
 */
@Service
public class LayananProdi {

    /**
     * A proposal (PRG-01, PRG-10). {@code unitInduk}: the planned parent if it exists, else the
     * institution. {@code tanggal}: the date the proposal began; earlier than today for one entered
     * from the archive.
     */
    public record Usulan(String jenjang, String nama, String gelar, String rumpun, String rencanaInduk, UUID unitInduk,
                         UUID penanggungJawab, List<UUID> tim, LocalDate tanggal) {
    }

    /** A program already operating at installation (PRG-60), or transferred (PRG-35). */
    public record Terpasang(String jenjang, String nama, String gelar, String rumpun, UUID unitId, UUID keputusanIzin,
                            LocalDate mulai) {
    }

    public record Pindahan(String ptAsal, String izinAsal, String akreditasiAsal, int jumlahMahasiswa) {
    }

    public record Akreditasi(UUID unitId, String lembaga, String nomor, String peringkat, LocalDate mulai,
                             LocalDate sampai, UUID keputusanId, UUID menggantikan) {
    }

    public record Penutupan(UUID keputusanId, LocalDate berhentiMenerima, String rencana, LocalDate perkiraanSelesai) {
    }

    private final JdbcClient db;
    private final HakAkses hak;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final LayananKegiatan kegiatan;
    private final KueriKegiatan kueriKegiatan;
    private final AturanOrganisasi organisasi;
    private final AturanUnitProgram aturanUnit;
    private final Label label;

    LayananProdi(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, LayananKegiatan kegiatan,
                 KueriKegiatan kueriKegiatan, AturanOrganisasi organisasi, AturanUnitProgram aturanUnit, HakAkses hak, Label label) {
        this.label = label;
        this.hak = hak;
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.kegiatan = kegiatan;
        this.kueriKegiatan = kueriKegiatan;
        this.organisasi = organisasi;
        this.aturanUnit = aturanUnit;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- The program (PRG-01 to PRG-04, PRG-10)

    /** Registers a proposal: the program, its name as proposed, its dossier activity, stage usulan. */
    public UUID usulkan(Usulan u) {
        return jalankan(() -> {
            wajibAdmin();
            wajib(u.nama(), "program_nama_wajib", "Nama program studi wajib diisi.");
            if (u.tanggal() == null || u.tanggal().isAfter(hariIni())) {
                throw new PerubahanDitolak("usulan_tanggal", "Tanggal usulan wajib diisi dan tidak sesudah hari ini.");
            }
            LocalDate t = u.tanggal();
            UUID kegiatanId = kegiatan.daftarkan(new LayananKegiatan.Daftar(u.unitInduk(), "usulan_prodi",
                "Usulan program studi " + u.nama().strip(), t, t, "Dokumen usulan", "daring", null, u.penanggungJawab(),
                u.tim(), List.of(), t.isBefore(hariIni()) ? "Usulan dicatat sesudah dimulai" : null, "dicatat", false));
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into program_studi (id, jenjang, asal, rencana_induk, kegiatan_usulan_id)
                    values (?, ?, 'usulan', ?, ?)""").params(id, u.jenjang(), kosong(u.rencanaInduk()), kegiatanId).update();
            nama(id, u.nama(), u.gelar(), u.rumpun(), t, null);
            tahap(id, "usulan", t, null, null, null, null);
            jejak.catat("usulkan_prodi", "admin_organisasi", "program_studi", id, "Mengusulkan program studi " + u.nama().strip());
            return id;
        });
    }

    /** A program operating at installation: its permit, its unit (founded by Module 1), stage beroperasi. */
    public UUID catatTerpasang(Terpasang p) {
        return jalankan(() -> {
            wajibAdmin();
            UUID id = Uuid7.baru();
            db.sql("insert into program_studi (id, jenjang, asal, unit_id) values (?, ?, 'terpasang', ?)")
                .params(id, p.jenjang(), p.unitId()).update();
            nama(id, p.nama(), p.gelar(), p.rumpun(), p.mulai(), p.keputusanIzin());
            tahap(id, "beroperasi", p.mulai(), p.keputusanIzin(), null, null, "Beroperasi saat aplikasi dipasang");
            jejak.catat("catat_prodi", "admin_organisasi", "program_studi", id, "Mencatat program studi " + p.nama());
            return id;
        });
    }

    /** A program transferred from another institution (PRG-35), operating from the transfer decree. */
    public UUID catatPindahan(Terpasang p, Pindahan asal) {
        return jalankan(() -> {
            wajibAdmin();
            UUID id = Uuid7.baru();
            db.sql("insert into program_studi (id, jenjang, asal, unit_id) values (?, ?, 'pindahan', ?)")
                .params(id, p.jenjang(), p.unitId()).update();
            nama(id, p.nama(), p.gelar(), p.rumpun(), p.mulai(), p.keputusanIzin());
            db.sql("""
                    insert into pindahan_prodi (program_id, pt_asal, izin_asal, akreditasi_asal, jumlah_mahasiswa, keputusan_id)
                    values (?, ?, ?, ?, ?, ?)""")
                .params(id, asal.ptAsal(), asal.izinAsal(), asal.akreditasiAsal(), asal.jumlahMahasiswa(), p.keputusanIzin())
                .update();
            tahap(id, "beroperasi", p.mulai(), p.keputusanIzin(), null, null, "Pindahan dari " + asal.ptAsal());
            jejak.catat("catat_prodi_pindahan", "admin_organisasi", "program_studi", id,
                "Mencatat program studi " + p.nama() + " pindahan dari " + asal.ptAsal());
            return id;
        });
    }

    /** A name, degree title, and cluster from a date, with the decree that set them (PRG-03). */
    public void gantiNama(UUID program, String nama, String gelar, String rumpun, LocalDate mulai, UUID keputusan) {
        jalankan(() -> {
            wajibAdmin();
            db.sql("update nama_program set " + Pelaku.UBAH + """
                    , berlaku = daterange(lower(berlaku), ?::date)
                    where program_id = ? and berlaku @> ?::date and lower(berlaku) < ?::date""")
                .params(mulai, program, mulai, mulai).update();
            nama(program, nama, gelar, rumpun, mulai, keputusan);
            jejak.catat("ganti_nama_prodi", "admin_organisasi", "program_studi", program, "Nama program studi menjadi " + nama);
            return null;
        });
    }

    public void kodePddikti(UUID program, String kode) {
        jalankan(() -> {
            wajibAdmin();
            db.sql("update program_studi set " + Pelaku.UBAH + ", kode_pddikti = ? where id = ?").params(kode.strip(), program).update();
            jejak.catat("kode_pddikti_prodi", "admin_organisasi", "program_studi", program, "Kode PDDikti " + kode.strip());
            return null;
        });
    }

    // --- Submission and outcome (PRG-10, PRG-12, PRG-13, PRG-20 to PRG-22)

    public void putuskanMengajukan(UUID program, LocalDate tanggal, String dasar) {
        jalankan(() -> {
            wajibAdmin();
            wajib(dasar, "keputusan_mengajukan_dasar", "Sebutkan keputusan atau notulen yang memutuskan pengajuan.");
            db.sql("update program_studi set " + Pelaku.UBAH + ", diputuskan = ?, dasar_keputusan = ? where id = ?").params(tanggal, dasar.strip(), program)
                .update();
            jejak.catat("putuskan_mengajukan_prodi", "admin_organisasi", "program_studi", program, "Diputuskan diajukan: " + dasar.strip());
            return null;
        });
    }

    /** A submission through a portal; the program moves to diajukan from that date, resting on it. */
    public UUID ajukan(UUID program, String portal, String idPortal, LocalDate tanggal) {
        return jalankan(() -> {
            wajibAdmin();
            UUID id = Uuid7.baru();
            db.sql("insert into pengajuan_prodi (id, program_id, portal, id_portal, diajukan) values (?, ?, ?, ?, ?)")
                .params(id, program, portal, idPortal.strip(), tanggal).update();
            tahap(program, "diajukan", tanggal, null, null, id, null);
            jejak.catat("ajukan_prodi", "admin_organisasi", "program_studi", program, "Diajukan lewat %s, id %s".formatted(portal, idPortal));
            return id;
        });
    }

    public UUID mintaRevisi(UUID pengajuan, LocalDate diterima, String permintaan, LocalDate tenggat) {
        return jalankan(() -> {
            wajibAdmin();
            UUID id = Uuid7.baru();
            db.sql("insert into revisi_pengajuan (id, pengajuan_id, diterima, permintaan, tenggat) values (?, ?, ?, ?, ?)")
                .params(id, pengajuan, diterima, permintaan, tenggat).update();
            jejak.catat("revisi_prodi", "admin_organisasi", "pengajuan_prodi", pengajuan, "Permintaan revisi: " + permintaan);
            return id;
        });
    }

    /** The answer to a revision; its documents are attached to the dossier activity (Module 5). */
    public void jawabRevisi(UUID revisi, LocalDate dijawab, String jawaban) {
        jalankan(() -> {
            wajibAdmin();
            int n = db.sql("update revisi_pengajuan set " + Pelaku.UBAH + ", dijawab = ?, jawaban = ? where id = ? and dijawab is null")
                .params(dijawab, jawaban, revisi).update();
            if (n == 0) {
                throw new PerubahanDitolak("revisi_sudah_dijawab", "Permintaan revisi ini sudah dijawab.");
            }
            jejak.catat("jawab_revisi_prodi", "admin_organisasi", "revisi_pengajuan", revisi, "Dijawab: " + jawaban);
            return null;
        });
    }

    /** The refusal, resting on the letter recorded in the agenda (A4). */
    public void ditolak(UUID program, UUID naskahMasuk, LocalDate diterima) {
        jalankan(() -> {
            wajibAdmin();
            if (naskahMasuk == null) {
                throw new PerubahanDitolak("tahap_dokumen", "Pilih surat penolakan dari agenda surat masuk.");
            }
            tahap(program, "ditolak", diterima, null, naskahMasuk, null, null);
            jejak.catat("prodi_ditolak", "admin_organisasi", "program_studi", program, "Usulan ditolak");
            return null;
        });
    }

    /**
     * The permit took effect (A2): links the unit founded by Module 1 from the permit's effective
     * date and moves the program to beroperasi from that date, resting on the permit.
     */
    public void beroperasi(UUID program, UUID unit, UUID keputusanIzin) {
        jalankan(() -> {
            wajibAdmin();
            LocalDate mulai = tanggalBerlaku(keputusanIzin);
            db.sql("update program_studi set " + Pelaku.UBAH + ", unit_id = ? where id = ?").params(unit, program).update();
            tahap(program, "beroperasi", mulai, keputusanIzin, null, null, null);
            jejak.catat("prodi_beroperasi", "admin_organisasi", "program_studi", program, "Beroperasi sejak " + mulai);
            return null;
        });
    }

    public void rujukKurikulum(UUID program, String jalur, String tag) {
        jalankan(() -> {
            wajibAdmin();
            db.sql("insert into kurikulum_rujukan (id, program_id, jalur, tag, dicatat) values (?, ?, ?, ?, ?)")
                .params(Uuid7.baru(), program, jalur.strip(), tag.strip(), hariIni()).update();
            jejak.catat("kurikulum_prodi", "admin_organisasi", "program_studi", program, "Kurikulum " + jalur + " @ " + tag);
            return null;
        });
    }

    public void usulkanDosen(UUID program, UUID orang, String peran, String keterangan) {
        jalankan(() -> {
            wajibAdmin();
            db.sql("insert into dosen_usulan (program_id, orang_id, peran, keterangan) values (?, ?, ?, ?)")
                .params(program, orang, peran, kosong(keterangan)).update();
            jejak.catat("dosen_usulan_prodi", "admin_organisasi", "program_studi", program, "Dosen diusulkan: " + orang);
            return null;
        });
    }

    // --- Accreditation (PRG-31 to PRG-34; A5)

    public UUID catatAkreditasi(Akreditasi a) {
        return jalankan(() -> {
            wajibAdmin();
            if (!db.sql("""
                    select exists (select 1 from unit u join jenis_unit j on j.id = u.jenis_unit_id
                                   where u.id = ? and j.kode in ('institusi', 'prodi'))""")
                    .param(a.unitId()).query(Boolean.class).single()) {
                throw new PerubahanDitolak("akreditasi_bukan_prodi_atau_institusi",
                    "Hanya program studi yang memiliki unit, atau institusi, yang diakreditasi.");
            }
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into akreditasi (id, unit_id, lembaga, nomor, peringkat, berlaku, keputusan_id, menggantikan_id)
                    values (?, ?, ?, ?, ?, daterange(?::date, ?::date), ?, ?)""")
                .params(id, a.unitId(), a.lembaga(), a.nomor().strip(), a.peringkat().strip(), a.mulai(), a.sampai().plusDays(1),
                    a.keputusanId(), a.menggantikan()).update();
            jejak.catat("akreditasi", "admin_organisasi", "akreditasi", id,
                "Akreditasi %s %s, %s sampai %s".formatted(a.nomor(), a.peringkat(), a.mulai(), a.sampai()));
            return id;
        });
    }

    /** The accreditor responsible for a program from a date (PRG-33). */
    public void tetapkanPenanggung(UUID program, String lembaga, LocalDate mulai) {
        jalankan(() -> {
            wajibAdmin();
            db.sql("update penanggung_akreditasi set " + Pelaku.UBAH + """
                    , berlaku = daterange(lower(berlaku), ?::date)
                    where program_id = ? and berlaku @> ?::date and lower(berlaku) < ?::date""")
                .params(mulai, program, mulai, mulai).update();
            db.sql("insert into penanggung_akreditasi (id, program_id, lembaga, berlaku) values (?, ?, ?, daterange(?::date, null))")
                .params(Uuid7.baru(), program, lembaga, mulai).update();
            jejak.catat("penanggung_akreditasi", "admin_organisasi", "program_studi", program, "Lembaga akreditasi " + lembaga + " sejak " + mulai);
            return null;
        });
    }

    /** An accreditor of the closed list (A5), with history like Module 5's type lists. */
    public void tambahLembaga(String kode, String nama, LocalDate mulai) {
        jalankan(() -> {
            wajibAdmin();
            wajib(kode, "lembaga_wajib", "Kode lembaga akreditasi wajib diisi.");
            wajib(nama, "lembaga_wajib", "Nama lembaga akreditasi wajib diisi.");
            if (mulai == null) {
                throw new PerubahanDitolak("lembaga_wajib", "Tanggal mulai lembaga akreditasi wajib diisi.");
            }
            db.sql("insert into lembaga_akreditasi (kode, nama, berlaku) values (?, ?, daterange(?::date, null))")
                .params(kode.strip(), nama.strip(), mulai).update();
            jejak.catat("lembaga_akreditasi", "admin_organisasi", null, null, "Lembaga akreditasi " + kode + " " + nama);
            return null;
        });
    }

    // --- Closure (PRG-40, PRG-41)

    public void tutup(UUID program, Penutupan p) {
        jalankan(() -> {
            wajibAdmin();
            wajib(p.rencana(), "penutupan_rencana", "Rencana pengalihan mahasiswa wajib diisi.");
            db.sql("""
                    insert into penutupan_prodi (program_id, keputusan_id, berhenti_menerima, rencana, perkiraan_selesai)
                    values (?, ?, ?, ?, ?)""")
                .params(program, p.keputusanId(), p.berhentiMenerima(), p.rencana().strip(), p.perkiraanSelesai()).update();
            tahap(program, "penutupan", tanggalBerlaku(p.keputusanId()), p.keputusanId(), null, null, null);
            jejak.catat("tutup_prodi", "admin_organisasi", "program_studi", program, "Penutupan; berhenti menerima " + p.berhentiMenerima());
            return null;
        });
    }

    public void sisaMahasiswa(UUID program, LocalDate tanggal, int jumlah) {
        jalankan(() -> {
            wajibAdmin();
            db.sql("insert into sisa_mahasiswa (id, program_id, tanggal, jumlah, sumber) values (?, ?, ?, ?, 'manual')")
                .params(Uuid7.baru(), program, tanggal, jumlah).update();
            jejak.catat("sisa_mahasiswa", "admin_organisasi", "program_studi", program, jumlah + " mahasiswa pada " + tanggal);
            return null;
        });
    }

    /** Closed: the unit has been dissolved by Module 1; resting on the closure decree (PRG-41). */
    public void ditutup(UUID program, LocalDate tanggal) {
        jalankan(() -> {
            wajibAdmin();
            UUID keputusan = db.sql("select keputusan_id from penutupan_prodi where program_id = ?").param(program)
                .query(UUID.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("tahap_urutan", "Program studi belum memiliki keputusan penutupan."));
            tahap(program, "ditutup", tanggal, keputusan, null, null, null);
            jejak.catat("prodi_ditutup", "admin_organisasi", "program_studi", program, "Ditutup " + tanggal);
            return null;
        });
    }

    // --- Helpers

    private void nama(UUID program, String nama, String gelar, String rumpun, LocalDate mulai, UUID keputusan) {
        db.sql("""
                insert into nama_program (id, program_id, nama, gelar, rumpun, berlaku, keputusan_id)
                values (?, ?, ?, ?, ?, daterange(?::date, null), ?)""")
            .params(Uuid7.baru(), program, nama.strip(), gelar.strip(), rumpun.strip(), mulai, keputusan).update();
    }

    /** The stages that may follow each stage (design, section 2). A program starts as a proposal, or operating. */
    private static final Map<String, Set<String>> SESUDAH = Map.of(
        "usulan", Set.of("diajukan"),
        "diajukan", Set.of("beroperasi", "ditolak"),
        "ditolak", Set.of("diajukan"),
        "beroperasi", Set.of("penutupan"),
        "penutupan", Set.of("ditutup"),
        "ditutup", Set.of());

    private record Tahap(String tahap, LocalDate mulai) {
    }

    /**
     * Moves a program to a stage. Stages are only added: nothing here changes or removes one. The
     * program's row is locked, so two moves follow each other; the organization is locked because
     * the unit's period must agree with the stage.
     */
    private void tahap(UUID program, String tahap, LocalDate mulai, UUID keputusan, UUID naskahMasuk, UUID pengajuan,
                       String catatan) {
        organisasi.kunci();
        db.sql("select id from program_studi where id = ? for update").param(program).query(UUID.class).single();
        Optional<Tahap> akhir = db.sql("""
                select tahap, mulai from tahap_program where program_id = ?
                order by mulai desc, dibuat_pada desc limit 1""").param(program).query(Tahap.class).optional();
        if (akhir.isEmpty()) {
            if (!tahap.equals("usulan") && !tahap.equals("beroperasi")) {
                throw new PerubahanDitolak("tahap_urutan",
                    "Tahap pertama adalah usulan, atau beroperasi untuk program studi yang sudah berjalan.");
            }
        } else {
            if (mulai.isBefore(akhir.get().mulai())) {
                throw new PerubahanDitolak("tahap_tanggal_mundur", "%s pada %s, tahap terakhir (%s) mulai %s."
                    .formatted(label.tahapProdi(tahap), TanggalBerpresisi.format(mulai, "hari"), label.tahapProdi(akhir.get().tahap()).toLowerCase(Locale.ROOT),
                        TanggalBerpresisi.format(akhir.get().mulai(), "hari")));
            }
            if (!SESUDAH.get(akhir.get().tahap()).contains(tahap)) {
                throw new PerubahanDitolak("tahap_urutan", "Dari %s tidak dapat ke %s."
                    .formatted(label.tahapProdi(akhir.get().tahap()).toLowerCase(Locale.ROOT), label.tahapProdi(tahap).toLowerCase(Locale.ROOT)));
            }
        }
        // A permit or a closure takes effect on its decree's date; a program closes (ditutup) when its
        // last student has left, later than the closure decree it rests on.
        if (keputusan != null && (tahap.equals("beroperasi") || tahap.equals("penutupan"))) {
            LocalDate berlaku = tanggalBerlaku(keputusan);
            if (!berlaku.equals(mulai)) {
                throw new PerubahanDitolak("tahap_tanggal_keputusan",
                    "%s mulai %s, sedangkan keputusannya berlaku %s."
                        .formatted(label.tahapProdi(tahap), TanggalBerpresisi.format(mulai, "hari"), TanggalBerpresisi.format(berlaku, "hari")));
            }
        }
        db.sql("""
                insert into tahap_program (id, program_id, tahap, mulai, keputusan_id, naskah_masuk_id, pengajuan_id, catatan)
                values (?, ?, ?, ?, ?, ?, ?, ?)""")
            .params(Uuid7.baru(), program, tahap, mulai, keputusan, naskahMasuk, pengajuan, catatan).update();
        aturanUnit.periksa();
    }

    private LocalDate tanggalBerlaku(UUID keputusan) {
        return db.sql("select tanggal_berlaku from keputusan where id = ?").param(keputusan).query(LocalDate.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("keputusan_tidak_ada", "Keputusan tidak ada."));
    }

    private void wajibAdmin() {
        if (!hak.boleh(Pelaku.wajib(), Izin.KELOLA_PRODI)) {
            throw new PerubahanDitolak("bukan_admin_organisasi", "Program studi dicatat oleh administrator data organisasi.");
        }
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
