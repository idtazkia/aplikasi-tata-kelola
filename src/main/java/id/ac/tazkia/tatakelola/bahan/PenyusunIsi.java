package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.mutu.KueriMutu;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import id.ac.tazkia.tatakelola.strategi.KueriStrategi;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Turns the items of a version into the text its readers get (design E8). What cannot be published
 * is refused per item with {@link PerubahanDitolak} (E9); the caller gathers the refusals.
 */
@Component
class PenyusunIsi {

    /** One item of a version. {@code rujukan} is a record, or the code of an indicator. */
    record Butir(String jenis, String rujukan, UUID unitId, String periode, String teks) {
    }

    private static final Locale ID = Locale.of("id", "ID");
    /** The statements of a plan shown to readers, in order, with their headings. */
    private static final Map<String, String> VMTS = new LinkedHashMap<>();

    static {
        VMTS.put("visi", "Visi");
        VMTS.put("misi", "Misi");
        VMTS.put("tujuan", "Tujuan");
    }

    private final JdbcClient db;
    private final Clock jam;
    private final KueriLembar lembar;
    private final KueriStrategi strategi;
    private final KueriMutu mutu;
    private final KueriKegiatan kegiatan;

    PenyusunIsi(JdbcClient db, Clock jam, KueriLembar lembar, KueriStrategi strategi, KueriMutu mutu, KueriKegiatan kegiatan) {
        this.db = db;
        this.jam = jam;
        this.lembar = lembar;
        this.strategi = strategi;
        this.mutu = mutu;
        this.kegiatan = kegiatan;
    }

    List<IsiBahan.Blok> susun(Butir b) {
        if (b.teks() != null && PenerbitLembar.memuatDataPribadi(b.teks())) {
            throw new PerubahanDitolak("bahan_data_pribadi", "Teks memuat nomor 16 angka atau alamat email.");
        }
        return switch (b.jenis()) {
            case "lembar" -> lembar(id(b, "lembar"));
            case "vmts" -> vmts(b.unitId());
            case "indikator" -> indikator(b.rujukan(), b.unitId(), b.periode());
            case "survei" -> survei(id(b, "kegiatan"), b.teks());
            case "dokumen" -> dokumen(id(b, "dokumen"));
            case "temuan" -> temuan(b.rujukan(), b.teks());
            case "teks" -> List.of(new IsiBahan.Paragraf(b.teks(), null, null));
            default -> throw new IllegalStateException("jenis butir bahan tidak dikenal: " + b.jenis());
        };
    }

    /** A valid sheet published after the one cited, which the comparison of text alone does not show (E10). */
    Optional<String> versiBaru(Butir b) {
        return lembarBaru(b).map(x -> "Data " + x.topik() + " " + x.unit() + " memiliki versi " + x.nomor() + ".");
    }

    /** The item citing the latest valid version of its sheet; any other item as it is. */
    Butir terbaru(Butir b) {
        return lembarBaru(b).map(x -> new Butir(b.jenis(), "lembar:" + x.id(), b.unitId(), b.periode(), b.teks())).orElse(b);
    }

    private Optional<KueriLembar.Lembar> lembarBaru(Butir b) {
        if (!b.jenis().equals("lembar")) {
            return Optional.empty();
        }
        KueriLembar.Lembar l = lembar.lembar(id(b, "lembar"));
        return lembar.versi(l.topikId()).stream().filter(x -> x.status().equals("terbit") && x.nomor() > l.nomor()).findFirst();
    }

    private List<IsiBahan.Blok> lembar(UUID id) {
        KueriLembar.Lembar l = lembar.lembar(id);
        if (!l.status().equals("terbit")) {
            throw new PerubahanDitolak("bahan_lembar_terbit", "Data " + l.topik() + " " + l.unit() + " belum terbit atau sumbernya sudah gugur.");
        }
        IsiBahan.Sumber s = sumber(l.sumber());
        return lembar.baris(id).stream().<IsiBahan.Blok>map(x -> new IsiBahan.Fakta(
            x.keterangan() == null ? x.label() : x.label() + " (" + x.keterangan() + ")", x.nilai(), x.satuan(), l.perTanggal(), s)).toList();
    }

    private List<IsiBahan.Blok> vmts(UUID unit) {
        LocalDate t = LocalDate.now(jam);
        KueriStrategi.Versi v = strategi.vmts(unit, t)
            .orElseThrow(() -> new PerubahanDitolak("bahan_vmts_berlaku", "Unit ini tidak memiliki visi dan misi yang berlaku."));
        IsiBahan.Sumber s = v.keputusanId() == null ? new IsiBahan.Sumber(v.judul(), null, "versi:" + v.id())
            : sumber("keputusan:" + v.keputusanId());
        List<KueriStrategi.Pernyataan> semua = strategi.pernyataan(v.id());
        List<IsiBahan.Blok> hasil = new ArrayList<>();
        VMTS.forEach((jenis, judul) -> {
            List<String> teks = semua.stream().filter(p -> p.jenis().equals(jenis)).map(KueriStrategi.Pernyataan::teks).toList();
            if (teks.size() == 1) {
                hasil.add(new IsiBahan.Paragraf(judul + ": " + teks.getFirst(), v.berlakuMulai(), s));
            } else if (!teks.isEmpty()) {
                hasil.add(new IsiBahan.Paragraf(judul + ":", v.berlakuMulai(), s));
                hasil.add(new IsiBahan.Daftar("angka", teks));
            }
        });
        return hasil;
    }

    private List<IsiBahan.Blok> indikator(String kode, UUID unit, String periode) {
        LocalDate t = LocalDate.now(jam);
        KueriStrategi.Indikator i = strategi.riwayatIndikator(kode).stream().reduce((x, y) -> y)
            .orElseThrow(() -> new PerubahanDitolak("indikator_tidak_ada", "Indikator " + kode + " tidak ada."));
        KueriStrategi.Nilai n = strategi.nilai(kode, unit, periode);
        if (!n.ada()) {
            throw new PerubahanDitolak("bahan_indikator_bernilai", "Indikator " + i.nama() + " " + periode + " belum memiliki nilai.");
        }
        for (KueriMutu.Survei s : mutu.daftarSurvei()) {
            if (s.kurang() && mengutip(n.rujukan(), s.kegiatanId())) {
                throw new PerubahanDitolak("bahan_survei_memadai",
                    "Indikator " + i.nama() + " " + periode + " dihitung dari survei " + s.judul() + ", yang respondennya di bawah batas minimum.");
            }
        }
        List<List<String>> baris = new ArrayList<>();
        String capaian = nilai(i, n.nilai(), n.peringkat());
        strategi.laporan(periode, t).stream()
            .filter(x -> x.indikatorKode().equals(kode) && x.unitId().equals(unit) && x.periode().equals(periode))
            .forEach(x -> baris.add(List.of(x.rencanaKode(), periode, nilai(i, x.target(), x.targetPeringkat()), capaian)));
        if (baris.isEmpty()) {
            throw new PerubahanDitolak("bahan_indikator_bertarget", "Indikator " + i.nama() + " " + periode + " belum memiliki target.");
        }
        LocalDate akhir = strategi.periode(kode, periode).akhir();
        return List.of(new IsiBahan.Tabel(List.of("Rencana", "Periode", "Target", "Capaian"), baris, akhir.isAfter(t) ? t : akhir,
            new IsiBahan.Sumber("Capaian indikator " + i.nama(), null, null)));
    }

    private boolean mengutip(List<String> rujukan, UUID survei) {
        return rujukan.contains("kegiatan:" + survei)
            || db.sql("select 'bukti:' || id from bukti where kegiatan_id = ?").param(survei).query(String.class).list().stream()
                .anyMatch(rujukan::contains);
    }

    /** Text in Indonesian notation; {@code jumlah} is a bare count. */
    private String nilai(KueriStrategi.Indikator i, BigDecimal nilai, Integer peringkat) {
        if (peringkat != null) {
            return strategi.namaPeringkat(i.skalaKode(), peringkat);
        }
        return switch (i.satuan()) {
            case "jumlah" -> angka(nilai);
            case "persen" -> angka(nilai) + "%";
            default -> angka(nilai) + " " + i.satuan();
        };
    }

    private static String angka(BigDecimal n) {
        NumberFormat f = NumberFormat.getNumberInstance(ID);
        f.setMaximumFractionDigits(4);
        return f.format(n);
    }

    private List<IsiBahan.Blok> survei(UUID id, String tindakLanjut) {
        KueriMutu.Survei s = mutu.daftarSurvei().stream().filter(x -> x.kegiatanId().equals(id)).findFirst()
            .orElseThrow(() -> new PerubahanDitolak("survei_tidak_ada", "Survei " + id + " tidak ada."));
        if (s.minimum() == null) {
            throw new PerubahanDitolak("bahan_survei_memadai", "Batas minimum responden survei " + s.judul() + " belum ditetapkan.");
        }
        if (s.kurang()) {
            throw new PerubahanDitolak("bahan_survei_memadai", "Responden survei %s %s%%, di bawah batas minimum %s%%."
                .formatted(s.judul(), angka(s.tingkat()), angka(s.minimum())));
        }
        LocalDate t = db.sql("select selesai from kegiatan where id = ?").param(id).query(LocalDate.class).single();
        IsiBahan.Sumber sumber = new IsiBahan.Sumber(s.judul(), null, "kegiatan:" + id);
        List<IsiBahan.Blok> hasil = new ArrayList<>(List.of(
            new IsiBahan.Fakta("Jumlah responden", angka(BigDecimal.valueOf(s.responden())) + " dari " + angka(BigDecimal.valueOf(s.populasi())),
                "orang", t, sumber),
            new IsiBahan.Fakta("Tingkat respons", angka(s.tingkat()), "%", t, sumber)));
        if (tindakLanjut != null && !tindakLanjut.isBlank()) {
            hasil.add(new IsiBahan.Paragraf(tindakLanjut.strip(), t, sumber));
        }
        return hasil;
    }

    private List<IsiBahan.Blok> dokumen(UUID id) {
        String judul = db.sql("select judul from dokumen_terkendali where id = ?").param(id).query(String.class).optional()
            .orElseThrow(() -> new PerubahanDitolak("dokumen_tidak_ada", "Dokumen terkendali " + id + " tidak ada."));
        return db.sql("""
                select n.teks, n.tanggal from revisi_dokumen r join nomor n on n.id = r.nomor_id
                where r.dokumen_id = ? and n.status = 'ditetapkan' order by r.rev desc limit 1""").param(id)
            .query((rs, i) -> List.<IsiBahan.Blok>of(new IsiBahan.Fakta(judul, rs.getString(1), null, rs.getObject(2, LocalDate.class),
                new IsiBahan.Sumber(judul, rs.getString(1), "dokumen:" + id)))).optional()
            .orElseThrow(() -> new PerubahanDitolak("bahan_dokumen_berlaku", "Dokumen " + judul + " belum memiliki revisi yang ditetapkan."));
    }

    /** Only the wording entered for this material; the source names the assessment, never the finding (RUJ-27). */
    private List<IsiBahan.Blok> temuan(String rujukan, String teks) {
        Rujukan.Bagian b = urai(rujukan);
        if (teks == null || teks.isBlank()) {
            throw new PerubahanDitolak("bahan_temuan_berteks", "Temuan wajib ditulis ulang dengan kalimat untuk pembaca bahan ini.");
        }
        record Asal(String rujukan, LocalDate tanggal) {
        }
        Optional<Asal> asal = switch (b.jenis()) {
            case "temuan" -> db.sql("""
                    select 'audit:' || a.audit_id as rujukan, a.laporan_final_pada::date as tanggal
                    from temuan_audit t join auditi a on a.id = t.auditi_id where t.id = ? and a.laporan_final_pada is not null""")
                .param(b.id()).query(Asal.class).optional();
            case "temuan_asesmen" -> db.sql("""
                    select 'akreditasi:' || x.pengajuan_id as rujukan, p.tanggal
                    from temuan_asesmen x join tahap_pengajuan p on p.pengajuan_id = x.pengajuan_id and p.tahap = x.tahap where x.id = ?""")
                .param(b.id()).query(Asal.class).optional();
            default -> throw new PerubahanDitolak("bahan_jenis_rujukan", "Pilih temuan audit atau temuan asesor.");
        };
        Asal a = asal.orElseThrow(() -> new PerubahanDitolak("bahan_temuan_final", "Temuan tidak ada atau laporan auditnya belum final."));
        return List.of(new IsiBahan.Paragraf(teks.strip(), a.tanggal(),
            new IsiBahan.Sumber(kegiatan.status(a.rujukan()).judul(), null, a.rujukan())));
    }

    /** Title and number of a record. A decree for named readers is refused, since the whole group would see it (E9). */
    private IsiBahan.Sumber sumber(String rujukan) {
        Rujukan.Bagian b = Rujukan.urai(rujukan);
        Optional<IsiBahan.Sumber> s = switch (b.jenis()) {
            case "keputusan" -> {
                wajibTerbuka(b.id());
                yield db.sql("select tentang, nomor_teks from keputusan where id = ?").param(b.id())
                    .query((rs, i) -> new IsiBahan.Sumber(rs.getString(1), rs.getString(2), rujukan)).optional();
            }
            case "naskah" -> db.sql("""
                    select ja.nama, n.nomor_teks from naskah_kegiatan n join jenis_artefak ja on ja.kode = n.jenis_artefak where n.id = ?""")
                .param(b.id()).query((rs, i) -> new IsiBahan.Sumber(rs.getString(1), rs.getString(2), rujukan)).optional();
            case "dokumen" -> db.sql("""
                    select d.judul, n.teks from dokumen_terkendali d join revisi_dokumen r on r.dokumen_id = d.id join nomor n on n.id = r.nomor_id
                    where d.id = ? and n.status = 'ditetapkan' order by r.rev desc limit 1""").param(b.id())
                .query((rs, i) -> new IsiBahan.Sumber(rs.getString(1), rs.getString(2), rujukan)).optional();
            case "bukti" -> {
                db.sql("select keputusan_id from bukti where id = ? and keputusan_id is not null").param(b.id()).query(UUID.class).optional()
                    .ifPresent(this::wajibTerbuka);
                yield db.sql("""
                        select ja.nama || ', ' || k.judul, b.isi_nomor
                        from bukti b join jenis_artefak ja on ja.kode = b.jenis_artefak join kegiatan k on k.id = b.kegiatan_id where b.id = ?""")
                    .param(b.id()).query((rs, i) -> new IsiBahan.Sumber(rs.getString(1), rs.getString(2), rujukan)).optional();
            }
            default -> throw new IllegalStateException("sumber bahan tidak dikenal: " + rujukan);
        };
        return s.orElseThrow(() -> new IllegalStateException("sumber bahan tidak ada: " + rujukan));
    }

    private void wajibTerbuka(UUID keputusan) {
        boolean terbuka = db.sql("select exists (select 1 from pembaca_keputusan where keputusan_id = ? and jenis = 'semua_pegawai')")
            .param(keputusan).query(Boolean.class).single();
        if (!terbuka) {
            throw new PerubahanDitolak("bahan_keputusan_terbuka",
                "Keputusan yang menjadi sumber hanya untuk pembaca tertentu, sedangkan bahan ini dibaca seluruh kelompok.");
        }
    }

    private static UUID id(Butir b, String jenis) {
        Rujukan.Bagian r = urai(b.rujukan());
        if (!r.jenis().equals(jenis)) {
            throw new PerubahanDitolak("bahan_jenis_rujukan", "Rujukan " + b.rujukan() + " tidak sesuai dengan jenis butirnya.");
        }
        return r.id();
    }

    private static Rujukan.Bagian urai(String rujukan) {
        try {
            return Rujukan.urai(rujukan);
        } catch (IllegalArgumentException e) {
            throw new PerubahanDitolak("rujukan_tidak_sah", "Rujukan " + rujukan + " tidak dikenal.");
        }
    }
}
