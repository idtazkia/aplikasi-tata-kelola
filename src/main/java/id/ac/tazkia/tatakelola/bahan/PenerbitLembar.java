package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * What a sheet must satisfy and how it becomes a published version, shared by its two ways out: the
 * signed memo and the head's confirmation of an existing source. Called inside their transaction.
 */
@Component
class PenerbitLembar {

    /** Sixteen digits, with or without separators: the length of a population number (RUJ-06). */
    private static final Pattern NOMOR_16 = Pattern.compile("(?<!\\d)\\d(?:[ .-]?\\d){15}(?!\\d)");
    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");

    private final JdbcClient db;
    private final KueriLembar kueri;
    private final Clock jam;

    PenerbitLembar(JdbcClient db, KueriLembar kueri, Clock jam) {
        this.db = db;
        this.kueri = kueri;
        this.jam = jam;
    }

    /** Locks the sheet until the transaction ends and refuses one that is no longer a draft (E2). */
    KueriLembar.Lembar kunciDraf(UUID id) {
        db.sql("select id from lembar where id = ? for update").param(id).query(UUID.class).optional();
        KueriLembar.Lembar l = kueri.lembar(id);
        if (l.status().equals("menunggu_tanda_tangan")) {
            throw new PerubahanDitolak("lembar_menunggu_tanda_tangan",
                "Memo data ini menunggu tanda tangan; isinya tidak dapat diubah sampai ditandatangani atau ditolak.");
        }
        if (!l.draf()) {
            throw new PerubahanDitolak("lembar_sudah_terbit", "Data ini sudah terbit. Susun versi baru untuk mengubahnya.");
        }
        return l;
    }

    static boolean memuatDataPribadi(String s) {
        return NOMOR_16.matcher(s).find() || EMAIL.matcher(s).find();
    }

    /** Personal data the application can recognize; the rest is the signer's to check (E5). */
    static void tanpaDataPribadi(KueriLembar.Baris b) {
        for (String s : java.util.Arrays.asList(b.label(), b.nilai(), b.satuan(), b.keterangan())) {
            if (s != null && memuatDataPribadi(s)) {
                throw new PerubahanDitolak("lembar_data_pribadi",
                    "Baris " + b.label() + " memuat nomor 16 angka atau alamat email. Data rujukan tidak memuat data pribadi.");
            }
        }
    }

    /** Refuses a sheet without lines or with an empty value, naming the lines (E6). */
    void wajibLengkap(UUID id) {
        List<KueriLembar.Baris> baris = kueri.baris(id);
        if (baris.isEmpty()) {
            throw new PerubahanDitolak("lembar_kosong", "Data ini belum memiliki baris.");
        }
        List<String> kosong = baris.stream().filter(b -> b.nilai() == null).map(KueriLembar.Baris::label).toList();
        if (!kosong.isEmpty()) {
            throw new PerubahanDitolak("lembar_nilai_wajib", "Nilai belum diisi: " + String.join(", ", kosong) + ".");
        }
    }

    /** Gives the next number of the topic; the topic's row orders two publications. */
    int terbitkan(KueriLembar.Lembar l, String sumber) {
        db.sql("select id from topik_rujukan where id = ? for update").param(l.topikId()).query(UUID.class).single();
        int nomor = db.sql("select coalesce(max(nomor), 0) + 1 from lembar where topik_id = ?").param(l.topikId())
            .query(Integer.class).single();
        db.sql("update lembar set " + Pelaku.UBAH + ", nomor = ?, sumber = ?, terbit_pada = ? where id = ?")
            .params(nomor, sumber, OffsetDateTime.now(jam), l.id()).update();
        return nomor;
    }
}
