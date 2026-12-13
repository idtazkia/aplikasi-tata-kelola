package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/** Reads of interview material: what is published, to whom, and what has changed since (design section 3). */
@Service
public class KueriBahan {

    /** {@code unit}: the units staff material is limited to; empty means every unit. */
    public record Bahan(UUID id, String keperluan, String keperluanJudul, String kelompok, UUID programId, String program,
                        UUID programUnitId, String kodePddikti, List<String> unit, OffsetDateTime ditarikPada, String alasanTarik) {

        public boolean ditarik() {
            return ditarikPada != null;
        }
    }

    public record Versi(UUID id, UUID bahanId, Integer nomor, String judul, String kegiatan, LocalDate mulai, LocalDate selesai,
                        OffsetDateTime terbitPada, OffsetDateTime berubahDiberitahukan) {
    }

    public record Butir(UUID id, String jenis, String rujukan, UUID unitId, String periode, String teks) {

        PenyusunIsi.Butir isi() {
            return new PenyusunIsi.Butir(jenis, rujukan, unitId, periode, teks);
        }
    }

    public record Bagian(UUID id, String judul, List<Butir> butir) {
    }

    /** An item of a draft as the composer names it. */
    public record Sebutan(UUID id, String jenis, String nama, String teks) {
    }

    public record Susunan(UUID id, String judul, List<Sebutan> butir) {
    }

    public record Pilihan(String rujukan, String nama) {
    }

    /** One part that would read differently today: as published, as it would be now, and what stands in the way. */
    public record Perubahan(String bagian, List<IsiBahan.Blok> lama, List<IsiBahan.Blok> baru, List<String> pesan) {

        public List<IsiBahan.Kelompok> kelompokLama() {
            return IsiBahan.kelompok(lama);
        }

        public List<IsiBahan.Kelompok> kelompokBaru() {
            return IsiBahan.kelompok(baru);
        }
    }

    private record Mentah(UUID id, String keperluan, String kelompok, UUID programId, String program, UUID programUnitId,
                          String kodePddikti, OffsetDateTime ditarikPada, String alasanTarik) {
    }

    private record BagianMentah(UUID id, String judul) {
    }

    private static final String BAHAN = """
            select b.id, b.keperluan, b.kelompok, b.program_id, p.unit_id as program_unit_id, p.kode_pddikti, b.ditarik_pada, b.alasan_tarik,
                   (select n.nama from nama_program n where n.program_id = p.id order by lower(n.berlaku) desc limit 1) as program
            from bahan b left join program_studi p on p.id = b.program_id""";

    private static final String VERSI = """
            select id, bahan_id, nomor, judul, kegiatan, mulai, selesai, terbit_pada, berubah_diberitahukan from versi_bahan""";

    private final JdbcClient db;
    private final Clock jam;
    private final ObjectMapper json;
    private final KueriKegiatan kegiatan;
    private final PenyusunIsi penyusun;
    private final AksesBahan akses;

    KueriBahan(JdbcClient db, Clock jam, ObjectMapper json, KueriKegiatan kegiatan, PenyusunIsi penyusun, AksesBahan akses) {
        this.db = db;
        this.jam = jam;
        this.json = json;
        this.kegiatan = kegiatan;
        this.penyusun = penyusun;
        this.akses = akses;
    }

    public Bahan bahan(UUID id) {
        return db.sql(BAHAN + " where b.id = ?").param(id).query(Mentah.class).optional().map(this::jadi)
            .orElseThrow(() -> new PerubahanDitolak("bahan_tidak_ada", "Bahan wawancara " + id + " tidak ada."));
    }

    public List<Bahan> keperluan(String keperluan) {
        return db.sql(BAHAN + " where b.keperluan = ? order by b.kelompok, program, b.id").param(keperluan).query(Mentah.class).list().stream()
            .map(this::jadi).toList();
    }

    /** Every version, the draft first, then the latest published. */
    public List<Versi> versi(UUID bahan) {
        return db.sql(VERSI + " where bahan_id = ? order by nomor desc nulls first").param(bahan).query(Versi.class).list();
    }

    public Optional<Versi> draf(UUID bahan) {
        return versi(bahan).stream().filter(v -> v.nomor() == null).findFirst();
    }

    public Optional<Versi> terbit(UUID bahan) {
        return versi(bahan).stream().filter(v -> v.nomor() != null).findFirst();
    }

    public List<Bagian> bagian(UUID versi) {
        return db.sql("select id, judul from bagian_bahan where versi_id = ? order by urutan").param(versi).query(BagianMentah.class).list().stream()
            .map(b -> new Bagian(b.id(), b.judul(),
                db.sql("select id, jenis, rujukan, unit_id, periode, teks from butir_bahan where bagian_id = ? order by urutan").param(b.id())
                    .query(Butir.class).list())).toList();
    }

    /** The parts of a draft with their items named, for the composer. */
    public List<Susunan> susunan(UUID versi) {
        LocalDate t = LocalDate.now(jam);
        return bagian(versi).stream().map(g -> new Susunan(g.id(), g.judul(), g.butir().stream().map(b -> new Sebutan(b.id(), b.jenis(),
            switch (b.jenis()) {
                case "teks" -> "";
                case "vmts" -> namaUnit(b.unitId(), t);
                case "indikator" -> b.rujukan() + " " + b.periode() + ", " + namaUnit(b.unitId(), t);
                default -> kegiatan.status(b.rujukan()).judul();
            }, b.teks())).toList())).toList();
    }

    private String namaUnit(UUID unit, LocalDate t) {
        return db.sql("select nama from nama_unit_pada(?, ?)").params(unit, t).query(String.class).single();
    }

    /** Findings of final audit reports and of assessors, latest first. Read by quality assurance only. */
    public List<Pilihan> pilihanTemuan() {
        return db.sql("""
                select rujukan, nama from (
                    select 'temuan:' || t.id as rujukan, a.kode || ' ' || t.kode || ': ' || left(t.kondisi, 100) as nama, x.laporan_final_pada as pada
                    from temuan_audit t join auditi x on x.id = t.auditi_id join audit_mutu a on a.id = x.audit_id where x.laporan_final_pada is not null
                    union all
                    select 'temuan_asesmen:' || s.id, s.kriteria_kode || ': ' || left(s.uraian, 100), p.tanggal
                    from temuan_asesmen s join tahap_pengajuan p on p.pengajuan_id = s.pengajuan_id and p.tahap = s.tahap) x
                order by pada desc, nama""").query(Pilihan.class).list();
    }

    /** The stored text of a published version. */
    public IsiBahan isi(UUID versi) {
        return json.readValue(db.sql("select isi::text from versi_bahan where id = ? and isi is not null").param(versi).query(String.class).single(),
            IsiBahan.class);
    }

    /** What the account may read now or soon: published, not withdrawn, its last day not passed (E12). */
    public List<Bahan> terbuka(UUID akun) {
        return beredar().stream().filter(b -> akses.boleh(akun, b.id())).toList();
    }

    /** Staff material for the home page: its period includes today, and the person belongs to one of its units (RUJ-26). */
    public List<Versi> beranda(UUID orang) {
        LocalDate t = LocalDate.now(jam);
        return db.sql(VERSI + """
                 v where v.nomor = (select max(x.nomor) from versi_bahan x where x.bahan_id = v.bahan_id)
                   and :t::date between v.mulai and v.selesai
                   and exists (select 1 from bahan b where b.id = v.bahan_id and b.kelompok = 'tendik' and b.ditarik_pada is null)
                   and (not exists (select 1 from unit_bahan u where u.bahan_id = v.bahan_id)
                        or exists (select 1 from unit_bahan u
                                   cross join (select ju.unit_id from jabatan_unit ju cross join lateral pelaksana_jabatan(ju.jabatan_id, :t) x
                                               where ju.berlaku @> :t::date and x.orang_id = :o
                                               union select unit_id from perekam_unit where orang_id = :o and dicabut_pada is null) s
                                   cross join lateral jalur_unit(s.unit_id, :t) j
                                   where u.bahan_id = v.bahan_id and j.unit_id = u.unit_id))
                order by v.mulai, v.judul""").param("t", t).param("o", orang).query(Versi.class).list();
    }

    /** Published, not withdrawn, last day today or later. */
    List<Bahan> beredar() {
        return db.sql(BAHAN + """
                 where b.ditarik_pada is null and exists (
                    select 1 from versi_bahan v where v.bahan_id = b.id and v.selesai >= ?
                      and v.nomor = (select max(x.nomor) from versi_bahan x where x.bahan_id = b.id))
                order by b.kelompok, program, b.id""").param(LocalDate.now(jam)).query(Mentah.class).list().stream().map(this::jadi).toList();
    }

    /** The published version compared with what its items give today (E10). */
    public List<Perubahan> perubahan(UUID versi) {
        List<IsiBahan.Bagian> lama = isi(versi).bagian();
        List<Bagian> butir = bagian(versi);
        List<Perubahan> hasil = new ArrayList<>();
        for (int i = 0; i < butir.size(); i++) {
            List<IsiBahan.Blok> baru = new ArrayList<>();
            List<String> pesan = new ArrayList<>();
            for (Butir b : butir.get(i).butir()) {
                try {
                    baru.addAll(penyusun.susun(penyusun.terbaru(b.isi())));
                    penyusun.versiBaru(b.isi()).ifPresent(pesan::add);
                } catch (PerubahanDitolak e) {
                    pesan.add(e.getMessage());
                }
            }
            if (!pesan.isEmpty() || !tanpaTanggalTabel(baru).equals(tanpaTanggalTabel(lama.get(i).blok()))) {
                hasil.add(new Perubahan(butir.get(i).judul(), lama.get(i).blok(), baru, pesan));
            }
        }
        return hasil;
    }

    /** The date of an indicator moves every day until its period ends; only its figures count as a change. */
    private static List<IsiBahan.Blok> tanpaTanggalTabel(List<IsiBahan.Blok> blok) {
        return blok.stream().map(b -> b instanceof IsiBahan.Tabel x ? new IsiBahan.Tabel(x.kolom(), x.baris(), null, x.sumber()) : b).toList();
    }

    private Bahan jadi(Mentah m) {
        List<String> unit = db.sql("select (select nama from nama_unit_pada(unit_id, ?)) from unit_bahan where bahan_id = ? order by 1")
            .params(LocalDate.now(jam), m.id()).query(String.class).list();
        return new Bahan(m.id(), m.keperluan(), kegiatan.status(m.keperluan()).judul(), m.kelompok(), m.programId(), m.program(),
            m.programUnitId(), m.kodePddikti(), unit, m.ditarikPada(), m.alasanTarik());
    }
}
