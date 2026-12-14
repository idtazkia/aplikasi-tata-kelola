package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.SumberMasalah;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Change sets that cite a decree the archive does not hold, change sets without one (ORG-20a), vacant positions (ORG-18), policy limits passed (ORG-12c,
 * ORG-15), and employees whose NIP or phone holds no digit, i.e. a mark for a value not yet known.
 */
@Component
class MasalahOrganisasi implements SumberMasalah {

    private static final int FAKTA_DISEBUT = 4;

    private final JdbcClient db;
    private final KueriOrganisasi kueri;

    MasalahOrganisasi(JdbcClient db, KueriOrganisasi kueri) {
        this.db = db;
        this.kueri = kueri;
    }

    @Override
    public List<Masalah> masalah(LocalDate t) {
        List<Masalah> hasil = new ArrayList<>();
        // One decree would settle all facts of a change set, so they are one problem.
        Map<UUID, List<KueriOrganisasi.FaktaTanpaSk>> perPerubahan = kueri.faktaTanpaSk(t, false).stream()
            .collect(Collectors.groupingBy(KueriOrganisasi.FaktaTanpaSk::perubahanId, LinkedHashMap::new, Collectors.toList()));
        perPerubahan.forEach((id, fakta) -> {
            String sebut = fakta.stream().limit(FAKTA_DISEBUT).map(KueriOrganisasi.FaktaTanpaSk::keterangan).collect(Collectors.joining("; "));
            int lain = fakta.size() - FAKTA_DISEBUT;
            hasil.add(new Masalah(Jenis.tanpa_sk, "tanpa_sk:" + id, sebut + (lain > 0 ? "; dan " + lain + " lainnya" : ""),
                "Dasar yang tercatat: " + fakta.getFirst().keteranganDasar() + ".", null, "/perubahan/" + id));
        });
        hasil.addAll(db.sql("""
                select id, judul, keterangan_dasar from perubahan
                where status = 'diberlakukan' and jenis_dasar = 'sk' and keputusan_id is null order by tanggal_berlaku, judul""")
            .query((rs, i) -> new Masalah(Jenis.sk_belum_dimuat, "sk_belum_dimuat:" + rs.getString("id"), rs.getString("keterangan_dasar"),
                "Dasar perubahan organisasi \"" + rs.getString("judul") + "\", tetapi belum terhubung ke keputusan di arsip.", null,
                "/perubahan/" + rs.getString("id"))).list());
        kueri.jabatanKosong(t).forEach(j -> hasil.add(new Masalah(Jenis.jabatan_kosong, "jabatan_kosong:" + j.jabatanId(), j.nama(),
            "Belum ada pejabat definitif atau Plt.", null, "/organisasi/unit/" + j.unitId())));
        kueri.peringatan(t).forEach(p -> hasil.add(new Masalah(Jenis.batas_masa,
            "batas_masa:" + p.jenis() + ":" + p.jabatanId() + ":" + p.orangId(),
            nama(p.orangId()) + " sebagai " + jabatan(p.jabatanId(), t), p.pesan() + ".", null, "/organisasi/orang/" + p.orangId())));
        hasil.addAll(db.sql("""
                select id, nama, concat_ws(' dan ', case when nip !~ '[0-9]' then 'NIP' end, case when ponsel !~ '[0-9]' then 'nomor ponsel' end) as kurang
                from orang where jenis = 'pegawai' and (nip !~ '[0-9]' or ponsel !~ '[0-9]') order by nama""")
            .query((rs, i) -> new Masalah(Jenis.data_pegawai, "data_pegawai:" + rs.getString("id"), rs.getString("nama"),
                "Belum diisi: " + rs.getString("kurang") + ".", null, "/organisasi/orang/" + rs.getString("id"))).list());
        return hasil;
    }

    private String nama(UUID orang) {
        return db.sql("select nama from orang where id = ?").param(orang).query(String.class).single();
    }

    private String jabatan(UUID jabatan, LocalDate t) {
        return db.sql("select nama from nama_jabatan_pada(?, ?)").params(jabatan, t).query(String.class).single();
    }
}
