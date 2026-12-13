package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.JamUji;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Enacts a change set the way the application does: on the approval route it is submitted by the
 * current actor and each step is approved by whoever exercises its position today, or recorded on
 * behalf of an external holder by the submitter. For tests about what a change does, not about
 * who approves it; the approval scenarios drive the steps themselves.
 */
public final class PersetujuanUji {

    private final JdbcClient db;
    private final LayananPerubahan perubahan;
    private final LayananPersetujuan persetujuan;

    public PersetujuanUji(JdbcClient db, LayananPerubahan perubahan, LayananPersetujuan persetujuan) {
        this.db = db;
        this.perubahan = perubahan;
        this.persetujuan = persetujuan;
    }

    /** Drafts, submits, and approves every step; a refusal surfaces as {@link PerubahanDitolak}. */
    public UUID berlakukan(Perubahan p, List<ItemPerubahan> item) {
        if (!p.rute().equals("persetujuan")) {
            return perubahan.berlakukanLangsung(p, item);
        }
        UUID id = perubahan.buatDraf(p);
        try {
            item.forEach(i -> perubahan.tambahItem(id, i));
            setujuiSemua(id);
        } catch (RuntimeException e) {
            if (List.of("draf", "diajukan", "dalam_persetujuan").contains(perubahan.status(id))) {
                hapus(id);
            }
            throw e;
        }
        return id;
    }

    /** Submits a draft and approves every step. */
    public void setujuiSemua(UUID id) {
        UUID pengaju = Pelaku.wajib();
        persetujuan.ajukan(id);
        while (List.of("diajukan", "dalam_persetujuan").contains(perubahan.status(id))) {
            LayananPersetujuan.LangkahTercatat l = persetujuan.langkah(id).stream()
                .filter(x -> x.keputusan() == null).findFirst().orElseThrow();
            putuskan(id, l, pengaju);
        }
    }

    private void putuskan(UUID id, LayananPersetujuan.LangkahTercatat l, UUID pengaju) {
        record Pelaksana(UUID orangId, String jenis, String nama, String email) {}
        Pelaksana x = db.sql("""
                select o.id as orang_id, o.jenis, o.nama, o.email
                from pelaksana_jabatan(?, ?) p join orang o on o.id = p.orang_id
                order by case p.status when 'plh' then 0 when 'definitif' then 1 else 2 end limit 1""")
            .params(l.jabatanId(), LocalDate.now(JamUji.JAM))
            .query(Pelaksana.class).single();
        String rujukan = l.peran().equals("pertimbangan") || x.jenis().equals("eksternal") ? "Dokumen uji" : null;
        if (x.jenis().equals("eksternal")) {
            Set<Peran> peran = Set.of(Peran.ADMIN_ORGANISASI, Peran.ADMIN_SISTEM);
            Pengguna admin = new Pengguna(pengaju, null, "Administrator instalasi", null, peran, izin(Peran.ADMIN_ORGANISASI, Peran.ADMIN_SISTEM));
            persetujuan.putuskan(id, "setuju", null, rujukan, admin);
            return;
        }
        UUID akun = akun(x.orangId());
        Pengguna p = new Pengguna(akun, x.orangId(), x.nama(), x.email(), Set.of(), Set.of());
        Pelaku.sebagai(akun, () -> {
            persetujuan.putuskan(id, "setuju", null, rujukan, p);
            return null;
        });
    }

    /** The person's account, created as if they had signed in once. */
    public UUID akun(UUID orang) {
        Optional<UUID> ada = db.sql("select id from akun where orang_id = ?").param(orang).query(UUID.class).optional();
        if (ada.isPresent()) {
            return ada.get();
        }
        UUID id = Uuid7.baru();
        db.sql("insert into akun (id, subjek, orang_id, instalasi, dibuat_pada) values (?, ?, ?, false, now())")
            .params(id, "uji-" + orang, orang).update();
        return id;
    }

    /** What the roles may do, from the table the application reads. */
    private Set<Izin> izin(Peran... peran) {
        if (peran.length == 0) {
            return Set.of();
        }
        return db.sql("select distinct izin from peran_izin where peran in (:p)")
            .param("p", java.util.Arrays.stream(peran).map(Peran::kode).toList())
            .query(String.class).list().stream().map(Izin::valueOf).collect(java.util.stream.Collectors.toSet());
    }

    /** The person as signed in, with the roles given. */
    public Pengguna pengguna(UUID orang, Peran... peran) {
        return new Pengguna(akun(orang), orang, "Pengguna uji", null, Set.of(peran), izin(peran));
    }

    /**
     * A change set refused on the way is removed with its steps, as the direct enactment it
     * replaces left nothing behind; its audit entries stay, since the trail cannot be edited.
     */
    private void hapus(UUID id) {
        db.sql("delete from pemberitahuan where perubahan_id = ?").param(id).update();
        db.sql("delete from langkah_persetujuan where perubahan_id = ?").param(id).update();
        db.sql("delete from item_perubahan where perubahan_id = ?").param(id).update();
        db.sql("delete from perubahan where id = ?").param(id).update();
    }
}
