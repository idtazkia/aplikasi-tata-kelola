package id.ac.tazkia.tatakelola.bersama;

import java.util.Arrays;

/**
 * Roles (Module 13, UI-01; design section 1). Only the two administrators are granted by hand
 * ({@code peran_orang}); the others follow from facts the modules keep ({@link SumberPeran}). The
 * code is what the database and the audit trail store, there as the capacity someone acted in.
 *
 * <p>A role is never what the code checks: that is {@link Izin}.
 */
public enum Peran {

    PEGAWAI("pegawai", "Pegawai"),
    PEJABAT("pejabat", "Pejabat yang disebut"),
    PEREKAM("perekam", "Perekam unit"),
    KEPALA_UNIT("kepala_unit", "Kepala unit"),
    KETUA("ketua", "Ketua"),
    WAKIL_KETUA("wakil_ketua", "Wakil Ketua"),
    PENJAMINAN_MUTU("penjaminan_mutu", "Penjaminan mutu"),
    PERENCANAAN("perencanaan", "Perencanaan"),
    AUDITOR("auditor", "Auditor"),
    ADMIN_ORGANISASI("admin_organisasi", "Administrator data organisasi"),
    ADMIN_SISTEM("admin_sistem", "Administrator sistem");

    private final String kode;
    private final String nama;

    Peran(String kode, String nama) {
        this.kode = kode;
        this.nama = nama;
    }

    public String kode() {
        return kode;
    }

    public String nama() {
        return nama;
    }

    public static Peran dari(String kode) {
        return Arrays.stream(values()).filter(p -> p.kode.equals(kode)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("peran tidak dikenal: " + kode));
    }
}
