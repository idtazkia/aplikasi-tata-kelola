package id.ac.tazkia.tatakelola.akreditasi;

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
 * Who reads an accreditation round beyond its stage and decision (Module 13, UI-35, UI-36). The
 * package: {@link Izin#BACA_PAKET} and the program's head. Readiness, estimate, and assessors'
 * findings: also {@link Izin#BACA_KESIAPAN} and the owners of the evidence cited in the round.
 */
@Component
public class AksesAkreditasi implements BatasBaca {

    private final JdbcClient db;
    private final HakAkses hak;
    private final Clock jam;

    AksesAkreditasi(JdbcClient db, HakAkses hak, Clock jam) {
        this.db = db;
        this.hak = hak;
        this.jam = jam;
    }

    public boolean paket(UUID akun, UUID pengajuan) {
        return hak.boleh(akun, Izin.BACA_PAKET) || kepala(akun, pengajuan);
    }

    private boolean kepala(UUID akun, UUID pengajuan) {
        LocalDate t = LocalDate.now(jam);
        return db.sql("""
                select exists (select 1 from pengajuan p cross join lateral pelaksana_jabatan(kepala_unit_pada(p.unit_id, ?), ?) x
                               join akun a on a.orang_id = x.orang_id where p.id = ? and a.id = ?)""")
            .params(t, t, pengajuan, akun).query(Boolean.class).single();
    }

    public boolean kesiapan(UUID akun, UUID pengajuan) {
        return hak.boleh(akun, Izin.BACA_KESIAPAN) || paket(akun, pengajuan)
            || pemilik(akun, "s.pengajuan_id = :id or (s.pengajuan_id is null and s.gelombang_id = (select gelombang_id from pengajuan where id = :id))",
                pengajuan);
    }

    /** The items every round of a batch shares: whoever reads the readiness of one of its rounds. */
    public boolean kesiapanInstitusi(UUID akun, UUID gelombang) {
        return hak.boleh(akun, Izin.BACA_KESIAPAN)
            || db.sql("select id from pengajuan where gelombang_id = ?").param(gelombang).query(UUID.class).list().stream()
                .anyMatch(p -> kesiapan(akun, p))
            || pemilik(akun, "s.pengajuan_id is null and s.gelombang_id = :id", gelombang);
    }

    public boolean isian(UUID akun, KueriAkreditasi.Isian i) {
        return i.institusi() ? kesiapanInstitusi(akun, i.gelombangId()) : kesiapan(akun, i.pengajuanId());
    }

    /**
     * Owners of cited evidence: the recorders and the person in charge of the activity it belongs to,
     * and whoever holds the position of a cited follow-up.
     */
    private boolean pemilik(UUID akun, String lingkup, UUID id) {
        return db.sql("""
                with dikutip as (
                    select split_part(c.rujukan, ':', 1) as jenis, split_part(c.rujukan, ':', 2) as id
                    from bukti_butir c join isian_butir s on s.id = c.isian_id where (%s)
                ), saya as (select orang_id from akun where id = :akun and orang_id is not null)
                select exists (
                    select 1 from dikutip c join kegiatan k on k.id::text = case c.jenis
                            when 'kegiatan' then c.id
                            when 'bukti' then (select b.kegiatan_id::text from bukti b where b.id::text = c.id)
                            when 'naskah' then (select n.kegiatan_id::text from naskah_kegiatan n where n.id::text = c.id) end
                        cross join saya
                    where k.penanggung_jawab = saya.orang_id or boleh_catat_kegiatan(k.unit_id, saya.orang_id, :t))
                or exists (
                    select 1 from dikutip c join tindak_lanjut tl on c.jenis = 'tindak_lanjut' and tl.id::text = c.id
                        cross join lateral pelaksana_jabatan(tl.jabatan_id, :t) x join saya on saya.orang_id = x.orang_id)"""
                .formatted(lingkup))
            .param("id", id).param("akun", akun).param("t", LocalDate.now(jam)).query(Boolean.class).single();
    }

    @Override
    public boolean boleh(UUID akun, Rujukan.Bagian b) {
        List<UUID> pengajuan = switch (b.jenis()) {
            case "temuan_asesmen" -> db.sql("select pengajuan_id from temuan_asesmen where id = ?").param(b.id()).query(UUID.class).list();
            case "tindak_lanjut" -> db.sql("select pengajuan_id from temuan_asesmen where tindak_lanjut_id = ?").param(b.id())
                .query(UUID.class).list();
            default -> List.of();
        };
        return pengajuan.stream().allMatch(p -> kesiapan(akun, p));
    }
}
