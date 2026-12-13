package id.ac.tazkia.tatakelola.surat;

import id.ac.tazkia.tatakelola.bersama.FormatTanggal;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.PenyimpananBerkas;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.integrasi.PengaturanIntegrasi;
import id.ac.tazkia.tatakelola.naskah.Blok;
import id.ac.tazkia.tatakelola.naskah.KlienTawqi;
import id.ac.tazkia.tatakelola.naskah.LayananPengajuan;
import id.ac.tazkia.tatakelola.naskah.PemilikPengajuan;
import id.ac.tazkia.tatakelola.naskah.PengaturanNaskah;
import id.ac.tazkia.tatakelola.naskah.PenggabungLampiran;
import id.ac.tazkia.tatakelola.naskah.PenyusunNaskah;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.register.LayananRegister;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/** Letters and memos written here (Module 15): drafting, submitting, and Tawqi's outcome. */
@Service
public class LayananSurat implements PemilikPengajuan {

    private static final Logger LOG = LoggerFactory.getLogger(LayananSurat.class);

    static final String PEMILIK = "surat";

    /** Refusals about the signer or Tawqi: the letter waits for these, and only these (L6). */
    private static final Set<String> MENUNGGU = Set.of("penerbit_tanpa_kode_tawqi", "penerbit_tanpa_pelaksana", "tawqi_gagal",
        "tawqi_tanpa_pemegang", "tawqi_pemegang_beda", "tawqi_belum_aktivasi", "tawqi_tanpa_nip");

    private static final TypeReference<List<Blok>> DAFTAR_BLOK = new TypeReference<>() {
    };

    /** What the form gives. {@code alamatLuar}, {@code tembusanLuar}: as typed, one line per line. */
    public record Draf(UUID unitId, JenisSurat jenis, String subjenis, String penerbit, String klas, String perihal, String tempat,
                       List<Blok> blok, String alamatLuar, List<Tujuan> kepada, List<Tujuan> tembusan, String tembusanLuar,
                       boolean tertutup) {
    }

    public record Baris(UUID id, UUID unitId, JenisSurat jenis, String subjenis, String penerbit, String klas, String perihal,
                        String tempat, String isi, String alamatLuar, String tembusanLuar, boolean tertutup, String status,
                        String tertundaKarena, String alasanKembali, String alasanCabut, UUID diajukanOleh, LocalDate tanggal,
                        UUID nomorId, String nomorTeks, UUID penandatanganOrangId, String penandatanganNama,
                        String penandatanganSebutan, String drafSha256, String berkasSha256, OffsetDateTime ditandatanganiPada) {

        /** As in a notification: the subject of a closed letter is left out. */
        String sebutan() {
            return jenis.nama() + (nomorTeks == null ? "" : " " + nomorTeks) + (tertutup ? "" : " perihal " + perihal);
        }
    }

    /** Of a submission: the number, or why nobody can sign yet; {@code galat} when Tawqi did not get it. */
    public record Hasil(String nomor, String menungguKarena, String galat, boolean tawqiTerjangkau) {
    }

    /** An addressee and one person who receives through it today; {@code orangId} null when nobody does. */
    public record Penerima(UUID tujuanId, String tujuan, UUID orangId, String nama) {
    }

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final PenyimpananBerkas berkas;
    private final LayananRegister register;
    private final LayananPengajuan pengajuan;
    private final KlienTawqi tawqi;
    private final PenyusunNaskah penyusun;
    private final PenggabungLampiran penggabung;
    private final PengaturanNaskah.Tawqi pengaturan;
    private final PengaturanIntegrasi jadwal;
    private final FormatTanggal tgl;
    private final ObjectMapper json;
    private final Pemberitahuan pemberitahuan;
    private final AksesSurat akses;

    LayananSurat(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, PenyimpananBerkas berkas,
                 LayananRegister register, LayananPengajuan pengajuan, KlienTawqi tawqi, PenyusunNaskah penyusun,
                 PenggabungLampiran penggabung, PengaturanNaskah.Tawqi pengaturan, PengaturanIntegrasi jadwal,
                 FormatTanggal tgl, ObjectMapper json, Pemberitahuan pemberitahuan, AksesSurat akses) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.berkas = berkas;
        this.register = register;
        this.pengajuan = pengajuan;
        this.tawqi = tawqi;
        this.penyusun = penyusun;
        this.penggabung = penggabung;
        this.pengaturan = pengaturan;
        this.jadwal = jadwal;
        this.tgl = tgl;
        this.json = json;
        this.pemberitahuan = pemberitahuan;
        this.akses = akses;
        for (JenisSurat j : JenisSurat.values()) {
            // Refuses to start without it, so that no letter is numbered and then cannot be sent (section 6).
            pengaturan.jenisDokumen(j.tawqi());
        }
    }

    // --- Drafting (SUR-01 to SUR-07)

    public UUID buat(Draf d) {
        return jalankan(() -> {
            wajibMenulis(d.unitId());
            periksa(d);
            UUID id = Uuid7.baru();
            db.sql("""
                    insert into surat (id, unit_id, jenis, subjenis, penerbit, klas, perihal, tempat, isi, alamat_luar,
                        tembusan_luar, tertutup, status)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, 'draf')""")
                .params(id, d.unitId(), d.jenis().name(), d.subjenis(), d.penerbit(), d.klas(), d.perihal().strip(),
                    d.tempat().strip(), tulis(d.blok()), kosong(d.alamatLuar()), kosong(d.tembusanLuar()), d.tertutup()).update();
            simpanTujuan(id, d);
            jejak.catat("draf_surat", "perekam", PEMILIK, id, "Menyusun " + baris(id).sebutan());
            return id;
        });
    }

    /** The unit and the type stay: another type is another letter. */
    public void ubah(UUID id, Draf d) {
        jalankan(() -> {
            Baris s = wajibDraf(id);
            if (!s.unitId().equals(d.unitId()) || s.jenis() != d.jenis()) {
                throw new PerubahanDitolak("surat_jenis_tetap", "Unit dan jenis naskah tidak dapat diubah; susun naskah baru.");
            }
            periksa(d);
            db.sql("update surat set " + Pelaku.UBAH + """
                    , subjenis = ?, penerbit = ?, klas = ?, perihal = ?, tempat = ?, isi = ?::jsonb, alamat_luar = ?,
                        tembusan_luar = ?, tertutup = ? where id = ?""")
                .params(d.subjenis(), d.penerbit(), d.klas(), d.perihal().strip(), d.tempat().strip(), tulis(d.blok()),
                    kosong(d.alamatLuar()), kosong(d.tembusanLuar()), d.tertutup(), id).update();
            db.sql("delete from tujuan_surat where surat_id = ?").param(id).update();
            simpanTujuan(id, d);
            jejak.catat("ubah_surat", "perekam", PEMILIK, id, "Mengubah draf " + baris(id).sebutan());
            return null;
        });
    }

    /**
     * Removes a draft. One that was submitted before stays as {@code dibatalkan}, out of every list:
     * its cancelled number in the register refers to it.
     */
    public void hapus(UUID id) {
        jalankan(() -> {
            Baris s = wajibDraf(id);
            boolean pernah = db.sql("select exists (select 1 from pengajuan_tawqi where surat_id = ?)").param(id)
                .query(Boolean.class).single();
            if (pernah) {
                db.sql("update surat set " + Pelaku.UBAH + ", status = 'dibatalkan' where id = ?").param(id).update();
            } else {
                db.sql("delete from lampiran_surat where surat_id = ?").param(id).update();
                db.sql("delete from tujuan_surat where surat_id = ?").param(id).update();
                db.sql("delete from surat where id = ?").param(id).update();
            }
            jejak.catat("hapus_surat", "perekam", PEMILIK, id, "Menghapus draf " + s.sebutan());
            return null;
        });
    }

    public void tambahLampiran(UUID id, String judul, String nama, byte[] isi) {
        if (judul == null || judul.isBlank()) {
            throw new PerubahanDitolak("judul_wajib", "Isi judul lampiran.");
        }
        PenggabungLampiran.periksa(nama, isi);
        jalankan(() -> {
            wajibDraf(id);
            db.sql("""
                    insert into lampiran_surat (id, surat_id, urutan, judul, berkas_sha256, berkas_nama)
                    values (?, ?, (select coalesce(max(urutan), 0) + 1 from lampiran_surat where surat_id = ?), ?, ?, ?)""")
                .params(Uuid7.baru(), id, id, judul.strip(), berkas.simpan(isi), nama).update();
            return null;
        });
    }

    public void hapusLampiran(UUID id, UUID lampiran) {
        jalankan(() -> {
            wajibDraf(id);
            db.sql("delete from lampiran_surat where id = ? and surat_id = ?").params(lampiran, id).update();
            return null;
        });
    }

    /** The rules of the draft against the codes and the structure of today (SUR-01 to SUR-04, L5). */
    private void periksa(Draf d) {
        LocalDate t = hariIni();
        if (d.perihal() == null || d.perihal().isBlank()) {
            throw new PerubahanDitolak("perihal_wajib", "Isi perihal naskah.");
        }
        LayananPengajuan.periksaPerihal(d.perihal());
        if (d.tempat() == null || d.tempat().isBlank()) {
            throw new PerubahanDitolak("tempat_wajib", "Isi tempat penerbitan.");
        }
        if (d.klas() == null) {
            throw new PerubahanDitolak("kode_wajib", "Klasifikasi wajib diisi.");
        }
        register.periksaKode(d.jenis().name(), d.penerbit(), d.klas(), d.subjenis(), t);
        if (!akses.kelolaSemua(Pelaku.wajib()) && db.sql("""
                select count(*) from penerbit p join jabatan_unit ju on ju.jabatan_id = p.jabatan_id and ju.berlaku @> :t::date
                join jalur_unit(:unit, :t::date) j on j.unit_id = ju.unit_id where p.kode = :kode""")
                .param("t", t).param("unit", d.unitId()).param("kode", d.penerbit()).query(Integer.class).single() == 0) {
            throw new PerubahanDitolak("penerbit_di_luar_unit",
                "Penerbit " + d.penerbit() + " bukan pejabat unit ini atau unit di atasnya.");
        }
        boolean luar = kosong(d.alamatLuar()) != null;
        if (d.jenis() != JenisSurat.S && (luar || kosong(d.tembusanLuar()) != null)) {
            throw new PerubahanDitolak("surat_luar_hanya_surat", d.jenis().nama() + " hanya untuk pegawai. Untuk pihak luar, susun surat.");
        }
        if (JenisSurat.KETERANGAN.equals(d.subjenis())) {
            if (luar || !d.kepada().isEmpty()) {
                throw new PerubahanDitolak("keterangan_tanpa_tujuan",
                    "Surat keterangan tidak memuat alamat tujuan. Pegawai yang perlu menerimanya ditulis sebagai tembusan.");
            }
        } else if (!luar && d.kepada().isEmpty()) {
            throw new PerubahanDitolak("surat_tanpa_tujuan", "Pilih atau tulis tujuan naskah ini.");
        }
        if (d.blok().isEmpty()) {
            throw new PerubahanDitolak("isi_surat_kosong", "Tambahkan minimal satu bagian isi.");
        }
        for (int i = 0; i < d.blok().size(); i++) {
            d.blok().get(i).periksa("bagian " + (i + 1));
        }
    }

    private void simpanTujuan(UUID id, Draf d) {
        for (Map.Entry<String, List<Tujuan>> x : Map.of("kepada", d.kepada(), "tembusan", d.tembusan()).entrySet()) {
            int urutan = 1;
            for (Tujuan j : x.getValue()) {
                db.sql("""
                        insert into tujuan_surat (id, surat_id, peran, urutan, jenis, jabatan_id, unit_id, orang_id)
                        values (?, ?, ?, ?, ?, ?, ?, ?)""")
                    .params(Uuid7.baru(), id, x.getKey(), urutan++, j.jenis(), j.sebagai("jabatan"), j.sebagai("unit"), j.sebagai("orang"))
                    .update();
            }
        }
    }

    /** A saved letter as its form: for changing it and for starting another from it (SUR-06). */
    public Draf draf(UUID id) {
        Baris s = baris(id);
        return new Draf(s.unitId(), s.jenis(), s.subjenis(), s.penerbit(), s.klas(), s.perihal(), s.tempat(), blok(s), s.alamatLuar(),
            tujuan(id, "kepada"), tujuan(id, "tembusan"), s.tembusanLuar(), s.tertutup());
    }

    private List<Tujuan> tujuan(UUID id, String peran) {
        return db.sql("""
                select jenis, coalesce(jabatan_id, unit_id, orang_id) as id from tujuan_surat where surat_id = ? and peran = ?
                order by urutan""").params(id, peran).query(Tujuan.class).list();
    }

    // --- Rendering

    /** The letter as it would be today, marked as a draft, without a number or a signer's name (SUR-05). */
    public byte[] pratinjau(UUID id) {
        Baris s = baris(id);
        LocalDate t = hariIni();
        String sebutan = db.sql("""
                select n.nama from penerbit x cross join lateral nama_jabatan_pada(x.jabatan_id, ?) n where x.kode = ?""")
            .params(t, s.penerbit()).query(String.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("kode_tidak_berlaku", "Penerbit " + s.penerbit() + " tidak berlaku."));
        return susun(s, "…", t, sebutan, LayananPengajuan.Penandatangan.blok(sebutan, "…", "…"), true).pdf();
    }

    private PenyusunNaskah.Hasil susun(Baris s, String nomor, LocalDate tanggal, String sebutan, Map<String, Object> penanda,
                                       boolean draf) {
        List<String> lampiran = db.sql("select berkas_sha256 from lampiran_surat where surat_id = ? order by urutan").param(s.id())
            .query(String.class).list();
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("bentuk", s.jenis().bentuk(s.subjenis()));
        d.put("kepala", s.jenis().kepala());
        d.put("judul", s.perihal());
        d.put("perihal", s.perihal());
        d.put("tempat", s.tempat());
        d.put("blok", json.readValue(s.isi(), List.class));
        d.put("kepada", tercetak(s.id(), "kepada", s.alamatLuar(), tanggal));
        d.put("tembusan", tercetak(s.id(), "tembusan", s.tembusanLuar(), tanggal));
        // Attachments are files of their own, joined below; the blocks of Module 11 are not used here.
        d.put("lampiran", List.of());
        d.put("jumlah-lampiran", lampiran.size());
        d.put("nomor", nomor);
        d.put("tanggal", tgl.hari(tanggal));
        d.put("penanda", penanda);
        PenyusunNaskah.Hasil h = penyusun.susun("permintaan", d, draf);
        byte[] pdf = penggabung.gabung(h.pdf(), lampiran.stream().map(berkas::baca).toList(), s.jenis().nama() + " " + sebutan, nomor,
            tgl.hari(tanggal), draf);
        if (!draf && pdf.length > pengaturan.ukuranMaks().toBytes()) {
            throw new PerubahanDitolak("naskah_terlalu_besar", ("Naskah beserta lampirannya berukuran %.1f MB; Tawqi menerima "
                + "maksimal %d MB. Perkecil file lampirannya.").formatted(pdf.length / 1048576.0, pengaturan.ukuranMaks().toMegabytes()));
        }
        return new PenyusunNaskah.Hasil(pdf, h.kotak());
    }

    /** External lines as typed, then the names of the addressees here. */
    private List<String> tercetak(UUID id, String peran, String luar, LocalDate t) {
        List<String> hasil = new ArrayList<>();
        if (luar != null) {
            luar.lines().map(String::strip).filter(x -> !x.isEmpty()).forEach(hasil::add);
        }
        hasil.addAll(db.sql("select " + NAMA_TUJUAN + " from tujuan_surat x where x.surat_id = :id and x.peran = :peran order by x.urutan")
            .param("t", t).param("id", id).param("peran", peran).query(String.class).list());
        return hasil;
    }

    /** The name of addressee {@code x} on day {@code :t}. */
    static final String NAMA_TUJUAN = """
        case x.jenis when 'semua_pegawai' then 'Seluruh pegawai'
                     when 'jabatan' then (select nama from nama_jabatan_pada(x.jabatan_id, cast(:t as date)))
                     when 'unit' then (select nama from nama_unit_pada(x.unit_id, cast(:t as date)))
                     else (select concat_ws(', ', concat_ws(' ', g.gelar_depan, o.nama), nullif(g.gelar_belakang, ''))
                           from orang o left join orang_gelar g on g.orang_id = o.id and g.berlaku @> cast(:t as date)
                           where o.id = x.orang_id) end""";

    // --- Submitting (SUR-10 to SUR-12)

    /** Submits and tries at once; when nobody can sign today, the letter waits with the reason (L6). */
    public Hasil ajukan(UUID id) {
        jalankan(() -> {
            Baris s = wajibDraf(id);
            periksa(draf(id));
            for (Penerima p : penerima(id)) {
                if (p.orangId() == null) {
                    throw new PerubahanDitolak("tujuan_tanpa_penerima",
                        "Tidak ada pegawai yang menerima naskah melalui tujuan " + p.tujuan() + " hari ini. Pilih tujuan lain.");
                }
            }
            db.sql("update surat set " + Pelaku.UBAH + """
                    , status = 'diajukan', diajukan_oleh = ?, alasan_kembali = null, tertunda_karena = null, coba_lagi_pada = null
                    where id = ?""").params(Pelaku.wajib(), id).update();
            jejak.catat("ajukan_surat", "perekam", PEMILIK, id, "Mengajukan " + s.sebutan());
            return null;
        });
        try {
            return coba(id);
        } catch (RuntimeException e) {
            kembaliBilaBelumBernomor(id, null);
            throw e;
        }
    }

    /** Numbers and sends a submitted letter, or keeps why it cannot be signed yet. */
    private Hasil coba(UUID id) {
        Optional<UUID> round;
        try {
            round = terbitkan(id);
        } catch (PerubahanDitolak e) {
            if (!MENUNGGU.contains(e.getAturan())) {
                throw e;
            }
            tunda(id, e.getMessage());
            LOG.info("Surat {} menunggu penanda tangan: {}", id, e.getMessage());
            return new Hasil(null, e.getMessage(), null, !e.getAturan().equals("tawqi_gagal"));
        }
        if (round.isEmpty()) {
            // The schedule took it at the same moment.
            return new Hasil(baris(id).nomorTeks(), null, null, true);
        }
        LayananPengajuan.Kiriman k = kirim(round.get());
        return new Hasil(baris(id).nomorTeks(), null, k.galat(), k.terkirim());
    }

    /** Signer check, number, PDF and round in one transaction. */
    private Optional<UUID> terbitkan(UUID id) {
        return jalankan(() -> {
            if (db.sql("select id from surat where id = ? and status = 'diajukan' for update skip locked").param(id)
                    .query(UUID.class).optional().isEmpty()) {
                return Optional.empty();
            }
            Baris s = baris(id);
            LocalDate t = hariIni();
            LayananPengajuan.Penandatangan ttd = penanda(s, t);
            UUID nomor = register.alokasi(new LayananRegister.Permintaan(s.jenis().name(), s.penerbit(), s.klas(), s.subjenis(), t,
                s.perihal(), rujukan(id), null, s.tertutup()));
            String teks = register.nomor(nomor).teks();
            PenyusunNaskah.Hasil h = susun(s, teks, t, ttd.sebutan(), ttd.cetak(), false);
            db.sql("update surat set " + Pelaku.UBAH + """
                    , status = 'menunggu_tanda_tangan', tanggal = ?, nomor_id = ?, nomor_teks = ?, penandatangan_orang_id = ?,
                        penandatangan_nama = ?, penandatangan_sebutan = ?, draf_sha256 = ?, tertunda_karena = null, coba_lagi_pada = ?
                    where id = ?""")
                // Kept until Tawqi has it, so a send cut off by a restart is made again.
                .params(t, nomor, teks, ttd.orangId(), ttd.namaLengkap(), ttd.sebutan(), berkas.simpan(h.pdf()), cobaLagi(), id).update();
            UUID round = pengajuan.siapkan(PEMILIK, id, List.of(ttd), LayananPengajuan.kotak(h, 1));
            jejak.catat("terbitkan_surat", "perekam", PEMILIK, id, "Mengajukan " + teks + " untuk ditandatangani " + ttd.namaLengkap());
            return Optional.of(round);
        });
    }

    /** Whoever exercises the issuing position today, a Plh included. */
    private LayananPengajuan.Penandatangan penanda(Baris s, LocalDate t) {
        UUID jabatan = db.sql("select jabatan_id from penerbit where kode = ? and berlaku @> ?::date").params(s.penerbit(), t)
            .query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("kode_tidak_berlaku", "Penerbit " + s.penerbit() + " tidak berlaku."));
        return pengajuan.periksaPenanda(jabatan, t);
    }

    private LayananPengajuan.Kiriman kirim(UUID round) {
        Baris s = baris(pengajuan.pengajuan(round).pemilikId());
        LayananPengajuan.Kiriman k = pengajuan.kirim(round, berkas.baca(s.drafSha256()),
            // Tawqi shows the title outside the document itself; a closed subject stays inside it.
            s.tertutup() ? s.nomorTeks() : s.nomorTeks() + " — " + s.perihal(), KlienTawqi.Subjek.naskah(s.nomorTeks()), s.tanggal(),
            s.jenis().tawqi(), new LayananPengajuan.Konteks(PEMILIK, s.id(), s.nomorTeks(), "perekam"));
        if (k.terkirim()) {
            db.sql("update surat set " + Pelaku.UBAH + ", tertunda_karena = null, coba_lagi_pada = null where id = ?").param(s.id()).update();
        } else {
            tunda(s.id(), "Pengiriman ke Tawqi gagal: " + k.galat());
        }
        return k;
    }

    private void tunda(UUID id, String karena) {
        db.sql("update surat set " + Pelaku.UBAH + """
                , tertunda_karena = ?, coba_lagi_pada = ? where id = ? and status in ('diajukan', 'menunggu_tanda_tangan')""")
            .params(karena, cobaLagi(), id).update();
    }

    private OffsetDateTime cobaLagi() {
        return OffsetDateTime.now(jam).plus(jadwal.jedaCoba());
    }

    /** What waits for its signer or was not received by Tawqi, as whoever submitted it. */
    void proses() {
        for (UUID id : db.sql("""
                select id from surat where status in ('diajukan', 'menunggu_tanda_tangan') and coba_lagi_pada <= ?
                order by coba_lagi_pada, id limit 200""").param(OffsetDateTime.now(jam)).query(UUID.class).list()) {
            Baris s = baris(id);
            boolean tawqiTerjangkau = Pelaku.sebagai(s.diajukanOleh(), () -> {
                try {
                    if (s.status().equals("menunggu_tanda_tangan")) {
                        Optional<UUID> round = belumTerkirim(id);
                        return round.isEmpty() || kirim(round.get()).terkirim();
                    }
                    return coba(id).tawqiTerjangkau();
                } catch (PerubahanDitolak e) {
                    // No longer about the signer: the writer has to change something.
                    kembaliBilaBelumBernomor(id, e.getMessage());
                    pemberitahuanPengaju(s, "%s kembali menjadi draf: %s".formatted(s.sebutan(), e.getMessage()));
                } catch (RuntimeException e) {
                    LOG.error("Penerbitan surat {} gagal: {}", id, e.getMessage(), e);
                    tunda(id, "Penyusunan naskah gagal karena kesalahan aplikasi; hubungi administrator.");
                }
                return true;
            });
            if (!tawqiTerjangkau) {
                // Tawqi is away: the others would each wait for the same answer.
                return;
            }
        }
    }

    private Optional<UUID> belumTerkirim(UUID id) {
        return db.sql("""
                select id from pengajuan_tawqi where surat_id = ? and status in ('disiapkan', 'gagal_kirim')
                order by putaran desc limit 1""").param(id).query(UUID.class).optional();
    }

    // --- Taking back and revoking

    /** Back to a draft, while it waits for a signer or Tawqi has not received it. */
    public void tarik(UUID id) {
        jalankan(() -> {
            Baris s = kunci(id);
            wajibMenulis(s.unitId());
            if (s.status().equals("menunggu_tanda_tangan")) {
                UUID round = pengajuan.gagalTerakhir(PEMILIK, id)
                    .orElseThrow(() -> new PerubahanDitolak("naskah_menunggu_tidak_ditarik",
                        "Naskah ini sudah diterima Tawqi dan tidak dapat ditarik. Penanda tangan dapat menolaknya di Tawqi."));
                register.batalkan(s.nomorId(), "Ditarik sebelum diterima Tawqi");
                pengajuan.selesai(round, "ditarik", null, null);
            } else if (!s.status().equals("diajukan")) {
                throw bukan(s, "diajukan");
            }
            kembaliKeDraf(id, null);
            jejak.catat("tarik_surat", "perekam", PEMILIK, id, "Menarik " + s.sebutan());
            return null;
        });
    }

    /** Revokes a signed letter: in Tawqi, here, and in the register (L8). */
    public void cabut(UUID id, String alasan) {
        if (alasan == null || alasan.isBlank()) {
            throw new PerubahanDitolak("cabut_alasan_wajib", "Alasan pencabutan wajib diisi.");
        }
        Baris s = baris(id);
        wajibMenulis(s.unitId());
        if (!s.status().equals("ditandatangani")) {
            throw bukan(s, "ditandatangani");
        }
        String dok = pengajuan.dokumenTertanda(PEMILIK, id)
            .orElseThrow(() -> new IllegalStateException("surat " + id + " tertanda tanpa dokumen Tawqi"));
        try {
            tawqi.cabut(dok, alasan.strip());
        } catch (KlienTawqi.TawqiGagal e) {
            throw new PerubahanDitolak("tawqi_gagal", "Tawqi tidak dapat mencabut naskah: " + e.getMessage());
        }
        jalankan(() -> {
            if (!kunci(id).status().equals("ditandatangani")) {
                throw bukan(s, "ditandatangani");
            }
            db.sql("update surat set " + Pelaku.UBAH + ", status = 'dicabut', alasan_cabut = ? where id = ?")
                .params(alasan.strip(), id).update();
            register.cabut(s.nomorId(), alasan.strip());
            for (UUID o : penerimaTercatat(id)) {
                pemberitahuan.kirimRujukan(o, s.sebutan() + " dicabut." + (s.tertutup() ? "" : " Alasan: " + alasan.strip()), rujukan(id));
            }
            jejak.catat("cabut_surat", "perekam", PEMILIK, id, "Mencabut " + s.nomorTeks() + (s.tertutup() ? "" : ". Alasan: " + alasan.strip()));
            return null;
        });
    }

    /** After a refusal other than the signer's: nothing was numbered, so the writer has it back. */
    private void kembaliBilaBelumBernomor(UUID id, String alasan) {
        jalankan(() -> {
            if (kunci(id).status().equals("diajukan")) {
                kembaliKeDraf(id, alasan);
            }
            return null;
        });
    }

    private void kembaliKeDraf(UUID id, String alasan) {
        db.sql("update surat set " + Pelaku.UBAH + """
                , status = 'draf', alasan_kembali = ?, tertunda_karena = null, coba_lagi_pada = null, tanggal = null, nomor_id = null,
                    nomor_teks = null, penandatangan_orang_id = null, penandatangan_nama = null, penandatangan_sebutan = null,
                    draf_sha256 = null
                where id = ?""").params(alasan, id).update();
    }

    // --- Tawqi's outcome

    @Override
    public String pemilik() {
        return PEMILIK;
    }

    @Override
    public void ditandatangani(LayananPengajuan.Pengajuan r, KlienTawqi.Dokumen d, byte[] pdf, String sumber) {
        jalankan(() -> {
            Baris s = wajibMenunggu(r.pemilikId());
            register.lampirkan(s.nomorId(), s.nomorTeks().replace('/', '-') + ".pdf", pdf);
            db.sql("update surat set " + Pelaku.UBAH + """
                    , status = 'ditandatangani', berkas_sha256 = ?, ditandatangani_pada = ?, tertunda_karena = null, coba_lagi_pada = null
                    where id = ?""").params(berkas.simpan(pdf), OffsetDateTime.now(jam), s.id()).update();
            pengajuan.selesai(r.id(), "ditandatangani", d.documentCode(), null);
            bagikan(s);
            pemberitahuanPengaju(s, s.sebutan() + " sudah ditandatangani " + s.penandatanganNama() + ".");
            jejak.catat("surat_ditandatangani", "tawqi", PEMILIK, s.id(), "%s ditandatangani %s (%s; %s)"
                .formatted(s.nomorTeks(), s.penandatanganNama(), d.documentCode(), sumber));
            return null;
        });
    }

    /** The people behind the addressees of today receive it (L10). */
    private void bagikan(Baris s) {
        List<Penerima> semua = penerima(s.id());
        for (Penerima p : semua) {
            if (p.orangId() == null) {
                pemberitahuanPengaju(s, "%s tidak diterima siapa pun melalui tujuan %s: tidak ada pemegangnya hari ini."
                    .formatted(s.sebutan(), p.tujuan()));
            }
        }
        for (UUID o : semua.stream().map(Penerima::orangId).filter(java.util.Objects::nonNull).distinct().toList()) {
            db.sql("insert into penerima_surat (surat_id, orang_id) values (?, ?)").params(s.id(), o).update();
            pemberitahuan.kirimRujukan(o, "%s dari %s.".formatted(s.sebutan(), s.penandatanganSebutan()), rujukan(s.id()));
        }
    }

    /** Back to its writer with the reason, the number cancelled (L7). */
    @Override
    public void ditolak(LayananPengajuan.Pengajuan r, KlienTawqi.Dokumen d, String alasan, String sumber) {
        jalankan(() -> {
            Baris s = wajibMenunggu(r.pemilikId());
            register.batalkan(s.nomorId(), "Ditolak penanda tangan: " + alasan);
            pengajuan.selesai(r.id(), "ditolak", null, alasan);
            kembaliKeDraf(s.id(), alasan);
            pemberitahuanPengaju(s, "%s ditolak %s: %s".formatted(s.sebutan(), s.penandatanganNama(), alasan));
            jejak.catat("surat_ditolak", "tawqi", PEMILIK, s.id(), "%s ditolak %s: %s; nomor dibatalkan (%s)"
                .formatted(s.nomorTeks(), s.penandatanganNama(), alasan, sumber));
            return null;
        });
    }

    @Override
    public void berakhir(LayananPengajuan.Pengajuan r, KlienTawqi.Dokumen d, String alasan, String sumber) {
        jalankan(() -> {
            Baris s = wajibMenunggu(r.pemilikId());
            pengajuan.selesai(r.id(), "berakhir", null, alasan);
            jejak.catat("surat_menunggu_penanda", "tawqi", PEMILIK, s.id(),
                s.nomorTeks() + " menunggu penanda tangan baru: " + alasan + " (" + sumber + ")");
            return null;
        });
    }

    /** Its retry is the submission's scheduled check, so {@code coba_lagi_pada} stays empty. */
    @Override
    public void menungguPenanda(UUID id, String karena) {
        db.sql("update surat set " + Pelaku.UBAH + ", tertunda_karena = ? where id = ? and status = 'menunggu_tanda_tangan'")
            .params(karena, id).update();
    }

    /** To the new holder with the same number and date. */
    @Override
    public LayananPengajuan.Kiriman ajukanUlang(UUID id) {
        UUID round = jalankan(() -> {
            Baris s = wajibMenunggu(id);
            LayananPengajuan.Penandatangan ttd = penanda(s, hariIni());
            PenyusunNaskah.Hasil h = susun(s, s.nomorTeks(), s.tanggal(), ttd.sebutan(), ttd.cetak(), false);
            db.sql("update surat set " + Pelaku.UBAH + """
                    , penandatangan_orang_id = ?, penandatangan_nama = ?, penandatangan_sebutan = ?, draf_sha256 = ?, coba_lagi_pada = ?
                    where id = ?""")
                .params(ttd.orangId(), ttd.namaLengkap(), ttd.sebutan(), berkas.simpan(h.pdf()), cobaLagi(), id).update();
            UUID x = pengajuan.siapkan(PEMILIK, id, List.of(ttd), LayananPengajuan.kotak(h, 1));
            jejak.catat("ajukan_ulang_surat", "tawqi", PEMILIK, id,
                s.nomorTeks() + " diajukan ulang kepada " + ttd.namaLengkap() + " sesudah masa jabatan penanda tangan berakhir");
            return x;
        });
        return kirim(round);
    }

    @Override
    public String label(UUID id) {
        return baris(id).sebutan();
    }

    @Override
    public String rujukan(UUID id) {
        return PEMILIK + ":" + id;
    }

    /** Whoever submitted it; the installation account has nobody to tell. */
    private void pemberitahuanPengaju(Baris s, String teks) {
        db.sql("select orang_id from akun where id = ? and orang_id is not null").param(s.diajukanOleh()).query(UUID.class).optional()
            .ifPresent(o -> pemberitahuan.kirimRujukan(o, teks, rujukan(s.id())));
    }

    // --- Recipients

    /** Who would receive it today, per addressee; an addressee that reaches nobody has one row without a person. */
    public List<Penerima> penerima(UUID id) {
        return db.sql("""
                select x.id as tujuan_id, %s as tujuan, p.orang_id, o.nama
                from tujuan_surat x left join lateral (
                    select j.orang_id from pelaksana_jabatan(x.jabatan_id, cast(:t as date)) j where x.jenis = 'jabatan'
                    union
                    select j.orang_id from jabatan_unit ju cross join lateral jalur_unit(ju.unit_id, cast(:t as date)) u
                        cross join lateral pelaksana_jabatan(ju.jabatan_id, cast(:t as date)) j
                    where x.jenis = 'unit' and ju.berlaku @> cast(:t as date) and u.unit_id = x.unit_id
                    union
                    select r.orang_id from perekam_unit r cross join lateral jalur_unit(r.unit_id, cast(:t as date)) u
                    where x.jenis = 'unit' and r.dicabut_pada is null and u.unit_id = x.unit_id
                    union
                    select x.orang_id where x.jenis = 'orang'
                    union
                    select g.id from orang g where x.jenis = 'semua_pegawai' and g.jenis = 'pegawai') p on true
                left join orang o on o.id = p.orang_id
                where x.surat_id = :id order by x.peran, x.urutan, o.nama""".formatted(NAMA_TUJUAN))
            .param("t", hariIni()).param("id", id).query(Penerima.class).list();
    }

    private List<UUID> penerimaTercatat(UUID id) {
        return db.sql("select orang_id from penerima_surat where surat_id = ?").param(id).query(UUID.class).list();
    }

    // --- Reading

    public Baris baris(UUID id) {
        return db.sql("""
                select id, unit_id, jenis, subjenis, penerbit, klas, perihal, tempat, isi::text as isi, alamat_luar, tembusan_luar,
                       tertutup, status, tertunda_karena, alasan_kembali, alasan_cabut, diajukan_oleh, tanggal, nomor_id, nomor_teks,
                       penandatangan_orang_id, penandatangan_nama, penandatangan_sebutan, draf_sha256, berkas_sha256, ditandatangani_pada
                from surat where id = ?""").param(id).query(Baris.class).optional().orElseThrow(() -> tidakAda(id));
    }

    /** The file of a numbered letter: signed, or as sent to its signer. */
    public byte[] berkas(UUID id) {
        Baris s = baris(id);
        if (s.drafSha256() == null) {
            throw new PerubahanDitolak("naskah_belum_diajukan", "Naskah ini belum memiliki file.");
        }
        return berkas.baca(s.berkasSha256() == null ? s.drafSha256() : s.berkasSha256());
    }

    public byte[] berkasLampiran(UUID id, UUID lampiran) {
        return berkas.baca(db.sql("select berkas_sha256 from lampiran_surat where id = ? and surat_id = ?").params(lampiran, id)
            .query(String.class).optional().orElseThrow(() -> new PerubahanDitolak("lampiran_tidak_ada", "Lampiran tidak ada.")));
    }

    static PerubahanDitolak tidakAda(UUID id) {
        return new PerubahanDitolak("surat_tidak_ada", "Surat " + id + " tidak ada.");
    }

    private List<Blok> blok(Baris s) {
        return json.readValue(s.isi(), DAFTAR_BLOK);
    }

    private String tulis(List<Blok> blok) {
        // The type reference keeps each block's kind in the text.
        return json.writerFor(DAFTAR_BLOK).writeValueAsString(blok);
    }

    private Baris kunci(UUID id) {
        db.sql("select id from surat where id = ? for update").param(id).query(UUID.class).optional();
        return baris(id);
    }

    private Baris wajibDraf(UUID id) {
        Baris s = kunci(id);
        wajibMenulis(s.unitId());
        if (!s.status().equals("draf")) {
            throw bukan(s, "draf");
        }
        return s;
    }

    private Baris wajibMenunggu(UUID id) {
        Baris s = kunci(id);
        if (!s.status().equals("menunggu_tanda_tangan")) {
            throw new IllegalStateException("surat %s berstatus %s, tidak menunggu tanda tangan".formatted(id, s.status()));
        }
        return s;
    }

    private void wajibMenulis(UUID unit) {
        if (unit == null) {
            throw new PerubahanDitolak("unit_wajib", "Pilih unit penyusun.");
        }
        if (!akses.menulis(Pelaku.wajib(), unit)) {
            throw new PerubahanDitolak("bukan_perekam_unit", "Akun ini tidak berhak menyusun surat untuk unit ini.");
        }
    }

    private static PerubahanDitolak bukan(Baris s, String status) {
        return new PerubahanDitolak("surat_status_lain", "Langkah ini hanya untuk naskah berstatus %s; naskah ini berstatus %s."
            .formatted(status, s.status().replace('_', ' ')));
    }

    private static String kosong(String s) {
        return s == null || s.isBlank() ? null : s.strip();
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
