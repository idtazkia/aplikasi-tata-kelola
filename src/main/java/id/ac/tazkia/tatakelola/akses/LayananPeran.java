package id.ac.tazkia.tatakelola.akses;

import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.PemeriksaIzin;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** What a role may do, changed by the system administrator (Module 13, UI-04, UI-07, UI-08). */
@Service
public class LayananPeran {

    /** How a role stands to a permission. */
    public enum Nilai {
        TIDAK("–"), BOLEH("boleh"), MENU("boleh, di menu");

        private final String nama;

        Nilai(String nama) {
            this.nama = nama;
        }

        public String nama() {
            return nama;
        }
    }

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final HakAkses hak;
    private final Jejak jejak;

    LayananPeran(JdbcClient db, PlatformTransactionManager tm, HakAkses hak, Jejak jejak) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.hak = hak;
        this.jejak = jejak;
    }

    /** Every role with its value for every permission. */
    public Map<Izin, Map<Peran, Nilai>> matriks() {
        Map<Izin, Map<Peran, Nilai>> m = new EnumMap<>(Izin.class);
        for (Izin i : Izin.values()) {
            Map<Peran, Nilai> baris = new EnumMap<>(Peran.class);
            for (Peran p : Peran.values()) {
                baris.put(p, Nilai.TIDAK);
            }
            m.put(i, baris);
        }
        hak.tautan().forEach(x -> m.get(x.izin()).put(x.peran(), x.diMenu() ? Nilai.MENU : Nilai.BOLEH));
        return m;
    }

    /**
     * Saves the values of one role that differ from {@code semula}, the values the page showed. All
     * or nothing: a value somebody else changed meanwhile refuses the whole form.
     */
    public int simpan(Peran peran, Map<Izin, Nilai> semula, Map<Izin, Nilai> baru) {
        return transaksi.execute(s -> {
            if (!hak.boleh(Pelaku.wajib(), Izin.KELOLA_PERAN)) {
                throw new PerubahanDitolak("bukan_admin_sistem", "Izin peran diubah oleh administrator sistem.");
            }
            // Two administrators who each take a permission from another role must not leave it with none.
            db.sql("lock table peran_izin in share row exclusive mode").update();
            Map<Izin, Map<Peran, Nilai>> kini = matriks();
            List<Izin> berubah = baru.keySet().stream().filter(i -> baru.get(i) != semula.get(i)).sorted().toList();
            for (Izin i : berubah) {
                Nilai lama = kini.get(i).get(peran);
                if (lama != semula.get(i)) {
                    throw new PerubahanDitolak("izin_berubah", "Izin %s untuk %s sudah diubah orang lain menjadi \"%s\". Periksa nilainya di halaman ini, lalu simpan lagi."
                        .formatted(i.nama(), peran.nama(), lama.nama()));
                }
                ubah(peran, i, lama, baru.get(i), kini.get(i));
            }
            return berubah.size();
        });
    }

    private void ubah(Peran peran, Izin i, Nilai lama, Nilai baru, Map<Peran, Nilai> baris) {
        if (baru == Nilai.MENU && i.alamat() == null) {
            throw new PerubahanDitolak("izin_tanpa_halaman", "Izin " + i.nama() + " tidak memiliki halaman untuk menu.");
        }
        if (baru == Nilai.TIDAK && peran == Peran.ADMIN_SISTEM && PemeriksaIzin.TETAP_ADMIN_SISTEM.contains(i)) {
            throw new PerubahanDitolak("izin_tetap", "Izin " + i.nama() + " tidak dapat diambil dari administrator sistem.");
        }
        if (baru == Nilai.TIDAK && baris.entrySet().stream().allMatch(x -> x.getKey() == peran || x.getValue() == Nilai.TIDAK)) {
            throw new PerubahanDitolak("izin_peran_terakhir", "Izin " + i.nama() + " hanya dimiliki " + peran.nama()
                + ". Pilih \"boleh\" agar entrinya hilang dari menu, atau beri izin itu kepada peran lain terlebih dahulu.");
        }
        if (baru == Nilai.TIDAK) {
            db.sql("delete from peran_izin where peran = ? and izin = ?").params(peran.kode(), i.name()).update();
        } else if (lama == Nilai.TIDAK) {
            db.sql("insert into peran_izin (peran, izin, di_menu) values (?, ?, ?)").params(peran.kode(), i.name(), baru == Nilai.MENU)
                .update();
        } else {
            db.sql("update peran_izin set di_menu = ? where peran = ? and izin = ?").params(baru == Nilai.MENU, peran.kode(), i.name())
                .update();
        }
        jejak.catat("ubah_izin_peran", Peran.ADMIN_SISTEM, "peran_izin", null,
            "%s, izin %s: %s menjadi %s".formatted(peran.nama(), i.nama(), lama.nama(), baru.nama()));
    }
}
