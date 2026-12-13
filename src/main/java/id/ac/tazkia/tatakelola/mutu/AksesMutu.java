package id.ac.tazkia.tatakelola.mutu;

import id.ac.tazkia.tatakelola.bersama.BatasBaca;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Who reads audit reports, findings, corrective plans, monitoring judgements, and management reviews
 * (Module 13, UI-30): everyone with {@link Izin#BACA_MUTU_SEMUA}; with {@link Izin#BACA_MUTU} the
 * officials and recorders of the unit and of the units above it, and the audit team for its auditees;
 * the owner of a follow-up for the finding behind it.
 */
@Component
public class AksesMutu implements BatasBaca {

    private final JdbcClient db;
    private final HakAkses hak;
    private final Clock jam;

    AksesMutu(JdbcClient db, HakAkses hak, Clock jam) {
        this.db = db;
        this.hak = hak;
        this.jam = jam;
    }

    public boolean semua(UUID akun) {
        return hak.boleh(akun, Izin.BACA_MUTU_SEMUA);
    }

    public boolean boleh(UUID akun, UUID unit) {
        return semua(akun) || unit(akun).contains(unit);
    }

    /** Units whose records the account reads by position or as recorder, for a list to filter by. */
    List<UUID> unit(UUID akun) {
        if (!hak.boleh(akun, Izin.BACA_MUTU)) {
            return List.of();
        }
        return db.sql("""
                select u.id from unit u, akun a where a.id = ? and a.orang_id is not null and boleh_catat_kegiatan(u.id, a.orang_id, ?)""")
            .params(akun, hariIni()).query(UUID.class).list();
    }

    private record Auditi(UUID id, UUID unitId, boolean terbit, boolean tim) {
    }

    private static final String AUDITI = """
            select x.id, x.unit_id, x.laporan_final_pada is not null as terbit,
                   exists (select 1 from auditor_auditi o join akun a on a.orang_id = o.orang_id
                           where o.auditi_id = x.id and a.id = :akun) as tim
            from auditi x""";

    /** The answers, findings, and report of an auditee; before the report is final only those who work on it (QC-71). */
    public boolean bolehAuditi(UUID akun, UUID auditi) {
        return db.sql(AUDITI + " where x.id = :id").param("akun", akun).param("id", auditi).query(Auditi.class).optional()
            .map(x -> boleh(akun, x)).orElse(false);
    }

    private boolean boleh(UUID akun, Auditi x) {
        if (x.tim()) {
            return true;
        }
        return x.terbit() ? boleh(akun, x.unitId()) : hak.boleh(akun, Izin.KELOLA_MUTU) || kepala(akun, x.unitId());
    }

    private boolean kepala(UUID akun, UUID unit) {
        LocalDate t = hariIni();
        return db.sql("""
                select exists (select 1 from akun a join pelaksana_jabatan(kepala_unit_pada(?, ?), ?) x on x.orang_id = a.orang_id
                               where a.id = ?)""").params(unit, t, t, akun).query(Boolean.class).single();
    }

    /** SQL: the account exercises the position the follow-up {@code tl} is given to. */
    static final String PEMILIK = """
            exists (select 1 from akun a join pelaksana_jabatan(tl.jabatan_id, :t) o on o.orang_id = a.orang_id where a.id = :akun)""";

    public boolean bolehTemuan(UUID akun, UUID temuan) {
        return db.sql(AUDITI + " join temuan_audit f on f.auditi_id = x.id where f.id = :id").param("akun", akun).param("id", temuan)
            .query(Auditi.class).optional().map(x -> boleh(akun, x)).orElse(false)
            || db.sql("select exists (select 1 from temuan_audit f join tindak_lanjut tl on tl.id = f.tindak_lanjut_id where f.id = :id and "
                + PEMILIK + ")").param("id", temuan).param("akun", akun).param("t", hariIni()).query(Boolean.class).single();
    }

    /** Units of the finding, monitoring judgement, or management review a follow-up comes from; none for any other follow-up. */
    @Override
    public boolean boleh(UUID akun, Rujukan.Bagian b) {
        return switch (b.jenis()) {
            case "temuan" -> bolehTemuan(akun, b.id());
            case "tindak_lanjut" -> {
                List<Auditi> temuan = db.sql(AUDITI + " join temuan_audit f on f.auditi_id = x.id where f.tindak_lanjut_id = :id")
                    .param("akun", akun).param("id", b.id()).query(Auditi.class).list();
                List<UUID> unit = db.sql("""
                        select unit_id from penilaian_monev where tindak_lanjut_id = :id
                        union select k.unit_id from tindak_lanjut tl join rtm r on r.kegiatan_id = tl.kegiatan_id
                              join kegiatan k on k.id = r.kegiatan_id where tl.id = :id""").param("id", b.id()).query(UUID.class).list();
                yield temuan.stream().allMatch(x -> boleh(akun, x)) && unit.stream().allMatch(u -> boleh(akun, u));
            }
            default -> true;
        };
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }
}
