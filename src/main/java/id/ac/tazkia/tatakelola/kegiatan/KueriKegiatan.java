package id.ac.tazkia.tatakelola.kegiatan;

import id.ac.tazkia.tatakelola.bersama.CatatanTidakAda;
import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.HakBaca;
import id.ac.tazkia.tatakelola.akses.KueriAkses;
import id.ac.tazkia.tatakelola.bersama.Pola;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.bersama.TanggalBerpresisi;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Reads activities, evidence, follow-ups, reports, and references (ACT-30, ACT-50 to ACT-53;
 * design sections 5, 8 to 10). Other modules read activities through this class, never through
 * the tables: {@link #cari} is the lookup an audit checklist item "from the application" uses,
 * {@link #status} the state of any reference.
 */
@Component
public class KueriKegiatan {

    public record Ringkas(UUID id, String judul, String jenis, String jenisNama, UUID unitId, String unit,
                          LocalDate mulai, LocalDate selesai, String status, String kelengkapan) {
    }

    public record Artefak(String jenisArtefak, String nama, boolean wajib, String naskah, boolean terpenuhi) {
    }

    public record Bukti(UUID id, String jenisArtefak, String sumber, String namaAsli, String media, Long ukuran,
                        String berkasSha256, String status, String keadaan, UUID menggantikanId, LocalDate isiTanggal,
                        String isiNomor, String isiPenandatangan, String isiRingkasan, String rujukanJudul,
                        String rujukan, OffsetDateTime dibuatPada, String dibuatOleh, String artefakNama) {

        public String tautanRujukan() {
            return rujukan == null ? null : Rujukan.halaman(rujukan);
        }
    }

    public record Dasar(String jenis, String jenisLuar, String keterangan, UUID naskahMasukId, String naskahMasuk,
                        UUID keputusanId, String keputusan, UUID pernyataanId) {
    }

    public record Koreksi(String kolom, String lama, String baru, String alasan, OffsetDateTime pada, String oleh) {
    }

    public record TindakLanjut(UUID id, UUID kegiatanId, String kegiatan, String uraian, UUID jabatanId, String jabatan,
                               LocalDate tenggat, String status, String catatanTutup, String ditutupDengan,
                               OffsetDateTime ditutupPada, String menjawab) {

        public String tautanTutup() {
            return ditutupDengan == null ? null : Rujukan.halaman(ditutupDengan);
        }
    }

    public record Riwayat(String aksi, String catatan, String rujukan, OffsetDateTime waktu, String oleh) {

        public String tautan() {
            return rujukan == null ? null : Rujukan.halaman(rujukan);
        }
    }

    public record Detail(Ringkas ringkas, String tempat, String moda, String uraian, UUID penanggungJawabId,
                         String penanggungJawab, LocalDate didaftarkan, String alasanTerlambat, String alasanBatal,
                         String asal, boolean rekonstruksi, List<String> peserta, List<UUID> pesertaId, List<Dasar> dasar,
                         List<Artefak> artefak, List<Bukti> bukti, List<TindakLanjut> tindakLanjut,
                         List<Koreksi> koreksi) {
    }

    /** The current state of a referenced record (ACT-53). */
    public record Status(String rujukan, String jenis, String judul, String keadaan) {
    }

    /** Filter of {@link #cari}; null fields do not filter. {@code orangId}: person in charge or participant. */
    public record Kriteria(String jenis, UUID unitId, boolean termasukBawahan, LocalDate dari, LocalDate sampai,
                           String kelengkapan, Boolean tindakLanjutTerbuka, UUID orangId) {
    }

    /** ACT-50: one list per finding, for a unit and period. */
    public record Laporan(List<Ringkas> tanpaDasar, List<Ringkas> terlambatDidaftarkan, List<Ringkas> terlambat,
                          List<Ringkas> buktiDraf, List<TindakLanjut> lewatTenggat, List<Ringkas> tanpaTindakLanjut) {
    }

    private final JdbcClient db;
    private final HakAkses hak;
    private final HakBaca baca;
    private final Clock jam;

    KueriKegiatan(JdbcClient db, Clock jam, HakAkses hak, HakBaca baca) {
        this.baca = baca;
        this.hak = hak;
        this.db = db;
        this.jam = jam;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    // --- Rights (R2, R3)

    /** A plan line of a Renop in force, as an activity's source (Module 8, STR-41). */
    public record Butir(UUID id, String label) {
    }

    public List<Butir> butirBerlaku(LocalDate t) {
        return db.sql("""
                select p.id, r.kode || ' ' || p.kode || ' ' || p.teks as label
                from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id join rencana r on r.id = v.rencana_id
                where p.jenis = 'butir' and v.berlaku @> ?::date order by r.kode, p.urutan, p.kode""").param(t)
            .query(Butir.class).list();
    }

    public boolean bolehCatat(UUID unit, UUID akun, LocalDate tanggal) {
        return db.sql("""
                select a.instalasi or (a.orang_id is not null and boleh_catat_kegiatan(?, a.orang_id, ?))
                from akun a where a.id = ?""").params(unit, tanggal, akun).query(Boolean.class).single();
    }

    /** A recorder of the activity's unit, or the activity's person in charge (Module 7 design section 4). */
    public boolean bolehCatatKegiatan(UUID kegiatan, UUID akun, LocalDate tanggal) {
        return db.sql("""
                select a.instalasi or (a.orang_id is not null and (k.penanggung_jawab = a.orang_id
                                                                   or boleh_catat_kegiatan(k.unit_id, a.orang_id, ?)))
                from akun a, kegiatan k where a.id = ? and k.id = ?""").params(tanggal, akun, kegiatan)
            .query(Boolean.class).single();
    }

    public boolean bolehBacaBukti(UUID kegiatan, UUID akun, LocalDate tanggal) {
        return db.sql("""
                select a.instalasi or (a.orang_id is not null and boleh_baca_bukti(?, a.orang_id, ?))
                from akun a where a.id = ?""").params(kegiatan, tanggal, akun).query(Boolean.class).single();
    }

    // --- Lists and the record

    private static final String RINGKAS = """
        select k.id, k.judul, k.jenis, jk.nama as jenis_nama, k.unit_id, un.nama as unit, k.mulai, k.selesai,
               status_kegiatan(k.id, :t) as status, kelengkapan_kegiatan(k.id, :t) as kelengkapan
        from kegiatan k
        join jenis_kegiatan jk on jk.kode = k.jenis
        join unit_nama un on un.unit_id = k.unit_id and un.berlaku @> k.mulai
        """;

    public List<Ringkas> cari(Kriteria c) {
        Map<String, Object> q = new HashMap<>();
        return db.sql(susun(c, null, q)).params(q).query(Ringkas.class).list();
    }

    /** {@link #cari} for a page, and only {@code unit} when it is given. */
    public Halaman<Ringkas> halaman(Kriteria c, List<UUID> unit, Integer hal) {
        Map<String, Object> q = new HashMap<>();
        return Halaman.ambil(db, susun(c, unit, q), q, Ringkas.class, hal);
    }

    public long jumlah(Kriteria c, List<UUID> unit) {
        Map<String, Object> q = new HashMap<>();
        return db.sql("select count(*) from (" + susun(c, unit, q) + ") semua").params(q).query(Long.class).single();
    }

    private String susun(Kriteria c, List<UUID> unit, Map<String, Object> q) {
        LocalDate t = hariIni();
        StringBuilder sql = new StringBuilder(RINGKAS).append(" where true");
        q.put("t", t);
        if (unit != null) {
            sql.append(" and k.unit_id = any(:daftarUnit)");
            q.put("daftarUnit", unit.toArray(UUID[]::new));
        }
        if (c.jenis() != null) {
            sql.append(" and k.jenis = :jenis");
            q.put("jenis", c.jenis());
        }
        if (c.unitId() != null) {
            if (c.termasukBawahan()) {
                sql.append(" and exists (select 1 from jalur_unit(k.unit_id, k.mulai) j where j.unit_id = :unit)");
            } else {
                sql.append(" and k.unit_id = :unit");
            }
            q.put("unit", c.unitId());
        }
        if (c.dari() != null) {
            sql.append(" and k.selesai >= :dari");
            q.put("dari", c.dari());
        }
        if (c.sampai() != null) {
            sql.append(" and k.mulai <= :sampai");
            q.put("sampai", c.sampai());
        }
        if (c.kelengkapan() != null) {
            sql.append(" and kelengkapan_kegiatan(k.id, :t) = :lengkap");
            q.put("lengkap", c.kelengkapan());
        }
        if (c.tindakLanjutTerbuka() != null) {
            sql.append(c.tindakLanjutTerbuka() ? " and" : " and not")
                .append(" exists (select 1 from tindak_lanjut tl where tl.kegiatan_id = k.id and tl.status <> 'selesai')");
        }
        if (c.orangId() != null) {
            sql.append(" and (k.penanggung_jawab = :orang or exists (select 1 from peserta_kegiatan x where x.kegiatan_id = k.id and x.orang_id = :orang))");
            q.put("orang", c.orangId());
        }
        return sql.append(" order by k.mulai desc, k.judul, k.id").toString();
    }

    public Optional<Ringkas> ringkas(UUID id) {
        return db.sql(RINGKAS + " where k.id = :id").param("t", hariIni()).param("id", id).query(Ringkas.class).optional();
    }

    public Detail detail(UUID id) {
        LocalDate t = hariIni();
        Ringkas r = ringkas(id).orElseThrow(() -> new CatatanTidakAda("kegiatan tidak ada: " + id));
        var k = db.sql("""
                select k.tempat, k.moda, k.uraian, k.penanggung_jawab, o.nama, k.didaftarkan_tanggal, k.alasan_terlambat,
                       k.alasan_batal, k.asal, k.rekonstruksi
                from kegiatan k join orang o on o.id = k.penanggung_jawab where k.id = ?""").param(id).query().singleRow();
        List<String> peserta = db.sql("""
                select o.nama from peserta_kegiatan p join orang o on o.id = p.orang_id where p.kegiatan_id = ? order by o.nama""")
            .param(id).query(String.class).list();
        List<UUID> pesertaId = db.sql("select orang_id from peserta_kegiatan where kegiatan_id = ?").param(id)
            .query(UUID.class).list();
        List<Dasar> dasar = db.sql("""
                select d.jenis, d.jenis_luar, d.keterangan, d.naskah_masuk_id,
                       case when nm.id is not null then nm.urut || '/' || nm.tahun || ' ' || nm.perihal end as naskah_masuk,
                       d.keputusan_id, coalesce(kp.nomor_teks, kp.tentang) as keputusan, d.pernyataan_id
                from dasar_kegiatan d
                left join naskah_masuk nm on nm.id = d.naskah_masuk_id
                left join keputusan kp on kp.id = d.keputusan_id
                where d.kegiatan_id = ? order by d.dibuat_pada""").param(id).query(Dasar.class).list();
        List<Artefak> artefak = db.sql("""
                select a.jenis_artefak, ja.nama, a.wajib, ja.naskah,
                       exists (select 1 from bukti b where b.kegiatan_id = a.kegiatan_id and b.jenis_artefak = a.jenis_artefak
                               and status_bukti(b.id, ?) = 'final') as terpenuhi
                from artefak_kegiatan a join jenis_artefak ja on ja.kode = a.jenis_artefak
                where a.kegiatan_id = ? order by a.wajib desc, ja.nama""").params(t, id).query(Artefak.class).list();
        List<Bukti> bukti = db.sql(BUKTI + " where b.kegiatan_id = ? order by b.jenis_artefak, b.dibuat_pada")
            .params(t, id).query(Bukti.class).list();
        List<Koreksi> koreksi = db.sql("""
                select k.kolom, k.lama, k.baru, k.alasan, k.dibuat_pada as pada, %s as oleh
                from koreksi_kegiatan k join akun a on a.id = k.dibuat_oleh left join orang o on o.id = a.orang_id
                where k.kegiatan_id = ? order by k.dibuat_pada""".formatted(KueriAkses.namaPelaku("o", "a")))
            .param(id).query(Koreksi.class).list();
        return new Detail(r, (String) k.get("tempat"), (String) k.get("moda"), (String) k.get("uraian"),
            (UUID) k.get("penanggung_jawab"), (String) k.get("nama"),
            ((java.sql.Date) k.get("didaftarkan_tanggal")).toLocalDate(), (String) k.get("alasan_terlambat"),
            (String) k.get("alasan_batal"), (String) k.get("asal"), (Boolean) k.get("rekonstruksi"), peserta, pesertaId,
            dasar, artefak, bukti, tindakLanjutKegiatan(id), koreksi);
    }

    /** Corrections with names and dates in place of codes and ids, for a page. */
    public List<Koreksi> terbaca(List<Koreksi> daftar) {
        return daftar.stream().map(k -> new Koreksi(k.kolom(), nilaiTerbaca(k, k.lama()), nilaiTerbaca(k, k.baru()), k.alasan(),
            k.pada(), k.oleh())).toList();
    }

    private String nilaiTerbaca(Koreksi k, String nilai) {
        return switch (k.kolom()) {
            case "jenis" -> db.sql("select nama from jenis_kegiatan where kode = ?").param(nilai).query(String.class).single();
            case "unit_id" -> db.sql("select nama from nama_unit_pada(?, ?)").params(UUID.fromString(nilai),
                k.pada().toLocalDate()).query(String.class).single();
            default -> TanggalBerpresisi.format(LocalDate.parse(nilai), "hari");
        };
    }

    private static final String BUKTI = """
        select b.id, b.jenis_artefak, b.sumber, b.nama_asli, b.media, b.ukuran, b.berkas_sha256, b.status,
               status_bukti(b.id, ?) as keadaan, b.menggantikan_id, b.isi_tanggal, b.isi_nomor, b.isi_penandatangan,
               b.isi_ringkasan,
               case b.sumber
                   when 'nomor' then (select n.teks || case when n.perihal_tertutup then '' else ' ' || n.perihal end
                                      from nomor n where n.id = b.nomor_id)
                   when 'keputusan' then (select coalesce(kp.nomor_teks, 'Draf') || ' tentang ' || kp.tentang
                                          from keputusan kp where kp.id = b.keputusan_id)
                   when 'agenda' then (select 'Agenda ' || nm.urut || '/' || nm.tahun || ': ' || nm.pengirim || ', '
                                          || nm.perihal from naskah_masuk nm where nm.id = b.naskah_masuk_id)
                   when 'naskah' then (select coalesce(nk.nomor_teks, 'Tanpa nomor') from naskah_kegiatan nk
                                       where nk.id = b.naskah_id)
               end as rujukan_judul,
               case b.sumber
                   when 'nomor' then 'nomor:' || b.nomor_id
                   when 'keputusan' then 'keputusan:' || b.keputusan_id
               end as rujukan,
               b.dibuat_pada, %s as dibuat_oleh, ja.nama as artefak_nama
        from bukti b join akun a on a.id = b.dibuat_oleh left join orang o on o.id = a.orang_id
        join jenis_artefak ja on ja.kode = b.jenis_artefak
        """.formatted(KueriAkses.namaPelaku("o", "a"));

    public Optional<Bukti> bukti(UUID id) {
        return db.sql(BUKTI + " where b.id = ?").params(hariIni(), id).query(Bukti.class).optional();
    }

    public UUID kegiatanBukti(UUID bukti) {
        return db.sql("select kegiatan_id from bukti where id = ?").param(bukti).query(UUID.class).optional()
            .orElseThrow(() -> new CatatanTidakAda("bukti tidak ada: " + bukti));
    }

    // --- Follow-ups

    private static final String TINDAK_LANJUT = """
        select tl.id, tl.kegiatan_id, k.judul as kegiatan, tl.uraian, tl.jabatan_id,
               coalesce((select nama from nama_jabatan_pada(tl.jabatan_id, :t)),
                        (select nama from nama_jabatan_pada(tl.jabatan_id, tl.dibuat_pada::date))) as jabatan,
               tl.tenggat, tl.status, tl.catatan_tutup, tl.ditutup_dengan, tl.ditutup_pada, tl.menjawab
        from tindak_lanjut tl join kegiatan k on k.id = tl.kegiatan_id
        """;

    /** Follow-ups not closed and past their due date, from every source (ACT-50; Module 9 RTM input). */
    public List<TindakLanjut> tindakLanjutLewat(LocalDate t) {
        return db.sql(TINDAK_LANJUT + " where tl.status <> 'selesai' and tl.tenggat < :t2 and k.dibatalkan_pada is null order by tl.tenggat, tl.id")
            .param("t", hariIni()).param("t2", t).query(TindakLanjut.class).list();
    }

    public TindakLanjut tindakLanjut(UUID id) {
        return db.sql(TINDAK_LANJUT + " where tl.id = :id").param("t", hariIni()).param("id", id)
            .query(TindakLanjut.class).optional()
            .orElseThrow(() -> new CatatanTidakAda("tindak lanjut tidak ada: " + id));
    }

    public List<TindakLanjut> tindakLanjutKegiatan(UUID kegiatan) {
        return db.sql(TINDAK_LANJUT + " where tl.kegiatan_id = :k order by tl.tenggat").param("t", hariIni())
            .param("k", kegiatan).query(TindakLanjut.class).list();
    }

    /**
     * Follow-ups owned by the positions the person exercises today, all of them for the administrator:
     * the open ones by due date, or the closed ones, last closed first.
     */
    public Halaman<TindakLanjut> tindakLanjutMilik(UUID akun, boolean selesai, Integer hal) {
        Map<String, Object> q = new HashMap<>();
        return Halaman.ambil(db, milik(akun, selesai, q), q, TindakLanjut.class, hal);
    }

    public long jumlahTindakLanjutMilik(UUID akun, boolean selesai) {
        Map<String, Object> q = new HashMap<>();
        return db.sql("select count(*) from (" + milik(akun, selesai, q) + ") semua").params(q).query(Long.class).single();
    }

    private String milik(UUID akun, boolean selesai, Map<String, Object> q) {
        q.put("t", hariIni());
        String sql = TINDAK_LANJUT + " where tl.status " + (selesai ? "=" : "<>") + " 'selesai'";
        if (!hak.boleh(akun, Izin.TUTUP_TINDAK_LANJUT_SEMUA)) {
            q.put("akun", akun);
            sql += """
                 and exists (select 1 from akun a join pelaksana_jabatan(tl.jabatan_id, :t) x on x.orang_id = a.orang_id
                             where a.id = :akun)""";
        }
        return sql + (selesai ? " order by tl.ditutup_pada desc, tl.id" : " order by tl.tenggat, tl.id");
    }

    /** Whether the account may close or reopen it: the rule of {@code LayananKegiatan.wajibPemilik}. */
    public boolean pemilikTindakLanjut(UUID akun, UUID tindakLanjut) {
        return hak.boleh(akun, Izin.TUTUP_TINDAK_LANJUT_SEMUA) || db.sql("""
                select exists (select 1 from tindak_lanjut tl cross join lateral pelaksana_jabatan(tl.jabatan_id, ?) x
                               join akun a on a.orang_id = x.orang_id where tl.id = ? and a.id = ?)""")
            .params(hariIni(), tindakLanjut, akun).query(Boolean.class).single();
    }

    public boolean bolehBaca(UUID akun, String rujukan) {
        return baca.boleh(akun, rujukan);
    }

    /** The follow-ups as the account may read them: a closed one keeps its owner, due date, and status (UI-32). */
    public List<TindakLanjut> untuk(UUID akun, List<TindakLanjut> daftar) {
        return daftar.stream().map(x -> baca.boleh(akun, new Rujukan.Bagian("tindak_lanjut", x.id())) ? x
            : new TindakLanjut(x.id(), x.kegiatanId(), x.kegiatan(), null, x.jabatanId(), x.jabatan(), x.tenggat(), x.status(), null, null,
                x.ditutupPada(), null)).toList();
    }

    public List<Riwayat> riwayatTindakLanjut(UUID id) {
        return db.sql("""
                select r.aksi, r.catatan, r.rujukan, r.waktu, %s as oleh
                from riwayat_tindak_lanjut r join akun a on a.id = r.dibuat_oleh left join orang o on o.id = a.orang_id
                where r.tindak_lanjut_id = ? order by r.waktu, r.id""".formatted(KueriAkses.namaPelaku("o", "a")))
            .param(id).query(Riwayat.class).list();
    }

    // --- References (ACT-53, design A7)

    /** {@link #status} as the account may read it: of a closed record its kind and number, without a state (UI-32). */
    public Status statusUntuk(UUID akun, String rujukan) {
        Status s = status(rujukan);
        Rujukan.Bagian b = Rujukan.urai(rujukan);
        if (baca.boleh(akun, b)) {
            return s;
        }
        String judul = switch (b.jenis()) {
            case "temuan" -> "Temuan " + db.sql("select kode from temuan_audit where id = ?").param(b.id()).query(String.class).single();
            case "temuan_asesmen" -> "Temuan asesmen " + db.sql("select kriteria_kode from temuan_asesmen where id = ?").param(b.id())
                .query(String.class).single();
            case "tindak_lanjut" -> "Tindak lanjut";
            case "lembar" -> "Draf data rujukan";
            case "surat" -> "Surat atau memo";
            case "nomor" -> "Nomor " + db.sql("select teks from nomor where id = ?").param(b.id()).query(String.class).single();
            case "bahan" -> "Bahan wawancara";
            default -> throw new IllegalStateException("rekaman tertutup tanpa sebutan: " + b.jenis());
        };
        return new Status(rujukan, b.jenis(), judul, null);
    }

    /**
     * The current state of a referenced record, read when asked. An unknown or malformed reference
     * is an error ({@link IllegalArgumentException}), not an empty answer.
     */
    public Status status(String rujukan) {
        Rujukan.Bagian b = Rujukan.urai(rujukan);
        LocalDate t = hariIni();
        Optional<Status> s = switch (b.jenis()) {
            case "kegiatan" -> ringkas(b.id()).map(r -> new Status(rujukan, b.jenis(), r.judul(),
                r.status().equals("batal") ? "batal" : r.kelengkapan()));
            case "bukti" -> bukti(b.id()).map(x -> new Status(rujukan, b.jenis(),
                x.jenisArtefak() + (x.namaAsli() == null ? "" : " " + x.namaAsli()), x.keadaan()));
            case "naskah" -> db.sql("""
                    select ja.nama || coalesce(' ' || n.nomor_teks, ''), n.status
                    from naskah_kegiatan n join jenis_artefak ja on ja.kode = n.jenis_artefak where n.id = ?""").param(b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "tindak_lanjut" -> db.sql("select uraian, status from tindak_lanjut where id = ?").param(b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "keputusan" -> db.sql("""
                    select coalesce(k.nomor_teks, 'Draf') || ' tentang ' || k.tentang,
                           case when k.status in ('draf', 'ditelaah', 'disetujui') then 'draf'
                                when k.status = 'menunggu_tanda_tangan' then k.status
                                when k.id in (select keputusan_berlaku(?::date)) then 'berlaku'
                                else 'tidak_berlaku' end
                    from keputusan k where k.id = ?""").params(t, b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "nomor" -> db.sql("""
                    select teks || case when perihal_tertutup then '' else ' ' || perihal end,
                           case when dicabut_pada is null then status else 'dicabut' end
                    from nomor where id = ?""").param(b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "surat" -> db.sql("""
                    select case s.jenis when 'S' then 'Surat' when 'MEMO' then 'Memo' when 'ND' then 'Nota dinas' else 'Surat edaran' end
                               || coalesce(' ' || s.nomor_teks, '') || case when s.tertutup then '' else ' ' || s.perihal end, s.status
                    from surat s where s.id = ?""").param(b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "dokumen" -> db.sql("""
                    select d.jenis || '-' || d.klas || '-' || lpad(d.nn::text, 2, '0') || ' ' || d.judul,
                           'rev ' || coalesce((select max(r.rev)::text from revisi_dokumen r where r.dokumen_id = d.id), '-')
                    from dokumen_terkendali d where d.id = ?""").param(b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "prodi" -> db.sql("""
                    select n.nama, tahap_pada(p.id, ?)
                    from program_studi p join nama_program n on n.program_id = p.id
                    where p.id = ? order by lower(n.berlaku) desc limit 1""").params(t, b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "kewajiban" -> db.sql("""
                    select w.judul || ' ' || j.periode || ' (' || (select nama from nama_unit_pada(j.unit_id, j.tanggal)) || ')',
                           status_jatuh_tempo(j.id, ?)
                    from jatuh_tempo j join kewajiban w on w.id = j.kewajiban_id where j.id = ?""").params(t, b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "versi" -> db.sql("""
                    select r.kode || ' versi ' || v.nomor, v.status
                    from versi_rencana v join rencana r on r.id = v.rencana_id where v.id = ?""").param(b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "pernyataan" -> db.sql("""
                    select r.kode || ' ' || p.kode || ' ' || p.teks, v.status
                    from pernyataan p join versi_rencana v on v.id = p.versi_rencana_id join rencana r on r.id = v.rencana_id
                    where p.id = ?""").param(b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "temuan" -> db.sql("""
                    select 'Temuan ' || t.kode, coalesce(tl.status, t.status_konfirmasi)
                    from temuan_audit t left join tindak_lanjut tl on tl.id = t.tindak_lanjut_id where t.id = ?""").param(b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "audit" -> db.sql("select kode || ' ' || tahun_akademik, status from audit_mutu where id = ?").param(b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "akreditasi" -> db.sql("""
                    select i.nama || ' ' || g.kode || ' (' || (select nama from nama_unit_pada(p.unit_id, lower(g.tinjauan))) || ')',
                           case when p.akreditasi_id is null then 'berjalan' else 'diputuskan' end
                    from pengajuan p join gelombang g on g.id = p.gelombang_id join instrumen i on i.id = g.instrumen_id
                    where p.id = ?""").param(b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "temuan_asesmen" -> db.sql("""
                    select x.kriteria_kode || ' ' || x.uraian, coalesce(tl.status, 'tanpa_tindak_lanjut')
                    from temuan_asesmen x left join tindak_lanjut tl on tl.id = x.tindak_lanjut_id where x.id = ?""").param(b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "topik" -> db.sql("""
                    select p.nama || ', ' || (select nama from nama_unit_pada(p.unit_id, ?)), 'topik' from topik_rujukan p where p.id = ?""")
                .params(hariIni(), b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "lembar" -> db.sql("""
                    select p.nama || ', ' || (select nama from nama_unit_pada(p.unit_id, l.per_tanggal))
                               || coalesce(' (versi ' || l.nomor || ')', ''),
                           case when l.terbit_pada is null then 'draf' else 'terbit' end
                    from lembar l join topik_rujukan p on p.id = l.topik_id where l.id = ?""").param(b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            case "bahan" -> db.sql("""
                    select v.judul, case when b.ditarik_pada is not null then 'ditarik' when v.nomor is null then 'draf' else 'terbit' end
                    from bahan b join versi_bahan v on v.bahan_id = b.id where b.id = ? order by v.nomor desc nulls last limit 1""").param(b.id())
                .query((rs, i) -> new Status(rujukan, b.jenis(), rs.getString(1), rs.getString(2))).optional();
            default -> throw new IllegalArgumentException("rujukan tidak dikenal: " + rujukan);
        };
        return s.orElseThrow(() -> new CatatanTidakAda("rujukan tidak ada: " + rujukan));
    }

    // --- Reports (ACT-50) and the daily check (ACT-31, ACT-41)

    public Laporan laporan(UUID unit, LocalDate dari, LocalDate sampai) {
        LocalDate t = hariIni();
        String dasar = RINGKAS + " where k.unit_id = :unit and k.selesai >= :dari and k.mulai <= :sampai and k.dibatalkan_pada is null";
        var q = new java.util.LinkedHashMap<String, Object>();
        q.put("t", t);
        q.put("unit", unit);
        q.put("dari", dari);
        q.put("sampai", sampai);
        List<Ringkas> tanpaDasar = db.sql(dasar + " and not exists (select 1 from dasar_kegiatan d where d.kegiatan_id = k.id)"
            + " order by k.mulai").params(q).query(Ringkas.class).list();
        List<Ringkas> telatDaftar = db.sql(dasar + " and k.asal = 'dicatat' and k.didaftarkan_tanggal > k.mulai order by k.mulai")
            .params(q).query(Ringkas.class).list();
        List<Ringkas> terlambat = db.sql(dasar + " and kelengkapan_kegiatan(k.id, :t) = 'terlambat' order by k.mulai")
            .params(q).query(Ringkas.class).list();
        List<Ringkas> draf = db.sql(dasar + " and exists (select 1 from bukti b where b.kegiatan_id = k.id"
            + " and status_bukti(b.id, :t) = 'draf') order by k.mulai").params(q).query(Ringkas.class).list();
        List<TindakLanjut> lewat = db.sql(TINDAK_LANJUT + """
                 where k.unit_id = :unit and k.selesai >= :dari and k.mulai <= :sampai
                   and tl.status <> 'selesai' and tl.tenggat < :t order by tl.tenggat""")
            .params(q).query(TindakLanjut.class).list();
        List<Ringkas> tanpaTl = db.sql(dasar + " " + """
                 and jk.butuh_tindak_lanjut and status_kegiatan(k.id, :t) = 'terlaksana'
                 and not exists (select 1 from tindak_lanjut tl where tl.kegiatan_id = k.id) order by k.mulai""")
            .params(q).query(Ringkas.class).list();
        return new Laporan(tanpaDasar, telatDaftar, terlambat, draf, lewat, tanpaTl);
    }

    /** Activities overdue on a date, every unit; for the administrator's list and the daily check. */
    public List<Ringkas> terlambat(LocalDate t) {
        return db.sql(RINGKAS + " where k.dibatalkan_pada is null and kelengkapan_kegiatan(k.id, :t) = 'terlambat'"
            + " order by k.selesai").param("t", t).query(Ringkas.class).list();
    }

    // --- Lookups for forms and the agent API

    public record Pilihan(String kode, String nama) {
    }

    public record PilihanId(UUID id, String nama) {
    }

    // Records a person may cite, chosen by number and title. Years bound the lists; the page says which.

    /** Numbers in force whose subject is open and whose document the account may read (Module 15 L9). */
    public List<PilihanId> nomorDirujuk(UUID akun, int dari, int hingga) {
        return db.sql("""
                select id, teks || ' ' || perihal as nama from nomor
                where status = 'ditetapkan' and dicabut_pada is null and not perihal_tertutup
                  and extract(year from tanggal) between ? and ? order by tanggal desc, teks""").params(dari, hingga)
            .query(PilihanId.class).list().stream().filter(n -> bolehBaca(akun, Rujukan.dari("nomor", n.id()))).toList();
    }

    public List<PilihanId> keputusanDirujuk(int dari, int hingga) {
        return db.sql("""
                select id, nomor_teks || ' tentang ' || tentang as nama from keputusan
                where status in ('ditetapkan', 'dicatat') and nomor_teks is not null
                  and extract(year from tanggal_ditetapkan) between ? and ?
                order by tanggal_ditetapkan desc, nomor_teks""").params(dari, hingga).query(PilihanId.class).list();
    }

    public List<PilihanId> agendaDirujuk(int dari, int hingga) {
        return db.sql("""
                select id, 'Agenda ' || urut || '/' || tahun || ': ' || pengirim || ', ' || perihal as nama from naskah_masuk
                where tahun between ? and ? order by tahun desc, urut desc""").params(dari, hingga).query(PilihanId.class).list();
    }

    public List<PilihanId> dokumenDirujuk() {
        return db.sql("""
                select id, jenis || '-' || klas || '-' || lpad(nn::text, 2, '0') || ' ' || judul as nama
                from dokumen_terkendali order by jenis, klas, nn""").query(PilihanId.class).list();
    }

    /** Activities not cancelled that started on a date or later, newest first. */
    public List<Ringkas> kegiatanSejak(LocalDate dari) {
        return cari(new Kriteria(null, null, false, dari, null, null, null, null)).stream()
            .filter(k -> !k.status().equals("batal") && !k.mulai().isBefore(dari)).toList();
    }

    public List<Pilihan> jenisKegiatan(LocalDate t) {
        return db.sql("select kode, nama from jenis_kegiatan where berlaku @> ?::date order by nama").param(t)
            .query(Pilihan.class).list();
    }

    public List<Pilihan> jenisArtefak(LocalDate t) {
        return db.sql("select kode, nama from jenis_artefak where berlaku @> ?::date order by nama").param(t)
            .query(Pilihan.class).list();
    }

    /** Units the account may record for today; every unit for the administrator. */
    public List<PilihanId> unitBolehCatat(UUID akun) {
        LocalDate t = hariIni();
        List<PilihanId> semua = db.sql("""
                select u.id, un.nama from unit u join unit_nama un on un.unit_id = u.id and un.berlaku @> ?::date
                where u.berlaku @> ?::date order by un.nama""").params(t, t).query(PilihanId.class).list();
        List<PilihanId> hasil = new ArrayList<>();
        for (PilihanId u : semua) {
            if (bolehCatat(u.id(), akun, t)) {
                hasil.add(u);
            }
        }
        return hasil;
    }

    public List<PilihanId> unit(String cari) {
        LocalDate t = hariIni();
        return db.sql("""
                select u.id, un.nama || ' [' || un.kode || ']' as nama
                from unit u join unit_nama un on un.unit_id = u.id and un.berlaku @> ?::date
                where u.berlaku @> ?::date and (un.nama ilike ? or un.kode ilike ?) order by un.nama""")
            .params(t, t, "%" + cari + "%", "%" + cari + "%").query(PilihanId.class).list();
    }

    public List<PilihanId> jabatan(String cari) {
        LocalDate t = hariIni();
        return db.sql("""
                select j.id, jn.nama || ' [' || jn.kode || ']' as nama
                from jabatan j join jabatan_nama jn on jn.jabatan_id = j.id and jn.berlaku @> ?::date
                where j.berlaku @> ?::date and (jn.nama ilike ? or jn.kode ilike ?) order by jn.nama""")
            .params(t, t, "%" + cari + "%", "%" + cari + "%").query(PilihanId.class).list();
    }

    public List<PilihanId> pegawai(String cari) {
        return db.sql("""
                select id, nama from orang where jenis = 'pegawai' and (nama ilike ? or email ilike ?) order by nama""")
            .params("%" + cari + "%", "%" + cari + "%").query(PilihanId.class).list();
    }

    /** An internal document of an activity (ACT-71). */
    public record Naskah(UUID id, UUID kegiatanId, String jenisArtefak, String nama, String naskah, String status,
                         String nomorTeks, java.time.LocalDate tanggal, String alasanKembali, String alasanCabut,
                         String isi, String penerbit, String klas) {
    }

    private static final String NASKAH = """
        select n.id, n.kegiatan_id, n.jenis_artefak, ja.nama, ja.naskah, n.status, n.nomor_teks, n.tanggal,
               n.alasan_kembali, n.alasan_cabut, n.isi::text as isi, n.penerbit, n.klas
        from naskah_kegiatan n join jenis_artefak ja on ja.kode = n.jenis_artefak
        """;

    public List<Naskah> naskahKegiatan(UUID kegiatan) {
        return db.sql(NASKAH + " where n.kegiatan_id = ? order by n.dibuat_pada").param(kegiatan).query(Naskah.class).list();
    }

    public Naskah naskah(UUID id) {
        return db.sql(NASKAH + " where n.id = ?").param(id).query(Naskah.class).optional()
            .orElseThrow(() -> new CatatanTidakAda("naskah tidak ada: " + id));
    }

    public List<UUID> penandaNaskah(UUID id) {
        return db.sql("select jabatan_id from penanda_naskah where naskah_id = ? order by urutan").param(id)
            .query(UUID.class).list();
    }

    /** Artefact kinds drafted from a template on the pages of an activity (ACT-71); the other two come from their own module. */
    public List<Pilihan> jenisBernaskah(LocalDate t) {
        return db.sql("select kode, nama from jenis_artefak where naskah not in ('memo_data', 'kalender_akademik') and berlaku @> ?::date order by nama")
            .param(t).query(Pilihan.class).list();
    }

    public record JenisLengkap(String kode, String nama, String berkas, String naskah, String jenisNaskah,
                               boolean internalBawaan, LocalDate mulai, LocalDate sampai) {
    }

    public record KegiatanJenis(String kode, String nama, int hariLengkap, boolean butuhTindakLanjut, LocalDate mulai,
                                LocalDate sampai) {
    }

    public List<JenisLengkap> semuaJenisArtefak() {
        return db.sql("""
                select kode, nama, berkas, naskah, jenis_naskah, internal_bawaan, lower(berlaku) as mulai,
                       upper(berlaku) as sampai from jenis_artefak order by nama""").query(JenisLengkap.class).list();
    }

    private static final String DITUTUP = " and upper(berlaku) is not null and upper(berlaku) <= :t";
    private static final String BERLAKU = " and (upper(berlaku) is null or upper(berlaku) > :t)";

    public Halaman<KegiatanJenis> cariJenisKegiatan(String teks, boolean ditutup, Integer hal) {
        return Halaman.ambil(db, """
                select kode, nama, hari_lengkap, butuh_tindak_lanjut, lower(berlaku) as mulai, upper(berlaku) as sampai
                from jenis_kegiatan where (nama ilike :teks or kode ilike :teks)""" + (ditutup ? DITUTUP : BERLAKU)
            + " order by nama, kode", Map.of("teks", Pola.memuat(teks), "t", hariIni()), KegiatanJenis.class, hal);
    }

    public Optional<KegiatanJenis> jenisKegiatan(String kode) {
        return db.sql("""
                select kode, nama, hari_lengkap, butuh_tindak_lanjut, lower(berlaku) as mulai, upper(berlaku) as sampai
                from jenis_kegiatan where kode = ?""").param(kode).query(KegiatanJenis.class).optional();
    }

    public Halaman<JenisLengkap> cariJenisArtefak(String teks, boolean ditutup, Integer hal) {
        return Halaman.ambil(db, """
                select kode, nama, berkas, naskah, jenis_naskah, internal_bawaan, lower(berlaku) as mulai,
                       upper(berlaku) as sampai
                from jenis_artefak where (nama ilike :teks or kode ilike :teks)""" + (ditutup ? DITUTUP : BERLAKU)
            + " order by nama, kode", Map.of("teks", Pola.memuat(teks), "t", hariIni()), JenisLengkap.class, hal);
    }

    /** One line of a type's evidence list, in force now or from a later date. */
    public record Susunan(String jenisArtefak, String nama, boolean wajib, LocalDate mulai, LocalDate sampai) {
    }

    public List<Susunan> susunan(String jenisKegiatan) {
        return db.sql("""
                select a.jenis_artefak, ja.nama, a.wajib, lower(a.berlaku) as mulai, upper(a.berlaku) as sampai
                from artefak_jenis_kegiatan a join jenis_artefak ja on ja.kode = a.jenis_artefak
                where a.jenis_kegiatan = ? and not isempty(a.berlaku) and (upper(a.berlaku) is null or upper(a.berlaku) > ?)
                order by a.wajib desc, ja.nama, mulai""").params(jenisKegiatan, hariIni()).query(Susunan.class).list();
    }

    public record Perekam(UUID id, UUID orangId, String orang, UUID unitId, String unit, OffsetDateTime diberikanPada,
                          String alasanBeri, OffsetDateTime dicabutPada, String alasanCabut) {
    }

    /** Grants in force, by name; or the revoked ones, last revoked first. */
    public Halaman<Perekam> perekam(boolean dicabut, Integer hal) {
        return Halaman.ambil(db, PEREKAM + " where r.dicabut_pada is " + (dicabut ? "not null order by r.dicabut_pada desc, r.id"
            : "null order by o.nama, r.id"), Map.of("t", hariIni()), Perekam.class, hal);
    }

    public long jumlahPerekam(boolean dicabut) {
        return db.sql("select count(*) from perekam_unit where dicabut_pada is " + (dicabut ? "not null" : "null"))
            .query(Long.class).single();
    }

    public Optional<Perekam> perekam(UUID id) {
        return db.sql(PEREKAM + " where r.id = :id").param("t", hariIni()).param("id", id).query(Perekam.class).optional();
    }

    private static final String PEREKAM = """
                select r.id, r.orang_id, o.nama as orang, r.unit_id, un.nama as unit, r.diberikan_pada, r.alasan_beri,
                       r.dicabut_pada, r.alasan_cabut
                from perekam_unit r join orang o on o.id = r.orang_id
                join unit_nama un on un.unit_id = r.unit_id and un.berlaku @> :t::date
                """;
}
