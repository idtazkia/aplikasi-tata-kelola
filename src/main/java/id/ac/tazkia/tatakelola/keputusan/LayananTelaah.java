package id.ac.tazkia.tatakelola.keputusan;

import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.Pengguna;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Review of a decree's text before it goes to its signer (DEC-61 to DEC-67; design section 10).
 * Every step starts by locking the decree, so two reviewers deciding at once follow each other.
 */
@Service
public class LayananTelaah {

    /** A step that waits for the user; {@code sebagai}: the position as they exercise it. */
    public record Tugas(UUID id, UUID keputusanId, String tentang, String peran, String sebagai) {
    }

    private record Langkah(UUID id, String peran, UUID jabatanId, String jabatan) {
    }

    private record Pelaksana(UUID orangId, String nama, String sebutan) {
    }

    /** Undecided steps of the latest round whose turn it is: a consideration waits for every review. */
    private static final String TERBUKA = """
            from telaah_keputusan l join keputusan k on k.id = l.keputusan_id
            where k.status = 'ditelaah' and l.hasil is null
              and l.putaran = (select max(x.putaran) from telaah_keputusan x where x.keputusan_id = l.keputusan_id)
              and (l.peran = 'telaah'
                   or not exists (select 1 from telaah_keputusan x where x.keputusan_id = l.keputusan_id
                                  and x.putaran = l.putaran and x.peran = 'telaah' and x.hasil is null))
            """;

    private final JdbcClient db;
    private final Clock jam;
    private final Jejak jejak;
    private final Pemberitahuan pemberitahuan;
    private final LayananKeputusan keputusan;

    LayananTelaah(JdbcClient db, Clock jam, Jejak jejak, Pemberitahuan pemberitahuan, LayananKeputusan keputusan) {
        this.db = db;
        this.jam = jam;
        this.jejak = jejak;
        this.pemberitahuan = pemberitahuan;
        this.keputusan = keputusan;
    }

    private LocalDate hariIni() {
        return LocalDate.now(jam);
    }

    public void tambahPenelaah(UUID id, String peran, UUID jabatan) {
        keputusan.jalankan(() -> {
            keputusan.wajibDraf(id);
            if (jabatan == null) {
                throw new PerubahanDitolak("penelaah_jabatan_wajib", "Pilih jabatan penelaah.");
            }
            db.sql("insert into penelaah_keputusan (id, keputusan_id, peran, jabatan_id) values (?, ?, ?, ?)")
                .params(Uuid7.baru(), id, peran, jabatan).update();
            return null;
        });
    }

    public void hapusPenelaah(UUID id, UUID penelaah) {
        keputusan.jalankan(() -> {
            keputusan.wajibDraf(id);
            db.sql("delete from penelaah_keputusan where id = ? and keputusan_id = ?").params(penelaah, id).update();
            return null;
        });
    }

    /** Locks the draft and opens a new round with the reviewers named on it (DEC-62 to DEC-64). */
    public void kirim(UUID id) {
        keputusan.jalankan(() -> {
            LayananKeputusan.Baris k = keputusan.wajibDraf(id);
            keputusan.periksaLengkap(k);
            List<Langkah> penelaah = db.sql("""
                    select id, peran, jabatan_id, (select nama from nama_jabatan_pada(jabatan_id, ?)) as jabatan
                    from penelaah_keputusan where keputusan_id = ? order by dibuat_pada, id""")
                .params(hariIni(), id).query(Langkah.class).list();
            if (penelaah.isEmpty()) {
                throw new PerubahanDitolak("penelaah_wajib", "Pilih penelaah keputusan ini.");
            }
            UUID pengirim = orangDari(Pelaku.wajib());
            int putaran = db.sql("select coalesce(max(putaran), 0) + 1 from telaah_keputusan where keputusan_id = ?")
                .param(id).query(Integer.class).single();
            for (Langkah p : penelaah) {
                List<Pelaksana> x = pelaksana(p.jabatanId());
                if (x.isEmpty()) {
                    throw new PerubahanDitolak("penelaah_tanpa_pejabat", "Jabatan " + p.jabatan()
                        + " hari ini tidak dijalankan pegawai yang dapat masuk ke aplikasi. Pilih penelaah lain.");
                }
                if (x.stream().allMatch(o -> o.orangId().equals(pengirim))) {
                    throw new PerubahanDitolak("penelaah_pengirim", "Jabatan " + p.jabatan()
                        + " Anda jalankan sendiri; pengirim tidak menelaah keputusannya. Pilih penelaah lain.");
                }
                db.sql("insert into telaah_keputusan (id, keputusan_id, putaran, peran, jabatan_id) values (?, ?, ?, ?, ?)")
                    .params(Uuid7.baru(), id, putaran, p.peran(), p.jabatanId()).update();
            }
            db.sql("update keputusan set " + Pelaku.UBAH + """
                    , status = 'ditelaah', telaah_diajukan_oleh = ?, alasan_kembali = null, dikembalikan_oleh = null
                    where id = ?""").params(Pelaku.wajib(), id).update();
            jejak.catat("kirim_telaah", keputusan.kapasitas(k), "keputusan", id,
                "Mengirim draf keputusan tentang " + k.tentang() + " untuk ditelaah (putaran " + putaran + ")");
            beritahuGiliran(k);
            return null;
        });
    }

    /** Decides one step as the signed-in person: {@code hasil} setuju or kembalikan. */
    public void putuskan(UUID id, UUID langkah, String hasil, String catatan, String rujukan, Pengguna p) {
        keputusan.jalankan(() -> {
            LayananKeputusan.Baris k = keputusan.kunci(id);
            Langkah l = terbuka(id).stream().filter(x -> x.id().equals(langkah)).findFirst()
                .orElseThrow(() -> new PerubahanDitolak("telaah_tidak_menunggu",
                    "Telaah ini tidak sedang menunggu: sudah diputuskan, belum gilirannya, atau keputusannya sudah ditarik."));
            Pelaksana x = pelaksana(l.jabatanId()).stream().filter(o -> p.adalah(o.orangId())).findFirst()
                .orElseThrow(() -> new PerubahanDitolak("bukan_penelaah", "Anda tidak menjalankan jabatan " + l.jabatan() + " hari ini."));
            if (k.telaahDiajukanOleh().equals(p.akunId())) {
                throw new PerubahanDitolak("pengirim_tidak_menelaah", "Pengirim tidak menelaah keputusannya sendiri.");
            }
            boolean setuju = switch (hasil) {
                case "setuju" -> true;
                case "kembalikan" -> false;
                default -> throw new PerubahanDitolak("telaah_hasil_sah", "Hasil telaah tidak dikenal: " + hasil);
            };
            if (!setuju) {
                LayananKeputusan.wajib(catatan, "telaah_kembali_bercatatan", "Isi catatan tentang apa yang harus diperbaiki.");
            }
            if (l.peran().equals("pertimbangan")) {
                LayananKeputusan.wajib(rujukan, "telaah_pertimbangan_berujukan", "Isi rujukan notulen rapat yang mempertimbangkannya.");
            }
            db.sql("update telaah_keputusan set " + Pelaku.UBAH + """
                    , hasil = ?, orang_id = ?, nama = ?, sebutan = ?, catatan = ?, rujukan = ?, waktu = ? where id = ?""")
                .params(hasil, x.orangId(), x.nama(), x.sebutan(), LayananKeputusan.kosong(catatan),
                    LayananKeputusan.kosong(rujukan), OffsetDateTime.now(jam), l.id()).update();
            jejak.catat(setuju ? "setujui_telaah" : "kembalikan_telaah", "jabatan", "keputusan", id,
                "%s keputusan tentang %s sebagai %s%s".formatted(setuju ? "Menyetujui" : "Mengembalikan", k.tentang(), x.sebutan(),
                    setuju ? "" : ". Catatan: " + catatan.strip()));
            UUID pengirim = orangDari(k.telaahDiajukanOleh());
            if (!setuju) {
                keputusan.kembaliKeDraf(id, catatan.strip(), x.nama() + ", " + x.sebutan());
                beritahu(pengirim, "Keputusan tentang " + k.tentang() + " dikembalikan " + x.sebutan() + ": " + catatan.strip(), id);
            } else if (sisa(id) == 0) {
                db.sql("update keputusan set " + Pelaku.UBAH + ", status = 'disetujui' where id = ?").param(id).update();
                String teks = "Telaah keputusan tentang " + k.tentang() + " selesai";
                beritahu(pengirim, teks + "; menunggu ditetapkan administrator.", id);
                administrator().stream().filter(a -> !a.equals(pengirim)).forEach(a -> beritahu(a, teks + " dan dapat ditetapkan.", id));
            } else if (l.peran().equals("telaah") && terbuka(id).stream().allMatch(y -> y.peran().equals("pertimbangan"))) {
                beritahuGiliran(k);
            }
            return null;
        });
    }

    /** The drafting unit or the administrator takes it back from review (DEC-66). */
    public void buka(UUID id, String alasan) {
        LayananKeputusan.wajib(alasan, "alasan_wajib", "Isi alasan.");
        keputusan.jalankan(() -> {
            LayananKeputusan.Baris k = keputusan.kunci(id);
            if (!k.status().equals("ditelaah") && !k.status().equals("disetujui")) {
                throw new PerubahanDitolak("keputusan_tidak_ditelaah", "Hanya keputusan yang sedang atau selesai ditelaah yang dapat dibuka kembali.");
            }
            UUID pelaku = orangDari(Pelaku.wajib());
            String nama = pelaku == null ? "administrator instalasi"
                : db.sql("select nama from orang where id = ?").param(pelaku).query(String.class).single();
            keputusan.kembaliKeDraf(id, alasan.strip(), nama);
            jejak.catat("buka_telaah", keputusan.kapasitas(k), "keputusan", id,
                "Membuka kembali draf keputusan tentang " + k.tentang() + ". Alasan: " + alasan.strip());
            UUID pengirim = orangDari(k.telaahDiajukanOleh());
            if (pengirim != null && !pengirim.equals(pelaku)) {
                beritahu(pengirim, "Keputusan tentang " + k.tentang() + " dibuka kembali oleh " + nama + ": " + alasan.strip(), id);
            }
            return null;
        });
    }

    /** Steps waiting for the user today; the sender is not asked. */
    public List<Tugas> tugas(Pengguna p) {
        if (p.orangId() == null) {
            return List.of();
        }
        return db.sql("""
                select l.id, k.id as keputusan_id, k.tentang, l.peran,
                       (select x.sebutan_jabatan from pelaksana_jabatan(l.jabatan_id, :t) x where x.orang_id = :orang limit 1) as sebagai
                """ + TERBUKA + """
                  and k.telaah_diajukan_oleh <> :akun
                  and exists (select 1 from pelaksana_jabatan(l.jabatan_id, :t) x where x.orang_id = :orang)
                order by l.dibuat_pada, l.id""")
            .param("t", hariIni()).param("orang", p.orangId()).param("akun", p.akunId()).query(Tugas.class).list();
    }

    private List<Langkah> terbuka(UUID id) {
        return db.sql("select l.id, l.peran, l.jabatan_id, (select nama from nama_jabatan_pada(l.jabatan_id, :t)) as jabatan "
                + TERBUKA + " and k.id = :id order by l.dibuat_pada, l.id")
            .param("t", hariIni()).param("id", id).query(Langkah.class).list();
    }

    private int sisa(UUID id) {
        return db.sql("""
                select count(*) from telaah_keputusan where keputusan_id = :id and hasil is null
                  and putaran = (select max(putaran) from telaah_keputusan where keputusan_id = :id)""")
            .param("id", id).query(Integer.class).single();
    }

    /** Employees exercising the position today; outsiders have no account here. */
    private List<Pelaksana> pelaksana(UUID jabatan) {
        return db.sql("""
                select x.orang_id, o.nama, x.sebutan_jabatan as sebutan
                from pelaksana_jabatan(?, ?) x join orang o on o.id = x.orang_id where o.jenis = 'pegawai'""")
            .params(jabatan, hariIni()).query(Pelaksana.class).list();
    }

    private void beritahuGiliran(LayananKeputusan.Baris k) {
        for (Langkah l : terbuka(k.id())) {
            String teks = "Keputusan tentang " + k.tentang() + " menunggu " + l.peran() + " " + l.jabatan() + ".";
            pelaksana(l.jabatanId()).forEach(x -> beritahu(x.orangId(), teks, k.id()));
        }
    }

    private List<UUID> administrator() {
        return db.sql("select orang_id from peran_orang where peran = ? and dicabut_pada is null").param(Peran.ADMIN_ORGANISASI.kode())
            .query(UUID.class).list();
    }

    /** The installation account has no person and gets no notification. */
    private void beritahu(UUID orang, String teks, UUID id) {
        if (orang != null) {
            pemberitahuan.kirimRujukan(orang, teks, Rujukan.dari("keputusan", id));
        }
    }

    private UUID orangDari(UUID akun) {
        return db.sql("select orang_id from akun where id = ?").param(akun).query(UUID.class).list().getFirst();
    }
}
