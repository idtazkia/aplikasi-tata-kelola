package id.ac.tazkia.tatakelola.surat;

import id.ac.tazkia.tatakelola.bersama.BatasBaca;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Who writes for a unit (L5) and who reads a letter (L9). The number of a letter is closed with it,
 * so the register, the evidence and the accreditation pages give its file to its readers only.
 */
@Component
public class AksesSurat implements BatasBaca {

    /**
     * Who reads letter {@code s} besides the administrator; parameters {@code :orang} and {@code :t}.
     * The signer reads it from the moment it is sent; the recipients once it is signed.
     */
    static final String TERBACA = """
        (s.status <> 'dibatalkan' and (boleh_catat_kegiatan(s.unit_id, cast(:orang as uuid), cast(:t as date))
         or (s.status in ('menunggu_tanda_tangan', 'ditandatangani', 'dicabut') and s.penandatangan_orang_id = cast(:orang as uuid))
         or (s.status in ('ditandatangani', 'dicabut') and """ + diterima() + ")))";

    private final JdbcClient db;
    private final HakAkses hak;
    private final Clock jam;

    AksesSurat(JdbcClient db, HakAkses hak, Clock jam) {
        this.db = db;
        this.hak = hak;
        this.jam = jam;
    }

    /** Addressed to the person: received at the signature, or meant for every employee (L10). */
    static String diterima() {
        return """
            (exists (select 1 from penerima_surat r where r.surat_id = s.id and r.orang_id = cast(:orang as uuid))
             or exists (select 1 from tujuan_surat x join orang o on o.id = cast(:orang as uuid)
                        where x.surat_id = s.id and x.jenis = 'semua_pegawai' and o.jenis = 'pegawai'))""";
    }

    boolean kelolaSemua(UUID akun) {
        return hak.boleh(akun, Izin.KELOLA_SURAT_SEMUA);
    }

    boolean menulis(UUID akun, UUID unit) {
        return kelolaSemua(akun) || db.sql("""
                select a.orang_id is not null and boleh_catat_kegiatan(?, a.orang_id, ?) from akun a where a.id = ?""")
            .params(unit, LocalDate.now(jam), akun).query(Boolean.class).single();
    }

    boolean membaca(UUID akun, UUID surat) {
        return kelolaSemua(akun) || db.sql("""
                select exists (select 1 from surat s where s.id = :surat and a.orang_id is not null and %s)
                from akun a where a.id = :akun""".formatted(TERBACA.replace("cast(:orang as uuid)", "a.orang_id")))
            .param("surat", surat).param("akun", akun).param("t", LocalDate.now(jam)).query(Boolean.class).single();
    }

    @Override
    public boolean boleh(UUID akun, Rujukan.Bagian b) {
        return switch (b.jenis()) {
            case "surat" -> membaca(akun, b.id());
            case "nomor" -> db.sql("select id from surat where nomor_id = ?").param(b.id()).query(UUID.class).optional()
                .map(s -> membaca(akun, s)).orElse(true);
            default -> true;
        };
    }
}
