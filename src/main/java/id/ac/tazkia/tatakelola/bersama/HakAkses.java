package id.ac.tazkia.tatakelola.bersama;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * The roles of an account today and what they may do (Module 13 design sections 1 to 3). Read from
 * the database on every call, so a role or permission that is withdrawn ends at once (ACC-10).
 */
@Service
public class HakAkses {

    /** One link of role and permission. */
    public record Tautan(Peran peran, Izin izin, boolean diMenu) {
    }

    private record Akun(UUID orangId, boolean instalasi) {
    }

    private final JdbcClient db;
    private final Clock jam;
    private final List<SumberPeran> sumber;

    HakAkses(JdbcClient db, Clock jam, List<SumberPeran> sumber) {
        this.db = db;
        this.jam = jam;
        this.sumber = sumber;
    }

    /** Empty for an account of another system or of an application: it acts through its own checks. */
    public Set<Peran> peran(UUID akun) {
        Akun a = db.sql("select orang_id, instalasi from akun where id = ?").param(akun).query(Akun.class).single();
        if (a.instalasi()) {
            // Design A1 of Module 2: it acts until an employee holds the system administrator role.
            return Collections.unmodifiableSet(EnumSet.of(Peran.PEGAWAI, Peran.ADMIN_ORGANISASI, Peran.ADMIN_SISTEM));
        }
        Set<Peran> peran = EnumSet.noneOf(Peran.class);
        if (a.orangId() != null) {
            peran.add(Peran.PEGAWAI);
            LocalDate t = LocalDate.now(jam);
            sumber.forEach(s -> peran.addAll(s.peran(a.orangId(), t)));
        }
        return Collections.unmodifiableSet(peran);
    }

    public boolean boleh(UUID akun, Izin izin) {
        return izin(peran(akun)).contains(izin);
    }

    /**
     * The role through which the account has the permission, as the audit trail records it; empty
     * without the permission. Of several, the one declared last in {@link Peran}: the administrator
     * before a function, a function before a position.
     */
    public Optional<Peran> kapasitas(UUID akun, Izin izin) {
        Set<Peran> peran = peran(akun);
        return tautan().stream().filter(x -> x.izin() == izin && peran.contains(x.peran())).map(Tautan::peran)
            .max(Comparator.naturalOrder());
    }

    /** The sum of the permissions of the roles (UI-05). */
    public Set<Izin> izin(Set<Peran> peran) {
        Set<Izin> izin = EnumSet.noneOf(Izin.class);
        tautan().stream().filter(x -> peran.contains(x.peran())).forEach(x -> izin.add(x.izin()));
        return Collections.unmodifiableSet(izin);
    }

    public List<Tautan> tautan() {
        return db.sql("select peran, izin, di_menu from peran_izin")
            .query((rs, i) -> new Tautan(Peran.dari(rs.getString(1)), Izin.valueOf(rs.getString(2)), rs.getBoolean(3))).list();
    }

    /** Menu entries of the roles by group, in the order of {@link Izin}. Groups without entries are absent. */
    public Map<Izin.GrupMenu, List<Izin>> menu(Set<Peran> peran) {
        List<Tautan> semua = tautan();
        Set<Peran> penyumbang = EnumSet.noneOf(Peran.class);
        penyumbang.addAll(peran);
        if (peran.contains(Peran.KETUA)) {
            // The Ketua is a recorder through the position; its entries are not their work (D1).
            penyumbang.remove(Peran.PEREKAM);
        }
        Set<Izin> izin = EnumSet.noneOf(Izin.class);
        semua.stream().filter(x -> x.diMenu() && penyumbang.contains(x.peran())).forEach(x -> izin.add(x.izin()));
        if (peran.contains(Peran.ADMIN_ORGANISASI)) {
            Set<Izin> admin = izin(Set.of(Peran.ADMIN_ORGANISASI));
            for (Peran fungsi : List.of(Peran.PENJAMINAN_MUTU, Peran.PERENCANAAN)) {
                if (!adaPembawa(fungsi)) {
                    // Reserve rights show while nobody does the work (D3).
                    semua.stream().filter(x -> x.diMenu() && x.peran() == fungsi && admin.contains(x.izin()))
                        .forEach(x -> izin.add(x.izin()));
                }
            }
        }
        Map<Izin.GrupMenu, List<Izin>> menu = new EnumMap<>(Izin.GrupMenu.class);
        izin.forEach(i -> menu.computeIfAbsent(i.grup(), g -> new ArrayList<>()).add(i));
        return menu;
    }

    private boolean adaPembawa(Peran fungsi) {
        LocalDate t = LocalDate.now(jam);
        return db.sql("""
                select exists (select 1 from unit u join jenis_unit ju on ju.id = u.jenis_unit_id
                               cross join lateral pembawa_fungsi(?, u.id, ?) f
                               where ju.kode = 'institusi' and u.berlaku @> ?::date)""")
            .params(fungsi.kode(), t, t).query(Boolean.class).single();
    }
}
