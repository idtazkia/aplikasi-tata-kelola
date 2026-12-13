package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Halaman;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Pola;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Change sets (ORG-21 to ORG-25): drafted, previewed, enacted. A change set on the approval route
 * is enacted by its final approval ({@link LayananPersetujuan}); the record-only and import routes
 * are enacted here by the administrator.
 *
 * <p>A draft never touches the fact tables (ORG-22). Preview and enactment run the same code:
 * apply the items, then check every rule ({@link AturanOrganisasi}). Preview rolls back; enactment
 * commits.
 */
@Service
public class LayananPerubahan {

    /** Structure on the day before and on the effective date, or the rule that refuses the change set. */
    public record Pratinjau(List<KueriOrganisasi.UnitStruktur> sebelum, List<KueriOrganisasi.UnitStruktur> sesudah,
                            PerubahanDitolak ditolak) {

        public boolean diterima() {
            return ditolak == null;
        }

        /** Units whose existence, name, code or parent differ between the two dates (ORG-23). */
        public List<UUID> berbeda() {
            Map<UUID, KueriOrganisasi.UnitStruktur> a = sebelum.stream()
                .collect(Collectors.toMap(KueriOrganisasi.UnitStruktur::unitId, Function.identity()));
            Map<UUID, KueriOrganisasi.UnitStruktur> b = sesudah.stream()
                .collect(Collectors.toMap(KueriOrganisasi.UnitStruktur::unitId, Function.identity()));
            return java.util.stream.Stream.concat(a.keySet().stream(), b.keySet().stream()).distinct()
                .filter(id -> !Objects.equals(a.get(id), b.get(id)))
                .toList();
        }
    }

    private final JdbcClient db;
    private final PenerapanItem penerapan;
    private final AturanOrganisasi aturan;
    private final KueriOrganisasi kueri;
    private final TransactionTemplate transaksi;
    /** Preview runs alone, so its rollback never touches a caller's transaction. */
    private final TransactionTemplate transaksiTerpisah;
    private final JsonMapper json;
    private final Clock jam;
    private final Jejak jejak;
    private final List<PengamatOrganisasi> pengamat;

    LayananPerubahan(JdbcClient db, PenerapanItem penerapan, AturanOrganisasi aturan, KueriOrganisasi kueri,
                     PlatformTransactionManager tm, JsonMapper json, Clock jam, Jejak jejak,
                     List<PengamatOrganisasi> pengamat) {
        this.pengamat = pengamat;
        this.jejak = jejak;
        this.db = db;
        this.penerapan = penerapan;
        this.aturan = aturan;
        this.kueri = kueri;
        this.transaksi = new TransactionTemplate(tm);
        this.transaksiTerpisah = new TransactionTemplate(tm);
        this.transaksiTerpisah.setPropagationBehavior(TransactionTemplate.PROPAGATION_REQUIRES_NEW);
        this.json = json;
        this.jam = jam;
    }

    /** Creates a draft. {@code p.id()} null: a new id is assigned. */
    public UUID buatDraf(Perubahan p) {
        UUID id = p.id() == null ? Uuid7.baru() : p.id();
        jalankan(() -> db.sql("""
                insert into perubahan (id, judul, tanggal_berlaku, presisi_tanggal, jenis_dasar, keterangan_dasar, rute, status, putaran)
                values (?, ?, ?, ?, ?, ?, ?, 'draf', 0)""")
            .params(id, p.judul(), p.tanggalBerlaku(), p.presisiTanggal(), p.jenisDasar(), p.keteranganDasar(), p.rute())
            .update());
        return id;
    }

    public void tambahItem(UUID perubahan, ItemPerubahan item) {
        jalankan(() -> {
            wajibDraf(perubahan);
            String isi = json.writerFor(ItemPerubahan.class).writeValueAsString(item);
            db.sql("""
                    insert into item_perubahan (id, perubahan_id, urutan, jenis, isi)
                    values (?, ?, (select coalesce(max(urutan), 0) + 1 from item_perubahan where perubahan_id = ?), ?, ?::jsonb)""")
                .params(Uuid7.baru(), perubahan, perubahan, json.readTree(isi).get("jenis").asString(), isi)
                .update();
        });
    }

    public List<ItemPerubahan> item(UUID perubahan) {
        return db.sql("select isi::text from item_perubahan where perubahan_id = ? order by urutan")
            .param(perubahan).query(String.class).list().stream()
            .map(s -> json.readValue(s, ItemPerubahan.class))
            .toList();
    }

    /** Applies the draft in a transaction that is always rolled back (ORG-23, ORG-24). */
    public Pratinjau pratinjau(UUID perubahan) {
        Perubahan p = baca(perubahan);
        List<KueriOrganisasi.UnitStruktur> sebelum = kueri.struktur(p.tanggalBerlaku().minusDays(1));
        Simulasi<List<KueriOrganisasi.UnitStruktur>> s = simulasikan(perubahan, x -> kueri.struktur(x.tanggalBerlaku()));
        return new Pratinjau(sebelum, s.diterima() ? s.hasil() : List.of(), s.ditolak());
    }

    /** What a question would answer if the draft were enacted, or the rule that refuses the draft. */
    public record Simulasi<T>(T hasil, PerubahanDitolak ditolak) {

        public boolean diterima() {
            return ditolak == null;
        }
    }

    /**
     * Applies the draft's items, checks every rule, asks {@code pertanyaan}, and rolls back. Runs in
     * its own transaction, so the rollback never touches a caller's. A refused draft answers no
     * question: the result carries only the refusal.
     */
    public <T> Simulasi<T> simulasikan(UUID perubahan, Function<Perubahan, T> pertanyaan) {
        return transaksiTerpisah.execute(tx -> {
            tx.setRollbackOnly();
            Perubahan p = baca(perubahan);
            try {
                penerapan.terapkan(p, item(perubahan));
                aturan.periksa();
            } catch (PerubahanDitolak e) {
                return new Simulasi<T>(null, e);
            } catch (DataAccessException e) {
                return new Simulasi<T>(null, PerubahanDitolak.dari(e));
            }
            return new Simulasi<>(pertanyaan.apply(p), null);
        });
    }

    /** One line of the change set list. */
    public record Ringkasan(UUID id, String judul, java.time.LocalDate tanggalBerlaku, String presisiTanggal,
                            String jenisDasar, String rute, String status, int jumlahItem) {}

    /** Change sets, latest effective date first. */
    public List<Ringkasan> daftar() {
        return db.sql("""
                select p.id, p.judul, p.tanggal_berlaku, p.presisi_tanggal, p.jenis_dasar, p.rute, p.status,
                       (select count(*) from item_perubahan i where i.perubahan_id = p.id) as jumlah_item
                from perubahan p
                order by p.tanggal_berlaku desc, p.id desc""")
            .query(Ringkasan.class).list();
    }

    /** Change sets by part of their title or basis, status, and kind of basis; a null filter is not applied. */
    public Halaman<Ringkasan> cari(String teks, String status, String dasar, Integer hal) {
        Map<String, Object> p = new HashMap<>();
        StringBuilder q = new StringBuilder("""
                select p.id, p.judul, p.tanggal_berlaku, p.presisi_tanggal, p.jenis_dasar, p.rute, p.status,
                       (select count(*) from item_perubahan i where i.perubahan_id = p.id) as jumlah_item
                from perubahan p where true""");
        if (teks != null && !teks.isBlank()) {
            q.append(" and p.judul || ' ' || p.keterangan_dasar ilike :teks");
            p.put("teks", Pola.memuat(teks));
        }
        if (status != null && !status.isBlank()) {
            q.append(" and p.status = :status");
            p.put("status", status);
        }
        if (dasar != null && !dasar.isBlank()) {
            q.append(" and p.jenis_dasar = :dasar");
            p.put("dasar", dasar);
        }
        return Halaman.ambil(db, q.append(" order by p.tanggal_berlaku desc, p.id desc").toString(), p, Ringkasan.class, hal);
    }

    /** The order numbers of the items, in the order of {@link #item}; removing one leaves a gap. */
    List<Integer> urutanItem(UUID perubahan) {
        return db.sql("select urutan from item_perubahan where perubahan_id = ? order by urutan").param(perubahan)
            .query(Integer.class).list();
    }

    public String status(UUID id) {
        return db.sql("select status from perubahan where id = ?").param(id).query(String.class).optional()
            .orElseThrow(() -> new PerubahanTidakAda(id));
    }

    /** Removes one item of a draft; the items after it keep their order. */
    public void hapusItem(UUID perubahan, int urutan) {
        jalankan(() -> {
            wajibDraf(perubahan);
            db.sql("delete from item_perubahan where perubahan_id = ? and urutan = ?").params(perubahan, urutan).update();
        });
    }

    /** Withdraws a draft. It stays listed, with its items, as a record of what was proposed. */
    public void tarik(UUID perubahan) {
        jalankan(() -> {
            wajibDraf(perubahan);
            db.sql("update perubahan set " + Pelaku.UBAH + ", status = 'ditarik' where id = ?").param(perubahan).update();
            jejak.catat("tarik", Peran.ADMIN_ORGANISASI, "perubahan", perubahan, "Menarik draf " + baca(perubahan).judul());
        });
    }

    private void wajibDraf(UUID perubahan) {
        String status = status(perubahan);
        if (!status.equals("draf")) {
            throw new PerubahanDitolak("perubahan_bukan_draf", "perubahan " + perubahan + " berstatus " + status);
        }
    }

    /** A change set id that does not exist. */
    public static class PerubahanTidakAda extends RuntimeException {

        PerubahanTidakAda(UUID id) {
            super("perubahan " + id + " tidak ada");
        }
    }

    /**
     * Enacts a draft on the record-only or import route (ORG-25g, ORG-25h): every item, or none
     * (ORG-25). The approval route is enacted only by its final approval.
     */
    public void berlakukan(UUID perubahan) {
        jalankan(() -> {
            Perubahan p = baca(perubahan);
            wajibDraf(perubahan);
            if (p.rute().equals("persetujuan")) {
                throw new PerubahanDitolak("perlu_persetujuan", "perubahan " + perubahan + " harus disetujui lebih dahulu");
            }
            List<ItemPerubahan> item = item(perubahan);
            if (p.rute().equals("catat_saja")) {
                periksaCatatSaja(p, item);
            }
            terapkan(p, item);
        });
    }

    /**
     * Attaches a draft change set to the decree that will carry it (Module 4, design section 4):
     * the decree becomes its basis, and the signature of {@code jabatanTandaTangan} completes the
     * route's last step when that step is on that position. Null detaches it.
     */
    public void tautkanKeputusan(UUID perubahan, UUID keputusan, UUID jabatanTandaTangan, String keteranganDasar) {
        String status = status(perubahan);
        if (!status.equals("draf")) {
            throw new PerubahanDitolak("perubahan_bukan_draf", "perubahan " + perubahan + " berstatus " + status);
        }
        if (keputusan == null) {
            db.sql("update perubahan set " + Pelaku.UBAH + ", keputusan_id = null, jabatan_tanda_tangan = null where id = ?")
                .param(perubahan).update();
            return;
        }
        db.sql("update perubahan set " + Pelaku.UBAH + """
                , keputusan_id = ?, jabatan_tanda_tangan = ?, jenis_dasar = 'sk', keterangan_dasar = ?
                where id = ?""")
            .params(keputusan, jabatanTandaTangan, keteranganDasar, perubahan).update();
    }

    /** Links an enacted or imported change set to the decree it cites as text (Module 4, DEC-41). */
    public void tautkanDasar(UUID perubahan, UUID keputusan) {
        db.sql("update perubahan set " + Pelaku.UBAH + ", keputusan_id = ? where id = ?").params(keputusan, perubahan).update();
    }

    /** Enacts a change set whose last step was just approved, inside the approval's transaction. */
    void berlakukanSetelahDisetujui(UUID perubahan) {
        Perubahan p = baca(perubahan);
        terapkan(p, item(perubahan));
    }

    private void terapkan(Perubahan p, List<ItemPerubahan> item) {
        aturan.kunci();
        penerapan.terapkan(p, item);
        aturan.periksa();
        db.sql("update perubahan set " + Pelaku.UBAH + ", status = 'diberlakukan', waktu_diberlakukan = ? where id = ?")
            .params(OffsetDateTime.now(jam), p.id()).update();
        jejak.catat("berlakukan", Peran.ADMIN_ORGANISASI, "perubahan", p.id(),
            "Memberlakukan " + p.judul() + " (rute " + p.rute() + ")");
        List<String> jenis = item.stream().map(LayananPersetujuan::jenis).distinct().toList();
        pengamat.forEach(x -> x.berubah(jenis, p.tanggalBerlaku()));
    }

    /**
     * ORG-25g: the record-only route carries only facts the institution does not decide, those of
     * the Foundation: its unit (of the root type), its positions and their holders, and persons.
     */
    private void periksaCatatSaja(Perubahan p, List<ItemPerubahan> item) {
        LocalDate d = p.tanggalBerlaku();
        Map<UUID, UUID> jabatanBaru = new java.util.HashMap<>();
        for (ItemPerubahan i : item) {
            if (i instanceof ItemPerubahan.DirikanJabatan j) {
                jabatanBaru.put(j.id(), j.unit());
            }
        }
        for (ItemPerubahan i : item) {
            boolean yayasan = switch (i) {
                case ItemPerubahan.CatatOrang x -> true;
                case ItemPerubahan.UbahGelar x -> true;
                case ItemPerubahan.DirikanUnit x -> jenisAkar(x.jenisUnit());
                case ItemPerubahan.GantiNamaUnit x -> unitAkar(x.unit());
                case ItemPerubahan.BubarkanUnit x -> unitAkar(x.unit());
                case ItemPerubahan.DirikanJabatan x -> unitAkar(x.unit());
                default -> {
                    UUID jabatan = LayananPersetujuan.jabatanSasaran(i);
                    yield jabatan != null && unitAkar(jabatanBaru.containsKey(jabatan) ? jabatanBaru.get(jabatan)
                        : unitJabatan(jabatan, d));
                }
            };
            if (!yayasan) {
                throw new PerubahanDitolak("catat_saja_bukan_yayasan",
                    "butir " + LayananPersetujuan.jenis(i) + " bukan tentang yayasan");
            }
        }
    }

    private boolean jenisAkar(String kode) {
        return db.sql("""
                select not exists (select 1 from aturan_induk a join jenis_unit j on j.id = a.jenis_unit_id where j.kode = ?)""")
            .param(kode).query(Boolean.class).single();
    }

    private boolean unitAkar(UUID unit) {
        return db.sql("""
                select not exists (select 1 from aturan_induk a join unit u on u.jenis_unit_id = a.jenis_unit_id where u.id = ?)""")
            .param(unit).query(Boolean.class).single();
    }

    private UUID unitJabatan(UUID jabatan, LocalDate d) {
        return db.sql("""
                select unit_id from jabatan_unit where jabatan_id = ?
                  and (berlaku @> ?::date or berlaku @> (?::date - 1))
                order by lower(berlaku) desc limit 1""")
            .params(jabatan, d, d).query(UUID.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("jabatan_tidak_berlaku", "jabatan " + jabatan + " tidak berlaku pada " + d));
    }

    /** Drafts, adds the items and enacts, in one transaction: all or nothing. */
    public UUID berlakukanLangsung(Perubahan p, List<ItemPerubahan> item) {
        return transaksi.execute(tx -> {
            UUID id = buatDraf(p);
            item.forEach(i -> tambahItem(id, i));
            berlakukan(id);
            return id;
        });
    }

    public Perubahan baca(UUID id) {
        return db.sql("""
                select id, judul, tanggal_berlaku, presisi_tanggal, jenis_dasar, keterangan_dasar, rute
                from perubahan where id = ?""")
            .param(id).query(Perubahan.class).optional().orElseThrow(() -> new PerubahanTidakAda(id));
    }

    /** Runs in a transaction (joining the caller's, if any) and translates the database's refusals. */
    private void jalankan(Runnable kerja) {
        try {
            transaksi.executeWithoutResult(tx -> kerja.run());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
