package id.ac.tazkia.tatakelola.akreditasi;

import id.ac.tazkia.tatakelola.bersama.Izin;
import id.ac.tazkia.tatakelola.bersama.HakAkses;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * What a record cited as accreditation evidence is worth now (design C6): whether its state is
 * final, and the files it holds. A decree is read on the batch's date, since accreditation looks
 * back over years; everything else as it stands. A kind without a rule here is an error.
 */
@Component
public class KeadaanBukti {

    private static final String INDIKATOR = "indikator:";

    /** A file under its permanent address (C9): the record's kind and id, never its name or number. */
    public record Berkas(String alamat, String sha256, String media) {
    }

    public record Keadaan(String rujukan, String judul, String keadaan, boolean akhir, List<Berkas> berkas, String tautan) {
    }

    private final JdbcClient db;
    private final HakAkses hak;
    private final Clock jam;
    private final KueriKegiatan kegiatan;
    private final KueriStrategi strategi;

    KeadaanBukti(JdbcClient db, Clock jam, KueriKegiatan kegiatan, KueriStrategi strategi, HakAkses hak) {
        this.hak = hak;
        this.db = db;
        this.jam = jam;
        this.kegiatan = kegiatan;
        this.strategi = strategi;
    }

    /**
     * The state of a reference for a unit; {@code sampai} is the end of the batch's review period.
     * An unknown reference is refused.
     */
    public Keadaan baca(String rujukan, UUID unit, LocalDate sampai) {
        if (rujukan != null && rujukan.startsWith(INDIKATOR)) {
            return indikator(rujukan, unit);
        }
        KueriKegiatan.Status s;
        Rujukan.Bagian b;
        try {
            b = Rujukan.urai(rujukan);
            s = kegiatan.status(rujukan);
        } catch (IllegalArgumentException e) {
            throw new PerubahanDitolak("rujukan_tidak_sah", "Rujukan " + rujukan + " tidak dikenal: " + e.getMessage());
        }
        LocalDate hariIni = LocalDate.now(jam);
        LocalDate t = sampai.isBefore(hariIni) ? sampai : hariIni;
        return switch (b.jenis()) {
            case "keputusan" -> {
                boolean berlaku = db.sql("select ? in (select keputusan_berlaku(?::date))").params(b.id(), t).query(Boolean.class).single();
                String keadaan = berlaku ? "berlaku" : s.keadaan().equals("berlaku") ? "tidak_berlaku" : s.keadaan();
                yield jadi(s, keadaan, berlaku, berkas("""
                    select 'keputusan-' || k.id || '.pdf', k.berkas_sha256, 'application/pdf' from keputusan k
                    where k.id = ? and k.berkas_sha256 is not null""", b.id()));
            }
            case "kegiatan" -> jadi(s, s.keadaan(), s.keadaan().equals("lengkap"),
                db.sql("select id from bukti where kegiatan_id = ? and status_bukti(id, ?) = 'final' order by dibuat_pada, id")
                    .params(b.id(), t).query(UUID.class).list().stream().flatMap(x -> berkasBukti(x).stream()).distinct().toList());
            case "bukti" -> {
                String keadaan = db.sql("select status_bukti(?, ?)").params(b.id(), t).query(String.class).single();
                yield jadi(s, keadaan, keadaan.equals("final"), berkasBukti(b.id()));
            }
            case "naskah" -> jadi(s, s.keadaan(), s.keadaan().equals("ditandatangani"), berkas("""
                select 'naskah-' || id || '.pdf', berkas_sha256, 'application/pdf' from naskah_kegiatan
                where id = ? and berkas_sha256 is not null""", b.id()));
            case "nomor" -> {
                // A closed document (Module 11) has no file here, so it never enters a package.
                List<Berkas> f = berkas("""
                    select 'nomor-' || id || '.pdf', berkas_sha256, 'application/pdf' from nomor
                    where id = ? and berkas_sha256 is not null and not perihal_tertutup""", b.id());
                yield jadi(s, s.keadaan(), s.keadaan().equals("ditetapkan") && !f.isEmpty(), f);
            }
            case "surat" -> {
                List<Berkas> f = berkas("""
                    select 'surat-' || id || '.pdf', berkas_sha256, 'application/pdf' from surat
                    where id = ? and berkas_sha256 is not null and not tertutup""", b.id());
                yield jadi(s, s.keadaan(), s.keadaan().equals("ditandatangani") && !f.isEmpty(), f);
            }
            case "dokumen" -> {
                List<Berkas> f = berkas("""
                    select 'dokumen-' || r.dokumen_id || '.pdf', n.berkas_sha256, 'application/pdf'
                    from revisi_dokumen r join nomor n on n.id = r.nomor_id
                    where r.dokumen_id = ? and n.status = 'ditetapkan' order by r.rev desc limit 1""", b.id());
                yield jadi(s, s.keadaan(), !f.isEmpty(), f);
            }
            case "versi", "pernyataan" -> jadi(s, s.keadaan(), s.keadaan().equals("berlaku"), List.of());
            case "temuan", "tindak_lanjut" -> jadi(s, s.keadaan(), s.keadaan().equals("selesai"), List.of());
            case "audit" -> jadi(s, s.keadaan(), s.keadaan().equals("disetujui"), List.of());
            case "lembar" -> {
                Optional<String> sumber = db.sql("select sumber from lembar where id = ? and terbit_pada is not null").param(b.id())
                    .query(String.class).optional();
                if (sumber.isEmpty()) {
                    yield jadi(s, s.keadaan(), false, List.of());
                }
                // Worth what its source is worth (Module 14 design E4); the values are on paper there.
                Keadaan x = baca(sumber.get(), unit, sampai);
                yield jadi(s, x.akhir() ? "terbit" : "sumber_gugur", x.akhir(), x.berkas());
            }
            case "prodi" -> jadi(s, s.keadaan(), s.keadaan().equals("beroperasi"), List.of());
            case "kewajiban", "akreditasi", "temuan_asesmen", "topik", "bahan" -> throw new PerubahanDitolak("rujukan_bukan_bukti",
                "Rujukan " + b.jenis() + " bukan bukti akreditasi; kutip catatan yang dihasilkannya.");
            default -> throw new IllegalStateException("jenis rujukan belum memiliki aturan bukti akreditasi: " + b.jenis());
        };
    }

    /** The state as the account may read it; {@code tautan} null for a closed record (UI-32). */
    Keadaan untuk(UUID akun, Keadaan k) {
        if (k.rujukan().startsWith(INDIKATOR) || kegiatan.bolehBaca(akun, k.rujukan())) {
            return k;
        }
        return new Keadaan(k.rujukan(), kegiatan.statusUntuk(akun, k.rujukan()).judul(), k.keadaan(), k.akhir(), k.berkas(), null);
    }

    /** {@code indikator:<kode>:<periode>}: the figure of the unit; final when there is one. */
    private Keadaan indikator(String rujukan, UUID unit) {
        String[] b = rujukan.split(":", 3);
        if (b.length != 3 || b[2].isBlank()) {
            throw new PerubahanDitolak("rujukan_tidak_sah", "Rujukan indikator ditulis indikator:KODE:PERIODE.");
        }
        KueriStrategi.Indikator i = strategi.riwayatIndikator(b[1]).stream().reduce((x, y) -> y)
            .orElseThrow(() -> new PerubahanDitolak("indikator_tidak_ada", "Indikator " + b[1] + " tidak ada."));
        KueriStrategi.Nilai n = strategi.nilai(b[1], unit, b[2]);
        String nilai = n.nilai() != null ? n.nilai().stripTrailingZeros().toPlainString()
            : n.peringkat() != null ? strategi.namaPeringkat(i.skalaKode(), n.peringkat()) : "tanpa_nilai";
        return new Keadaan(rujukan, i.nama() + " " + b[2], nilai, n.ada(), List.of(), "/strategi/indikator/" + b[1]);
    }

    /**
     * The file of one activity evidence: its own, or that of the record it names. Its address is
     * that of the first version, so a replacement keeps the address (C9). Evidence that names an
     * incoming letter by its agenda number has no file here.
     */
    private List<Berkas> berkasBukti(UUID bukti) {
        return berkas("""
            with recursive rantai as (
                select id, menggantikan_id from bukti where id = ?
                union all select b.id, b.menggantikan_id from bukti b join rantai r on b.id = r.menggantikan_id)
            select case b.sumber
                       when 'berkas' then 'bukti-' || (select id from rantai where menggantikan_id is null)
                                          || '.' || lower(substring(b.nama_asli from '[^.]+$'))
                       when 'keputusan' then 'keputusan-' || b.keputusan_id || '.pdf'
                       when 'nomor' then 'nomor-' || b.nomor_id || '.pdf'
                       when 'naskah' then 'naskah-' || b.naskah_id || '.pdf' end,
                   coalesce(b.berkas_sha256, k.berkas_sha256, n.berkas_sha256, nk.berkas_sha256), coalesce(b.media, 'application/pdf')
            from bukti b left join keputusan k on k.id = b.keputusan_id left join nomor n on n.id = b.nomor_id and not n.perihal_tertutup
            left join naskah_kegiatan nk on nk.id = b.naskah_id
            where b.id = (select id from rantai limit 1)
              and coalesce(b.berkas_sha256, k.berkas_sha256, n.berkas_sha256, nk.berkas_sha256) is not null""", bukti);
    }

    private List<Berkas> berkas(String sql, UUID id) {
        return db.sql(sql).param(id).query(KeadaanBukti::berkas).list();
    }

    private static Berkas berkas(ResultSet rs, int i) throws SQLException {
        return new Berkas(rs.getString(1), rs.getString(2), rs.getString(3));
    }

    private static Keadaan jadi(KueriKegiatan.Status s, String keadaan, boolean akhir, List<Berkas> berkas) {
        return new Keadaan(s.rujukan(), s.judul(), keadaan, akhir, berkas, Rujukan.halaman(s.rujukan()));
    }

    /**
     * Whether the account may read the files of a record. A citation opens them to whoever judges
     * the item, so only a reader of the record may cite it (C10).
     */
    public boolean bolehBaca(String rujukan, UUID akun) {
        if (rujukan.startsWith(INDIKATOR)) {
            return true;
        }
        Rujukan.Bagian b = Rujukan.urai(rujukan);
        LocalDate t = LocalDate.now(jam);
        return switch (b.jenis()) {
            case "keputusan" -> hak.boleh(akun, Izin.LIHAT_KEPUTUSAN_SEMUA) || db.sql("""
                    select exists (select 1 from akun a join keputusan k on k.id = ?
                                   where a.id = ? and k.status in ('menunggu_tanda_tangan', 'ditetapkan', 'dicatat') and boleh_baca_keputusan(k.id, a.orang_id, ?))""")
                .params(b.id(), akun, t).query(Boolean.class).single();
            case "kegiatan" -> kegiatan.bolehBacaBukti(b.id(), akun, t);
            case "bukti" -> kegiatan.bolehBacaBukti(kegiatan.kegiatanBukti(b.id()), akun, t);
            case "naskah" -> {
                Optional<UUID> k = db.sql("select kegiatan_id from naskah_kegiatan where id = ?").param(b.id()).query(UUID.class).optional();
                yield k.isPresent() && kegiatan.bolehBacaBukti(k.get(), akun, t);
            }
            case "lembar", "surat", "nomor" -> kegiatan.bolehBaca(akun, rujukan);
            // Other numbers, controlled documents, plans, audits, findings and programs are read by every employee.
            default -> true;
        };
    }
}
