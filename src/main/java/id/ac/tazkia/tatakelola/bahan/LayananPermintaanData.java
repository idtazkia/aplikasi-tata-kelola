package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.bersama.FormatTanggal;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Pemberitahuan;
import id.ac.tazkia.tatakelola.bersama.Rujukan;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import id.ac.tazkia.tatakelola.kegiatan.KueriKegiatan;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Quality assurance asks units for data for an audit or an accreditation round (RUJ-10 to RUJ-12; design section 2). */
@Service
public class LayananPermintaanData {

    /** Occasions that need data. */
    static final Set<String> KEPERLUAN = Set.of("audit", "akreditasi");

    private final JdbcClient db;
    private final TransactionTemplate transaksi;
    private final Clock jam;
    private final Jejak jejak;
    private final KueriLembar kueri;
    private final LayananLembar lembar;
    private final AksesLembar akses;
    private final KueriKegiatan kegiatan;
    private final KueriOrganisasi organisasi;
    private final Pemberitahuan pemberitahuan;
    private final FormatTanggal tgl;

    LayananPermintaanData(JdbcClient db, PlatformTransactionManager tm, Clock jam, Jejak jejak, KueriLembar kueri, LayananLembar lembar,
                          AksesLembar akses, KueriKegiatan kegiatan, KueriOrganisasi organisasi, Pemberitahuan pemberitahuan,
                          FormatTanggal tgl) {
        this.tgl = tgl;
        this.db = db;
        this.transaksi = new TransactionTemplate(tm);
        this.jam = jam;
        this.jejak = jejak;
        this.kueri = kueri;
        this.lembar = lembar;
        this.akses = akses;
        this.kegiatan = kegiatan;
        this.organisasi = organisasi;
        this.pemberitahuan = pemberitahuan;
    }

    /** Asks a unit for a topic, which is started when the unit has none of that name. A version being drafted answers it. */
    public UUID minta(String keperluan, UUID unit, String topik, LocalDate tenggat) {
        return jalankan(() -> {
            wajibPengelola();
            LocalDate t = LocalDate.now(jam);
            String judul = judul(keperluan);
            String namaUnit = organisasi.namaUnitPada(unit, t).map(KueriOrganisasi.Nama::nama)
                .orElseThrow(() -> new PerubahanDitolak("unit_tidak_ada", "Unit " + unit + " tidak ada pada hari ini."));
            if (tenggat == null || tenggat.isBefore(t)) {
                throw new PerubahanDitolak("permintaan_tenggat_sah", "Tenggat wajib diisi dan tidak sebelum hari ini.");
            }
            List<UUID> penerima = penerima(unit, t);
            if (penerima.isEmpty()) {
                throw new PerubahanDitolak("unit_tanpa_penerima",
                    "Unit " + namaUnit + " tidak memiliki kepala atau perekam yang dapat menerima permintaan ini.");
            }
            UUID p = lembar.topik(unit, topik).orElseGet(() -> lembar.buatTopik(unit, topik, "penjaminan_mutu"));
            List<KueriLembar.Permintaan> ada = kueri.permintaanTopik(p);
            if (ada.stream().anyMatch(r -> r.keperluan().equals(keperluan))) {
                throw new PerubahanDitolak("permintaan_data_unik", "Topik " + topik.strip() + " sudah diminta untuk " + judul + ".");
            }
            UUID draf = kueri.versi(p).stream().filter(l -> !l.pernahTerbit()).map(KueriLembar.Lembar::id).findFirst().orElse(null);
            UUID id = Uuid7.baru();
            db.sql("insert into permintaan_data (id, keperluan, topik_id, tenggat, lembar_id) values (?, ?, ?, ?, ?)")
                .params(id, keperluan, p, tenggat, draf).update();
            for (UUID o : penerima) {
                pemberitahuan.kirimRujukan(o, "Data %s unit %s diminta untuk %s, paling lambat %s.".formatted(topik.strip(), namaUnit, judul,
                    tgl.hari(tenggat)), Rujukan.dari("topik", p));
            }
            jejak.catat("minta_data_rujukan", "penjaminan_mutu", "permintaan_data", id,
                "Meminta data %s unit %s untuk %s, tenggat %s".formatted(topik.strip(), namaUnit, judul, tenggat));
            return id;
        });
    }

    /** Answers a request with a version already published, recent enough in the judgement of who asks (E7). */
    public void jawab(UUID id, UUID versi) {
        jalankan(() -> {
            KueriLembar.Permintaan r = terbuka(id);
            KueriLembar.Lembar l = kueri.lembar(versi);
            if (!l.topikId().equals(r.topikId()) || !l.status().equals("terbit")) {
                throw new PerubahanDitolak("jawaban_versi_terbit", "Pilih versi yang sudah terbit dari topik " + r.topik() + ".");
            }
            db.sql("update permintaan_data set " + Pelaku.UBAH + ", lembar_id = ? where id = ?").params(versi, id).update();
            jejak.catat("jawab_permintaan_data", "penjaminan_mutu", "permintaan_data", id,
                "Memakai data %s unit %s versi %d untuk %s".formatted(r.topik(), r.unit(), l.nomor(), r.keperluanJudul()));
            return null;
        });
    }

    public void batalkan(UUID id, String alasan) {
        jalankan(() -> {
            KueriLembar.Permintaan r = terbuka(id);
            if (alasan == null || alasan.isBlank()) {
                throw new PerubahanDitolak("permintaan_data_batal_beralasan", "Alasan pembatalan wajib diisi.");
            }
            db.sql("update permintaan_data set " + Pelaku.UBAH + ", dibatalkan_pada = ?, alasan_batal = ? where id = ?")
                .params(OffsetDateTime.now(jam), alasan.strip(), id).update();
            jejak.catat("batalkan_permintaan_data", "penjaminan_mutu", "permintaan_data", id,
                "Membatalkan permintaan data %s unit %s: %s".formatted(r.topik(), r.unit(), alasan.strip()));
            return null;
        });
    }

    /** Whoever exercises the unit's head position, and the unit's own recorders. */
    List<UUID> penerima(UUID unit, LocalDate t) {
        return db.sql("""
                select orang_id from pelaksana_jabatan(kepala_unit_pada(?, ?), ?)
                union select orang_id from perekam_unit where unit_id = ? and dicabut_pada is null""")
            .params(unit, t, t, unit).query(UUID.class).list();
    }

    /** The occasion's title; a reference of another kind, or to nothing, is refused. */
    String judul(String keperluan) {
        try {
            if (KEPERLUAN.contains(Rujukan.urai(keperluan).jenis())) {
                return kegiatan.status(keperluan).judul();
            }
        } catch (IllegalArgumentException e) {
            throw new PerubahanDitolak("keperluan_sah", "Keperluan " + keperluan + " tidak ada.");
        }
        throw new PerubahanDitolak("keperluan_sah", "Data diminta untuk rencana audit atau pengajuan akreditasi.");
    }

    private KueriLembar.Permintaan terbuka(UUID id) {
        wajibPengelola();
        KueriLembar.Permintaan r = kueri.permintaan(id);
        if (r.alasanBatal() != null) {
            throw new PerubahanDitolak("permintaan_data_batal", "Permintaan ini sudah dibatalkan.");
        }
        return r;
    }

    private void wajibPengelola() {
        if (!akses.pengelola(Pelaku.wajib())) {
            throw new PerubahanDitolak("bukan_penjaminan_mutu", "Data rujukan diminta oleh penjaminan mutu.");
        }
    }

    private <T> T jalankan(Supplier<T> kerja) {
        try {
            return transaksi.execute(x -> kerja.get());
        } catch (DataAccessException e) {
            throw PerubahanDitolak.dari(e);
        }
    }
}
