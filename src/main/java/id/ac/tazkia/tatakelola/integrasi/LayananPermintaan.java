package id.ac.tazkia.tatakelola.integrasi;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.FormatTanggal;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.keputusan.LayananKeputusan;
import id.ac.tazkia.tatakelola.naskah.KlienTawqi;
import id.ac.tazkia.tatakelola.naskah.LayananPengajuan;
import id.ac.tazkia.tatakelola.naskah.PemilikPengajuan;
import id.ac.tazkia.tatakelola.naskah.PenyusunNaskah;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.register.LayananRegister;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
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
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Documents other applications ask this one to issue (INT-20 to INT-29; design section 2).
 * Accepting a request ({@link #terima}) checks and stores it; issuing it ({@link #proses}) is a
 * second step, retried until the signer is ready and Tawqi has the document.
 */
@Service
public class LayananPermintaan implements PemilikPengajuan {

    private static final Logger LOG = LoggerFactory.getLogger(LayananPermintaan.class);

    /** Larger than any letter; keeps one request from filling memory and the database. */
    private static final int BATAS_ISI = 1_000_000;

    /** {@code baru}: false when the same request was stored before (INT-22). */
    public record Diterima(UUID id, boolean baru) {
    }

    public record Baris(UUID id, UUID aplikasiId, UUID akunId, String aplikasi, String referensi, String jenis,
                        String subjenis, String penerbit, String klas, String bentuk, String perihal, String isi,
                        boolean tertutup, String dimintaOleh, UUID menggantikanId, String status, String tertundaKarena,
                        OffsetDateTime cobaLagiPada, String alasan, LocalDate tanggal, UUID nomorId, String nomorTeks,
                        UUID penandatanganOrangId, String penandatanganNama, String penandatanganSebutan,
                        String drafSha256, String berkasSha256, UUID keputusanId, OffsetDateTime dibuatPada) {

        /** Whether the person may read the document here (INT-29, R4). */
        public boolean terbacaOleh(Pengguna p) {
            return p.boleh(Izin.KELOLA_PERMINTAAN) || (p.orangId() != null && p.orangId().equals(penandatanganOrangId));
        }
    }

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final PenyimpananBerkas berkas;
    private final LayananRegister register;
    private final LayananPengajuan pengajuan;
    private final LayananKeputusan keputusan;
    private final LayananPeristiwa peristiwa;
    private final KlienTawqi tawqi;
    private final PenyusunNaskah penyusun;
    private final FormatTanggal tgl;
    private final PengaturanIntegrasi pengaturan;

    /** Strict for what is sent, and stable for its hash: properties in one order, nulls left out. */
    private final JsonMapper json = JsonMapper.builder()
        .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
        .build();

    LayananPermintaan(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, PenyimpananBerkas berkas,
                      LayananRegister register, LayananPengajuan pengajuan, LayananKeputusan keputusan,
                      LayananPeristiwa peristiwa, KlienTawqi tawqi, PenyusunNaskah penyusun, FormatTanggal tgl,
                      PengaturanIntegrasi pengaturan) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.berkas = berkas;
        this.register = register;
        this.pengajuan = pengajuan;
        this.keputusan = keputusan;
        this.peristiwa = peristiwa;
        this.tawqi = tawqi;
        this.penyusun = penyusun;
        this.tgl = tgl;
        this.pengaturan = pengaturan;
    }

    // --- Accepting (INT-20 to INT-22)

    /** {@code badan}: the request as received. A body that does not parse is a {@link JacksonException}. */
    public Diterima terima(LayananAplikasi.Pemakai a, byte[] badan) {
        IsiPermintaan p = urai(badan);
        String isi = json.writeValueAsString(p);
        String hash = LayananAplikasi.sha256(isi);
        return jalankan(() -> {
            // One application's requests are accepted one after the other, so a repeat sent at the same
            // moment finds the first.
            db.sql("select id from aplikasi where id = ? for no key update").param(a.aplikasiId()).query(UUID.class).single();
            Optional<Map<String, Object>> ada = db.sql("select id, isi_sha256 from permintaan_naskah where aplikasi_id = ? and referensi = ?")
                .params(a.aplikasiId(), p.referensi()).query().listOfRows().stream().findFirst();
            if (ada.isPresent()) {
                if (!hash.equals(ada.get().get("isi_sha256"))) {
                    throw new PerubahanDitolak("referensi_isi_beda",
                        "Referensi " + p.referensi() + " sudah dipakai untuk permintaan dengan isi lain.");
                }
                return new Diterima((UUID) ada.get().get("id"), false);
            }
            periksaWewenang(a, p);
            UUID id = Uuid7.baru();
            UUID draf = p.berupaKeputusan() ? drafKeputusan(p) : null;
            db.sql("""
                    insert into permintaan_naskah (id, aplikasi_id, referensi, jenis, subjenis, penerbit, klas, bentuk,
                        perihal, isi, isi_sha256, tertutup, diminta_oleh, menggantikan_id, status, keputusan_id, berubah_pada)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?, ?, ?)""")
                .params(id, a.aplikasiId(), p.referensi(), p.jenis(), p.subjenis(), p.penerbit(), p.klas(), p.bentuk(),
                    p.perihal().strip(), isi, hash, p.tertutup(), p.dimintaOleh(), p.menggantikan(),
                    draf == null ? "diterima" : "diperiksa", draf, OffsetDateTime.now(jam)).update();
            jejak.catat("terima_permintaan", "aplikasi", "permintaan", id,
                "Menerima permintaan naskah %s-%s/%s%s, diminta oleh %s".formatted(p.jenis(), p.penerbit(), p.klas(),
                    p.tertutup() ? "" : " perihal " + p.perihal().strip(), p.dimintaOleh()));
            if (draf != null) {
                peristiwa.beriTahuAdministrator("Aplikasi %s mengirim draf keputusan tentang %s. Periksa dan ajukan, atau tolak permintaannya."
                    .formatted(a.kode(), p.perihal().strip()), "permintaan:" + id);
            }
            return new Diterima(id, true);
        });
    }

    /** The request, checked by itself. */
    private IsiPermintaan urai(byte[] badan) {
        if (badan.length > BATAS_ISI) {
            throw new PerubahanDitolak("isi_terlalu_besar", "Isi permintaan paling besar " + BATAS_ISI + " byte.");
        }
        IsiPermintaan p = json.readValue(badan, IsiPermintaan.class);
        if (p == null) {
            throw new PerubahanDitolak("isi_tidak_lengkap", "Badan permintaan kosong.");
        }
        p.periksa();
        if (json.writeValueAsString(p).contains("\\u0000")) {
            throw new PerubahanDitolak("isi_tidak_sesuai", "Isi memuat karakter NUL (U+0000).");
        }
        return p;
    }

    /** The request against the codes in force, the application's permissions, and the request it replaces. */
    private void periksaWewenang(LayananAplikasi.Pemakai a, IsiPermintaan p) {
        register.periksaKode(p.jenis(), p.penerbit(), p.klas(), p.subjenis(), hariIni());
        if (db.sql("select count(*) from izin_aplikasi where aplikasi_id = ? and jenis = ? and penerbit = ? and klas = ?")
                .params(a.aplikasiId(), p.jenis(), p.penerbit(), p.klas()).query(Integer.class).single() == 0) {
            throw new PerubahanDitolak("izin_aplikasi_kurang", "Aplikasi %s tidak diizinkan meminta naskah %s-%s/%s."
                .formatted(a.kode(), p.jenis(), p.penerbit(), p.klas()));
        }
        if (p.menggantikan() != null) {
            periksaMenggantikan(a, p.menggantikan());
        }
    }

    /**
     * The document a request would become, marked as a draft (INT-50). Checked as a request; nothing
     * is written, and neither a holder of the position nor Tawqi is needed.
     */
    public byte[] pratinjau(LayananAplikasi.Pemakai a, byte[] badan) {
        IsiPermintaan p = urai(badan);
        periksaWewenang(a, p);
        if (!p.berupaKeputusan()) {
            return pratinjau(p.bentuk(), p.penerbit(), json.writeValueAsString(p));
        }
        IsiPermintaan.Keputusan k = p.keputusan();
        return keputusan.pratinjau(kepala(p), Map.of("menimbang", k.menimbang(), "mengingat", k.mengingat(),
                "memperhatikan", k.memperhatikan(), "tembusan", p.tembusan()), k.diktum(),
            p.lampiran().stream().map(l -> new LayananKeputusan.LampiranPdf(l.judul(), lampiranPdf(l))).toList());
    }

    private static LayananKeputusan.Draf kepala(IsiPermintaan p) {
        IsiPermintaan.Keputusan k = p.keputusan();
        return new LayananKeputusan.Draf(p.penerbit(), p.klas(), p.perihal(), p.tempat(), k.tanggalBerlaku(),
            k.sejakDitetapkan(), k.berlakuSampai());
    }

    private byte[] lampiranPdf(IsiPermintaan.Lampiran l) {
        return penyusun.susunTanpaTanda("lampiran", peta(json.writeValueAsString(l)), false);
    }

    /** A corrected document names the one it replaces (INT-26), which has ended without being in use. */
    private void periksaMenggantikan(LayananAplikasi.Pemakai a, UUID lama) {
        String status = db.sql("select status from permintaan_naskah where id = ? and aplikasi_id = ?")
            .params(lama, a.aplikasiId()).query(String.class).optional().orElseThrow(() -> KueriPermintaan.tidakAda(lama));
        if (!List.of("ditolak", "ditarik", "dicabut").contains(status)) {
            throw new PerubahanDitolak("permintaan_masih_berlaku",
                "Permintaan yang digantikan berstatus " + status + "; hanya yang ditolak, ditarik, atau dicabut dapat digantikan.");
        }
    }

    /** The decree as a draft for the administrator (R1). */
    private UUID drafKeputusan(IsiPermintaan p) {
        IsiPermintaan.Keputusan k = p.keputusan();
        UUID id = keputusan.buatDraf(kepala(p), "aplikasi");
        keputusan.simpanBagian(id, "menimbang", bagian(k.menimbang()));
        keputusan.simpanBagian(id, "mengingat", bagian(k.mengingat()));
        keputusan.simpanBagian(id, "memperhatikan", bagian(k.memperhatikan()));
        keputusan.simpanBagian(id, "tembusan", bagian(p.tembusan()));
        keputusan.simpanDiktum(id, k.diktum());
        for (IsiPermintaan.Lampiran l : p.lampiran()) {
            keputusan.tambahLampiran(id, l.judul(), l.judul().replaceAll("[^A-Za-z0-9 ._-]", "-") + ".pdf",
                lampiranPdf(l));
        }
        return id;
    }

    private static List<LayananKeputusan.Bagian> bagian(List<String> teks) {
        return teks.stream().map(t -> new LayananKeputusan.Bagian(t, null)).toList();
    }

    // --- Issuing (INT-23, INT-24)

    /** Issues what is waiting and sends again what failed; what is not ready keeps its reason. */
    void proses() {
        for (UUID id : db.sql("""
                select p.id from permintaan_naskah p
                where p.status in ('diterima', 'menunggu_tanda_tangan')
                  and (p.coba_lagi_pada <= ? or (p.status = 'diterima' and p.coba_lagi_pada is null))
                order by p.dibuat_pada, p.id limit 200""").param(OffsetDateTime.now(jam)).query(UUID.class).list()) {
            Baris p = baris(id);
            try {
                Pelaku.sebagai(p.akunId(), () -> {
                    (p.status().equals("diterima") ? terbitkan(id) : belumTerkirim(id)).ifPresent(this::kirim);
                    return null;
                });
            } catch (PerubahanDitolak e) {
                LOG.info("Permintaan {} belum dapat diterbitkan: {}", id, e.getMessage());
                Pelaku.sebagai(p.akunId(), () -> tunda(id, e.getMessage()));
                if (e.getAturan().equals("tawqi_gagal")) {
                    // Tawqi is away: the others would each wait for the same answer.
                    return;
                }
            } catch (RuntimeException e) {
                LOG.error("Penerbitan permintaan {} gagal: {}", id, e.getMessage(), e);
                Pelaku.sebagai(p.akunId(), () -> tunda(id, "Penyusunan naskah gagal karena kesalahan aplikasi Tata Kelola; lihat log."));
            }
        }
    }

    private Void tunda(UUID id, String karena) {
        OffsetDateTime kini = OffsetDateTime.now(jam);
        db.sql("update permintaan_naskah set " + Pelaku.UBAH + """
                , berubah_pada = case when tertunda_karena is distinct from ? then ? else berubah_pada end,
                    tertunda_karena = ?, coba_lagi_pada = ?
                where id = ? and status in ('diterima', 'menunggu_tanda_tangan')""")
            .params(karena, kini, karena, kini.plus(pengaturan.jedaCoba()), id).update();
        return null;
    }

    /** Signer check, number, PDF and round in one transaction; the round to send, unless it was taken meanwhile. */
    private Optional<UUID> terbitkan(UUID id) {
        return jalankan(() -> {
            if (db.sql("select id from permintaan_naskah where id = ? and status = 'diterima' for update skip locked").param(id)
                    .query(UUID.class).optional().isEmpty()) {
                return Optional.empty();
            }
            Baris p = baris(id);
            LocalDate t = hariIni();
            LayananPengajuan.Penandatangan ttd = penanda(p, t);
            UUID nomor = register.alokasi(new LayananRegister.Permintaan(p.jenis(), p.penerbit(), p.klas(), p.subjenis(), t,
                p.perihal(), "permintaan:" + id, null, p.tertutup()));
            String teks = register.nomor(nomor).teks();
            PenyusunNaskah.Hasil h = susun(p.bentuk(), p.isi(), teks, t, ttd.cetak(), false);
            OffsetDateTime kini = OffsetDateTime.now(jam);
            db.sql("update permintaan_naskah set " + Pelaku.UBAH + """
                    , status = 'menunggu_tanda_tangan', tanggal = ?, nomor_id = ?, nomor_teks = ?,
                        penandatangan_orang_id = ?, penandatangan_nama = ?, penandatangan_sebutan = ?, draf_sha256 = ?,
                        tertunda_karena = null, coba_lagi_pada = ?, berubah_pada = ?
                    where id = ?""")
                // Kept until Tawqi has it, so a send cut off by a restart is made again.
                .params(t, nomor, teks, ttd.orangId(), ttd.namaLengkap(), ttd.sebutan(), berkas.simpan(h.pdf()),
                    kini.plus(pengaturan.jedaCoba()), kini, id).update();
            UUID round = pengajuan.siapkan("permintaan", id, List.of(ttd), LayananPengajuan.kotak(h, 1));
            jejak.catat("terbitkan_permintaan", "aplikasi", "permintaan", id,
                "Mengajukan " + teks + " untuk ditandatangani " + ttd.namaLengkap());
            return Optional.of(round);
        });
    }

    private Optional<UUID> belumTerkirim(UUID id) {
        return db.sql("""
                select id from pengajuan_tawqi where permintaan_id = ? and status in ('disiapkan', 'gagal_kirim')
                order by putaran desc limit 1""").param(id).query(UUID.class).optional();
    }

    private LayananPengajuan.Kiriman kirim(UUID round) {
        Baris p = baris(pengajuan.pengajuan(round).pemilikId());
        LayananPengajuan.Kiriman k = pengajuan.kirim(round, berkas.baca(p.drafSha256()),
            // Tawqi shows the title outside the document itself; a closed subject stays inside it.
            p.tertutup() ? p.nomorTeks() : p.nomorTeks() + " — " + p.perihal(),
            subjek(p), p.tanggal(), IsiPermintaan.JENIS_TAWQI.get(p.jenis()),
            new LayananPengajuan.Konteks("permintaan", p.id(), p.nomorTeks(), "aplikasi"));
        if (k.terkirim()) {
            db.sql("update permintaan_naskah set " + Pelaku.UBAH + """
                    , berubah_pada = case when tertunda_karena is null then berubah_pada else ? end,
                        tertunda_karena = null, coba_lagi_pada = null where id = ?""")
                .params(OffsetDateTime.now(jam), p.id()).update();
        } else {
            tunda(p.id(), "Pengiriman ke Tawqi gagal: " + k.galat());
        }
        return k;
    }

    /** Whom the document is about, or its number (INT-51); also for a closed document (Q7). */
    private KlienTawqi.Subjek subjek(Baris p) {
        IsiPermintaan.Subjek s = json.readValue(p.isi(), IsiPermintaan.class).subjek();
        return s == null ? KlienTawqi.Subjek.naskah(p.nomorTeks())
            : new KlienTawqi.Subjek(s.nama(), s.pengenal(), s.labelPengenal());
    }

    /** Whoever exercises the issuing position today, checked here and in Tawqi; a Plh signs these (INT-24). */
    private LayananPengajuan.Penandatangan penanda(Baris p, LocalDate t) {
        UUID jabatan = db.sql("select jabatan_id from penerbit where kode = ? and berlaku @> ?::date").params(p.penerbit(), t)
            .query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("kode_tidak_berlaku", "Penerbit " + p.penerbit() + " tidak berlaku."));
        return pengajuan.periksaPenanda(jabatan, t);
    }

    private PenyusunNaskah.Hasil susun(String bentuk, String isi, String nomor, LocalDate tanggal, Map<String, Object> penanda,
                                       boolean draf) {
        Map<String, Object> d = peta(isi);
        d.put("bentuk", bentuk);
        // Fields the shape does not use are absent in what was sent; the template reads every one.
        d.putIfAbsent("judul", "");
        d.putIfAbsent("kepada", List.of());
        d.put("kepala", "MEMO");
        d.put("jumlah-lampiran", ((List<?>) d.get("lampiran")).size());
        d.put("nomor", nomor);
        d.put("tanggal", tgl.hari(tanggal));
        d.put("penanda", penanda);
        return penyusun.susun("permintaan", d, draf);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> peta(String isi) {
        return json.readValue(isi, LinkedHashMap.class);
    }

    /** The file for a page: signed, as sent to its signer, or rendered now as a draft when it has no number. */
    public byte[] berkasTampil(UUID id) {
        Baris p = baris(id);
        if (p.berkasSha256() != null) {
            return berkas.baca(p.berkasSha256());
        }
        if (p.drafSha256() != null) {
            return berkas.baca(p.drafSha256());
        }
        if (p.keputusanId() != null) {
            return keputusan.pratinjau(p.keputusanId());
        }
        return pratinjau(p.bentuk(), p.penerbit(), p.isi());
    }

    /** Rendered now as a draft, without a number or a signer's name. */
    private byte[] pratinjau(String bentuk, String penerbit, String isi) {
        LocalDate t = hariIni();
        String sebutan = db.sql("""
                select n.nama from penerbit x cross join lateral nama_jabatan_pada(x.jabatan_id, ?) n where x.kode = ?""")
            .params(t, penerbit).query(String.class).single();
        return susun(bentuk, isi, "…", t, LayananPengajuan.Penandatangan.blok(sebutan, "…", "…"), true).pdf();
    }

    /** The signed file, for the sender. */
    public byte[] berkasTertanda(LayananAplikasi.Pemakai a, UUID id) {
        Baris p = milik(a, id);
        if (p.berkasSha256() == null) {
            throw new PerubahanDitolak("naskah_belum_ditandatangani", "Naskah ini belum ditandatangani.");
        }
        return berkas.baca(p.berkasSha256());
    }

    // --- Ending a request (INT-27, INT-28, INT-28a)

    /** Withdraws a document Tawqi has not received (INT-27). */
    public void tarik(LayananAplikasi.Pemakai a, UUID id, String alasan) {
        String sebab = alasan(alasan);
        milik(a, id);
        jalankan(() -> {
            Baris p = kunci(id);
            switch (p.status()) {
                case "diterima" -> {
                }
                case "diperiksa" -> wajibDrafKeputusan(p);
                case "menunggu_tanda_tangan" -> {
                    UUID round = pengajuan.gagalTerakhir("permintaan", id)
                        .orElseThrow(() -> new PerubahanDitolak("naskah_menunggu_tidak_ditarik",
                            "Naskah ini sudah dikirim ke Tawqi dan tidak dapat ditarik; berakhir dengan tanda tangan atau penolakan."));
                    register.batalkan(p.nomorId(), "Ditarik aplikasi pengirim: " + sebab);
                    pengajuan.selesai(round, "ditarik", null, sebab);
                }
                default -> throw sudahBerakhir(p);
            }
            akhiri(id, "ditarik", sebab);
            jejak.catat("tarik_permintaan", "aplikasi", "permintaan", id, "Menarik permintaan. Alasan: " + sebab);
            return null;
        });
    }

    /** Revokes a signed document, in Tawqi and here; a decree is revoked by another decree (INT-28). */
    public void cabut(LayananAplikasi.Pemakai a, UUID id, String alasan) {
        String sebab = alasan(alasan);
        Baris p = milik(a, id);
        if (p.keputusanId() != null) {
            throw new PerubahanDitolak("keputusan_dicabut_dengan_keputusan",
                "Keputusan hanya dicabut dengan keputusan lain.");
        }
        if (!p.status().equals("ditandatangani")) {
            throw new PerubahanDitolak("naskah_belum_ditandatangani",
                "Hanya naskah yang ditandatangani yang dapat dicabut; naskah ini berstatus " + p.status() + ".");
        }
        String dok = pengajuan.dokumenTertanda("permintaan", id)
            .orElseThrow(() -> new IllegalStateException("permintaan " + id + " tertanda tanpa dokumen Tawqi"));
        try {
            tawqi.cabut(dok, sebab);
        } catch (KlienTawqi.TawqiGagal e) {
            throw new PerubahanDitolak("tawqi_gagal", "Tawqi tidak dapat mencabut naskah: " + e.getMessage());
        }
        jalankan(() -> {
            if (!kunci(id).status().equals("ditandatangani")) {
                throw sudahBerakhir(p);
            }
            akhiri(id, "dicabut", sebab);
            register.cabut(p.nomorId(), sebab);
            jejak.catat("cabut_permintaan", "aplikasi", "permintaan", id, "Mencabut " + p.nomorTeks() + ". Alasan: " + sebab);
            peristiwa.naskah(id, "dicabut");
            return null;
        });
    }

    /** The administrator refuses a decree an application sent (INT-28a). Its draft can no longer be submitted. */
    public void tolak(UUID id, String alasan) {
        String sebab = alasan(alasan);
        jalankan(() -> {
            Baris p = kunci(id);
            if (!p.status().equals("diperiksa")) {
                throw new PerubahanDitolak("permintaan_tidak_diperiksa", "Hanya draf keputusan yang masih diperiksa yang dapat ditolak.");
            }
            wajibDrafKeputusan(p);
            akhiri(id, "ditolak", sebab);
            jejak.catat("tolak_permintaan", Peran.ADMIN_ORGANISASI, "permintaan", id,
                "Menolak draf keputusan tentang " + p.perihal() + " dari aplikasi " + p.aplikasi() + ". Alasan: " + sebab);
            peristiwa.naskah(id, "ditolak");
            return null;
        });
    }

    private void wajibDrafKeputusan(Baris p) {
        String status = db.sql("select status from keputusan where id = ?").param(p.keputusanId()).query(String.class).single();
        if (!List.of("draf", "ditelaah", "disetujui").contains(status)) {
            throw new PerubahanDitolak("naskah_menunggu_tidak_ditarik",
                "Keputusan ini sudah diajukan untuk ditandatangani; berakhir dengan tanda tangan atau penolakan.");
        }
    }

    private void akhiri(UUID id, String status, String alasan) {
        db.sql("update permintaan_naskah set " + Pelaku.UBAH + """
                , status = ?, alasan = ?, tertunda_karena = null, coba_lagi_pada = null, berubah_pada = ? where id = ?""")
            .params(status, alasan, OffsetDateTime.now(jam), id).update();
    }

    private static String alasan(String s) {
        if (s == null || s.isBlank()) {
            throw new PerubahanDitolak("alasan_wajib", "Isi alasan.");
        }
        return s.strip();
    }

    private static PerubahanDitolak sudahBerakhir(Baris p) {
        return new PerubahanDitolak("permintaan_sudah_berakhir", "Permintaan ini sudah berstatus " + p.status() + ".");
    }

    // --- Tawqi's outcome

    @Override
    public String pemilik() {
        return "permintaan";
    }

    @Override
    public void ditandatangani(LayananPengajuan.Pengajuan r, KlienTawqi.Dokumen d, byte[] pdf, String sumber) {
        jalankan(() -> {
            Baris p = wajibMenunggu(r.pemilikId());
            register.lampirkan(p.nomorId(), p.nomorTeks().replace('/', '-') + ".pdf", pdf);
            db.sql("update permintaan_naskah set " + Pelaku.UBAH + """
                    , status = 'ditandatangani', berkas_sha256 = ?, tertunda_karena = null, coba_lagi_pada = null,
                        berubah_pada = ? where id = ?""")
                .params(berkas.simpan(pdf), OffsetDateTime.now(jam), p.id()).update();
            pengajuan.selesai(r.id(), "ditandatangani", d.documentCode(), null);
            jejak.catat("permintaan_ditandatangani", "tawqi", "permintaan", p.id(), "%s ditandatangani %s (%s; %s)"
                .formatted(p.nomorTeks(), p.penandatanganNama(), d.documentCode(), sumber));
            peristiwa.naskah(p.id(), "ditandatangani");
            return null;
        });
    }

    /** A rejected letter ends here: correcting it is the sender's, as a new request (INT-26). */
    @Override
    public void ditolak(LayananPengajuan.Pengajuan r, KlienTawqi.Dokumen d, String alasan, String sumber) {
        jalankan(() -> {
            Baris p = wajibMenunggu(r.pemilikId());
            register.batalkan(p.nomorId(), "Ditolak penanda tangan: " + alasan);
            pengajuan.selesai(r.id(), "ditolak", null, alasan);
            akhiri(p.id(), "ditolak", alasan);
            jejak.catat("permintaan_ditolak", "tawqi", "permintaan", p.id(), "%s ditolak %s: %s; nomor dibatalkan (%s)"
                .formatted(p.nomorTeks(), p.penandatanganNama(), alasan, sumber));
            peristiwa.naskah(p.id(), "ditolak");
            return null;
        });
    }

    @Override
    public void berakhir(LayananPengajuan.Pengajuan r, KlienTawqi.Dokumen d, String alasan, String sumber) {
        jalankan(() -> {
            Baris p = wajibMenunggu(r.pemilikId());
            pengajuan.selesai(r.id(), "berakhir", null, alasan);
            jejak.catat("permintaan_menunggu_penanda", "tawqi", "permintaan", p.id(),
                p.nomorTeks() + " menunggu penanda tangan baru: " + alasan + " (" + sumber + ")");
            return null;
        });
    }

    /**
     * The sender and the administrator's list see what the letter waits for (INT-25). Its retry is the
     * submission's scheduled check, so {@code coba_lagi_pada} stays empty.
     */
    @Override
    public void menungguPenanda(UUID id, String karena) {
        db.sql("update permintaan_naskah set " + Pelaku.UBAH + """
                , tertunda_karena = ?, berubah_pada = ?
                where id = ? and status = 'menunggu_tanda_tangan' and tertunda_karena is distinct from ?""")
            .params(karena, OffsetDateTime.now(jam), id, karena).update();
    }

    /** To the new holder with the same number (INT-25). */
    @Override
    public LayananPengajuan.Kiriman ajukanUlang(UUID id) {
        UUID round = jalankan(() -> {
            Baris p = wajibMenunggu(id);
            LayananPengajuan.Penandatangan ttd = penanda(p, hariIni());
            PenyusunNaskah.Hasil h = susun(p.bentuk(), p.isi(), p.nomorTeks(), p.tanggal(), ttd.cetak(), false);
            OffsetDateTime kini = OffsetDateTime.now(jam);
            db.sql("update permintaan_naskah set " + Pelaku.UBAH + """
                    , penandatangan_orang_id = ?, penandatangan_nama = ?, penandatangan_sebutan = ?, draf_sha256 = ?,
                        coba_lagi_pada = ?, berubah_pada = ? where id = ?""")
                .params(ttd.orangId(), ttd.namaLengkap(), ttd.sebutan(), berkas.simpan(h.pdf()),
                    kini.plus(pengaturan.jedaCoba()), kini, id).update();
            UUID x = pengajuan.siapkan("permintaan", id, List.of(ttd), LayananPengajuan.kotak(h, 1));
            jejak.catat("ajukan_ulang_permintaan", "tawqi", "permintaan", id,
                p.nomorTeks() + " diajukan ulang kepada " + ttd.namaLengkap() + " sesudah masa jabatan penanda tangan berakhir");
            return x;
        });
        return kirim(round);
    }

    @Override
    public String label(UUID id) {
        Baris p = baris(id);
        return (p.nomorTeks() == null ? "Permintaan naskah" : p.nomorTeks()) + " dari aplikasi " + p.aplikasi();
    }

    @Override
    public String rujukan(UUID id) {
        return "permintaan:" + id;
    }

    // --- Reading

    public Baris baris(UUID id) {
        return db.sql("""
                select p.id, p.aplikasi_id, a.akun_id, a.nama as aplikasi, p.referensi, p.jenis, p.subjenis, p.penerbit,
                       p.klas, p.bentuk, p.perihal, p.isi::text as isi, p.tertutup, p.diminta_oleh, p.menggantikan_id,
                       p.status, p.tertunda_karena, p.coba_lagi_pada, p.alasan, p.tanggal, p.nomor_id, p.nomor_teks,
                       p.penandatangan_orang_id, p.penandatangan_nama, p.penandatangan_sebutan, p.draf_sha256,
                       p.berkas_sha256, p.keputusan_id, p.dibuat_pada
                from permintaan_naskah p join aplikasi a on a.id = p.aplikasi_id where p.id = ?""").param(id)
            .query(Baris.class).optional().orElseThrow(() -> KueriPermintaan.tidakAda(id));
    }

    private Baris milik(LayananAplikasi.Pemakai a, UUID id) {
        Baris p = baris(id);
        if (!p.aplikasiId().equals(a.aplikasiId())) {
            throw KueriPermintaan.tidakAda(id);
        }
        return p;
    }

    private Baris kunci(UUID id) {
        db.sql("select id from permintaan_naskah where id = ? for update").param(id).query(UUID.class).optional();
        return baris(id);
    }

    private Baris wajibMenunggu(UUID id) {
        Baris p = kunci(id);
        if (!p.status().equals("menunggu_tanda_tangan")) {
            throw new IllegalStateException("permintaan %s berstatus %s, tidak menunggu tanda tangan".formatted(id, p.status()));
        }
        return p;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    private <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(tx -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
