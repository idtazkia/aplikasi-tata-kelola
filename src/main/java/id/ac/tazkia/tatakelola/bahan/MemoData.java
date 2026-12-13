package id.ac.tazkia.tatakelola.bahan;

import id.ac.tazkia.tatakelola.bersama.FormatTanggal;
import id.ac.tazkia.tatakelola.bersama.Jejak;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.kegiatan.IsiNaskah;
import id.ac.tazkia.tatakelola.organisasi.KueriOrganisasi;
import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * The memo that declares a sheet's values (design E3). The draft holds the sheet's id, not a copy of
 * its lines: they are read when the PDF is rendered, and a sheet cannot change while its memo waits.
 * The signature publishes the sheet.
 */
@Component
class MemoData implements IsiNaskah {

    static final String NASKAH = "memo_data";

    private final JdbcClient db;
    private final KueriLembar kueri;
    private final PenerbitLembar penerbit;
    private final AksesLembar akses;
    private final KueriOrganisasi organisasi;
    private final FormatTanggal tgl;
    private final Jejak jejak;
    private final Clock jam;

    MemoData(JdbcClient db, KueriLembar kueri, PenerbitLembar penerbit, AksesLembar akses, KueriOrganisasi organisasi, FormatTanggal tgl,
             Jejak jejak, Clock jam) {
        this.db = db;
        this.kueri = kueri;
        this.penerbit = penerbit;
        this.akses = akses;
        this.organisasi = organisasi;
        this.tgl = tgl;
        this.jejak = jejak;
        this.jam = jam;
    }

    @Override
    public String naskah() {
        return NASKAH;
    }

    @Override
    public void periksa(UUID kegiatanId, Map<String, Object> isi) {
        KueriLembar.Lembar l = penerbit.kunciDraf(lembar(isi));
        if (!akses.mengisi(Pelaku.wajib(), l.unitId())) {
            throw new PerubahanDitolak("bukan_perekam_unit", "Anda tidak berhak mengisi data rujukan unit " + l.unit() + ".");
        }
        UUID unit = db.sql("select unit_id from kegiatan where id = ?").param(kegiatanId).query(UUID.class).single();
        if (!unit.equals(l.unitId())) {
            throw new PerubahanDitolak("memo_kegiatan_unit_lain", "Memo data disusun dalam kegiatan milik unit " + l.unit() + ".");
        }
    }

    /** Every value is there and the only signer is the unit's head (R1), as of the day it is sent. */
    @Override
    public void periksaAjukan(UUID naskahId, UUID kegiatanId, Map<String, Object> isi, List<UUID> penanda) {
        KueriLembar.Lembar l = penerbit.kunciDraf(lembar(isi));
        if (!naskahId.equals(l.naskahId())) {
            throw new PerubahanDitolak("memo_bukan_milik_lembar", "Memo ini tidak lagi dipakai. Buat memo dari halaman data rujukannya.");
        }
        penerbit.wajibLengkap(l.id());
        if (!organisasi.kepalaUnit(l.unitId(), LocalDate.now(jam)).map(List::of).equals(java.util.Optional.of(penanda))) {
            throw new PerubahanDitolak("memo_penanda_kepala_unit",
                "Memo data ditandatangani kepala unit " + l.unit() + " saja. Perbarui memo dari halaman data rujukannya.");
        }
    }

    @Override
    public Map<String, Object> tampilan(Map<String, Object> isi) {
        KueriLembar.Lembar l = kueri.lembar(lembar(isi));
        List<Map<String, Object>> baris = new ArrayList<>();
        for (KueriLembar.Baris b : kueri.baris(l.id())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", b.label());
            m.put("nilai", b.nilai());
            m.put("satuan", b.satuan());
            m.put("keterangan", b.keterangan());
            baris.add(m);
        }
        Map<String, Object> hasil = new LinkedHashMap<>(isi);
        hasil.put("unit", l.unit());
        hasil.put("topik", l.topik());
        hasil.put("per_tanggal", tgl.hari(l.perTanggal()));
        hasil.put("baris", baris);
        return hasil;
    }

    @Override
    public void ditandatangani(UUID naskahId, UUID kegiatanId, Map<String, Object> isi) {
        KueriLembar.Lembar l = kueri.lembar(lembar(isi));
        int nomor = penerbit.terbitkan(l, "naskah:" + naskahId);
        jejak.catat("terbitkan_data_rujukan", "tawqi", "lembar", l.id(),
            "Data rujukan %s unit %s versi %d terbit dengan memo yang ditandatangani".formatted(l.topik(), l.unit(), nomor));
    }

    private static UUID lembar(Map<String, Object> isi) {
        Object v = isi.get("lembar");
        try {
            return UUID.fromString(String.valueOf(v));
        } catch (IllegalArgumentException e) {
            throw new PerubahanDitolak("lembar_tidak_ada", "Memo data wajib menyebut lembar data rujukannya.");
        }
    }
}
