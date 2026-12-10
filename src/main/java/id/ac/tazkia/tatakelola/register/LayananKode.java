package id.ac.tazkia.tatakelola.register;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Code lists, issuers, and managers, with history (REG-03 to REG-05; design section 1). A code is
 * added from a date and retired by closing its period; it is never deleted or given to another
 * meaning. Each method runs in the caller's transaction when there is one (the import) and in its
 * own otherwise (the pages).
 */
@Service
public class LayananKode {

    static final List<String> DAFTAR = List.of("jenis_naskah", "klasifikasi", "subjenis_surat", "jenis_dokumen");

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Jejak jejak;

    LayananKode(JdbcClient db, PlatformTransactionManager tm, Jejak jejak) {
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jejak = jejak;
    }

    /** {@code semuaPenerbit} only for document types (S, BA, ND, MEMO: every issuer may use them). */
    public void tambahKode(String daftar, String kode, String nama, Boolean semuaPenerbit, LocalDate mulai) {
        if (!DAFTAR.contains(daftar)) {
            throw new IllegalArgumentException("Daftar kode tidak dikenal: " + daftar);
        }
        if (daftar.equals("jenis_naskah") != (semuaPenerbit != null)) {
            throw new IllegalArgumentException("semua_penerbit diisi untuk jenis naskah saja");
        }
        wajib(kode, "Kode");
        wajib(nama, "Nama");
        wajibTanggal(mulai);
        jalankan(() -> {
            if (daftar.equals("jenis_naskah")) {
                db.sql("insert into jenis_naskah (kode, nama, semua_penerbit, berlaku) values (?, ?, ?, daterange(?, null))")
                    .params(kode.strip(), nama.strip(), semuaPenerbit, mulai).update();
            } else {
                db.sql("insert into " + daftar + " (kode, nama, berlaku) values (?, ?, daterange(?, null))")
                    .params(kode.strip(), nama.strip(), mulai).update();
            }
            jejak.catat("ubah_kode_register", Peran.ADMIN_ORGANISASI, daftar, null,
                "Menambah kode %s (%s) mulai %s".formatted(kode.strip(), nama.strip(), mulai));
        });
    }

    /** Retires a code; {@code sampai} is its last day. Old numbers keep referring to it. */
    public void tutupKode(String daftar, String kode, LocalDate sampai) {
        if (!DAFTAR.contains(daftar) && !daftar.equals("penerbit")) {
            throw new IllegalArgumentException("Daftar kode tidak dikenal: " + daftar);
        }
        wajibTanggal(sampai);
        jalankan(() -> {
            int n = db.sql("update " + daftar + " set berlaku = daterange(lower(berlaku), ?) where kode = ? and upper_inf(berlaku)")
                .params(sampai.plusDays(1), kode).update();
            if (n == 0) {
                throw new PerubahanDitolak("kode_tidak_terbuka", "Kode %s tidak ada atau sudah ditutup.".formatted(kode));
            }
            jejak.catat("ubah_kode_register", Peran.ADMIN_ORGANISASI, daftar, null,
                "Menutup kode %s, berlaku sampai %s".formatted(kode, sampai));
        });
    }

    /** An issuer code for the position whose code is {@code kodeJabatan} on {@code mulai}. */
    public void tambahPenerbit(String kode, String kodeJabatan, LocalDate mulai) {
        wajib(kode, "Kode penerbit");
        wajibTanggal(mulai);
        jalankan(() -> {
            UUID jabatan = db.sql("select jabatan_id from jabatan_nama where kode = ? and berlaku @> ?::date")
                .params(kodeJabatan, mulai).query(UUID.class).optional()
                .orElseThrow(() -> new PerubahanDitolak("jabatan_tidak_ada",
                    "Tidak ada jabatan berkode %s pada %s.".formatted(kodeJabatan, mulai)));
            db.sql("insert into penerbit (kode, jabatan_id, berlaku) values (?, ?, daterange(?, null))")
                .params(kode.strip(), jabatan, mulai).update();
            jejak.catat("ubah_kode_register", Peran.ADMIN_ORGANISASI, "penerbit", jabatan,
                "Menambah penerbit %s untuk jabatan %s mulai %s".formatted(kode.strip(), kodeJabatan, mulai));
        });
    }

    public void izinkan(String jenis, String penerbit) {
        jalankan(() -> {
            db.sql("insert into izin_penerbit (jenis, penerbit) values (?, ?)").params(jenis, penerbit).update();
            jejak.catat("ubah_kode_register", Peran.ADMIN_ORGANISASI, "izin_penerbit", null,
                "Mengizinkan %s menerbitkan %s".formatted(penerbit, jenis));
        });
    }

    /**
     * Sets the manager of a type's registers (one issuer, or every issuer when {@code penerbit}
     * is null) from {@code mulai}; the row in force for the same scope closes the day before.
     */
    public void tetapkanPengelola(String jenis, String penerbit, String pengelola, LocalDate mulai, String keterangan) {
        wajibTanggal(mulai);
        jalankan(() -> {
            db.sql("""
                    update pengelola_register set berlaku = daterange(lower(berlaku), ?)
                    where jenis = ? and penerbit is not distinct from ? and berlaku @> ?::date""")
                .params(mulai, jenis, penerbit, mulai).update();
            db.sql("""
                    insert into pengelola_register (id, jenis, penerbit, pengelola, berlaku, keterangan)
                    values (?, ?, ?, ?, daterange(?, null), ?)""")
                .params(Uuid7.baru(), jenis, penerbit, pengelola, mulai,
                    keterangan == null || keterangan.isBlank() ? null : keterangan.strip())
                .update();
            jejak.catat("ubah_kode_register", Peran.ADMIN_ORGANISASI, "pengelola_register", null,
                "Register %s-%s dikelola %s mulai %s".formatted(jenis, penerbit == null ? "*" : penerbit, pengelola, mulai));
        });
    }

    private static void wajib(String nilai, String nama) {
        if (nilai == null || nilai.isBlank()) {
            throw new PerubahanDitolak("kode_wajib", nama + " wajib diisi.");
        }
    }

    private static void wajibTanggal(LocalDate t) {
        if (t == null) {
            throw new PerubahanDitolak("tanggal_wajib", "Isi tanggal.");
        }
    }

    private void jalankan(Runnable kerja) {
        try {
            transaksi.executeWithoutResult(tx -> kerja.run());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
