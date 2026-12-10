package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Label;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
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
    private final PengaturanAkses pengaturan;

    KueriAkses(JdbcClient db, PengaturanAkses pengaturan) {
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
        if (a.orangId() == null) {
            // Design A1: the installation account acts until an employee holds the system administrator role.
            if (a.adaAdminSistem()) {
                throw new MasukDitolak("instalasi_berakhir");
            }
            return new Pengguna(a.id(), null, "Administrator instalasi", pengaturan.adminAwal(),
                Set.of(Peran.ADMIN_ORGANISASI, Peran.ADMIN_SISTEM));
        }
        if (!a.jenis().equals("pegawai")) {
            throw new MasukDitolak("bukan_pegawai");
        }
        if (a.diblokir()) {
            throw new MasukDitolak("diblokir");
        }
        Set<String> peran = Set.copyOf(db.sql("select peran from peran_orang where orang_id = ? and dicabut_pada is null")
            .param(a.orangId()).query(String.class).list());
        return new Pengguna(a.id(), a.orangId(), a.nama(), a.email(), peran);
    }

    public List<JabatanBerwenang> jabatanBerwenang(UUID orang, LocalDate tanggal) {
        return db.sql("select sebutan_jabatan as sebutan, status from jabatan_berwenang(?, ?)")
            .params(orang, tanggal).query(JabatanBerwenang.class).list();
    }

    /** Employees with their current roles, named for display ({@code peran}: comma-separated names). */
    public List<PegawaiAkses> pegawai() {
        return db.sql("""
                select o.id, o.nama, o.email,
                       coalesce((select string_agg(p.peran, ',' order by p.peran) from peran_orang p
                                 where p.orang_id = o.id and p.dicabut_pada is null), '') as peran,
                       exists (select 1 from blokir_masuk b where b.orang_id = o.id and b.sampai is null) as diblokir
                from orang o where o.jenis = 'pegawai' order by o.nama""")
            .query(PegawaiAkses.class).list().stream()
            .map(p -> new PegawaiAkses(p.id(), p.nama(), p.email(), p.peran().isEmpty() ? ""
                : java.util.Arrays.stream(p.peran().split(",")).map(Label.PERAN::get)
                    .collect(java.util.stream.Collectors.joining(", ")), p.diblokir()))
            .toList();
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

    /** The latest entries, newest first; {@code aksi} null for every action. */
    public List<EntriJejak> jejak(String aksi, int batas) {
        return db.sql("""
                select j.waktu,
                       coalesce(%s, j.email, 'Konfigurasi instalasi') as pelaku,
                       j.kapasitas, j.aksi, j.uraian
                from jejak j left join akun a on a.id = j.akun_id left join orang o on o.id = a.orang_id
                where (cast(? as varchar) is null or j.aksi = ?)
                order by j.waktu desc, j.id desc limit ?""".formatted(namaPelaku("o", "a")))
            .params(aksi, aksi, batas).query(EntriJejak.class).list();
    }
}
