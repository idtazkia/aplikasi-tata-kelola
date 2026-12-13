package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.akreditasi.KeadaanBukti;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.LayananKegiatan;
import id.ac.tazkia.tatakelola.kegiatan.LayananNaskahKegiatan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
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
 * Writing sheets of reference data (RUJ-01 to RUJ-07; design section 1): a unit drafts a version of
 * a topic, then either its head signs the memo made from it, or the head confirms a source that
 * existed already.
 */
@Service
public class LayananLembar {

    /** Kinds of record a sheet can rest on without a memo of its own (E4). */
    static final Set<String> SUMBER = Set.of("keputusan", "naskah", "bukti", "dokumen");

    /**
     * The memo to make. {@code kegiatanId}: the activity that will hold it, such as the one of the
     * yearly obligation; null registers a new one for the unit.
     */
    public record Memo(UUID kegiatanId, String tempat, String klas) {
    }

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final KueriLembar kueri;
    private final PenerbitLembar penerbit;
    private final AksesLembar akses;
    private final KueriOrganisasi organisasi;
    private final LayananKegiatan kegiatan;
    private final LayananNaskahKegiatan naskah;
    private final KeadaanBukti keadaan;
    private final PengaturanBahan pengaturan;

    LayananLembar(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, KueriLembar kueri, PenerbitLembar penerbit,
                  AksesLembar akses, KueriOrganisasi organisasi, LayananKegiatan kegiatan, LayananNaskahKegiatan naskah, KeadaanBukti keadaan,
                  PengaturanBahan pengaturan) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.kueri = kueri;
        this.penerbit = penerbit;
        this.akses = akses;
        this.organisasi = organisasi;
        this.kegiatan = kegiatan;
        this.naskah = naskah;
        this.keadaan = keadaan;
        this.pengaturan = pengaturan;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- Drafting

    /** Starts a topic of a unit; a unit's topic has one name. */
    public UUID tambahTopik(UUID unit, String nama) {
        return jalankan(() -> {
            wajibMengisi(unit);
            if (topik(unit, nama).isPresent()) {
                throw new PerubahanDitolak("topik_unik", "Unit ini sudah memiliki topik " + nama.strip() + ".");
            }
            return buatTopik(unit, nama, "perekam");
        });
    }

    /** The topic of that name, for a service that has checked who asks. */
    Optional<UUID> topik(UUID unit, String nama) {
        if (nama == null || nama.isBlank() || nama.strip().length() > 150) {
            throw new PerubahanDitolak("topik_nama_isi", "Nama topik wajib diisi, paling panjang 150 karakter.");
        }
        return db.sql("select id from topik_rujukan where unit_id = ? and lower(nama) = lower(?)").params(unit, nama.strip())
            .query(UUID.class).optional();
    }

    UUID buatTopik(UUID unit, String nama, String kapasitas) {
        UUID id = Uuid7.baru();
        db.sql("insert into topik_rujukan (id, unit_id, nama) values (?, ?, ?)").params(id, unit, nama.strip()).update();
        jejak.catat("tambah_topik_data", kapasitas, "topik", id, "Menambah topik data rujukan " + nama.strip());
        return id;
    }

    /**
     * Starts the next version, with the labels, units of measure and order of the latest published
     * one and no values (E6). Requests nothing published answers are linked to it (E7).
     */
    public UUID mulaiVersi(UUID topikId, LocalDate perTanggal) {
        return jalankan(() -> {
            KueriLembar.Topik p = kueri.topik(topikId);
            wajibMengisi(p.unitId());
            periksaTanggal(perTanggal);
            db.sql("select id from topik_rujukan where id = ? for update").param(topikId).query(UUID.class).single();
            List<KueriLembar.Lembar> versi = kueri.versi(topikId);
            if (versi.stream().anyMatch(l -> !l.pernahTerbit())) {
                throw new PerubahanDitolak("lembar_draf_tunggal", "Topik ini sudah memiliki versi yang belum terbit. Lanjutkan versi itu.");
            }
            UUID id = Uuid7.baru();
            db.sql("insert into lembar (id, topik_id, per_tanggal) values (?, ?, ?)").params(id, topikId, perTanggal).update();
            if (!versi.isEmpty()) {
                db.sql("""
                        insert into baris_lembar (lembar_id, urutan, label, satuan)
                        select ?, urutan, label, satuan from baris_lembar where lembar_id = ?""")
                    .params(id, versi.getFirst().id()).update();
            }
            for (KueriLembar.Permintaan r : kueri.permintaanTopik(topikId)) {
                if (r.lembarId() == null || r.status().equals("sumber_gugur")) {
                    db.sql("update permintaan_data set " + Pelaku.UBAH + ", lembar_id = ? where id = ?").params(id, r.id()).update();
                }
            }
            jejak.catat("susun_data_rujukan", "perekam", "lembar", id, "Menyusun data rujukan %s unit %s".formatted(p.nama(), p.unit()));
            return id;
        });
    }

    /** Replaces the lines of a draft. A value may be empty until the sheet is published. */
    public void simpan(UUID id, LocalDate perTanggal, List<KueriLembar.Baris> baris) {
        jalankan(() -> {
            KueriLembar.Lembar l = penerbit.kunciDraf(id);
            wajibMengisi(l.unitId());
            periksaTanggal(perTanggal);
            Set<String> label = new HashSet<>();
            db.sql("update lembar set " + Pelaku.UBAH + ", per_tanggal = ? where id = ?").params(perTanggal, id).update();
            db.sql("delete from baris_lembar where lembar_id = ?").param(id).update();
            int urutan = 1;
            for (KueriLembar.Baris x : baris) {
                KueriLembar.Baris b = new KueriLembar.Baris(isi(x.label()), isi(x.nilai()), isi(x.satuan()), isi(x.keterangan()));
                if (b.label() == null) {
                    throw new PerubahanDitolak("baris_lembar_label_isi", "Baris " + urutan + " berisi nilai tanpa uraian.");
                }
                panjang(b.label(), b.label(), 150);
                panjang(b.label(), b.nilai(), 300);
                panjang(b.label(), b.satuan(), 50);
                panjang(b.label(), b.keterangan(), 300);
                if (!label.add(b.label().toLowerCase(Locale.ROOT))) {
                    throw new PerubahanDitolak("baris_lembar_label_unik", "Uraian " + b.label() + " ditulis lebih dari sekali.");
                }
                PenerbitLembar.tanpaDataPribadi(b);
                db.sql("insert into baris_lembar (lembar_id, urutan, label, nilai, satuan, keterangan) values (?, ?, ?, ?, ?, ?)")
                    .params(id, urutan++, b.label(), b.nilai(), b.satuan(), b.keterangan()).update();
            }
            jejak.catat("ubah_data_rujukan", "perekam", "lembar", id, "Mengubah data rujukan " + l.topik() + " unit " + l.unit());
            return null;
        });
    }

    // --- Publishing

    /**
     * Drafts the memo of a sheet, or brings the existing draft up to date; it is previewed and sent
     * for signature on its own page. The issuer and only signer is the unit's head position (R1).
     */
    public UUID buatMemo(UUID id, Memo m) {
        return jalankan(() -> {
            KueriLembar.Lembar l = penerbit.kunciDraf(id);
            wajibMengisi(l.unitId());
            penerbit.wajibLengkap(id);
            if (isi(m.tempat()) == null || isi(m.klas()) == null) {
                throw new PerubahanDitolak("memo_lengkap", "Tempat penerbitan dan klasifikasi memo wajib diisi.");
            }
            LocalDate t = hariIni();
            UUID kepala = organisasi.kepalaUnit(l.unitId(), t).orElseThrow(() -> new PerubahanDitolak("unit_tanpa_kepala",
                "Jabatan kepala unit " + l.unit() + " belum dicatat, sehingga tidak ada yang menandatangani memonya."));
            List<KueriOrganisasi.Pemegang> pemegang = organisasi.pemegangPada(kepala, t);
            if (pemegang.isEmpty()) {
                throw new PerubahanDitolak("unit_tanpa_kepala",
                    "Jabatan kepala unit " + l.unit() + " sedang kosong, sehingga tidak ada yang menandatangani memonya.");
            }
            String kode = db.sql("select kode from penerbit where jabatan_id = ? and berlaku @> ?::date").params(kepala, t)
                .query(String.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("kepala_bukan_penerbit",
                    "Kepala unit " + l.unit() + " belum terdaftar sebagai penerbit naskah di register."));
            LayananNaskahKegiatan.Draf d = new LayananNaskahKegiatan.Draf(artefak(t),
                Map.of("tempat", m.tempat().strip(), "lembar", id.toString()), kode, m.klas().strip(), List.of(kepala));
            if (l.naskahId() != null) {
                naskah.ubahDraf(l.naskahId(), d);
                return l.naskahId();
            }
            UUID k = m.kegiatanId() != null ? m.kegiatanId() : kegiatan.daftarkan(new LayananKegiatan.Daftar(l.unitId(),
                pengaturan.jenisKegiatan(), "Data rujukan " + l.topik(), t, t, m.tempat().strip(), "luring", null,
                pemegang.getFirst().orangId(), List.of(), List.of(), null, "dicatat", false));
            UUID n = naskah.buatDraf(k, d);
            db.sql("update lembar set " + Pelaku.UBAH + ", naskah_id = ? where id = ?").params(n, id).update();
            return n;
        });
    }

    /** Publishes on a source that existed already; no signature covers the lines, so the head does it (E4). */
    public void terbitkan(UUID id, String rujukan) {
        jalankan(() -> {
            KueriLembar.Lembar l = penerbit.kunciDraf(id);
            if (!akses.kepala(Pelaku.wajib(), l.unitId())) {
                throw new PerubahanDitolak("bukan_kepala_unit",
                    "Data yang bersumber dari dokumen yang sudah ada diterbitkan kepala unit " + l.unit() + ".");
            }
            penerbit.wajibLengkap(id);
            String sumber = Rujukan.dariAlamat(rujukan);
            KeadaanBukti.Keadaan k = keadaan.baca(sumber, l.unitId(), hariIni());
            if (!SUMBER.contains(Rujukan.urai(sumber).jenis())) {
                throw new PerubahanDitolak("sumber_jenis_sah",
                    "Sumber data adalah keputusan, naskah kegiatan, bukti kegiatan, atau dokumen terkendali.");
            }
            if (!keadaan.bolehBaca(sumber, Pelaku.wajib())) {
                throw new PerubahanDitolak("sumber_tidak_terbaca", "Anda tidak berhak membaca dokumen itu.");
            }
            if (!k.akhir()) {
                throw new PerubahanDitolak("sumber_belum_final", k.judul() + " belum final atau tidak berlaku lagi.");
            }
            int nomor = penerbit.terbitkan(l, sumber);
            jejak.catat("terbitkan_data_rujukan", "kepala_unit", "lembar", id,
                "Menerbitkan data rujukan %s unit %s versi %d dari %s".formatted(l.topik(), l.unit(), nomor, k.judul()));
            return null;
        });
    }

    // --- Helpers

    /** The artefact kind of the memo in the activity type of the setting; a type without one is a wrong installation. */
    private String artefak(LocalDate t) {
        return db.sql("""
                select a.jenis_artefak from artefak_jenis_kegiatan a join jenis_artefak j on j.kode = a.jenis_artefak
                where a.jenis_kegiatan = ? and j.naskah = ? and a.berlaku @> ?::date""")
            .params(pengaturan.jenisKegiatan(), MemoData.NASKAH, t).query(String.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("jenis_kegiatan_tanpa_memo", "Jenis kegiatan " + pengaturan.jenisKegiatan()
                + " (tatakelola.bahan.jenis-kegiatan) tidak memiliki artefak dengan templat memo_data."));
    }

    private void periksaTanggal(LocalDate perTanggal) {
        if (perTanggal == null || perTanggal.isAfter(hariIni())) {
            throw new PerubahanDitolak("lembar_tanggal_sah", "Tanggal data wajib diisi dan tidak sesudah hari ini.");
        }
    }

    private void wajibMengisi(UUID unit) {
        if (!akses.mengisi(Pelaku.wajib(), unit)) {
            throw new PerubahanDitolak("bukan_perekam_unit", "Anda tidak berhak mengisi data rujukan unit "
                + organisasi.namaUnitPada(unit, hariIni()).map(KueriOrganisasi.Nama::nama)
                    .orElseThrow(() -> new PerubahanDitolak("unit_tidak_ada", "Unit " + unit + " tidak ada.")) + ".");
        }
    }

    private static String isi(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private static void panjang(String label, String s, int batas) {
        if (s != null && s.length() > batas) {
            throw new PerubahanDitolak("baris_lembar_panjang", "Isian pada baris %s melebihi %d karakter.".formatted(label, batas));
        }
    }

    private <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(x -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
