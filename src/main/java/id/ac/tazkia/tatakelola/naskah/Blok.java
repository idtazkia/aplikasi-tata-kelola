package id.ac.tazkia.tatakelola.naskah;

import static id.ac.tazkia.tatakelola.naskah.PeriksaIsi.ada;
import static id.ac.tazkia.tatakelola.naskah.PeriksaIsi.berisi;
import static id.ac.tazkia.tatakelola.naskah.PeriksaIsi.salah;
import static id.ac.tazkia.tatakelola.naskah.PeriksaIsi.salahSatu;
import static id.ac.tazkia.tatakelola.naskah.PeriksaIsi.semuaBerisi;
import static id.ac.tazkia.tatakelola.naskah.PeriksaIsi.wajib;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.util.List;

/**
 * One block of text of a letter or memo, sent by another application (Module 11 design section 2) or
 * written here (Module 15 L1); {@code naskah/blok.typ} prints each kind.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "tipe")
@JsonSubTypes({
    @JsonSubTypes.Type(value = Blok.Paragraf.class, name = "paragraf"),
    @JsonSubTypes.Type(value = Blok.Rincian.class, name = "rincian"),
    @JsonSubTypes.Type(value = Blok.Daftar.class, name = "daftar"),
    @JsonSubTypes.Type(value = Blok.Berlabel.class, name = "berlabel"),
    @JsonSubTypes.Type(value = Blok.Tengah.class, name = "tengah"),
    @JsonSubTypes.Type(value = Blok.Tabel.class, name = "tabel")})
public sealed interface Blok {

    /** Refuses a block that cannot be printed; {@code di} is its place in the request. */
    void periksa(String di);

    record Paragraf(String teks) implements Blok {
        @Override
        public void periksa(String di) {
            wajib(teks, di + ".teks");
        }
    }

    record Pasangan(String label, String nilai) {
    }

    /** Particulars: a label and its value per row. */
    record Rincian(List<Pasangan> baris) implements Blok {
        @Override
        public void periksa(String di) {
            berisi(baris, di + ".baris");
            for (int i = 0; i < baris.size(); i++) {
                wajib(baris.get(i).label(), di + ".baris[" + i + "].label");
                wajib(baris.get(i).nilai(), di + ".baris[" + i + "].nilai");
            }
        }
    }

    record Daftar(String penomoran, List<String> butir) implements Blok {
        @Override
        public void periksa(String di) {
            salahSatu(penomoran, PENOMORAN, di + ".penomoran");
            semuaBerisi(butir, di + ".butir");
        }
    }

    /** A label with its points, as in the basis of an assignment. */
    record Berlabel(String label, String penomoran, List<String> butir) implements Blok {
        @Override
        public void periksa(String di) {
            wajib(label, di + ".label");
            salahSatu(penomoran, PENOMORAN, di + ".penomoran");
            semuaBerisi(butir, di + ".butir");
        }
    }

    record Tengah(String teks, Boolean tebal) implements Blok {
        @Override
        public void periksa(String di) {
            wajib(teks, di + ".teks");
            ada(tebal, di + ".tebal");
        }
    }

    /** {@code lebar}: share of the width, from 1 to 100; {@code rata}: kiri, tengah, kanan. */
    record Kolom(String judul, Integer lebar, String rata) {
    }

    record Tabel(List<Kolom> kolom, List<List<String>> baris) implements Blok {
        @Override
        public void periksa(String di) {
            berisi(kolom, di + ".kolom");
            for (int i = 0; i < kolom.size(); i++) {
                String k = di + ".kolom[" + i + "]";
                wajib(kolom.get(i).judul(), k + ".judul");
                ada(kolom.get(i).lebar(), k + ".lebar");
                if (kolom.get(i).lebar() < 1 || kolom.get(i).lebar() > 100) {
                    throw salah(k + ".lebar harus 1 hingga 100.");
                }
                salahSatu(kolom.get(i).rata(), List.of("kiri", "tengah", "kanan"), k + ".rata");
            }
            berisi(baris, di + ".baris");
            for (int i = 0; i < baris.size(); i++) {
                // An empty cell is allowed; a missing one would shift the rest of the row.
                if (baris.get(i) == null || baris.get(i).size() != kolom.size() || baris.get(i).contains(null)) {
                    throw salah(di + ".baris[" + i + "] harus berisi " + kolom.size() + " sel, sebanyak kolomnya.");
                }
            }
        }
    }

    List<String> PENOMORAN = List.of("angka", "huruf", "tanpa");
}
