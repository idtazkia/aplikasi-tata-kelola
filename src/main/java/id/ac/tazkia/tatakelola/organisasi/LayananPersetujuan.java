package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Izin;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Approval of change sets on the approval route (ORG-25a to ORG-25f; design, section 4): submit,
 * decide each step, withdraw. Routes are read on the submission date and written as the steps of
 * a round; the final approval enacts the change set in the same transaction.
 */
@Service
public class LayananPersetujuan {

    /** A step of a route, before or after submission. */
    public record Langkah(int urutan, String peran, UUID jabatanId, String jabatan) {}

    /**
     * A step of the current or an earlier round, with its decision. {@code sebagai}: the capacity,
     * such as "Plh. Ketua"; null while pending.
     */
    public record LangkahTercatat(int putaran, int urutan, String peran, UUID jabatanId, String jabatan,
                                  String keputusan, String pelaku, String sebagai, boolean atasNama,
                                  String catatan, String rujukan, OffsetDateTime waktu) {}

    /** A change set awaiting a step the user can take. */
    public record Tugas(UUID perubahanId, String judul, LocalDate tanggalBerlaku, String presisiTanggal,
                        String peran, String jabatan, boolean atasNama) {}

    /** Who may act on a pending step: the holding they act through, and whether on someone's behalf. */
    private record Pelaksana(UUID pemegangJabatanId, String sebutan, boolean atasNama) {}

    private final JdbcClient db;
    private final LayananPerubahan perubahan;
    private final TransactionTemplate transaksi;
    private final Jejak jejak;
    private final Pemberitahuan pemberitahuan;
    private final Clock jam;

    LayananPersetujuan(JdbcClient db, LayananPerubahan perubahan, PlatformTransactionManager tm, Jejak jejak,
                       Pemberitahuan pemberitahuan, Clock jam) {
        this.db = db;
        this.perubahan = perubahan;
        this.transaksi = new TransactionTemplate(tm);
        this.jejak = jejak;
        this.pemberitahuan = pemberitahuan;
        this.jam = jam;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    /**
     * The route the change set would follow if submitted on {@code tanggal}: the union of its
     * items' routes, proposers first, then the Senate, then the deciders (ORG-25b). Refused with
     * {@code rute_tidak_ada} when an item kind has no route on that date.
     */
    public List<Langkah> rute(UUID id, LocalDate tanggal) {
        Set<UUID> usul = new LinkedHashSet<>();
        Set<UUID> pertimbangan = new LinkedHashSet<>();
        Set<UUID> putusan = new LinkedHashSet<>();
        for (ItemPerubahan item : perubahan.item(id)) {
            String jenis = jenis(item);
            UUID sasaran = jabatanSasaran(item);
            record Rute(UUID usul, UUID pertimbangan, UUID putusan) {}
            Rute r = db.sql("""
                    select usul, pertimbangan, putusan from rute_persetujuan
                    where jenis_item = ? and berlaku @> ?::date
                      and (jabatan_sasaran is null or jabatan_sasaran = ?)
                    order by jabatan_sasaran nulls last limit 1""")
                .params(jenis, tanggal, sasaran).query(Rute.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("rute_tidak_ada",
                    "tidak ada rute persetujuan untuk butir " + jenis + " pada " + tanggal));
            usul.add(r.usul());
            if (r.pertimbangan() != null) {
                pertimbangan.add(r.pertimbangan());
            }
            putusan.add(r.putusan());
        }
        List<Langkah> hasil = new ArrayList<>();
        tambah(hasil, "usul", usul, tanggal);
        tambah(hasil, "pertimbangan", pertimbangan, tanggal);
        tambah(hasil, "putusan", putusan, tanggal);
        return hasil;
    }

    /** The route if submitted today. */
    public List<Langkah> ruteHariIni(UUID id) {
        return rute(id, hariIni());
    }

    private void tambah(List<Langkah> hasil, String peran, Set<UUID> jabatan, LocalDate tanggal) {
        for (UUID j : jabatan) {
            hasil.add(new Langkah(hasil.size() + 1, peran, j, namaJabatan(j, tanggal)));
        }
    }

    private String namaJabatan(UUID jabatan, LocalDate tanggal) {
        return db.sql("select nama from jabatan_nama where jabatan_id = ? and berlaku @> ?::date")
            .params(jabatan, tanggal).query(String.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("jabatan_tidak_berlaku",
                "jabatan " + jabatan + " tidak berlaku pada " + tanggal));
    }

    /** The item kind's code, as stored in routes and in {@code item_perubahan.jenis}: its Jackson type name. */
    static String jenis(ItemPerubahan item) {
        return JENIS.get(item.getClass());
    }

    private static final java.util.Map<Class<?>, String> JENIS = java.util.Arrays
        .stream(ItemPerubahan.class.getAnnotation(JsonSubTypes.class).value())
        .collect(java.util.stream.Collectors.toMap(JsonSubTypes.Type::value, JsonSubTypes.Type::name));

    /** The position an item is about, for routes that name one (a KPS appointment goes to the Senate). */
    static UUID jabatanSasaran(ItemPerubahan item) {
        return switch (item) {
            case ItemPerubahan.GantiNamaJabatan i -> i.jabatan();
            case ItemPerubahan.PindahJabatan i -> i.jabatan();
            case ItemPerubahan.UbahGarisLapor i -> i.jabatan();
            case ItemPerubahan.HapusJabatan i -> i.jabatan();
            case ItemPerubahan.TetapkanKodeTawqi i -> i.jabatan();
            case ItemPerubahan.TetapkanUrutanPlh i -> i.jabatan();
            case ItemPerubahan.Angkat i -> i.jabatan();
            case ItemPerubahan.Akhiri i -> i.jabatan();
            case ItemPerubahan.CatatKetidakhadiran i -> i.jabatan();
            default -> null;
        };
    }

    /**
     * Submits a draft on the approval route: the change set must pass every rule now, and every
     * item needs a route. Writes the steps of the next round and notifies the first step's
     * persons.
     */
    public void ajukan(UUID id) {
        jalankan(() -> {
            Perubahan p = perubahan.baca(id);
            String status = perubahan.status(id);
            if (!status.equals("draf")) {
                throw new PerubahanDitolak("perubahan_bukan_draf", "perubahan " + id + " berstatus " + status);
            }
            if (!p.rute().equals("persetujuan")) {
                throw new PerubahanDitolak("rute_tanpa_persetujuan", "rute " + p.rute() + " tidak melalui persetujuan");
            }
            if (perubahan.item(id).isEmpty()) {
                throw new PerubahanDitolak("perubahan_kosong", "perubahan " + id + " belum memiliki butir");
            }
            LayananPerubahan.Simulasi<Boolean> uji = perubahan.simulasikan(id, x -> true);
            if (!uji.diterima()) {
                throw uji.ditolak();
            }
            List<Langkah> langkah = rute(id, hariIni());
            int putaran = db.sql("select putaran from perubahan where id = ?").param(id).query(Integer.class).single() + 1;
            for (Langkah l : langkah) {
                db.sql("""
                        insert into langkah_persetujuan (id, perubahan_id, putaran, urutan, peran, jabatan_id)
                        values (?, ?, ?, ?, ?, ?)""")
                    .params(Uuid7.baru(), id, putaran, l.urutan(), l.peran(), l.jabatanId()).update();
            }
            db.sql("update perubahan set " + Pelaku.UBAH + """
                    , status = 'diajukan', putaran = ?, diajukan_oleh = ?, diajukan_pada = ?
                    where id = ?""")
                .params(putaran, Pelaku.wajib(), OffsetDateTime.now(jam), id).update();
            jejak.catat("ajukan", Peran.ADMIN_ORGANISASI, "perubahan", id,
                "Mengajukan " + p.judul() + " (putaran " + putaran + ")");
            beritahuLangkah(id, p.judul(), langkah.getFirst());
        });
    }

    /**
     * Decides the pending step as the signed-in user (ORG-25c, ORG-25d): {@code keputusan} setuju,
     * kembalikan, or tolak. Approving the last step enacts the change set.
     */
    public void putuskan(UUID id, String keputusan, String catatan, String rujukan, Pengguna pengguna) {
        jalankan(() -> {
            Perubahan p = perubahan.baca(id);
            String status = perubahan.status(id);
            if (!status.equals("diajukan") && !status.equals("dalam_persetujuan")) {
                throw new PerubahanDitolak("perubahan_tidak_dalam_persetujuan", "perubahan " + id + " berstatus " + status);
            }
            LangkahTertunda l = tertunda(id).orElseThrow();
            if (langkahTandaTangan(id, l)) {
                throw new PerubahanDitolak("langkah_lewat_tanda_tangan",
                    "langkah " + l.jabatan() + " diputuskan dengan menandatangani keputusannya di Tawqi");
            }
            Pelaksana pelaksana = pelaksana(l, pengguna).orElseThrow(() -> new PerubahanDitolak("bukan_giliran",
                pengguna.nama() + " tidak menjalankan jabatan " + l.jabatan() + " pada " + hariIni()));
            UUID pengaju = db.sql("select diajukan_oleh from perubahan where id = ?").param(id).query(UUID.class).single();
            if (!pelaksana.atasNama() && pengaju.equals(pengguna.akunId())) {
                throw new PerubahanDitolak("pengaju_tidak_memutuskan", "pengaju tidak dapat memutuskan langkah perubahannya");
            }
            db.sql("update langkah_persetujuan set " + Pelaku.UBAH + """
                    , keputusan = ?, lewat_tanda_tangan = false, akun_id = ?, pemegang_jabatan_id = ?, atas_nama = ?, catatan = ?, rujukan = ?, waktu = ?
                    where id = ?""")
                .params(keputusan, pengguna.akunId(), pelaksana.pemegangJabatanId(), pelaksana.atasNama(),
                    kosongJadiNull(catatan), kosongJadiNull(rujukan), OffsetDateTime.now(jam), l.id())
                .update();
            String sebagai = pelaksana.atasNama() ? "atas nama " + pelaksana.sebutan() : "sebagai " + pelaksana.sebutan();
            jejak.catat(AKSI.get(keputusan), pelaksana.atasNama() ? Peran.ADMIN_ORGANISASI.kode() : "jabatan", "perubahan", id,
                "%s %s %s%s".formatted(NAMA_KEPUTUSAN.get(keputusan), p.judul(), sebagai,
                    catatan == null || catatan.isBlank() ? "" : ". Catatan: " + catatan.strip()));
            UUID orangPengaju = orangDari(pengaju);
            switch (keputusan) {
                case "setuju" -> {
                    Optional<LangkahTertunda> berikut = tertunda(id);
                    if (berikut.isPresent() && langkahTandaTangan(id, berikut.get())) {
                        // The rest is the signature (design A4 of Module 4): the decree goes to Tawqi.
                        db.sql("update perubahan set " + Pelaku.UBAH + ", status = 'dalam_persetujuan' where id = ?").param(id).update();
                        beritahu(orangPengaju, "Perubahan " + p.judul()
                            + " disetujui; keputusannya siap diajukan untuk ditandatangani.", id);
                    } else if (berikut.isPresent()) {
                        db.sql("update perubahan set " + Pelaku.UBAH + ", status = 'dalam_persetujuan' where id = ?").param(id).update();
                        beritahuLangkah(id, p.judul(), new Langkah(berikut.get().urutan(), berikut.get().peran(),
                            berikut.get().jabatanId(), berikut.get().jabatan()));
                    } else if (keputusanPembawa(id) != null) {
                        db.sql("update perubahan set " + Pelaku.UBAH + ", status = 'disetujui' where id = ?").param(id).update();
                        beritahu(orangPengaju, "Perubahan " + p.judul()
                            + " disetujui; berlaku setelah keputusannya ditandatangani.", id);
                    } else {
                        perubahan.berlakukanSetelahDisetujui(id);
                        beritahu(orangPengaju, "Perubahan " + p.judul() + " disetujui dan diberlakukan.", id);
                    }
                }
                case "kembalikan" -> {
                    db.sql("update perubahan set " + Pelaku.UBAH + ", status = 'draf' where id = ?").param(id).update();
                    beritahu(orangPengaju, "Perubahan " + p.judul() + " dikembalikan: " + catatan.strip(), id);
                }
                case "tolak" -> {
                    db.sql("update perubahan set " + Pelaku.UBAH + ", status = 'ditolak' where id = ?").param(id).update();
                    beritahu(orangPengaju, "Perubahan " + p.judul() + " ditolak: " + catatan.strip(), id);
                }
                default -> throw new PerubahanDitolak("langkah_keputusan_sah", "keputusan tidak dikenal: " + keputusan);
            }
        });
    }

    private static final java.util.Map<String, String> AKSI = java.util.Map.of(
        "setuju", "setujui", "kembalikan", "kembalikan", "tolak", "tolak");

    private static final java.util.Map<String, String> NAMA_KEPUTUSAN = java.util.Map.of(
        "setuju", "Menyetujui", "kembalikan", "Mengembalikan", "tolak", "Menolak");

    /** Whether {@link #tarik} is open to the person. */
    boolean bolehTarik(UUID id, Pengguna pengguna) {
        return db.sql("""
                select exists (select 1 from perubahan where id = ? and diajukan_oleh = ?
                               and status in ('diajukan', 'dalam_persetujuan'))""")
            .params(id, pengguna.akunId()).query(Boolean.class).single();
    }

    /** Withdraws a submitted change set; only the person who submitted it may (ORG-25a). */
    public void tarik(UUID id, Pengguna pengguna) {
        jalankan(() -> {
            Perubahan p = perubahan.baca(id);
            String status = perubahan.status(id);
            if (!status.equals("diajukan") && !status.equals("dalam_persetujuan")) {
                throw new PerubahanDitolak("perubahan_tidak_dalam_persetujuan", "perubahan " + id + " berstatus " + status);
            }
            UUID pengaju = db.sql("select diajukan_oleh from perubahan where id = ?").param(id).query(UUID.class).single();
            if (!pengaju.equals(pengguna.akunId())) {
                throw new PerubahanDitolak("hanya_pengaju_menarik", "hanya pengaju yang dapat menarik pengajuan");
            }
            db.sql("update perubahan set " + Pelaku.UBAH + ", status = 'ditarik' where id = ?").param(id).update();
            jejak.catat("tarik", Peran.ADMIN_ORGANISASI, "perubahan", id, "Menarik pengajuan " + p.judul());
        });
    }

    /**
     * Whether the change set carried by a decree is ready for its signature (Module 4, DEC-31): it
     * is approved, or only the signature step is left.
     */
    public boolean siapDitandatangani(UUID id) {
        String status = perubahan.status(id);
        if (status.equals("disetujui")) {
            return true;
        }
        if (!status.equals("diajukan") && !status.equals("dalam_persetujuan")) {
            return false;
        }
        return tertunda(id).map(l -> langkahTandaTangan(id, l)).orElse(false);
    }

    /**
     * The decree carrying the change set is signed (Module 4, design A4): completes the signature
     * step as {@code orang} exercising the position, then enacts. {@code rujukan}: Tawqi's document
     * code. Runs in the caller's transaction, as the actor on this thread.
     */
    public void putuskanLewatTandaTangan(UUID id, UUID orang, String rujukan) {
        jalankan(() -> {
            Perubahan p = perubahan.baca(id);
            String status = perubahan.status(id);
            if (status.equals("disetujui")) {
                perubahan.berlakukanSetelahDisetujui(id);
                return;
            }
            LangkahTertunda l = tertunda(id).filter(x -> langkahTandaTangan(id, x))
                .orElseThrow(() -> new PerubahanDitolak("perubahan_belum_siap_ditandatangani",
                    "perubahan " + p.judul() + " berstatus " + status));
            UUID pemegang = pemegangPelaksana(l.jabatanId(), orang);
            db.sql("update langkah_persetujuan set " + Pelaku.UBAH + """
                    , keputusan = 'setuju', lewat_tanda_tangan = true, pemegang_jabatan_id = ?, atas_nama = false,
                        rujukan = ?, waktu = ?
                    where id = ?""")
                .params(pemegang, rujukan, OffsetDateTime.now(jam), l.id()).update();
            jejak.catat("setujui", "tawqi", "perubahan", id,
                "Menyetujui " + p.judul() + " dengan menandatangani keputusan " + rujukan);
            perubahan.berlakukanSetelahDisetujui(id);
            beritahu(orangDari(db.sql("select diajukan_oleh from perubahan where id = ?").param(id).query(UUID.class).single()),
                "Perubahan " + p.judul() + " diberlakukan: keputusannya ditandatangani.", id);
        });
    }

    /**
     * The signer rejected the decree in Tawqi (Module 4, design A2): the signature step is recorded
     * as returned with the reason, and the change set goes back to draft. A change set already
     * approved by someone else stays approved; only the decree's text is redrafted.
     */
    public void kembalikanLewatTandaTangan(UUID id, UUID orang, String alasan, String rujukan) {
        jalankan(() -> {
            Perubahan p = perubahan.baca(id);
            if (perubahan.status(id).equals("disetujui")) {
                return;
            }
            LangkahTertunda l = tertunda(id).filter(x -> langkahTandaTangan(id, x))
                .orElseThrow(() -> new PerubahanDitolak("perubahan_belum_siap_ditandatangani",
                    "perubahan " + p.judul() + " berstatus " + perubahan.status(id)));
            db.sql("update langkah_persetujuan set " + Pelaku.UBAH + """
                    , keputusan = 'kembalikan', lewat_tanda_tangan = true, pemegang_jabatan_id = ?, atas_nama = false,
                        catatan = ?, rujukan = ?, waktu = ?
                    where id = ?""")
                .params(pemegangPelaksana(l.jabatanId(), orang), alasan, rujukan, OffsetDateTime.now(jam), l.id()).update();
            db.sql("update perubahan set " + Pelaku.UBAH + ", status = 'draf' where id = ?").param(id).update();
            jejak.catat("kembalikan", "tawqi", "perubahan", id,
                "Mengembalikan " + p.judul() + " dengan menolak keputusan di Tawqi. Catatan: " + alasan);
            beritahu(orangDari(db.sql("select diajukan_oleh from perubahan where id = ?").param(id).query(UUID.class).single()),
                "Perubahan " + p.judul() + " dikembalikan: keputusannya ditolak penandatangan: " + alasan, id);
        });
    }

    /** The decree carrying the change set, if any. */
    private UUID keputusanPembawa(UUID id) {
        return db.sql("select keputusan_id from perubahan where id = ?").param(id).query(UUID.class).list().getFirst();
    }

    /** The last step of the round, on the position whose signature completes it (design A4 of Module 4). */
    private boolean langkahTandaTangan(UUID id, LangkahTertunda l) {
        return db.sql("""
                select coalesce(p.jabatan_tanda_tangan = ?
                                and ? = (select max(x.urutan) from langkah_persetujuan x
                                         where x.perubahan_id = p.id and x.putaran = p.putaran), false)
                from perubahan p where p.id = ?""")
            .params(l.jabatanId(), l.urutan(), id).query(Boolean.class).single();
    }

    /** The holding through which {@code orang} exercises the position today. */
    private UUID pemegangPelaksana(UUID jabatan, UUID orang) {
        return pelaksanaJabatan(jabatan).stream().filter(x -> x.orangId().equals(orang)).findFirst()
            .map(PelaksanaJabatan::pemegangJabatanId)
            .orElseThrow(() -> new PerubahanDitolak("penandatangan_bukan_pelaksana",
                "penanda tangan tidak menjalankan jabatan itu pada " + hariIni()));
    }

    /** Every step of every round, in order. */
    public List<LangkahTercatat> langkah(UUID id) {
        return db.sql("""
                select l.putaran, l.urutan, l.peran, l.jabatan_id,
                       coalesce((select jn.nama from jabatan_nama jn
                                 where jn.jabatan_id = l.jabatan_id and jn.berlaku @> coalesce(l.waktu, now())::date),
                                (select jn.nama from jabatan_nama jn where jn.jabatan_id = l.jabatan_id
                                 order by upper(jn.berlaku) desc nulls first limit 1)) as jabatan,
                       l.keputusan,
                       (select coalesce(o.nama, 'Administrator instalasi') from akun a left join orang o on o.id = a.orang_id
                        where a.id = l.akun_id) as pelaku,
                       (select case pj.status when 'plh' then 'Plh. ' when 'plt' then 'Plt. ' else '' end || jn.nama
                        from pemegang_jabatan pj join jabatan_nama jn on jn.jabatan_id = pj.jabatan_id
                        where pj.id = l.pemegang_jabatan_id and jn.berlaku @> l.waktu::date) as sebagai,
                       coalesce(l.atas_nama, false) as atas_nama, l.catatan, l.rujukan, l.waktu
                from langkah_persetujuan l
                where l.perubahan_id = ?
                order by l.putaran desc, l.urutan""")
            .param(id).query(LangkahTercatat.class).list();
    }

    /** Change sets whose pending step the user can take today, oldest submission first. */
    public List<Tugas> tugas(Pengguna pengguna) {
        List<Tugas> hasil = new ArrayList<>();
        for (UUID id : db.sql("""
                select id from perubahan where status in ('diajukan', 'dalam_persetujuan') order by diajukan_pada""")
                .query(UUID.class).list()) {
            Optional<LangkahTertunda> l = tertunda(id);
            if (l.isEmpty() || langkahTandaTangan(id, l.get())) {
                continue;
            }
            Optional<Pelaksana> boleh = pelaksana(l.get(), pengguna);
            UUID pengaju = db.sql("select diajukan_oleh from perubahan where id = ?").param(id).query(UUID.class).single();
            if (boleh.isPresent() && (boleh.get().atasNama() || !pengaju.equals(pengguna.akunId()))) {
                Perubahan p = perubahan.baca(id);
                hasil.add(new Tugas(id, p.judul(), p.tanggalBerlaku(), p.presisiTanggal(), l.get().peran(),
                    l.get().jabatan(), boleh.get().atasNama()));
            }
        }
        return hasil;
    }

    /**
     * Whether the user may see the change set without the organization data role: they exercise
     * the position of one of its steps today, or acted on one.
     */
    public boolean terlibat(UUID id, Pengguna pengguna) {
        return db.sql("""
                select exists (
                    select 1 from langkah_persetujuan l
                    where l.perubahan_id = ?
                      and (l.akun_id = ?
                           or exists (select 1 from pelaksana_jabatan(l.jabatan_id, ?) x where x.orang_id = ?)))""")
            .params(id, pengguna.akunId(), hariIni(), pengguna.orangId()).query(Boolean.class).single();
    }

    private record LangkahTertunda(UUID id, int urutan, String peran, UUID jabatanId, String jabatan) {}

    /** The first undecided step of the current round. */
    private Optional<LangkahTertunda> tertunda(UUID id) {
        return db.sql("""
                select l.id, l.urutan, l.peran, l.jabatan_id,
                       (select jn.nama from jabatan_nama jn where jn.jabatan_id = l.jabatan_id and jn.berlaku @> ?::date) as jabatan
                from langkah_persetujuan l join perubahan p on p.id = l.perubahan_id and p.putaran = l.putaran
                where l.perubahan_id = ? and l.keputusan is null
                order by l.urutan limit 1""")
            .params(hariIni(), id).query(LangkahTertunda.class).optional();
    }

    private record PelaksanaJabatan(UUID pemegangJabatanId, UUID orangId, String status, String sebutanJabatan,
                                    String jenisOrang) {}

    private List<PelaksanaJabatan> pelaksanaJabatan(UUID jabatan) {
        return db.sql("""
                select x.pemegang_jabatan_id, x.orang_id, x.status, x.sebutan_jabatan, o.jenis as jenis_orang
                from pelaksana_jabatan(?, ?) x join orang o on o.id = x.orang_id
                order by case x.status when 'plh' then 0 when 'definitif' then 1 else 2 end""")
            .params(jabatan, hariIni()).query(PelaksanaJabatan.class).list();
    }

    /**
     * How the user may act on the step: through their own holding of its position today, or, for a
     * position whose persons exercising it cannot sign in, as organization data administrator on
     * their behalf (Q9).
     */
    private Optional<Pelaksana> pelaksana(LangkahTertunda l, Pengguna pengguna) {
        List<PelaksanaJabatan> semua = pelaksanaJabatan(l.jabatanId());
        Optional<Pelaksana> sendiri = semua.stream()
            .filter(x -> pengguna.orangId() != null && x.orangId().equals(pengguna.orangId()))
            .findFirst().map(x -> new Pelaksana(x.pemegangJabatanId(), x.sebutanJabatan(), false));
        if (sendiri.isPresent()) {
            return sendiri;
        }
        boolean tanpaAkun = !semua.isEmpty() && semua.stream().allMatch(x -> x.jenisOrang().equals("eksternal"));
        if (tanpaAkun && pengguna.boleh(Izin.KELOLA_PERUBAHAN)) {
            PelaksanaJabatan x = semua.getFirst();
            return Optional.of(new Pelaksana(x.pemegangJabatanId(), x.sebutanJabatan(), true));
        }
        return Optional.empty();
    }

    /** Notifies whoever can take the step: the persons exercising its position, or the administrators. */
    private void beritahuLangkah(UUID id, String judul, Langkah l) {
        List<PelaksanaJabatan> semua = pelaksanaJabatan(l.jabatanId());
        if (semua.isEmpty()) {
            throw new PerubahanDitolak("jabatan_tanpa_pelaksana",
                "tidak ada yang menjalankan jabatan " + l.jabatan() + " pada " + hariIni());
        }
        boolean tanpaAkun = semua.stream().allMatch(x -> x.jenisOrang().equals("eksternal"));
        String teks = "Perubahan " + judul + " menunggu " + NAMA_PERAN.get(l.peran()) + " " + l.jabatan() + ".";
        if (tanpaAkun) {
            for (UUID admin : db.sql("""
                    select orang_id from peran_orang where peran = 'admin_organisasi' and dicabut_pada is null""")
                    .query(UUID.class).list()) {
                beritahu(admin, teks + " Catat putusannya atas nama " + l.jabatan() + ".", id);
            }
        } else {
            semua.stream().map(PelaksanaJabatan::orangId).distinct().forEach(o -> beritahu(o, teks, id));
        }
    }

    private static final java.util.Map<String, String> NAMA_PERAN = java.util.Map.of(
        "usul", "usulan", "pertimbangan", "pertimbangan", "putusan", "putusan");

    /** The installation account has no person and gets no notification. */
    private void beritahu(UUID orang, String teks, UUID perubahan) {
        if (orang != null) {
            pemberitahuan.kirim(orang, teks, perubahan);
        }
    }

    /** The account's person; null for the installation account, which has none. */
    private UUID orangDari(UUID akun) {
        return db.sql("select orang_id from akun where id = ?").param(akun).query(UUID.class).list().getFirst();
    }

    private static String kosongJadiNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private void jalankan(Runnable kerja) {
        try {
            transaksi.executeWithoutResult(tx -> kerja.run());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
