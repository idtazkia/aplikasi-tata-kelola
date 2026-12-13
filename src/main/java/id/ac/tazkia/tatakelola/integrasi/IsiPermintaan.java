package id.ac.tazkia.tatakelola.integrasi;

import static id.ac.tazkia.tatakelola.naskah.PeriksaIsi.ada;
import static id.ac.tazkia.tatakelola.naskah.PeriksaIsi.berisi;
import static id.ac.tazkia.tatakelola.naskah.PeriksaIsi.salah;
import static id.ac.tazkia.tatakelola.naskah.PeriksaIsi.semuaBerisi;
import static id.ac.tazkia.tatakelola.naskah.PeriksaIsi.wajib;

import com.fasterxml.jackson.annotation.JsonInclude;
import id.ac.tazkia.tatakelola.naskah.Blok;
import id.ac.tazkia.tatakelola.naskah.LayananPengajuan;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What another application sends to have a document issued (INT-20; design section 2): codes,
 * addressees and the text as blocks. Everything a shape does not use is refused, everything it
 * needs is required; nothing is filled in here.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record IsiPermintaan(String referensi, String jenis, String subjenis, String penerbit, String klas,
                            String judul, String perihal, List<String> kepada, String tempat, List<Blok> blok,
                            List<String> tembusan, List<Lampiran> lampiran, String dimintaOleh, Boolean tertutup,
                            UUID menggantikan, Subjek subjek, Keputusan keputusan) {

    /** Number types printed from blocks, with the kind Tawqi knows them by ({@code tatakelola.tawqi.jenis-dokumen}). */
    static final Map<String, String> JENIS_TAWQI = Map.of("S", "surat", "ST", "surat_tugas", "MEMO", "memo");
    static final String JENIS_KEPUTUSAN = "SK";

    static final String KETERANGAN = "keterangan";
    static final String SURAT = "surat";
    static final String MEMO = "memo";
    static final String KEPUTUSAN = "keputusan";

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Lampiran(String judul, List<Blok> blok) {
    }

    /** Whom the document is about, shown by Tawqi to anyone who checks it (INT-51). */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Subjek(String nama, String pengenal, String labelPengenal) {
    }

    /**
     * The parts of a decree; {@code perihal} is what it is about. It takes effect on
     * {@code tanggalBerlaku}, or on the date it is set when {@code berlakuSejakDitetapkan} (INT-52).
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Keputusan(List<String> menimbang, List<String> mengingat, List<String> memperhatikan,
                            List<String> diktum, LocalDate tanggalBerlaku, Boolean berlakuSejakDitetapkan,
                            LocalDate berlakuSampai) {

        boolean sejakDitetapkan() {
            return Boolean.TRUE.equals(berlakuSejakDitetapkan);
        }
    }

    /**
     * The layout, which this application chooses from the type; the sender does not name one. A letter
     * ({@code S}) has addressees, except a statement, which has a title instead.
     */
    String bentuk() {
        return switch (jenis) {
            case JENIS_KEPUTUSAN -> KEPUTUSAN;
            case "MEMO" -> MEMO;
            case "ST" -> KETERANGAN;
            case "S" -> KETERANGAN.equals(subjenis) ? KETERANGAN : SURAT;
            default -> throw new PerubahanDitolak("jenis_tidak_dilayani",
                "Aplikasi lain dapat meminta naskah berjenis S, ST, MEMO, dan SK, bukan " + jenis + ".");
        };
    }

    boolean berupaKeputusan() {
        return KEPUTUSAN.equals(bentuk());
    }

    /** Everything but the codes, which the register checks. */
    void periksa() {
        wajib(referensi, "referensi");
        if (referensi.length() > 100) {
            throw salah("referensi paling panjang 100 karakter.");
        }
        for (Object[] w : new Object[][] {{jenis, "jenis"}, {penerbit, "penerbit"}, {klas, "klas"},
            {perihal, "perihal"}, {tempat, "tempat"}, {dimintaOleh, "dimintaOleh"}}) {
            wajib((String) w[0], (String) w[1]);
        }
        LayananPengajuan.periksaPerihal(perihal);
        if (!dimintaOleh.matches("[^@\\s]+@[^@\\s]+") || dimintaOleh.length() > 200) {
            throw salah("dimintaOleh harus alamat surel orang yang meminta naskah ini.");
        }
        ada(tertutup, "tertutup");
        String bentuk = bentuk();
        if (jenis.equals("S")) {
            wajib(subjenis, "subjenis");
        }
        ada(tembusan, "tembusan");
        if (!tembusan.isEmpty()) {
            semuaBerisi(tembusan, "tembusan");
        }
        ada(lampiran, "lampiran");
        for (int i = 0; i < lampiran.size(); i++) {
            wajib(lampiran.get(i).judul(), "lampiran[" + i + "].judul");
            periksaBlok(lampiran.get(i).blok(), "lampiran[" + i + "].blok");
        }
        if (bentuk.equals(KETERANGAN)) {
            wajib(judul, "judul");
        } else {
            tanpa(judul, "judul");
        }
        if (bentuk.equals(SURAT) || bentuk.equals(MEMO)) {
            semuaBerisi(kepada, "kepada");
        } else {
            tanpa(kepada, "kepada");
        }
        if (berupaKeputusan()) {
            tanpa(blok, "blok");
            ada(keputusan, "keputusan");
            for (Object[] w : new Object[][] {{keputusan.menimbang(), "menimbang"}, {keputusan.mengingat(), "mengingat"},
                {keputusan.diktum(), "diktum"}}) {
                semuaBerisi(daftar(w[0]), "keputusan." + w[1]);
            }
            ada(keputusan.memperhatikan(), "keputusan.memperhatikan");
            if (!keputusan.memperhatikan().isEmpty()) {
                semuaBerisi(keputusan.memperhatikan(), "keputusan.memperhatikan");
            }
            if (keputusan.sejakDitetapkan()) {
                if (keputusan.tanggalBerlaku() != null) {
                    throw salah("keputusan.tanggalBerlaku tidak diisi bila keputusan.berlakuSejakDitetapkan true.");
                }
            } else if (keputusan.tanggalBerlaku() == null) {
                throw new PerubahanDitolak("isi_tidak_lengkap",
                    "Isi salah satu: medan keputusan.tanggalBerlaku, atau keputusan.berlakuSejakDitetapkan dengan true.");
            }
            tanpa(subjek, "subjek");
            if (tertutup) {
                throw salah("tertutup tidak berlaku untuk keputusan; pembacanya diatur pada keputusan itu.");
            }
        } else {
            tanpa(keputusan, "keputusan");
            periksaBlok(blok, "blok");
            if (subjek != null) {
                periksaSubjek();
            }
        }
    }

    /** The lengths are Tawqi's. */
    private void periksaSubjek() {
        wajib(subjek.nama(), "subjek.nama");
        paling(subjek.nama(), 255, "subjek.nama");
        if (subjek.pengenal() != null || subjek.labelPengenal() != null) {
            wajib(subjek.pengenal(), "subjek.pengenal");
            paling(subjek.pengenal(), 255, "subjek.pengenal");
            wajib(subjek.labelPengenal(), "subjek.labelPengenal");
            paling(subjek.labelPengenal(), 100, "subjek.labelPengenal");
        }
    }

    private static void paling(String s, int maks, String medan) {
        if (s.length() > maks) {
            throw salah(medan + " paling panjang " + maks + " karakter.");
        }
    }

    @SuppressWarnings("unchecked")
    private static List<String> daftar(Object o) {
        return (List<String>) o;
    }

    private static void periksaBlok(List<Blok> blok, String di) {
        berisi(blok, di);
        for (int i = 0; i < blok.size(); i++) {
            blok.get(i).periksa(di + "[" + i + "]");
        }
    }

    private void tanpa(Object o, String medan) {
        if (o != null) {
            throw salah(medan + " tidak dipakai oleh naskah berbentuk " + bentuk() + ".");
        }
    }
}
