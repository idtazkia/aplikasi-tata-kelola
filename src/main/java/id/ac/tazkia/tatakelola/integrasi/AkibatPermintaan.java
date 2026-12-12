package id.ac.tazkia.tatakelola.integrasi;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.keputusan.AkibatKeputusan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** What a decree another application asked for tells back to that application (design section 2, Decrees). */
@Component
class AkibatPermintaan implements AkibatKeputusan {

    private final JdbcClient db;
    private final Clock jam;
    private final LayananPeristiwa peristiwa;

    AkibatPermintaan(JdbcClient db, Clock jam, LayananPeristiwa peristiwa) {
        this.db = db;
        this.jam = jam;
        this.peristiwa = peristiwa;
    }

    /** The request is locked, so its sender cannot withdraw it while the decree goes to its signer. */
    @Override
    public void periksaSebelumAjukan(UUID keputusan) {
        db.sql("select status from permintaan_naskah where keputusan_id = ? for update").param(keputusan)
            .query(String.class).optional().ifPresent(status -> {
                if (!status.equals("diperiksa")) {
                    throw new PerubahanDitolak("permintaan_sudah_berakhir",
                        "Permintaan aplikasi untuk keputusan ini sudah " + status + "; drafnya tidak dapat diajukan.");
                }
            });
    }

    @Override
    public void ditetapkan(UUID keputusan) {
        OffsetDateTime kini = OffsetDateTime.now(jam);
        db.sql("select id from permintaan_naskah where keputusan_id = ?").param(keputusan).query(UUID.class).optional()
            .ifPresent(id -> {
                db.sql("update permintaan_naskah p set " + Pelaku.UBAH + """
                        , status = 'ditandatangani', nomor_id = k.nomor_id, nomor_teks = k.nomor_teks,
                            tanggal = k.tanggal_ditetapkan, penandatangan_orang_id = k.penandatangan_orang_id,
                            penandatangan_nama = k.penandatangan_nama, penandatangan_sebutan = k.penandatangan_sebutan,
                            berkas_sha256 = k.berkas_sha256, berubah_pada = ?
                        from keputusan k where k.id = p.keputusan_id and p.id = ?""").params(kini, id).update();
                peristiwa.naskah(id, "ditandatangani");
            });
        String nomor = db.sql("select nomor_teks from keputusan where id = ?").param(keputusan).query(String.class).single();
        for (UUID id : db.sql("""
                select p.id from relasi_keputusan r join permintaan_naskah p on p.keputusan_id = r.terhadap_id
                where r.keputusan_id = ? and r.jenis = 'mencabut' and r.diktum is null and p.status = 'ditandatangani'""")
                .param(keputusan).query(UUID.class).list()) {
            db.sql("update permintaan_naskah set " + Pelaku.UBAH + ", status = 'dicabut', alasan = ?, berubah_pada = ? where id = ?")
                .params("Dicabut dengan Keputusan " + nomor, kini, id).update();
            peristiwa.naskah(id, "dicabut");
        }
    }
}
