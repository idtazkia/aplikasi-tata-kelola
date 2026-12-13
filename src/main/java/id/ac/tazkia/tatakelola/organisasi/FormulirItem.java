package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.Uuid7;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The form of each item kind, as data: one generic template renders them, one binder turns the
 * submitted fields into an {@link ItemPerubahan}. Field names are the record components', so the
 * binder hands them to Jackson unchanged.
 */
final class FormulirItem {

    enum Tipe { TEKS, ANGKA, TANGGAL, UNIT, JABATAN, ORANG, JENIS_UNIT, STATUS_PEMEGANG, JENIS_ORANG, DAFTAR_UNIT, DAFTAR_JABATAN,
        DAFTAR_JENIS_ITEM, BADAN, JENIS_BADAN, PERAN_BADAN, FUNGSI, YA_TIDAK }

    record Medan(String nama, String label, Tipe tipe, boolean wajib) {

        boolean daftar() {
            return tipe == Tipe.DAFTAR_UNIT || tipe == Tipe.DAFTAR_JABATAN || tipe == Tipe.DAFTAR_JENIS_ITEM;
        }
    }

    /** {@code idBaru}: the item creates something and gets a new identity in field {@code id}. */
    record Jenis(String kelompok, String kode, String judul, boolean idBaru, List<Medan> medan) {}

    private static Medan wajib(String nama, String label, Tipe tipe) {
        return new Medan(nama, label, tipe, true);
    }

    private static Medan boleh(String nama, String label, Tipe tipe) {
        return new Medan(nama, label, tipe, false);
    }

    static final Map<String, Jenis> SEMUA = new LinkedHashMap<>();

    private static void jenis(String kelompok, String kode, String judul, boolean idBaru, Medan... medan) {
        SEMUA.put(kode, new Jenis(kelompok, kode, judul, idBaru, List.of(medan)));
    }

    static {
        jenis("Unit", "dirikan_unit", "Dirikan unit", true,
            wajib("jenisUnit", "Jenis unit", Tipe.JENIS_UNIT), wajib("kode", "Kode", Tipe.TEKS),
            wajib("nama", "Nama", Tipe.TEKS), boleh("induk", "Induk", Tipe.UNIT),
            boleh("pendahulu", "Unit yang diteruskan (penggabungan atau pemecahan)", Tipe.DAFTAR_UNIT));
        jenis("Unit", "ganti_nama_unit", "Ganti nama unit", false,
            wajib("unit", "Unit", Tipe.UNIT), wajib("kode", "Kode baru", Tipe.TEKS), wajib("nama", "Nama baru", Tipe.TEKS));
        jenis("Unit", "pindah_unit", "Pindahkan unit", false,
            wajib("unit", "Unit", Tipe.UNIT), wajib("induk", "Induk baru", Tipe.UNIT));
        jenis("Unit", "bubarkan_unit", "Bubarkan unit", false, wajib("unit", "Unit", Tipe.UNIT));
        jenis("Jabatan", "dirikan_jabatan", "Dirikan jabatan", true,
            wajib("unit", "Unit", Tipe.UNIT), wajib("kode", "Kode", Tipe.TEKS), wajib("nama", "Nama", Tipe.TEKS),
            boleh("atasan", "Atasan", Tipe.JABATAN), boleh("kodeTawqi", "Kode Tawqi (jabatan penanda tangan)", Tipe.TEKS),
            boleh("periodeMaks", "Batas periode berturut-turut", Tipe.ANGKA));
        jenis("Jabatan", "ganti_nama_jabatan", "Ganti nama jabatan", false,
            wajib("jabatan", "Jabatan", Tipe.JABATAN), wajib("kode", "Kode baru", Tipe.TEKS), wajib("nama", "Nama baru", Tipe.TEKS));
        jenis("Jabatan", "pindah_jabatan", "Pindahkan jabatan ke unit lain", false,
            wajib("jabatan", "Jabatan", Tipe.JABATAN), wajib("unit", "Unit baru", Tipe.UNIT));
        jenis("Jabatan", "ubah_garis_lapor", "Ubah garis lapor", false,
            wajib("jabatan", "Jabatan", Tipe.JABATAN), wajib("atasan", "Atasan baru", Tipe.JABATAN));
        jenis("Jabatan", "hapus_jabatan", "Hapus jabatan", false, wajib("jabatan", "Jabatan", Tipe.JABATAN));
        jenis("Jabatan", "tetapkan_kode_tawqi", "Tetapkan kode Tawqi jabatan", false,
            wajib("jabatan", "Jabatan", Tipe.JABATAN), wajib("kode", "Kode di Tawqi", Tipe.TEKS));
        jenis("Jabatan", "tetapkan_urutan_plh", "Tetapkan urutan Plh", false,
            wajib("jabatan", "Jabatan", Tipe.JABATAN), wajib("pengganti", "Pengganti, menurut urutan", Tipe.DAFTAR_JABATAN));
        jenis("Pemegang jabatan", "angkat", "Angkat pemegang jabatan", false,
            wajib("jabatan", "Jabatan", Tipe.JABATAN), wajib("orang", "Orang", Tipe.ORANG),
            wajib("status", "Status", Tipe.STATUS_PEMEGANG), boleh("sampai", "Hingga (hari terakhir)", Tipe.TANGGAL));
        jenis("Pemegang jabatan", "akhiri", "Akhiri masa jabatan", false,
            wajib("jabatan", "Jabatan", Tipe.JABATAN), wajib("orang", "Orang", Tipe.ORANG));
        jenis("Pemegang jabatan", "catat_ketidakhadiran", "Catat ketidakhadiran pemegang", false,
            wajib("jabatan", "Jabatan", Tipe.JABATAN), wajib("orang", "Orang", Tipe.ORANG),
            wajib("sampai", "Hingga (hari terakhir)", Tipe.TANGGAL));
        jenis("Unit", "tetapkan_kepala_unit", "Tetapkan kepala unit", false,
            wajib("unit", "Unit", Tipe.UNIT), wajib("jabatan", "Jabatan kepala", Tipe.JABATAN));
        jenis("Unit", "akhiri_kepala_unit", "Akhiri kepala unit", false, wajib("unit", "Unit", Tipe.UNIT));
        jenis("Badan", "bentuk_badan", "Bentuk badan (senat, SPI, dewan penyantun, tim)", true,
            wajib("jenisBadan", "Jenis badan", Tipe.JENIS_BADAN), wajib("kode", "Kode", Tipe.TEKS),
            wajib("nama", "Nama", Tipe.TEKS), wajib("unit", "Lingkup (unit)", Tipe.UNIT),
            wajib("wajibKetua", "Wajib memiliki ketua", Tipe.YA_TIDAK),
            wajib("wajibSekretaris", "Wajib memiliki sekretaris", Tipe.YA_TIDAK),
            boleh("minAnggota", "Jumlah anggota minimal", Tipe.ANGKA),
            boleh("larangan", "Jabatan yang tidak boleh menjadi ketua atau sekretaris", Tipe.DAFTAR_JABATAN));
        jenis("Badan", "bubarkan_badan", "Bubarkan badan", false, wajib("badan", "Badan", Tipe.BADAN));
        jenis("Badan", "tetapkan_anggota", "Tetapkan anggota badan", false,
            wajib("badan", "Badan", Tipe.BADAN), wajib("peran", "Peran", Tipe.PERAN_BADAN),
            boleh("jabatan", "Karena jabatan (isi salah satu)", Tipe.JABATAN),
            boleh("orang", "Secara pribadi (isi salah satu)", Tipe.ORANG));
        jenis("Badan", "akhiri_anggota", "Akhiri anggota badan", false,
            wajib("badan", "Badan", Tipe.BADAN), boleh("jabatan", "Karena jabatan (isi salah satu)", Tipe.JABATAN),
            boleh("orang", "Secara pribadi (isi salah satu)", Tipe.ORANG));
        jenis("Fungsi", "tugaskan_fungsi", "Tugaskan fungsi", false,
            wajib("fungsi", "Fungsi", Tipe.FUNGSI), wajib("cakupan", "Cakupan (unit dan di bawahnya)", Tipe.UNIT),
            boleh("unit", "Kepada unit (isi salah satu)", Tipe.UNIT), boleh("jabatan", "Kepada jabatan (isi salah satu)", Tipe.JABATAN),
            boleh("badan", "Kepada badan (isi salah satu)", Tipe.BADAN));
        jenis("Fungsi", "akhiri_fungsi", "Akhiri penugasan fungsi", false,
            wajib("fungsi", "Fungsi", Tipe.FUNGSI), wajib("cakupan", "Cakupan", Tipe.UNIT));
        jenis("Orang", "catat_orang", "Catat orang", true,
            wajib("jenisOrang", "Jenis", Tipe.JENIS_ORANG), wajib("nama", "Nama tanpa gelar", Tipe.TEKS),
            boleh("gelarDepan", "Gelar depan", Tipe.TEKS), boleh("gelarBelakang", "Gelar belakang", Tipe.TEKS),
            wajib("email", "Email kantor", Tipe.TEKS), wajib("ponsel", "Ponsel", Tipe.TEKS),
            boleh("nip", "NIP", Tipe.TEKS), boleh("nidn", "NIDN", Tipe.TEKS));
        jenis("Orang", "ubah_gelar", "Ubah gelar", false,
            wajib("orang", "Orang", Tipe.ORANG), boleh("gelarDepan", "Gelar depan", Tipe.TEKS),
            boleh("gelarBelakang", "Gelar belakang", Tipe.TEKS));
        jenis("Kebijakan", "ubah_kebijakan_pelaksana", "Ubah batas hari Plh", false,
            wajib("batasHariPlh", "Batas hari Plh", Tipe.ANGKA));
        jenis("Kebijakan", "tetapkan_rute", "Tetapkan rute persetujuan", false,
            wajib("jenisItem", "Untuk jenis butir", Tipe.DAFTAR_JENIS_ITEM),
            boleh("jabatanSasaran", "Hanya untuk butir tentang jabatan", Tipe.JABATAN),
            wajib("usul", "Diusulkan oleh", Tipe.JABATAN),
            boleh("pertimbangan", "Pertimbangan Senat dicatat oleh", Tipe.JABATAN),
            wajib("putusan", "Diputuskan oleh", Tipe.JABATAN));
    }

    private FormulirItem() {
    }

    static Optional<Jenis> jenis(String kode) {
        return Optional.ofNullable(SEMUA.get(kode));
    }

    /** Fields left empty that the form requires, by field name. */
    static Map<String, String> periksa(Jenis jenis, Map<String, List<String>> isian) {
        Map<String, String> galat = new LinkedHashMap<>();
        for (Medan m : jenis.medan()) {
            if (m.wajib() && nilai(isian, m.nama()).isEmpty()) {
                galat.put(m.nama(), "wajib diisi");
            }
        }
        return galat;
    }

    /** The item from the submitted fields; empty optional fields become null. */
    static ItemPerubahan ikat(Jenis jenis, Map<String, List<String>> isian, JsonMapper json) {
        ObjectNode node = json.createObjectNode();
        node.put("jenis", jenis.kode());
        if (jenis.idBaru()) {
            node.put("id", Uuid7.baru().toString());
        }
        for (Medan m : jenis.medan()) {
            List<String> v = nilai(isian, m.nama());
            if (m.daftar()) {
                ArrayNode a = node.putArray(m.nama());
                v.forEach(a::add);
            } else if (!v.isEmpty()) {
                node.put(m.nama(), v.getFirst());
            }
        }
        return json.treeToValue(node, ItemPerubahan.class);
    }

    private static List<String> nilai(Map<String, List<String>> isian, String nama) {
        return isian.getOrDefault(nama, List.of()).stream().map(String::strip).filter(s -> !s.isEmpty()).toList();
    }
}
