package id.ac.tazkia.tatakelola.bahan;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The text of a published version, as its readers see it (design E8, section 5). Never recomputed. */
public record IsiBahan(List<Bagian> bagian) {

    public record Bagian(String judul, List<Blok> blok) {

        public List<Kelompok> kelompok() {
            return IsiBahan.kelompok(blok);
        }
    }

    /** Consecutive blocks that share a date and a source, printed once below them on the pages. */
    public record Kelompok(List<Blok> blok, LocalDate perTanggal, Sumber sumber) {
    }

    public static List<Kelompok> kelompok(List<Blok> blok) {
        List<Kelompok> hasil = new ArrayList<>();
        for (Blok b : blok) {
            Kelompok k = switch (b) {
                case Paragraf x -> new Kelompok(new ArrayList<>(), x.perTanggal(), x.sumber());
                case Tabel x -> new Kelompok(new ArrayList<>(), x.perTanggal(), x.sumber());
                case Fakta x -> new Kelompok(new ArrayList<>(), x.perTanggal(), x.sumber());
                // A list belongs to the text above it.
                case Daftar x -> hasil.isEmpty() ? new Kelompok(new ArrayList<>(), null, null) : hasil.getLast();
            };
            if (hasil.isEmpty() || !Objects.equals(hasil.getLast().perTanggal(), k.perTanggal())
                || !Objects.equals(hasil.getLast().sumber(), k.sumber())) {
                hasil.add(k);
            }
            hasil.getLast().blok().add(b);
        }
        return hasil;
    }

    /** Where a fact comes from. {@code rujukan}: the record itself, from which the address on the site is found. */
    public record Sumber(String judul, String nomor, String rujukan) {
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "tipe")
    @JsonSubTypes({
        @JsonSubTypes.Type(value = Paragraf.class, name = "paragraf"),
        @JsonSubTypes.Type(value = Daftar.class, name = "daftar"),
        @JsonSubTypes.Type(value = Tabel.class, name = "tabel"),
        @JsonSubTypes.Type(value = Fakta.class, name = "fakta")})
    public sealed interface Blok {

        /** The name of the kind, as in JSON; templates choose the markup by it. */
        default String jenis() {
            return switch (this) {
                case Paragraf x -> "paragraf";
                case Daftar x -> "daftar";
                case Tabel x -> "tabel";
                case Fakta x -> "fakta";
            };
        }
    }

    /** {@code perTanggal} and {@code sumber} are null when the text states no fact. */
    public record Paragraf(String teks, LocalDate perTanggal, Sumber sumber) implements Blok {
    }

    public record Daftar(String penomoran, List<String> butir) implements Blok {
    }

    public record Tabel(List<String> kolom, List<List<String>> baris, LocalDate perTanggal, Sumber sumber) implements Blok {
    }

    public record Fakta(String label, String nilai, String satuan, LocalDate perTanggal, Sumber sumber) implements Blok {
    }
}
