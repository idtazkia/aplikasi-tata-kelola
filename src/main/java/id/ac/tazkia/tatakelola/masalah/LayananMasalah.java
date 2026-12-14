package id.ac.tazkia.tatakelola.masalah;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.bersama.SumberMasalah;
import id.ac.tazkia.tatakelola.bersama.SumberMasalah.Jenis;
import id.ac.tazkia.tatakelola.bersama.SumberMasalah.Masalah;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Problems in the data and what was decided about them (docs/modules/16-discrepancies). The modules
 * find the problems ({@link SumberMasalah}); this one keeps who handles each, and the decision that
 * closes one that correct data cannot remove.
 */
@Service
public class LayananMasalah {

    /** What is stored about a problem; every field after {@code uraian} may be null. */
    public record Penanganan(UUID id, String kunci, String jenis, String judul, String uraian, UUID penanggungJawabId,
                             String penanggungJawab, LocalDate tenggat, OffsetDateTime ditutupPada, String ditutupOleh,
                             String alasan, String dokumen) {
    }

    /** {@code penanganan}: null while nobody handles it. */
    public record Baris(Masalah masalah, Penanganan penanganan) {

        public boolean ditugaskan() {
            return penanganan != null && penanganan.penanggungJawabId() != null;
        }

        public boolean ditutup() {
            return penanganan != null && penanganan.ditutupPada() != null;
        }
    }

    /** {@code ditemukan}: false once the data no longer has the problem. */
    public record Rinci(Baris baris, boolean ditemukan) {

        public boolean terbuka() {
            return ditemukan && !baris.ditutup();
        }
    }

    public record Orang(UUID id, String nama) {
    }

    private static final String PENANGANAN = """
            select p.id, p.kunci, p.jenis, p.judul, p.uraian, p.penanggung_jawab_id, o.nama as penanggung_jawab, p.tenggat,
                   p.ditutup_pada, case when p.ditutup_pada is null then null else coalesce(oo.nama, 'Administrator instalasi') end as ditutup_oleh,
                   p.alasan, p.dokumen
            from penanganan_masalah p left join orang o on o.id = p.penanggung_jawab_id
            left join akun a on a.id = p.ditutup_oleh left join orang oo on oo.id = a.orang_id
            """;

    private final List<SumberMasalah> sumber;
    private final JdbcClient db;
    private final Clock jam;
    private final Jejak jejak;
    private final Pemberitahuan pemberitahuan;

    LayananMasalah(List<SumberMasalah> sumber, JdbcClient db, Clock jam, Jejak jejak, Pemberitahuan pemberitahuan) {
        this.sumber = sumber;
        this.db = db;
        this.jam = jam;
        this.jejak = jejak;
        this.pemberitahuan = pemberitahuan;
    }

    /** Found today and not closed, by kind, then by date. */
    public List<Baris> terbuka() {
        Map<String, Penanganan> ditangani = db.sql(PENANGANAN).query(Penanganan.class).list().stream()
            .collect(Collectors.toMap(Penanganan::kunci, Function.identity()));
        return ditemukan().stream().map(m -> new Baris(m, ditangani.get(m.kunci()))).filter(b -> !b.ditutup())
            .sorted(Comparator.comparing((Baris b) -> b.masalah().jenis())
                .thenComparing(b -> b.masalah().tanggal(), Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(b -> b.masalah().judul()).thenComparing(b -> b.masalah().kunci()))
            .toList();
    }

    /** Closed by a decision, the latest first, in the words of the day it was closed. */
    public List<Baris> ditutup() {
        return db.sql(PENANGANAN + " where p.ditutup_pada is not null order by p.ditutup_pada desc, p.id").query(Penanganan.class).list()
            .stream().map(p -> new Baris(tersimpan(p), p)).toList();
    }

    private List<Masalah> ditemukan() {
        LocalDate t = LocalDate.now(jam);
        List<Masalah> semua = new ArrayList<>(sumber.stream().flatMap(s -> s.masalah(t).stream()).toList());
        semua.addAll(db.sql(PENANGANAN + " where p.jenis = ?").param(Jenis.catatan.name()).query(Penanganan.class).list().stream()
            .map(LayananMasalah::tersimpan).toList());
        return semua;
    }

    private static Masalah tersimpan(Penanganan p) {
        return new Masalah(Jenis.valueOf(p.jenis()), p.kunci(), p.judul(), p.uraian(), null, null);
    }

    /** Empty for a problem that does not exist, and for a person who neither manages nor was given it. */
    public Optional<Rinci> rinci(Pengguna p, String kunci) {
        Optional<Penanganan> ditangani = db.sql(PENANGANAN + " where p.kunci = ?").param(kunci).query(Penanganan.class).optional();
        if (!p.boleh(Izin.KELOLA_MASALAH) && !ditangani.map(x -> milik(p, x)).orElse(false)) {
            return Optional.empty();
        }
        Optional<Masalah> kini = ditemukan().stream().filter(m -> m.kunci().equals(kunci)).findFirst();
        if (kini.isPresent()) {
            return Optional.of(new Rinci(new Baris(kini.get(), ditangani.orElse(null)), true));
        }
        return ditangani.map(x -> new Rinci(new Baris(tersimpan(x), x), false));
    }

    public Optional<String> kunci(UUID id) {
        return db.sql("select kunci from penanganan_masalah where id = ?").param(id).query(String.class).optional();
    }

    private static boolean milik(Pengguna p, Penanganan x) {
        return x.penanggungJawabId() != null && x.penanggungJawabId().equals(p.orangId());
    }

    /** Open problems given to the person. */
    public List<Baris> milik(Pengguna p) {
        if (p.orangId() == null || db.sql("select count(*) from penanganan_masalah where penanggung_jawab_id = ? and ditutup_pada is null")
                .param(p.orangId()).query(Integer.class).single() == 0) {
            return List.of();
        }
        return terbuka().stream().filter(b -> b.penanganan() != null && milik(p, b.penanganan())).toList();
    }

    public List<Orang> pegawai() {
        return db.sql("select id, nama from orang where jenis = 'pegawai' order by nama").query(Orang.class).list();
    }

    /** A problem the application cannot find by itself; returns its key. */
    @Transactional
    public String catat(Pengguna p, String judul, String uraian) {
        pengelola(p);
        wajib(judul, "masalah_judul", "Isi masalahnya.");
        wajib(uraian, "masalah_uraian", "Isi penjelasannya.");
        UUID id = Uuid7.baru();
        String kunci = Jenis.catatan + ":" + id;
        simpan(id, new Masalah(Jenis.catatan, kunci, judul.strip(), uraian.strip(), null, null));
        jejak.catat("catat_masalah", Peran.ADMIN_ORGANISASI, "penanganan_masalah", id, judul.strip());
        return kunci;
    }

    @Transactional
    public void tugaskan(Pengguna p, String kunci, UUID orang, LocalDate tenggat) {
        pengelola(p);
        Masalah m = terbuka(p, kunci);
        if (tenggat == null || tenggat.isBefore(LocalDate.now(jam))) {
            throw new PerubahanDitolak("masalah_tenggat", "Isi tenggat, hari ini atau sesudahnya.");
        }
        String nama = orang == null ? null : db.sql("select nama from orang where id = ? and jenis = 'pegawai'").param(orang)
            .query(String.class).optional().orElse(null);
        wajib(nama, "masalah_penanggung", "Pilih penanggung jawabnya.");
        UUID id = simpan(Uuid7.baru(), m);
        db.sql("update penanganan_masalah set " + Pelaku.UBAH + ", penanggung_jawab_id = ?, tenggat = ? where id = ?")
            .params(orang, tenggat, id).update();
        jejak.catat("tugaskan_masalah", Peran.ADMIN_ORGANISASI, "penanganan_masalah", id, m.judul() + ", kepada " + nama + ", tenggat " + tenggat);
        if (!orang.equals(p.orangId())) {
            pemberitahuan.kirimRujukan(orang, "Masalah data ditugaskan: " + m.judul() + ".", Rujukan.dari("masalah", id));
        }
    }

    @Transactional
    public void tutup(Pengguna p, String kunci, String alasan, String dokumen) {
        Masalah m = terbuka(p, kunci);
        if (!m.jenis().dapatDitutup()) {
            throw new PerubahanDitolak("masalah_harus_diperbaiki", "Masalah ini selesai setelah datanya diperbaiki dan tidak dapat ditutup.");
        }
        wajib(alasan, "masalah_alasan", "Isi alasan atau penyelesaiannya.");
        UUID id = simpan(Uuid7.baru(), m);
        db.sql("update penanganan_masalah set " + Pelaku.UBAH + ", ditutup_pada = ?, ditutup_oleh = ?, alasan = ?, dokumen = ? where id = ?")
            .params(OffsetDateTime.now(jam), p.akunId(), alasan.strip(), dokumen == null || dokumen.isBlank() ? null : dokumen.strip(), id)
            .update();
        jejak.catat("tutup_masalah", p.boleh(Izin.KELOLA_MASALAH) ? Peran.ADMIN_ORGANISASI.kode() : "penanggung_masalah",
            "penanganan_masalah", id, m.judul() + ". Alasan: " + alasan.strip());
    }

    /** Back on the list; why it had been closed stays in the audit trail. */
    @Transactional
    public void buka(Pengguna p, String kunci, String alasan) {
        pengelola(p);
        wajib(alasan, "masalah_alasan", "Isi alasan membukanya kembali.");
        Penanganan x = db.sql(PENANGANAN + " where p.kunci = ? and p.ditutup_pada is not null for update of p").param(kunci)
            .query(Penanganan.class).optional().orElseThrow(() -> new PerubahanDitolak("masalah_tidak_ditutup", "Masalah ini tidak sedang ditutup."));
        db.sql("update penanganan_masalah set " + Pelaku.UBAH + ", ditutup_pada = null, ditutup_oleh = null, alasan = null, dokumen = null where id = ?")
            .param(x.id()).update();
        jejak.catat("buka_masalah", Peran.ADMIN_ORGANISASI, "penanganan_masalah", x.id(), x.judul() + ". Alasan: " + alasan.strip());
    }

    /** The open problem as it is now, locked against another decision at the same moment. */
    private Masalah terbuka(Pengguna p, String kunci) {
        db.sql("select pg_advisory_xact_lock(hashtext('penanganan_masalah'), hashtext(?))").param(kunci).query().singleRow();
        return rinci(p, kunci).filter(Rinci::terbuka).map(r -> r.baris().masalah())
            .orElseThrow(() -> new PerubahanDitolak("masalah_tidak_terbuka", "Masalah ini sudah selesai atau ditutup."));
    }

    /** The words of this moment, which stay readable when the problem is gone. */
    private UUID simpan(UUID baru, Masalah m) {
        return db.sql("""
                insert into penanganan_masalah (id, kunci, jenis, judul, uraian) values (?, ?, ?, ?, ?)
                on conflict (kunci) do update set %s, judul = excluded.judul, uraian = excluded.uraian returning id""".formatted(Pelaku.UBAH))
            .params(baru, m.kunci(), m.jenis().name(), m.judul(), m.uraian()).query(UUID.class).single();
    }

    private static void pengelola(Pengguna p) {
        if (!p.boleh(Izin.KELOLA_MASALAH)) {
            throw new PerubahanDitolak("bukan_pengelola_masalah", "Hanya pengelola daftar masalah yang dapat melakukan ini.");
        }
    }

    private static void wajib(String nilai, String aturan, String pesan) {
        if (nilai == null || nilai.isBlank()) {
            throw new PerubahanDitolak(aturan, pesan);
        }
    }
}
