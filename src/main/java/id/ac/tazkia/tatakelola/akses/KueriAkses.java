package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Pola;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Reads of the Access module: the user of a request, roles, blocks, and the audit trail. */
@Service
public class KueriAkses {

    private record AkunDibaca(UUID id, UUID orangId, String nama, String email, String jenis, boolean diblokir,
                              boolean adaAdminSistem) {}

    public record PegawaiAkses(UUID id, String nama, String email, String peran, boolean diblokir) {}

    public record Hibah(UUID id, String peran, OffsetDateTime diberikanPada, String diberikanOleh, String alasanBeri,
                        OffsetDateTime dicabutPada, String dicabutOleh, String alasanCabut) {}

    public record Blokir(UUID id, OffsetDateTime dari, String oleh, String alasan, OffsetDateTime sampai,
                         String dibukaOleh, String alasanBuka) {}

    public record EntriJejak(OffsetDateTime waktu, String pelaku, String kapasitas, String aksi, String uraian) {}

    public record JabatanBerwenang(String sebutan, String status) {}

    public record Orang(UUID id, String nama, String email, String jenis) {}

    /** Name shown for an account (aliases {@code a}) of a person (alias {@code o}). */
    public static String namaPelaku(String o, String a) {
        return "coalesce(%s.nama, case when %s.instalasi then 'Administrator instalasi' when %s.sistem is not null then 'Sistem: ' || %s.sistem end)".formatted(o, a, a, a);
    }

    private final JdbcClient db;
    private final HakAkses hak;
    private final PengaturanAkses pengaturan;

    KueriAkses(JdbcClient db, PengaturanAkses pengaturan, HakAkses hak) {
        this.hak = hak;
        this.db = db;
        this.pengaturan = pengaturan;
    }

    /** The user of a request (ACC-05, ACC-10); refused when the account may no longer act. */
    Pengguna muat(UUID akun) {
        AkunDibaca a = db.sql("""
                select a.id, a.orang_id, o.nama, o.email, o.jenis,
                       exists (select 1 from blokir_masuk b where b.orang_id = a.orang_id and b.sampai is null) as diblokir,
                       exists (select 1 from peran_orang where peran = 'admin_sistem' and dicabut_pada is null)
                           as ada_admin_sistem
                from akun a left join orang o on o.id = a.orang_id
                where a.id = ?""")
            .param(akun).query(AkunDibaca.class).optional().orElseThrow(() -> new MasukDitolak("akun_tidak_ada"));
        Set<Peran> peran = hak.peran(akun);
        if (a.orangId() == null) {
            // Design A1: the installation account acts until an employee holds the system administrator role.
            if (a.adaAdminSistem()) {
                throw new MasukDitolak("instalasi_berakhir");
            }
            return new Pengguna(a.id(), null, "Administrator instalasi", pengaturan.adminAwal(),
                peran, hak.izin(peran));
        }
        if (!a.jenis().equals("pegawai")) {
            throw new MasukDitolak("bukan_pegawai");
        }
        if (a.diblokir()) {
            throw new MasukDitolak("diblokir");
        }
        return new Pengguna(a.id(), a.orangId(), a.nama(), a.email(), peran, hak.izin(peran));
    }

    public List<JabatanBerwenang> jabatanBerwenang(UUID orang, LocalDate tanggal) {
        return db.sql("select sebutan_jabatan as sebutan, status from jabatan_berwenang(?, ?)")
            .params(orang, tanggal).query(JabatanBerwenang.class).list();
    }

    /** Employees with the administrator roles they hold, named for display; a null filter is not applied. */
    public Halaman<PegawaiAkses> pegawai(String teks, String peran, boolean diblokir, Integer hal) {
        Map<String, Object> p = new HashMap<>();
        StringBuilder q = new StringBuilder("""
                select * from (
                    select o.id, o.nama, o.email,
                           coalesce((select string_agg(p.peran, ',' order by p.peran) from peran_orang p
                                     where p.orang_id = o.id and p.dicabut_pada is null), '') as peran,
                           exists (select 1 from blokir_masuk b where b.orang_id = o.id and b.sampai is null) as diblokir
                    from orang o where o.jenis = 'pegawai') x
                where true""");
        if (ada(teks)) {
            q.append(" and x.nama || ' ' || x.email ilike :teks");
            p.put("teks", Pola.memuat(teks));
        }
        if (ada(peran)) {
            q.append(" and :peran = any(string_to_array(x.peran, ','))");
            p.put("peran", peran);
        }
        if (diblokir) {
            q.append(" and x.diblokir");
        }
        Halaman<PegawaiAkses> h = Halaman.ambil(db, q.append(" order by x.nama, x.id").toString(), p, PegawaiAkses.class, hal);
        return new Halaman<>(h.isi().stream()
            .map(o -> new PegawaiAkses(o.id(), o.nama(), o.email(), o.peran().isEmpty() ? ""
                : Arrays.stream(o.peran().split(",")).map(x -> Peran.dari(x).nama()).collect(Collectors.joining(", ")), o.diblokir()))
            .toList(), h.nomor(), h.jumlah());
    }

    private static boolean ada(String teks) {
        return teks != null && !teks.isBlank();
    }

    public java.util.Optional<Orang> orang(UUID id) {
        return db.sql("select id, nama, email, jenis from orang where id = ?").param(id).query(Orang.class).optional();
    }

    public List<Hibah> hibah(UUID orang) {
        return db.sql("""
                select p.id, p.peran, p.diberikan_pada,
                       case when p.diberikan_oleh is null then 'Konfigurasi instalasi' else %s end as diberikan_oleh,
                       p.alasan_beri, p.dicabut_pada, %s as dicabut_oleh, p.alasan_cabut
                from peran_orang p
                left join akun a on a.id = p.diberikan_oleh left join orang o on o.id = a.orang_id
                left join akun a2 on a2.id = p.dicabut_oleh left join orang o2 on o2.id = a2.orang_id
                where p.orang_id = ? order by p.diberikan_pada desc"""
                .formatted(namaPelaku("o", "a"), namaPelaku("o2", "a2")))
            .param(orang).query(Hibah.class).list();
    }

    public List<Blokir> blokir(UUID orang) {
        return db.sql("""
                select b.id, b.dari, %s as oleh, b.alasan, b.sampai, %s as dibuka_oleh, b.alasan_buka
                from blokir_masuk b
                join akun a on a.id = b.oleh left join orang o on o.id = a.orang_id
                left join akun a2 on a2.id = b.dibuka_oleh left join orang o2 on o2.id = a2.orang_id
                where b.orang_id = ? order by b.dari desc"""
                .formatted(namaPelaku("o", "a"), namaPelaku("o2", "a2")))
            .param(orang).query(Blokir.class).list();
    }

    /** Entries newest first; a null filter is not applied. {@code dari} and {@code hingga} are days in {@code zona}, both included. */
    public Halaman<EntriJejak> jejak(String orang, String aksi, LocalDate dari, LocalDate hingga, ZoneId zona, Integer hal) {
        Map<String, Object> p = new HashMap<>();
        StringBuilder q = new StringBuilder("""
                select j.waktu,
                       coalesce(%s, j.email, 'Konfigurasi instalasi') as pelaku,
                       j.kapasitas, j.aksi, j.uraian
                from jejak j left join akun a on a.id = j.akun_id left join orang o on o.id = a.orang_id
                where true""".formatted(namaPelaku("o", "a")));
        if (ada(orang)) {
            q.append(" and concat_ws(' ', %s, o.email, j.email) ilike :orang".formatted(namaPelaku("o", "a")));
            p.put("orang", Pola.memuat(orang));
        }
        if (ada(aksi)) {
            q.append(" and j.aksi = :aksi");
            p.put("aksi", aksi);
        }
        if (dari != null) {
            q.append(" and j.waktu >= :dari");
            p.put("dari", dari.atStartOfDay(zona).toOffsetDateTime());
        }
        if (hingga != null) {
            q.append(" and j.waktu < :hingga");
            p.put("hingga", hingga.plusDays(1).atStartOfDay(zona).toOffsetDateTime());
        }
        return Halaman.ambil(db, q.append(" order by j.waktu desc, j.id desc").toString(), p, EntriJejak.class, hal);
    }

    /** Codes of the actions that the audit trail holds. */
    public List<String> tindakanJejak() {
        return db.sql("select distinct aksi from jejak").query(String.class).list();
    }

    /** A person's notifications, latest first. */
    Halaman<Pemberitahuan.Isi> pemberitahuan(UUID orang, boolean belumDibaca, Integer hal) {
        return Halaman.ambil(db, """
                select id, waktu, teks, perubahan_id, dibaca_pada, rujukan from pemberitahuan
                where orang_id = :orang and (dibaca_pada is null or not :belum) order by waktu desc, id desc""",
            Map.of("orang", orang, "belum", belumDibaca), Pemberitahuan.Isi.class, hal);
    }
}
