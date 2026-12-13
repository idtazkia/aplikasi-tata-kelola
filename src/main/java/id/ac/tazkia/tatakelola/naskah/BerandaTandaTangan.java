package id.ac.tazkia.tatakelola.naskah;

import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.bersama.SumberTugas;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Home page: documents waiting for the person's signature (HOM-10). Tawqi keeps the progress of each
 * signer (ACT-74), so a document with several signers stays here until the last one has signed, and
 * says so.
 */
@Component
class BerandaTandaTangan implements SumberTugas {

    private final JdbcClient db;
    private final List<PemilikPengajuan> pemilik;

    BerandaTandaTangan(JdbcClient db, List<PemilikPengajuan> pemilik) {
        this.db = db;
        this.pemilik = pemilik;
    }

    @Override
    public List<Tugas> tugas(Pengguna p, LocalDate t, LocalDate batas) {
        if (p.orangId() == null) {
            return List.of();
        }
        return db.sql("""
                select case when x.keputusan_id is not null then 'keputusan' when x.naskah_id is not null then 'naskah'
                            when x.permintaan_id is not null then 'permintaan' else 'surat' end as pemilik,
                       coalesce(x.keputusan_id, x.naskah_id, x.permintaan_id, x.surat_id) as pemilik_id,
                       (select count(*) from penanda_pengajuan s where s.pengajuan_id = x.id) as penanda
                from pengajuan_tawqi x
                where x.status = 'menunggu'
                  and exists (select 1 from penanda_pengajuan s join jabatan j on j.kode_tawqi = s.kode_jabatan
                              cross join lateral pelaksana_jabatan(j.id, :t) o
                              where s.pengajuan_id = x.id and o.orang_id = :orang)
                order by x.dikirim_pada""").param("t", t).param("orang", p.orangId())
            .query((rs, i) -> {
                PemilikPengajuan m = pemilik(rs.getString("pemilik"));
                UUID id = rs.getObject("pemilik_id", UUID.class);
                return new Tugas(SumberTugas.Jenis.tanda_tangan, "Tanda tangani: " + m.label(id), rs.getInt("penanda") == 1 ? "Di Tawqi"
                    : "Di Tawqi, bersama penanda tangan lain; abaikan bila sudah Anda tandatangani", null, Rujukan.halaman(m.rujukan(id)));
            }).list();
    }

    private PemilikPengajuan pemilik(String kode) {
        return pemilik.stream().filter(m -> m.pemilik().equals(kode)).findFirst()
            .orElseThrow(() -> new IllegalStateException("pemilik pengajuan tidak dikenal: " + kode));
    }
}
