package id.ac.tazkia.tatakelola.organisasi;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * One instruction in a change set (ORG-21). A draft stores its items as JSON; they reach the
 * fact tables only when the change set is previewed or enacted ({@link PenerapanItem}).
 *
 * <p>Every item takes effect on its change set's effective date. Items that create a unit or a
 * position carry the new identity ({@code id}), so later items in the same change set can refer
 * to it. {@code sampai} is the last day a holding or absence lasts, inclusive; null for no end.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "jenis")
@JsonSubTypes({
    @JsonSubTypes.Type(value = ItemPerubahan.CatatOrang.class, name = "catat_orang"),
    @JsonSubTypes.Type(value = ItemPerubahan.DirikanUnit.class, name = "dirikan_unit"),
    @JsonSubTypes.Type(value = ItemPerubahan.GantiNamaUnit.class, name = "ganti_nama_unit"),
    @JsonSubTypes.Type(value = ItemPerubahan.PindahUnit.class, name = "pindah_unit"),
    @JsonSubTypes.Type(value = ItemPerubahan.BubarkanUnit.class, name = "bubarkan_unit"),
    @JsonSubTypes.Type(value = ItemPerubahan.DirikanJabatan.class, name = "dirikan_jabatan"),
    @JsonSubTypes.Type(value = ItemPerubahan.GantiNamaJabatan.class, name = "ganti_nama_jabatan"),
    @JsonSubTypes.Type(value = ItemPerubahan.PindahJabatan.class, name = "pindah_jabatan"),
    @JsonSubTypes.Type(value = ItemPerubahan.UbahGarisLapor.class, name = "ubah_garis_lapor"),
    @JsonSubTypes.Type(value = ItemPerubahan.HapusJabatan.class, name = "hapus_jabatan"),
    @JsonSubTypes.Type(value = ItemPerubahan.TetapkanKodeTawqi.class, name = "tetapkan_kode_tawqi"),
    @JsonSubTypes.Type(value = ItemPerubahan.TetapkanUrutanPlh.class, name = "tetapkan_urutan_plh"),
    @JsonSubTypes.Type(value = ItemPerubahan.Angkat.class, name = "angkat"),
    @JsonSubTypes.Type(value = ItemPerubahan.Akhiri.class, name = "akhiri"),
    @JsonSubTypes.Type(value = ItemPerubahan.CatatKetidakhadiran.class, name = "catat_ketidakhadiran"),
    @JsonSubTypes.Type(value = ItemPerubahan.UbahGelar.class, name = "ubah_gelar"),
    @JsonSubTypes.Type(value = ItemPerubahan.UbahKebijakanPelaksana.class, name = "ubah_kebijakan_pelaksana"),
    @JsonSubTypes.Type(value = ItemPerubahan.TetapkanRute.class, name = "tetapkan_rute"),
    @JsonSubTypes.Type(value = ItemPerubahan.TetapkanKepalaUnit.class, name = "tetapkan_kepala_unit"),
    @JsonSubTypes.Type(value = ItemPerubahan.AkhiriKepalaUnit.class, name = "akhiri_kepala_unit"),
    @JsonSubTypes.Type(value = ItemPerubahan.BentukBadan.class, name = "bentuk_badan"),
    @JsonSubTypes.Type(value = ItemPerubahan.BubarkanBadan.class, name = "bubarkan_badan"),
    @JsonSubTypes.Type(value = ItemPerubahan.TetapkanAnggota.class, name = "tetapkan_anggota"),
    @JsonSubTypes.Type(value = ItemPerubahan.AkhiriAnggota.class, name = "akhiri_anggota"),
    @JsonSubTypes.Type(value = ItemPerubahan.TugaskanFungsi.class, name = "tugaskan_fungsi"),
    @JsonSubTypes.Type(value = ItemPerubahan.AkhiriFungsi.class, name = "akhiri_fungsi"),
    @JsonSubTypes.Type(value = ItemPerubahan.BerlakukanStandar.class, name = "berlakukan_standar"),
})
public sealed interface ItemPerubahan {

    /**
     * Records a person (ORG-10 to ORG-10b) with their titles from the effective date. The person has
     * no period of their own: what has history is their titles and their holdings.
     * {@code jenisOrang}: pegawai or eksternal.
     */
    record CatatOrang(UUID id, String jenisOrang, String nama, String email, String ponsel, String nip, String nidn,
                      String gelarDepan, String gelarBelakang) implements ItemPerubahan {}

    record DirikanUnit(UUID id, String jenisUnit, String kode, String nama, UUID induk, List<UUID> pendahulu)
        implements ItemPerubahan {}

    record GantiNamaUnit(UUID unit, String kode, String nama) implements ItemPerubahan {}

    record PindahUnit(UUID unit, UUID induk) implements ItemPerubahan {}

    record BubarkanUnit(UUID unit) implements ItemPerubahan {}

    /** {@code periodeMaks}: consecutive terms allowed by the statute; null where it sets none (ORG-15). */
    record DirikanJabatan(UUID id, UUID unit, String kode, String nama, UUID atasan, String kodeTawqi, Integer periodeMaks)
        implements ItemPerubahan {}

    record GantiNamaJabatan(UUID jabatan, String kode, String nama) implements ItemPerubahan {}

    record PindahJabatan(UUID jabatan, UUID unit) implements ItemPerubahan {}

    record UbahGarisLapor(UUID jabatan, UUID atasan) implements ItemPerubahan {}

    record HapusJabatan(UUID jabatan) implements ItemPerubahan {}

    /**
     * Sets the position's code in the signing application (ORG-07c), for a position founded without one.
     * The code has no period: it is an identifier in Tawqi, which never renames one.
     */
    record TetapkanKodeTawqi(UUID jabatan, String kode) implements ItemPerubahan {}

    /** Positions that stand in as Plh for {@code jabatan}, in order (ORG-12b). */
    record TetapkanUrutanPlh(UUID jabatan, List<UUID> pengganti) implements ItemPerubahan {}

    /** {@code status}: definitif, plt, or plh. */
    record Angkat(UUID jabatan, UUID orang, String status, LocalDate sampai) implements ItemPerubahan {}

    /** Ends the definitive or Plt holding of {@code orang} on {@code jabatan}. */
    record Akhiri(UUID jabatan, UUID orang) implements ItemPerubahan {}

    record CatatKetidakhadiran(UUID jabatan, UUID orang, LocalDate sampai) implements ItemPerubahan {}

    record UbahGelar(UUID orang, String gelarDepan, String gelarBelakang) implements ItemPerubahan {}

    /** Names {@code jabatan} the head of {@code unit} from the effective date, ending the previous head (ORG-07d). */
    record TetapkanKepalaUnit(UUID unit, UUID jabatan) implements ItemPerubahan {}

    /** The unit has no head recorded from the effective date (ORG-07d). */
    record AkhiriKepalaUnit(UUID unit) implements ItemPerubahan {}

    /**
     * Forms a body (ORG-09a) in the scope of {@code unit}, with its rules (ORG-09c): whether it must
     * have a ketua and a sekretaris throughout, its minimum number of members (null for none), and
     * the positions that may not hold those two seats. {@code jenisBadan}: senat, spi,
     * dewan_penyantun, tim.
     */
    record BentukBadan(UUID id, String jenisBadan, String kode, String nama, UUID unit, Boolean wajibKetua,
                       Boolean wajibSekretaris, Integer minAnggota, List<UUID> larangan) implements ItemPerubahan {}

    /** Ends a body with its seats and the functions it carries. */
    record BubarkanBadan(UUID badan) implements ItemPerubahan {}

    /** Seats a member (ORG-09b): ex officio by {@code jabatan}, or {@code orang} in person; exactly one. */
    record TetapkanAnggota(UUID badan, String peran, UUID jabatan, UUID orang) implements ItemPerubahan {}

    /** Ends the seat of {@code jabatan} or {@code orang} in the body. */
    record AkhiriAnggota(UUID badan, UUID jabatan, UUID orang) implements ItemPerubahan {}

    /** Assigns a function for a scope (ORG-09d) to a unit, a position, or a body; exactly one. */
    record TugaskanFungsi(String fungsi, UUID cakupan, UUID unit, UUID jabatan, UUID badan) implements ItemPerubahan {}

    /** Ends the assignment of a function for a scope. */
    record AkhiriFungsi(String fungsi, UUID cakupan) implements ItemPerubahan {}

    record UbahKebijakanPelaksana(int batasHariPlh) implements ItemPerubahan {}

    /**
     * The approval route of the item kinds {@code jenisItem} from the effective date (ORG-25b):
     * the proposing, considering (Senate, null for none), and deciding positions. With
     * {@code jabatanSasaran}, only for items about that position; it then wins over the route
     * without one.
     */
    record TetapkanRute(List<String> jenisItem, UUID jabatanSasaran, UUID usul, UUID pertimbangan, UUID putusan)
        implements ItemPerubahan {}

    /**
     * A version of the standards book adopted by the decree carrying this change set (Module 9 B2).
     * It changes no organization fact: it puts the version on the change set's approval route, so the
     * Senat considers it (Permendiktisaintek 39/2025 Pasal 64 ayat 3) before the Ketua signs.
     */
    record BerlakukanStandar(UUID versi) implements ItemPerubahan {}
}
