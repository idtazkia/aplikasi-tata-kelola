package id.ac.tazkia.tatakelola.surat;

import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.util.List;
import java.util.UUID;

/** An addressee inside the institution (L4); {@code id} null exactly for all employees. */
public record Tujuan(String jenis, UUID id) {

    static final String SEMUA = "semua_pegawai";

    /** From the form's value: {@code semua_pegawai}, or the kind and the id. */
    static Tujuan dari(String nilai) {
        if (SEMUA.equals(nilai)) {
            return new Tujuan(SEMUA, null);
        }
        int i = nilai.indexOf(':');
        if (i > 0 && List.of("jabatan", "unit", "orang").contains(nilai.substring(0, i))) {
            try {
                return new Tujuan(nilai.substring(0, i), UUID.fromString(nilai.substring(i + 1)));
            } catch (IllegalArgumentException e) {
                throw new PerubahanDitolak("tujuan_jenis_sah", "Tujuan tidak dikenal: " + nilai);
            }
        }
        throw new PerubahanDitolak("tujuan_jenis_sah", "Tujuan tidak dikenal: " + nilai);
    }

    public String nilai() {
        return id == null ? jenis : jenis + ":" + id;
    }

    UUID sebagai(String j) {
        return jenis.equals(j) ? id : null;
    }
}
