package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.bersama.FormatTanggal;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.naskah.KlienTawqi;
import id.ac.tazkia.tatakelola.naskah.LayananPengajuan;
import id.ac.tazkia.tatakelola.naskah.PemilikPengajuan;
import id.ac.tazkia.tatakelola.naskah.PenyusunNaskah;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.register.LayananRegister;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Internal documents of an activity (ACT-70 to ACT-76; design section 6): drafted from a template
 * per artefact kind, numbered when the kind is, signed in Tawqi by one or more positions in any
 * order. Signed, a document becomes final evidence of its activity.
 */
@Service
public class LayananNaskahKegiatan implements PemilikPengajuan {

    private static final Logger LOG = LoggerFactory.getLogger(LayananNaskahKegiatan.class);

    /** A draft: {@code isi} the template's fields (design A6), {@code penanda} the signing positions in order. */
    public record Draf(String jenisArtefak, Map<String, Object> isi, String penerbit, String klas, List<UUID> penanda) {
    }

    /** One signer's progress, read from Tawqi when asked (ACT-74). */
    public record Progres(String kode, String nama, String status, java.time.OffsetDateTime waktu, String alasan) {
    }

    /** The outcome of sending to Tawqi. */
    public record Kiriman(String nomor, boolean terkirim, String galat) {
    }

    record Baris(UUID id, UUID kegiatanId, String jenisArtefak, String isi, String penerbit, String klas,
                 LocalDate tanggal, String status, UUID nomorId, String nomorTeks, String drafSha256,
                 String berkasSha256) {
    }

    private record Jenis(String naskah, String jenisNaskah, String subjenis, String nama) {
    }

    /** Fields each template needs (design A6); lists are non-empty, person ids are employees. */
    private static final Map<String, List<String>> MEDAN = Map.of(
        "undangan", List.of("tempat", "kepada", "waktu", "acara"),
        "surat_tugas", List.of("tempat", "petugas", "tugas", "waktu"),
        "berita_acara", List.of("tempat", "uraian"),
        "notulen", List.of("tempat", "pimpinan", "pembahasan", "keputusan"),
        "kalender_akademik", List.of("tempat", "tahun_akademik", "semester"),
        "memo_data", List.of("tempat", "lembar"));


    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final PenyimpananBerkas berkas;
    private final LayananRegister register;
    private final LayananPengajuan pengajuan;
    private final KlienTawqi tawqi;
    private final PenyusunNaskah penyusun;
    private final FormatTanggal tgl;
    private final ObjectMapper json;
    private final LayananKegiatan kegiatan;
    private final List<IsiNaskah> isiNaskah;

    LayananNaskahKegiatan(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, PenyimpananBerkas berkas,
                          LayananRegister register, LayananPengajuan pengajuan, KlienTawqi tawqi, PenyusunNaskah penyusun,
                          FormatTanggal tgl, ObjectMapper json, LayananKegiatan kegiatan, List<IsiNaskah> isiNaskah) {
        this.isiNaskah = isiNaskah;
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.berkas = berkas;
        this.register = register;
        this.pengajuan = pengajuan;
        this.tawqi = tawqi;
        this.penyusun = penyusun;
        this.tgl = tgl;
        this.json = json;
        this.kegiatan = kegiatan;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- Drafting (ACT-71, ACT-72)

    /** Refuses the form of {@link #buatDraf} to whoever could not save it (Module 13, UI-13). */
    public void periksaSusun(UUID kegiatanId) {
        kegiatan.wajibPerekam(kegiatan.baris(kegiatanId));
    }

    public UUID buatDraf(UUID kegiatanId, Draf d) {
        return jalankan(() -> {
            LayananKegiatan.Baris k = kegiatan.baris(kegiatanId);
            kegiatan.wajibPerekam(k);
            periksaDraf(kegiatanId, d);
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into naskah_kegiatan (id, kegiatan_id, jenis_artefak, isi, penerbit, klas, status)
                    values (?, ?, ?, ?::jsonb, ?, ?, 'draf')""")
                .params(id, kegiatanId, d.jenisArtefak(), json.writeValueAsString(d.isi()), kosong(d.penerbit()),
                    kosong(d.klas())).update();
            simpanPenanda(id, d.penanda());
            jejak.catat("draf_naskah", "perekam", "kegiatan", kegiatanId,
                "Menyusun " + jenis(d.jenisArtefak()).nama() + " untuk " + k.judul());
            return id;
        });
    }

    public void ubahDraf(UUID id, Draf d) {
        jalankan(() -> {
            Baris n = wajibDraf(id);
            LayananKegiatan.Baris k = kegiatan.baris(n.kegiatanId());
            kegiatan.wajibPerekam(k);
            if (!n.jenisArtefak().equals(d.jenisArtefak())) {
                throw new PerubahanDitolak("naskah_jenis_tetap", "Jenis naskah tidak dapat diubah. Susun naskah baru.");
            }
            periksaDraf(n.kegiatanId(), d);
            db.sql("update naskah_kegiatan set " + Pelaku.UBAH + ", isi = ?::jsonb, penerbit = ?, klas = ? where id = ?")
                .params(json.writeValueAsString(d.isi()), kosong(d.penerbit()), kosong(d.klas()), id).update();
            db.sql("delete from penanda_naskah where naskah_id = ?").param(id).update();
            simpanPenanda(id, d.penanda());
            jejak.catat("ubah_naskah", "perekam", "kegiatan", n.kegiatanId(), "Mengubah draf " + jenis(n.jenisArtefak()).nama());
            return null;
        });
    }

    /** The PDF as it would be rendered, marked as a draft, with today's signers. */
    public byte[] pratinjau(UUID id) {
        Baris n = baris(id);
        LocalDate t = hariIni();
        List<Map<String, Object>> penanda = new ArrayList<>();
        for (UUID j : penandaDraf(id)) {
            String sebutan = db.sql("select sebutan_jabatan from pelaksana_jabatan(?, ?) limit 1").params(j, t)
                .query(String.class).optional()
                .orElseGet(() -> db.sql("select nama from nama_jabatan_pada(?, ?)").params(j, t).query(String.class).single());
            String nama = db.sql("""
                    select concat_ws(', ', concat_ws(' ', g.gelar_depan, o.nama), nullif(g.gelar_belakang, ''))
                    from pelaksana_jabatan(?, ?) x join orang o on o.id = x.orang_id
                    left join orang_gelar g on g.orang_id = o.id and g.berlaku @> ?::date limit 1""")
                .params(j, t, t).query(String.class).optional().orElse("…");
            penanda.add(LayananPengajuan.Penandatangan.blok(sebutan, nama, "…"));
        }
        return penyusun.susun(jenis(n.jenisArtefak()).naskah(), data(n, nomorTampil(n, "…"), "…", penanda, t), true).pdf();
    }

    // --- Submitting (ACT-72, ACT-73)

    public Kiriman ajukan(UUID id) {
        UUID round = jalankan(() -> {
            Baris n = wajibDraf(id);
            LayananKegiatan.Baris k = kegiatan.baris(n.kegiatanId());
            kegiatan.wajibPerekam(k);
            LayananPengajuan.periksaPerihal(k.judul());
            Jenis j = jenis(n.jenisArtefak());
            for (IsiNaskah x : isiNaskah) {
                if (x.naskah().equals(j.naskah())) {
                    x.periksaAjukan(id, n.kegiatanId(), json.readValue(n.isi(), Map.class), penandaDraf(id));
                }
            }
            LocalDate t = hariIni();
            List<LayananPengajuan.Penandatangan> ttd = periksaPenanda(id, t);
            UUID nomor = null;
            String teks = null;
            if (j.jenisNaskah() != null) {
                nomor = register.alokasi(new LayananRegister.Permintaan(j.jenisNaskah(), n.penerbit(), n.klas(), j.subjenis(),
                    t, j.nama() + " " + k.judul(), "naskah:" + id, null, false));
                teks = register.nomor(nomor).teks();
            }
            PenyusunNaskah.Hasil h = susun(n, teks, t, ttd);
            db.sql("update naskah_kegiatan set " + Pelaku.UBAH + """
                    , status = 'menunggu_tanda_tangan', tanggal = ?, nomor_id = ?, nomor_teks = ?,
                        draf_sha256 = ?, alasan_kembali = null
                    where id = ?""").params(t, nomor, teks, berkas.simpan(h.pdf()), id).update();
            tulisPenanda(id, ttd);
            UUID p = pengajuan.siapkan("naskah", id, ttd, LayananPengajuan.kotak(h, ttd.size()));
            jejak.catat("ajukan_naskah", "perekam", "kegiatan", n.kegiatanId(),
                "Mengajukan %s %sdari %s untuk ditandatangani %d pejabat".formatted(j.nama(),
                    teks == null ? "" : teks + " ", k.judul(), ttd.size()));
            return p;
        });
        return kirim(round);
    }

    /** Sends a failed round again (DEC-15). */
    public Kiriman kirimUlang(UUID id) {
        UUID round = pengajuan.gagalTerakhir("naskah", id)
            .orElseThrow(() -> new PerubahanDitolak("tidak_ada_kiriman_gagal", "Tidak ada pengiriman yang gagal."));
        return kirim(round);
    }

    /** Withdraws a round Tawqi never accepted; a document Tawqi holds cannot be withdrawn (ACT-75). */
    public void tarik(UUID id) {
        jalankan(() -> {
            Baris n = baris(id);
            UUID round = pengajuan.gagalTerakhir("naskah", id)
                .orElseThrow(() -> new PerubahanDitolak("naskah_menunggu_tidak_ditarik",
                    "Naskah yang sudah diterima Tawqi tidak dapat ditarik. Tunggu hingga naskah ditandatangani atau ditolak."));
            if (n.nomorId() != null) {
                register.batalkan(n.nomorId(), "pengiriman ke Tawqi gagal");
            }
            pengajuan.selesai(round, "ditarik", null, null);
            kembaliKeDraf(id, null);
            jejak.catat("tarik_naskah", "perekam", "kegiatan", n.kegiatanId(),
                "Menarik " + jenis(n.jenisArtefak()).nama() + " setelah pengiriman ke Tawqi gagal");
            return null;
        });
    }

    /** Signer progress while waiting, read from Tawqi (ACT-74); nothing is stored per signature. */
    public List<Progres> progres(UUID id) {
        Optional<String> dok = pengajuan.dokumenMenunggu("naskah", id).or(() -> pengajuan.dokumenTertanda("naskah", id));
        if (dok.isEmpty()) {
            return List.of();
        }
        Map<String, String> nama = new LinkedHashMap<>();
        for (Map<String, Object> r : db.sql("""
                select j.kode_tawqi, p.nama from penanda_naskah p join jabatan j on j.id = p.jabatan_id
                where p.naskah_id = ? order by p.urutan""").param(id).query().listOfRows()) {
            nama.put((String) r.get("kode_tawqi"), (String) r.get("nama"));
        }
        return tawqi.dokumen(dok.get()).signers().stream()
            .map(s -> new Progres(s.username(), nama.getOrDefault(s.username(), s.name()), s.status(),
                s.signedAt() == null ? null : java.time.OffsetDateTime.parse(s.signedAt()), s.rejectionReason()))
            .toList();
    }

    /** Why the document waits for a new signer, if it does (ACT-75). */
    public Optional<LayananPengajuan.Tertunda> tertunda(UUID id) {
        return pengajuan.tertunda("naskah", id);
    }

    /** Resubmits now if every signer is ready; the recorder of the unit only. */
    public Optional<LayananPengajuan.Kiriman> cobaAjukanUlang(UUID id) {
        kegiatan.wajibPerekam(kegiatan.baris(baris(id).kegiatanId()));
        return pengajuan.coba("naskah", id);
    }

    /** Whether the last send to Tawqi failed, so it can be sent again or withdrawn (DEC-15). */
    public boolean kirimanGagal(UUID id) {
        return pengajuan.gagalTerakhir("naskah", id).isPresent();
    }

    /** Revokes a signed document issued in error (ACT-76): in Tawqi, and as evidence. */
    public void cabut(UUID id, String alasan) {
        if (alasan == null || alasan.isBlank()) {
            throw new PerubahanDitolak("cabut_alasan_wajib", "Alasan pencabutan wajib diisi.");
        }
        Baris n = baris(id);
        kegiatan.wajibPerekam(kegiatan.baris(n.kegiatanId()));
        if (!n.status().equals("ditandatangani")) {
            throw new PerubahanDitolak("naskah_belum_ditandatangani", "Hanya naskah yang sudah ditandatangani yang dapat dicabut.");
        }
        String dok = pengajuan.dokumenTertanda("naskah", id)
            .orElseThrow(() -> new IllegalStateException("naskah " + id + " tertanda tanpa dokumen Tawqi"));
        try {
            tawqi.cabut(dok, alasan.strip());
        } catch (KlienTawqi.TawqiGagal e) {
            throw new PerubahanDitolak("tawqi_gagal", "Tawqi tidak dapat mencabut naskah: " + e.getMessage());
        }
        jalankan(() -> {
            db.sql("update naskah_kegiatan set " + Pelaku.UBAH + ", status = 'dicabut', alasan_cabut = ? where id = ?").params(alasan.strip(), id).update();
            db.sql("update bukti set " + Pelaku.UBAH + ", status = 'dicabut' where naskah_id = ?").param(id).update();
            if (n.nomorId() != null) {
                register.cabut(n.nomorId(), alasan.strip());
            }
            jejak.catat("cabut_naskah", "perekam", "kegiatan", n.kegiatanId(),
                "Mencabut " + jenis(n.jenisArtefak()).nama() + " " + (n.nomorTeks() == null ? "" : n.nomorTeks()) + ": " + alasan.strip());
            return null;
        });
    }

    // --- Outcome (ACT-74, ACT-75)

    @Override
    public String pemilik() {
        return "naskah";
    }

    @Override
    public void ditandatangani(LayananPengajuan.Pengajuan p, KlienTawqi.Dokumen d, byte[] pdf, String sumber) {
        jalankan(() -> {
            Baris n = baris(p.pemilikId());
            Jenis j = jenis(n.jenisArtefak());
            String hash = berkas.simpan(pdf);
            String nama = (n.nomorTeks() == null ? j.naskah() + "-" + n.id() : n.nomorTeks().replace('/', '-')) + ".pdf";
            if (n.nomorId() != null) {
                register.lampirkan(n.nomorId(), nama, pdf);
            }
            db.sql("update naskah_kegiatan set " + Pelaku.UBAH + ", status = 'ditandatangani', berkas_sha256 = ? where id = ?").params(hash, n.id()).update();
            pengajuan.selesai(p.id(), "ditandatangani", d.documentCode(), null);
            db.sql("""
                    insert into bukti (id, kegiatan_id, jenis_artefak, sumber, naskah_id, status, isi_tanggal, isi_nomor,
                        final_tanggal)
                    values (?, ?, ?, 'naskah', ?, 'final', ?, ?, ?)""")
                .params(Uuid7.baru(), n.kegiatanId(), n.jenisArtefak(), n.id(), n.tanggal(), n.nomorTeks(), hariIni()).update();
            String templat = j.naskah();
            for (IsiNaskah x : isiNaskah) {
                if (x.naskah().equals(templat)) {
                    x.ditandatangani(n.id(), n.kegiatanId(), json.readValue(n.isi(), Map.class));
                }
            }
            jejak.catat("naskah_ditandatangani", "tawqi", "kegiatan", n.kegiatanId(),
                j.nama() + " " + (n.nomorTeks() == null ? "" : n.nomorTeks() + " ") + "ditandatangani semua penanda tangan ("
                    + d.documentCode() + "; " + sumber + ")");
            return null;
        });
    }

    @Override
    public void ditolak(LayananPengajuan.Pengajuan p, KlienTawqi.Dokumen d, String alasan, String sumber) {
        jalankan(() -> {
            Baris n = baris(p.pemilikId());
            if (n.nomorId() != null) {
                register.batalkan(n.nomorId(), "Ditolak penanda tangan: " + alasan);
            }
            pengajuan.selesai(p.id(), "ditolak", null, alasan);
            kembaliKeDraf(n.id(), alasan);
            jejak.catat("naskah_ditolak", "tawqi", "kegiatan", n.kegiatanId(),
                jenis(n.jenisArtefak()).nama() + " ditolak: " + alasan + (n.nomorId() == null ? "" : "; nomor dibatalkan")
                    + " (" + sumber + ")");
            return null;
        });
    }

    /** A signer left office while it waited: the document keeps its number and waits for the new signer (ACT-75). */
    @Override
    public void berakhir(LayananPengajuan.Pengajuan p, KlienTawqi.Dokumen d, String alasan, String sumber) {
        jalankan(() -> {
            Baris n = baris(p.pemilikId());
            pengajuan.selesai(p.id(), "berakhir", null, alasan);
            jejak.catat("naskah_menunggu_penanda", "tawqi", "kegiatan", n.kegiatanId(),
                jenis(n.jenisArtefak()).nama() + " " + (n.nomorTeks() == null ? "" : n.nomorTeks() + " ")
                    + "menunggu penanda tangan baru: " + alasan + " (" + sumber + ")");
            return null;
        });
    }

    /** Resubmits for the new holders: every signer checked again, re-rendered with the same number. */
    @Override
    public LayananPengajuan.Kiriman ajukanUlang(UUID id) {
        UUID baru = jalankan(() -> {
            Baris n = baris(id);
            if (!n.status().equals("menunggu_tanda_tangan")) {
                throw new IllegalStateException("naskah " + id + " tidak menunggu tanda tangan");
            }
            Jenis j = jenis(n.jenisArtefak());
            List<LayananPengajuan.Penandatangan> ttd = periksaPenanda(n.id(), hariIni());
            PenyusunNaskah.Hasil h = susun(n, n.nomorTeks(), n.tanggal(), ttd);
            db.sql("update naskah_kegiatan set " + Pelaku.UBAH + ", draf_sha256 = ? where id = ?").params(berkas.simpan(h.pdf()), n.id()).update();
            tulisPenanda(n.id(), ttd);
            UUID x = pengajuan.siapkan("naskah", n.id(), ttd, LayananPengajuan.kotak(h, ttd.size()));
            jejak.catat("ajukan_ulang_naskah", "tawqi", "kegiatan", n.kegiatanId(),
                j.nama() + " diajukan ulang kepada pemegang jabatan yang baru");
            return x;
        });
        Kiriman k = kirim(baru);
        return new LayananPengajuan.Kiriman(k.terkirim(), k.galat());
    }

    @Override
    public String label(UUID id) {
        Baris n = baris(id);
        return jenis(n.jenisArtefak()).nama() + (n.nomorTeks() == null ? "" : " " + n.nomorTeks()) + " — "
            + kegiatan.baris(n.kegiatanId()).judul();
    }

    @Override
    public String rujukan(UUID id) {
        return "naskah:" + id;
    }

    // --- Helpers

    private Kiriman kirim(UUID round) {
        Baris n = baris(pengajuan.pengajuan(round).pemilikId());
        Jenis j = jenis(n.jenisArtefak());
        String label = j.nama() + (n.nomorTeks() == null ? "" : " " + n.nomorTeks());
        LayananPengajuan.Kiriman x = pengajuan.kirim(round, berkas.baca(n.drafSha256()),
            label + " — " + kegiatan.baris(n.kegiatanId()).judul(), KlienTawqi.Subjek.naskah(label), n.tanggal(), j.naskah(),
            new LayananPengajuan.Konteks("kegiatan", n.kegiatanId(), label, "perekam"));
        if (!x.terkirim()) {
            LOG.error("Pengiriman {} ke Tawqi gagal: {}", label, x.galat());
        }
        return new Kiriman(n.nomorTeks(), x.terkirim(), x.galat());
    }

    private List<LayananPengajuan.Penandatangan> periksaPenanda(UUID id, LocalDate t) {
        List<UUID> jabatan = penandaDraf(id);
        if (jabatan.isEmpty()) {
            throw new PerubahanDitolak("naskah_tanpa_penanda", "Pilih jabatan penanda tangan naskah ini.");
        }
        List<LayananPengajuan.Penandatangan> hasil = new ArrayList<>();
        for (UUID j : jabatan) {
            hasil.add(pengajuan.periksaPenanda(j, t));
        }
        return hasil;
    }

    private PenyusunNaskah.Hasil susun(Baris n, String nomor, LocalDate tanggal, List<LayananPengajuan.Penandatangan> ttd) {
        List<Map<String, Object>> penanda = ttd.stream().map(LayananPengajuan.Penandatangan::cetak).toList();
        return penyusun.susun(jenis(n.jenisArtefak()).naskah(), data(n, nomor, tgl.hari(tanggal), penanda, tanggal), false);
    }

    private Map<String, Object> data(Baris n, String nomor, String tanggal, List<Map<String, Object>> penanda, LocalDate pada) {
        Map<String, Object> k = db.sql("select judul, mulai, selesai, tempat from kegiatan where id = ?").param(n.kegiatanId())
            .query().singleRow();
        LocalDate mulai = ((java.sql.Date) k.get("mulai")).toLocalDate();
        LocalDate selesai = ((java.sql.Date) k.get("selesai")).toLocalDate();
        JsonNode isi = json.readTree(n.isi());
        Map<String, Object> isiTampil = new LinkedHashMap<>(json.convertValue(isi, Map.class));
        if (isi.has("petugas")) {
            List<Map<String, Object>> petugas = new ArrayList<>();
            for (JsonNode o : isi.get("petugas")) {
                UUID orang = UUID.fromString(o.asString());
                String jab = db.sql("select string_agg(sebutan_jabatan, ', ') from jabatan_berwenang(?, ?)")
                    .params(orang, pada).query(String.class).single();
                petugas.add(Map.of("nama", namaOrang(orang, pada), "jabatan", jab == null ? "Pegawai" : jab));
            }
            isiTampil.put("petugas", petugas);
        }
        if (isi.has("pimpinan")) {
            isiTampil.put("pimpinan", namaOrang(UUID.fromString(isi.get("pimpinan").asString()), pada));
        }
        String templat = jenis(n.jenisArtefak()).naskah();
        for (IsiNaskah x : isiNaskah) {
            if (x.naskah().equals(templat)) {
                isiTampil = new LinkedHashMap<>(x.tampilan(isiTampil));
            }
        }
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("nomor", nomor);
        d.put("tempat", isi.get("tempat").asString());
        d.put("tanggal", tanggal);
        d.put("kegiatan", Map.of("judul", k.get("judul"),
            "tanggal", mulai.equals(selesai) ? tgl.hari(mulai) : tgl.hari(mulai) + " s.d. " + tgl.hari(selesai),
            "tempat", k.get("tempat")));
        d.put("penanda", penanda);
        d.put("isi", isiTampil);
        return d;
    }

    private String namaOrang(UUID orang, LocalDate t) {
        return db.sql("""
                select concat_ws(', ', concat_ws(' ', g.gelar_depan, o.nama), nullif(g.gelar_belakang, ''))
                from orang o left join orang_gelar g on g.orang_id = o.id and g.berlaku @> ?::date where o.id = ?""")
            .params(t, orang).query(String.class).single();
    }

    private String nomorTampil(Baris n, String isian) {
        return jenis(n.jenisArtefak()).jenisNaskah() == null ? null : isian;
    }

    private void periksaDraf(UUID kegiatanId, Draf d) {
        Jenis j = jenis(d.jenisArtefak());
        if (j.naskah() == null) {
            throw new PerubahanDitolak("artefak_tanpa_templat", j.nama() + " tidak disusun di aplikasi. Lampirkan filenya.");
        }
        if (j.jenisNaskah() != null && (kosong(d.penerbit()) == null || kosong(d.klas()) == null)) {
            throw new PerubahanDitolak("naskah_bernomor_lengkap", j.nama() + " memerlukan nomor. Pilih penerbit dan klasifikasi.");
        }
        for (String m : MEDAN.get(j.naskah())) {
            Object v = d.isi() == null ? null : d.isi().get(m);
            boolean kosong = v == null || (v instanceof String s && s.isBlank()) || (v instanceof List<?> l && l.isEmpty());
            if (kosong) {
                throw new PerubahanDitolak("naskah_isi_wajib", "Isian " + m + " pada " + j.nama() + " wajib diisi.");
            }
        }
        for (String m : List.of("petugas", "pimpinan")) {
            Object v = d.isi().get(m);
            List<?> daftar = v instanceof List<?> l ? l : v == null ? List.of() : List.of(v);
            for (Object o : daftar) {
                boolean pegawai;
                try {
                    pegawai = db.sql("select exists (select 1 from orang where id = ? and jenis = 'pegawai')")
                        .param(UUID.fromString(o.toString())).query(Boolean.class).single();
                } catch (IllegalArgumentException e) {
                    pegawai = false;
                }
                if (!pegawai) {
                    throw new PerubahanDitolak("naskah_orang_tidak_dikenal", "Isian " + m + " memuat orang yang tidak dikenal: " + o);
                }
            }
        }
        if (d.penanda() == null || d.penanda().isEmpty()) {
            throw new PerubahanDitolak("naskah_tanpa_penanda", "Pilih jabatan penanda tangan naskah ini.");
        }
        for (IsiNaskah x : isiNaskah) {
            if (x.naskah().equals(j.naskah())) {
                x.periksa(kegiatanId, d.isi());
            }
        }
    }

    private void simpanPenanda(UUID id, List<UUID> penanda) {
        for (int i = 0; i < penanda.size(); i++) {
            db.sql("insert into penanda_naskah (naskah_id, urutan, jabatan_id) values (?, ?, ?)")
                .params(id, i + 1, penanda.get(i)).update();
        }
    }

    private void tulisPenanda(UUID id, List<LayananPengajuan.Penandatangan> ttd) {
        for (LayananPengajuan.Penandatangan x : ttd) {
            db.sql("update penanda_naskah set " + Pelaku.UBAH + ", orang_id = ?, nama = ?, sebutan = ? where naskah_id = ? and jabatan_id = ?")
                .params(x.orangId(), x.namaLengkap(), x.sebutan(), id, x.jabatanId()).update();
        }
    }

    private List<UUID> penandaDraf(UUID id) {
        return db.sql("select jabatan_id from penanda_naskah where naskah_id = ? order by urutan").param(id)
            .query(UUID.class).list();
    }

    private void kembaliKeDraf(UUID id, String alasan) {
        db.sql("update naskah_kegiatan set " + Pelaku.UBAH + """
                , status = 'draf', tanggal = null, nomor_id = null, nomor_teks = null, draf_sha256 = null,
                    alasan_kembali = ?
                where id = ?""").params(alasan, id).update();
        db.sql("update penanda_naskah set " + Pelaku.UBAH + ", orang_id = null, nama = null, sebutan = null where naskah_id = ?").param(id).update();
    }

    private Jenis jenis(String jenisArtefak) {
        return db.sql("select naskah, jenis_naskah, subjenis, nama from jenis_artefak where kode = ?").param(jenisArtefak)
            .query(Jenis.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("jenis_artefak_tidak_ada", "Jenis bukti " + jenisArtefak + " tidak ada."));
    }

    Baris baris(UUID id) {
        return db.sql("""
                select id, kegiatan_id, jenis_artefak, isi::text as isi, penerbit, klas, tanggal, status, nomor_id, nomor_teks,
                       draf_sha256, berkas_sha256
                from naskah_kegiatan where id = ?""").param(id).query(Baris.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("naskah_tidak_ada", "Naskah " + id + " tidak ada."));
    }

    private Baris wajibDraf(UUID id) {
        Baris n = baris(id);
        if (!n.status().equals("draf")) {
            throw new PerubahanDitolak("naskah_bukan_draf", "Naskah ini sudah diajukan, sehingga isinya tidak dapat diubah.");
        }
        return n;
    }

    public byte[] berkas(UUID id, boolean tertanda) {
        Baris n = baris(id);
        String hash = tertanda ? n.berkasSha256() : n.drafSha256();
        if (hash == null) {
            throw new PerubahanDitolak("naskah_tanpa_berkas", "Naskah ini belum memiliki file.");
        }
        return berkas.baca(hash);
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
