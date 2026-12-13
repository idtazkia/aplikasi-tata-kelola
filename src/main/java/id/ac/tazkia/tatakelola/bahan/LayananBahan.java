package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

/** Quality assurance composes, publishes, replaces, and withdraws interview material (RUJ-20 to RUJ-25; design section 3). */
@Service
public class LayananBahan {

    static final Set<String> KELOMPOK = Set.of("tendik", "dosen", "mahasiswa");
    private static final Set<String> JENIS = Set.of("lembar", "vmts", "indikator", "survei", "dokumen", "temuan", "teks");

    /** {@code kegiatan}: the occasion as the reader sees it, such as <em>Asesmen lapangan</em>. */
    public record Kepala(String judul, String kegiatan, LocalDate mulai, LocalDate selesai) {
    }

    /** A part as an agent sends it. */
    public record BagianDraf(String judul, List<ButirDraf> butir) {
    }

    public record ButirDraf(String jenis, String rujukan, UUID unitId, String periode, String teks) {
    }

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final ObjectMapper json;
    private final Jejak jejak;
    private final KueriBahan kueri;
    private final PenyusunIsi penyusun;
    private final AksesLembar akses;
    private final LayananPermintaanData permintaan;
    private final PengamatBahan pengamat;

    LayananBahan(JdbcClient db, PlatformTransactionManager tm, Clock jam, ObjectMapper json, Jejak jejak, KueriBahan kueri, PenyusunIsi penyusun,
                 AksesLembar akses, LayananPermintaanData permintaan, PengamatBahan pengamat) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.json = json;
        this.jejak = jejak;
        this.kueri = kueri;
        this.penyusun = penyusun;
        this.akses = akses;
        this.permintaan = permintaan;
        this.pengamat = pengamat;
    }

    /** Starts material for a group, with an empty draft. {@code unit}: staff only; empty means every unit. */
    public UUID buat(String keperluan, String kelompok, UUID program, List<UUID> unit, Kepala k) {
        return jalankan(() -> {
            wajibPengelola();
            String judul = permintaan.judul(keperluan);
            if (kelompok == null || !KELOMPOK.contains(kelompok)) {
                throw new PerubahanDitolak("bahan_kelompok_sah", "Kelompok pembaca wajib dipilih.");
            }
            if (kelompok.equals("tendik") != (program == null)) {
                throw new PerubahanDitolak("bahan_program_kelompok",
                    "Bahan dosen dan mahasiswa memerlukan program studi. Bahan tenaga kependidikan tanpa program studi.");
            }
            if (!unit.isEmpty() && !kelompok.equals("tendik")) {
                throw new PerubahanDitolak("bahan_unit_tendik", "Hanya bahan tenaga kependidikan yang dapat dibatasi pada unit.");
            }
            periksa(k);
            UUID id = Uuid7.baru();
            db.sql("insert into bahan (id, keperluan, kelompok, program_id) values (?, ?, ?, ?)").params(id, keperluan, kelompok, program).update();
            unit.stream().distinct().forEach(u -> db.sql("insert into unit_bahan (bahan_id, unit_id) values (?, ?)").params(id, u).update());
            tulisVersi(id, k);
            jejak.catat("buat_bahan_wawancara", "penjaminan_mutu", "bahan", id, "Menyusun bahan %s untuk %s".formatted(kelompok, judul));
            return id;
        });
    }

    public void ubahKepala(UUID bahan, Kepala k) {
        jalankan(() -> {
            UUID v = kunciDraf(bahan).id();
            periksa(k);
            db.sql("update versi_bahan set " + Pelaku.UBAH + ", judul = ?, kegiatan = ?, mulai = ?, selesai = ? where id = ?")
                .params(k.judul().strip(), k.kegiatan().strip(), k.mulai(), k.selesai(), v).update();
            return null;
        });
    }

    public UUID tambahBagian(UUID bahan, String judul) {
        return jalankan(() -> {
            UUID v = kunciDraf(bahan).id();
            if (judul == null || judul.isBlank()) {
                throw new PerubahanDitolak("bagian_bahan_judul_isi", "Judul bagian wajib diisi.");
            }
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into bagian_bahan (id, versi_id, urutan, judul)
                    values (?, ?, (select coalesce(max(urutan), 0) + 1 from bagian_bahan where versi_id = ?), ?)""")
                .params(id, v, v, judul.strip()).update();
            return id;
        });
    }

    public void hapusBagian(UUID bahan, UUID bagian) {
        jalankan(() -> {
            UUID v = kunciDraf(bahan).id();
            wajibMilik(v, bagian);
            db.sql("delete from butir_bahan where bagian_id = ?").param(bagian).update();
            db.sql("delete from bagian_bahan where id = ?").param(bagian).update();
            return null;
        });
    }

    /** Adds an item. Whether it can be published is judged at publication; a draft may name a sheet that is not signed yet. */
    public UUID tambahButir(UUID bahan, UUID bagian, String jenis, String rujukan, UUID unit, String periode, String teks) {
        return jalankan(() -> {
            UUID v = kunciDraf(bahan).id();
            wajibMilik(v, bagian);
            if (jenis == null || !JENIS.contains(jenis)) {
                throw new PerubahanDitolak("butir_bahan_jenis_sah", "Jenis isi " + jenis + " tidak dikenal.");
            }
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into butir_bahan (id, bagian_id, urutan, jenis, rujukan, unit_id, periode, teks)
                    values (?, ?, (select coalesce(max(urutan), 0) + 1 from butir_bahan where bagian_id = ?), ?, ?, ?, ?, ?)""")
                .params(id, bagian, bagian, jenis, isi(rujukan), unit, isi(periode), isi(teks)).update();
            return id;
        });
    }

    public void hapusButir(UUID bahan, UUID butir) {
        jalankan(() -> {
            UUID v = kunciDraf(bahan).id();
            int n = db.sql("delete from butir_bahan where id = ? and bagian_id in (select id from bagian_bahan where versi_id = ?)")
                .params(butir, v).update();
            if (n == 0) {
                throw new PerubahanDitolak("butir_bahan_tidak_ada", "Isi itu tidak ada pada draf ini.");
            }
            return null;
        });
    }

    /** Replaces every part and item of the draft at once, as an agent sends them. */
    public void gantiSusunan(UUID bahan, List<BagianDraf> bagian) {
        jalankan(() -> {
            UUID v = kunciDraf(bahan).id();
            db.sql("delete from butir_bahan where bagian_id in (select id from bagian_bahan where versi_id = ?)").param(v).update();
            db.sql("delete from bagian_bahan where versi_id = ?").param(v).update();
            for (BagianDraf g : bagian) {
                UUID id = tambahBagian(bahan, g.judul());
                if (g.butir() == null) {
                    throw new PerubahanDitolak("susunan_bahan_wajib", "Daftar isi bagian " + g.judul() + " wajib diisi.");
                }
                g.butir().forEach(x -> tambahButir(bahan, id, x.jenis(), x.rujukan(), x.unitId(), x.periode(), x.teks()));
            }
            return null;
        });
    }

    /** Starts a replacement with the items of the version before it, each sheet at its latest valid version (E11). */
    public UUID mulaiPengganti(UUID bahan) {
        return jalankan(() -> {
            kunci(bahan);
            if (kueri.draf(bahan).isPresent()) {
                throw new PerubahanDitolak("versi_bahan_draf_tunggal", "Bahan ini sudah memiliki draf pengganti.");
            }
            KueriBahan.Versi lama = kueri.terbit(bahan).orElseThrow();
            UUID v = tulisVersi(bahan, new Kepala(lama.judul(), lama.kegiatan(), lama.mulai(), lama.selesai()));
            int i = 0;
            for (KueriBahan.Bagian b : kueri.bagian(lama.id())) {
                UUID bagian = Uuid7.baru();
                db.sql("insert into bagian_bahan (id, versi_id, urutan, judul) values (?, ?, ?, ?)").params(bagian, v, ++i, b.judul()).update();
                int j = 0;
                for (KueriBahan.Butir x : b.butir()) {
                    db.sql("insert into butir_bahan (id, bagian_id, urutan, jenis, rujukan, unit_id, periode, teks) values (?, ?, ?, ?, ?, ?, ?, ?)")
                        .params(Uuid7.baru(), bagian, ++j, x.jenis(), penyusun.terbaru(x.isi()).rujukan(), x.unitId(), x.periode(), x.teks()).update();
                }
            }
            return v;
        });
    }

    /** Publishes the draft: its items become text, and every item that cannot be published is named in one refusal (E9). */
    public int terbitkan(UUID bahan) {
        return jalankan(() -> {
            KueriBahan.Versi v = kunciDraf(bahan);
            KueriBahan.Bahan b = kueri.bahan(bahan);
            if (b.programId() != null && b.kodePddikti() == null) {
                throw new PerubahanDitolak("bahan_kode_pddikti", "Program studi " + b.program() + " belum memiliki kode PDDikti.");
            }
            if (v.selesai().isBefore(LocalDate.now(jam))) {
                throw new PerubahanDitolak("bahan_periode_lewat", "Hari terakhir bahan ini sudah lewat.");
            }
            IsiBahan isi = susun(v.id());
            int nomor = kueri.terbit(bahan).map(KueriBahan.Versi::nomor).orElse(0) + 1;
            db.sql("update versi_bahan set " + Pelaku.UBAH + ", nomor = ?, isi = ?::jsonb, terbit_pada = ?, terbit_oleh = ? where id = ?")
                .params(nomor, json.writeValueAsString(isi), OffsetDateTime.now(jam), Pelaku.wajib(), v.id()).update();
            jejak.catat("terbitkan_bahan_wawancara", "penjaminan_mutu", "bahan", bahan,
                "Menerbitkan %s versi %d, %s sampai %s".formatted(v.judul(), nomor, v.mulai(), v.selesai()));
            beritahu(b, nomor, "terbit");
            return nomor;
        });
    }

    /** Takes the material out of view for good; a new one is composed instead (E11). */
    public void tarik(UUID bahan, String alasan) {
        jalankan(() -> {
            kunci(bahan);
            KueriBahan.Versi v = kueri.terbit(bahan)
                .orElseThrow(() -> new PerubahanDitolak("bahan_belum_terbit", "Bahan ini belum pernah terbit."));
            if (alasan == null || alasan.isBlank()) {
                throw new PerubahanDitolak("bahan_tarik_beralasan", "Alasan penarikan wajib diisi.");
            }
            db.sql("update bahan set " + Pelaku.UBAH + ", ditarik_pada = ?, ditarik_oleh = ?, alasan_tarik = ? where id = ?")
                .params(OffsetDateTime.now(jam), Pelaku.wajib(), alasan.strip(), bahan).update();
            jejak.catat("tarik_bahan_wawancara", "penjaminan_mutu", "bahan", bahan,
                "Menarik %s versi %d: %s".formatted(v.judul(), v.nomor(), alasan.strip()));
            beritahu(kueri.bahan(bahan), v.nomor(), "ditarik");
            return null;
        });
    }

    /** The text of a version as it would be published now; also the preview of a draft. */
    public IsiBahan susun(UUID versi) {
        List<String> galat = new ArrayList<>();
        List<IsiBahan.Bagian> hasil = new ArrayList<>();
        for (KueriBahan.Bagian b : kueri.bagian(versi)) {
            List<IsiBahan.Blok> blok = new ArrayList<>();
            for (KueriBahan.Butir x : b.butir()) {
                try {
                    blok.addAll(penyusun.susun(x.isi()));
                } catch (PerubahanDitolak e) {
                    galat.add(b.judul() + ": " + e.getMessage());
                }
            }
            if (b.butir().isEmpty()) {
                galat.add(b.judul() + ": belum berisi apa pun.");
            }
            hasil.add(new IsiBahan.Bagian(b.judul(), blok));
        }
        if (hasil.isEmpty()) {
            galat.add("Bahan ini belum memiliki bagian.");
        }
        if (!galat.isEmpty()) {
            throw new PerubahanDitolak("bahan_belum_dapat_terbit", String.join(" ", galat));
        }
        return new IsiBahan(hasil);
    }

    private void beritahu(KueriBahan.Bahan b, int versi, String status) {
        if (!b.kelompok().equals("tendik")) {
            pengamat.berubah(new PengamatBahan.Berubah(b.id(), versi, status, b.kodePddikti(), b.kelompok()));
        }
    }

    private UUID tulisVersi(UUID bahan, Kepala k) {
        UUID v = Uuid7.baru();
        db.sql("insert into versi_bahan (id, bahan_id, judul, kegiatan, mulai, selesai) values (?, ?, ?, ?, ?, ?)")
            .params(v, bahan, k.judul().strip(), k.kegiatan().strip(), k.mulai(), k.selesai()).update();
        return v;
    }

    private static void periksa(Kepala k) {
        if (isi(k.judul()) == null || isi(k.kegiatan()) == null) {
            throw new PerubahanDitolak("versi_bahan_judul_isi", "Judul dan nama kegiatan wajib diisi.");
        }
        if (k.mulai() == null || k.selesai() == null || k.selesai().isBefore(k.mulai())) {
            throw new PerubahanDitolak("versi_bahan_periode_sah", "Isi hari pertama dan hari terakhir. Hari terakhir tidak boleh sebelum hari pertama.");
        }
    }

    private void wajibMilik(UUID versi, UUID bagian) {
        if (!db.sql("select exists (select 1 from bagian_bahan where id = ? and versi_id = ?)").params(bagian, versi).query(Boolean.class).single()) {
            throw new PerubahanDitolak("bagian_bahan_tidak_ada", "Bagian itu tidak ada pada draf ini.");
        }
    }

    private KueriBahan.Versi kunciDraf(UUID bahan) {
        kunci(bahan);
        return kueri.draf(bahan)
            .orElseThrow(() -> new PerubahanDitolak("bahan_sudah_terbit", "Bahan ini sudah terbit. Susun pengganti untuk mengubahnya."));
    }

    /** Orders everything done to one material; nothing is done to withdrawn material. */
    private void kunci(UUID bahan) {
        wajibPengelola();
        db.sql("select id from bahan where id = ? for update").param(bahan).query(UUID.class).optional();
        if (kueri.bahan(bahan).ditarik()) {
            throw new PerubahanDitolak("bahan_ditarik", "Bahan ini sudah ditarik. Susun bahan baru.");
        }
    }

    private void wajibPengelola() {
        if (!akses.pengelola(Pelaku.wajib())) {
            throw new PerubahanDitolak("bukan_penjaminan_mutu", "Bahan wawancara disusun oleh penjaminan mutu.");
        }
    }

    private static String isi(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(x -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
