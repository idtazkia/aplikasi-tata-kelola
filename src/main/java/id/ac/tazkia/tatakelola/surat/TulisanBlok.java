package id.ac.tazkia.tatakelola.surat;

import id.ac.tazkia.tatakelola.naskah.Blok;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * One block of the body as it is typed (L2): a kind, for a list its numbering, and plain text. The
 * same text comes back when a draft is opened again.
 */
public record TulisanBlok(String tipe, String penomoran, String teks) {

    static final String PARAGRAF = "paragraf";
    static final String DAFTAR = "daftar";
    static final String RINCIAN = "rincian";
    static final String TABEL = "tabel";

    /** The blocks to print; a line that cannot be read is refused by the place it has on the page. */
    static List<Blok> baca(List<TulisanBlok> tulisan) {
        if (tulisan.isEmpty()) {
            throw new PerubahanDitolak("isi_surat_kosong", "Tambahkan sedikitnya satu bagian isi.");
        }
        List<Blok> hasil = new ArrayList<>();
        for (int i = 0; i < tulisan.size(); i++) {
            hasil.add(tulisan.get(i).blok("Bagian " + (i + 1)));
        }
        return hasil;
    }

    private Blok blok(String di) {
        List<String> baris = teks == null ? List.of() : teks.lines().filter(b -> !b.isBlank()).toList();
        if (baris.isEmpty()) {
            throw salah(di + " masih kosong. Isi atau hapus.");
        }
        return switch (tipe == null ? "" : tipe) {
            case PARAGRAF -> new Blok.Paragraf(teks.strip().replace("\r\n", "\n"));
            case DAFTAR -> {
                if (!List.of("angka", "huruf", "tanpa").contains(penomoran)) {
                    throw salah(di + ": pilih penomoran daftar.");
                }
                yield new Blok.Daftar(penomoran, baris.stream().map(String::strip).toList());
            }
            case RINCIAN -> {
                List<Blok.Pasangan> pasangan = new ArrayList<>();
                for (String b : baris) {
                    int i = b.indexOf(':');
                    if (i < 0 || b.substring(0, i).isBlank() || b.substring(i + 1).isBlank()) {
                        throw salah("%s: tulis baris “%s” sebagai label: nilai.".formatted(di, b.strip()));
                    }
                    pasangan.add(new Blok.Pasangan(b.substring(0, i).strip(), b.substring(i + 1).strip()));
                }
                yield new Blok.Rincian(pasangan);
            }
            case TABEL -> tabel(di, baris);
            default -> throw salah(di + ": pilih jenis bagian.");
        };
    }

    private static Blok tabel(String di, List<String> baris) {
        // A range copied from a spreadsheet arrives with tabs; a cell may then contain a bar.
        String pemisah = baris.stream().anyMatch(b -> b.contains("\t")) ? "\t" : "\\|";
        List<List<String>> sel = baris.stream().map(b -> Arrays.stream(b.split(pemisah, -1)).map(String::strip).toList()).toList();
        List<String> kepala = sel.getFirst();
        if (kepala.size() < 2 || kepala.contains("")) {
            throw salah(di + ": baris pertama tabel berisi judul kolom, sedikitnya dua, dipisahkan tab atau tanda |.");
        }
        if (sel.size() == 1) {
            throw salah(di + ": tabel belum berisi baris di bawah judul kolomnya.");
        }
        for (int i = 1; i < sel.size(); i++) {
            if (sel.get(i).size() != kepala.size()) {
                throw salah("%s: baris %d tabel berisi %d sel, sedangkan judulnya %d kolom."
                    .formatted(di, i + 1, sel.get(i).size(), kepala.size()));
            }
        }
        List<List<String>> isi = sel.subList(1, sel.size());
        List<Blok.Kolom> kolom = new ArrayList<>();
        for (int k = 0; k < kepala.size(); k++) {
            int kolomKe = k;
            // The widest text decides the share; very long and very short columns are held in between.
            int lebar = Math.clamp(sel.stream().mapToInt(b -> b.get(kolomKe).length()).max().orElseThrow(), 5, 40);
            boolean angka = isi.stream().map(b -> b.get(kolomKe)).allMatch(s -> s.matches("-?[0-9][0-9.,]*%?"));
            kolom.add(new Blok.Kolom(kepala.get(k), lebar, angka ? "kanan" : "kiri"));
        }
        return new Blok.Tabel(kolom, isi);
    }

    static TulisanBlok dari(Blok b) {
        return switch (b) {
            case Blok.Paragraf p -> new TulisanBlok(PARAGRAF, "angka", p.teks());
            case Blok.Daftar d -> new TulisanBlok(DAFTAR, d.penomoran(), String.join("\n", d.butir()));
            case Blok.Rincian r -> new TulisanBlok(RINCIAN, "angka",
                r.baris().stream().map(x -> x.label() + ": " + x.nilai()).collect(Collectors.joining("\n")));
            case Blok.Tabel t -> {
                List<List<String>> semua = new ArrayList<>();
                semua.add(t.kolom().stream().map(Blok.Kolom::judul).toList());
                semua.addAll(t.baris());
                String pemisah = semua.stream().flatMap(List::stream).anyMatch(s -> s.contains("|")) ? "\t" : " | ";
                yield new TulisanBlok(TABEL, "angka", semua.stream().map(x -> String.join(pemisah, x)).collect(Collectors.joining("\n")));
            }
            case Blok.Berlabel x -> throw new IllegalStateException("blok berlabel tidak ditulis di sini: " + x.label());
            case Blok.Tengah x -> throw new IllegalStateException("blok tengah tidak ditulis di sini: " + x.teks());
        };
    }

    private static PerubahanDitolak salah(String pesan) {
        return new PerubahanDitolak("isi_surat_tidak_terbaca", pesan);
    }
}
