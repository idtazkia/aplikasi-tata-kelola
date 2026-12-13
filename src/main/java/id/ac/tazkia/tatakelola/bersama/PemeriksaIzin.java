package id.ac.tazkia.tatakelola.bersama;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Compares {@code peran_izin} with the enums when the application starts (UI-09a): a link the code
 * does not know, or a permission nobody can have, stops it with the names.
 */
@Component
public class PemeriksaIzin implements InitializingBean {

    /** Without these the system administrator could not undo a mistake (UI-07). */
    public static final Set<Izin> TETAP_ADMIN_SISTEM = Set.of(Izin.KELOLA_AKSES, Izin.KELOLA_PERAN);

    private record Baris(String peran, String izin, boolean diMenu) {
    }

    private final JdbcClient db;

    PemeriksaIzin(JdbcClient db) {
        this.db = db;
    }

    @Override
    public void afterPropertiesSet() {
        List<String> salah = periksa();
        if (!salah.isEmpty()) {
            throw new IllegalStateException("Tabel peran_izin tidak cocok dengan kode: " + String.join("; ", salah));
        }
    }

    public List<String> periksa() {
        Set<String> peran = new HashSet<>(Arrays.stream(Peran.values()).map(Peran::kode).toList());
        Set<String> izin = new HashSet<>(Arrays.stream(Izin.values()).map(Izin::name).toList());
        List<String> salah = new ArrayList<>();
        List<Baris> baris = db.sql("select peran, izin, di_menu from peran_izin order by izin, peran").query(Baris.class).list();
        Set<String> terpakai = new HashSet<>();
        for (Baris b : baris) {
            if (!peran.contains(b.peran())) {
                salah.add("peran " + b.peran() + " tidak dikenal");
            }
            if (!izin.contains(b.izin())) {
                salah.add("izin " + b.izin() + " tidak dikenal");
            } else if (b.diMenu() && Izin.valueOf(b.izin()).alamat() == null) {
                salah.add("izin " + b.izin() + " tidak punya halaman, tetapi dipasang di menu " + b.peran());
            }
            terpakai.add(b.izin());
        }
        for (Izin i : Izin.values()) {
            if (!terpakai.contains(i.name())) {
                salah.add("izin " + i + " tidak dimiliki peran mana pun");
            }
        }
        for (Izin i : TETAP_ADMIN_SISTEM) {
            if (baris.stream().noneMatch(b -> b.izin().equals(i.name()) && b.peran().equals(Peran.ADMIN_SISTEM.kode()))) {
                salah.add("izin " + i + " harus dimiliki " + Peran.ADMIN_SISTEM.kode());
            }
        }
        return salah;
    }
}
