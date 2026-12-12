package id.ac.tazkia.tatakelola.organisasi;

import id.ac.tazkia.tatakelola.bersama.TanggalBerpresisi;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * A change set's items as sentences. Things the change set creates are named from its own items;
 * existing things by the name they had the day before the effective date, which is the name the
 * change acts on. An id with no name is shown as the id.
 */
@Component
public class UraianItem {

    private final KueriOrganisasi kueri;

    UraianItem(KueriOrganisasi kueri) {
        this.kueri = kueri;
    }

    public List<String> uraikan(Perubahan p, List<ItemPerubahan> item) {
        Map<UUID, String> baru = new HashMap<>();
        for (ItemPerubahan i : item) {
            switch (i) {
                case ItemPerubahan.DirikanUnit d -> baru.put(d.id(), d.nama());
                case ItemPerubahan.DirikanJabatan d -> baru.put(d.id(), d.nama());
                case ItemPerubahan.CatatOrang d -> baru.put(d.id(), d.nama());
                case ItemPerubahan.BentukBadan d -> baru.put(d.id(), d.nama());
                default -> { }
            }
        }
        LocalDate d = p.tanggalBerlaku();
        Nama n = id -> {
            if (id == null) {
                return "-";
            }
            String nama = baru.get(id);
            if (nama != null) {
                return nama;
            }
            return kueri.namaPada(id, d.minusDays(1)).or(() -> kueri.namaPada(id, d)).orElse(id.toString());
        };
        return item.stream().map(i -> uraikan(i, n)).toList();
    }

    @FunctionalInterface
    private interface Nama {
        String dari(UUID id);
    }

    private static String uraikan(ItemPerubahan item, Nama n) {
        return switch (item) {
            case ItemPerubahan.CatatOrang i -> "Catat %s %s (%s)".formatted(
                i.jenisOrang(), i.nama(), i.nip() == null ? "tanpa NIP" : "NIP " + i.nip());
            case ItemPerubahan.DirikanUnit i -> "Dirikan %s %s [%s]%s%s".formatted(i.jenisUnit(), i.nama(), i.kode(),
                i.induk() == null ? "" : " di bawah " + n.dari(i.induk()),
                i.pendahulu() == null || i.pendahulu().isEmpty() ? ""
                    : ", meneruskan " + i.pendahulu().stream().map(n::dari).collect(Collectors.joining(", ")));
            case ItemPerubahan.GantiNamaUnit i -> "Ganti nama %s menjadi %s [%s]".formatted(n.dari(i.unit()), i.nama(), i.kode());
            case ItemPerubahan.PindahUnit i -> "Pindahkan %s ke bawah %s".formatted(n.dari(i.unit()), n.dari(i.induk()));
            case ItemPerubahan.BubarkanUnit i -> "Bubarkan " + n.dari(i.unit());
            case ItemPerubahan.DirikanJabatan i -> "Dirikan jabatan %s [%s] di %s%s%s".formatted(i.nama(), i.kode(),
                n.dari(i.unit()), i.atasan() == null ? "" : ", melapor kepada " + n.dari(i.atasan()),
                i.kodeTawqi() == null ? "" : ", kode Tawqi " + i.kodeTawqi());
            case ItemPerubahan.GantiNamaJabatan i -> "Ganti nama jabatan %s menjadi %s [%s]".formatted(n.dari(i.jabatan()), i.nama(), i.kode());
            case ItemPerubahan.PindahJabatan i -> "Pindahkan jabatan %s ke %s".formatted(n.dari(i.jabatan()), n.dari(i.unit()));
            case ItemPerubahan.UbahGarisLapor i -> "%s melapor kepada %s".formatted(n.dari(i.jabatan()), n.dari(i.atasan()));
            case ItemPerubahan.HapusJabatan i -> "Hapus jabatan " + n.dari(i.jabatan());
            case ItemPerubahan.TetapkanKodeTawqi i -> "Kode Tawqi %s menjadi %s".formatted(n.dari(i.jabatan()), i.kode());
            case ItemPerubahan.TetapkanUrutanPlh i -> "Plh %s, menurut urutan: %s".formatted(n.dari(i.jabatan()),
                i.pengganti().stream().map(n::dari).collect(Collectors.joining(", ")));
            case ItemPerubahan.Angkat i -> "Angkat %s sebagai %s %s%s".formatted(n.dari(i.orang()), sebutan(i.status()),
                n.dari(i.jabatan()), i.sampai() == null ? "" : " sampai " + TanggalBerpresisi.format(i.sampai(), "hari"));
            case ItemPerubahan.Akhiri i -> "Akhiri %s sebagai %s".formatted(n.dari(i.orang()), n.dari(i.jabatan()));
            case ItemPerubahan.CatatKetidakhadiran i -> "%s (%s) berhalangan sampai %s".formatted(n.dari(i.orang()),
                n.dari(i.jabatan()), TanggalBerpresisi.format(i.sampai(), "hari"));
            case ItemPerubahan.UbahGelar i -> "Gelar %s menjadi: %s / %s".formatted(n.dari(i.orang()),
                i.gelarDepan() == null ? "-" : i.gelarDepan(), i.gelarBelakang() == null ? "-" : i.gelarBelakang());
            case ItemPerubahan.TetapkanKepalaUnit i -> "%s menjadi kepala %s".formatted(n.dari(i.jabatan()), n.dari(i.unit()));
            case ItemPerubahan.AkhiriKepalaUnit i -> "Akhiri kepala " + n.dari(i.unit());
            case ItemPerubahan.BentukBadan i -> "Bentuk %s %s [%s] lingkup %s%s%s%s".formatted(i.jenisBadan().replace('_', ' '),
                i.nama(), i.kode(), n.dari(i.unit()), Boolean.TRUE.equals(i.wajibKetua()) ? ", wajib ketua" : "",
                Boolean.TRUE.equals(i.wajibSekretaris()) ? ", wajib sekretaris" : "",
                i.minAnggota() == null ? "" : ", paling sedikit " + i.minAnggota() + " anggota")
                + (i.larangan() == null || i.larangan().isEmpty() ? ""
                    : "; tidak boleh menjadi ketua atau sekretaris: " + i.larangan().stream().map(n::dari).collect(Collectors.joining(", ")));
            case ItemPerubahan.BubarkanBadan i -> "Bubarkan " + n.dari(i.badan());
            case ItemPerubahan.TetapkanAnggota i -> "%s menjadi %s %s".formatted(
                i.jabatan() != null ? n.dari(i.jabatan()) + " (karena jabatan)" : n.dari(i.orang()), i.peran(), n.dari(i.badan()));
            case ItemPerubahan.AkhiriAnggota i -> "Akhiri %s dari %s".formatted(
                i.jabatan() != null ? n.dari(i.jabatan()) : n.dari(i.orang()), n.dari(i.badan()));
            case ItemPerubahan.TugaskanFungsi i -> "Fungsi %s untuk %s dibawa %s".formatted(i.fungsi().replace('_', ' '),
                n.dari(i.cakupan()), n.dari(i.unit() != null ? i.unit() : i.jabatan() != null ? i.jabatan() : i.badan()));
            case ItemPerubahan.AkhiriFungsi i -> "Akhiri fungsi %s untuk %s".formatted(i.fungsi().replace('_', ' '), n.dari(i.cakupan()));
            case ItemPerubahan.UbahKebijakanPelaksana i -> "Batas hari Plh menjadi " + i.batasHariPlh();
            case ItemPerubahan.BerlakukanStandar i -> "Memberlakukan versi buku standar mutu " + i.versi();
            case ItemPerubahan.TetapkanRute i -> "Rute persetujuan %s%s: diusulkan %s%s, diputuskan %s".formatted(
                i.jenisItem().stream().map(j -> FormulirItem.SEMUA.get(j) == null ? j : FormulirItem.SEMUA.get(j).judul())
                    .collect(Collectors.joining(", ")),
                i.jabatanSasaran() == null ? "" : " tentang " + n.dari(i.jabatanSasaran()),
                n.dari(i.usul()), i.pertimbangan() == null ? "" : ", pertimbangan Senat oleh " + n.dari(i.pertimbangan()),
                n.dari(i.putusan()));
        };
    }

    private static String sebutan(String status) {
        return switch (status) {
            case "definitif" -> "pejabat definitif";
            case "plt" -> "Plt.";
            case "plh" -> "Plh.";
            default -> status;
        };
    }
}
