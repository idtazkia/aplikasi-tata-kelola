package id.ac.tazkia.tatakelola.naskah;

import id.ac.tazkia.tatakelola.organisasi.DampakPerubahan;
import id.ac.tazkia.tatakelola.organisasi.ItemPerubahan;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Documents waiting in Tawqi for the signature of a position that a change set ends or removes: when
 * the holding ends in Tawqi they come back as HOLDER_ENDED and are sent again, with the same
 * number, to the new holder once ready (Module 4 DEC-14, Module 5 ACT-75).
 */
@Component
class DampakPenandatangan implements DampakPerubahan {

    private final JdbcClient db;
    private final LayananPengajuan pengajuan;

    DampakPenandatangan(JdbcClient db, LayananPengajuan pengajuan) {
        this.db = db;
        this.pengajuan = pengajuan;
    }

    @Override
    public List<String> dampak(List<ItemPerubahan> item) {
        List<String> hasil = new ArrayList<>();
        for (ItemPerubahan i : item) {
            UUID jabatan = switch (i) {
                case ItemPerubahan.Akhiri a -> a.jabatan();
                case ItemPerubahan.HapusJabatan h -> h.jabatan();
                default -> null;
            };
            if (jabatan == null) {
                continue;
            }
            String kode = db.sql("select kode_tawqi from jabatan where id = ?").param(jabatan)
                .query((rs, n) -> rs.getString(1)).optional().orElse(null);
            if (kode == null) {
                continue;
            }
            for (String label : pengajuan.menungguJabatan(kode)) {
                hasil.add(label + " menunggu tanda tangan jabatan ini di Tawqi. Setelah masa pemegangnya diakhiri di Tawqi, "
                    + "naskah dikirim ulang dengan nomor yang sama kepada pemegang yang baru.");
            }
        }
        return hasil;
    }
}
