package id.ac.tazkia.tatakelola.surat;

import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.util.Arrays;

/**
 * The documents written here (design section 1). The name is the number type of the register;
 * {@code tawqi} the kind in {@code tatakelola.tawqi.jenis-dokumen}; {@code kepala} what the layout
 * prints at the top, empty for a letter.
 */
public enum JenisSurat {

    S("Surat", "surat", ""),
    MEMO("Memo", "memo", "MEMO"),
    ND("Nota dinas", "nota_dinas", "NOTA DINAS"),
    SE("Surat edaran", "surat_edaran", "SURAT EDARAN");

    /** The subtype of a letter that has a title instead of addressees. */
    static final String KETERANGAN = "keterangan";

    private final String nama;
    private final String tawqi;
    private final String kepala;

    JenisSurat(String nama, String tawqi, String kepala) {
        this.nama = nama;
        this.tawqi = tawqi;
        this.kepala = kepala;
    }

    public String nama() {
        return nama;
    }

    String tawqi() {
        return tawqi;
    }

    String kepala() {
        return kepala;
    }

    /** The shape of {@code naskah/permintaan.typ}. */
    String bentuk(String subjenis) {
        return this != S ? "memo" : KETERANGAN.equals(subjenis) ? KETERANGAN : "surat";
    }

    static JenisSurat dari(String kode) {
        return Arrays.stream(values()).filter(j -> j.name().equals(kode)).findFirst()
            .orElseThrow(() -> new PerubahanDitolak("surat_jenis_sah", "Pilih jenis naskah."));
    }
}
