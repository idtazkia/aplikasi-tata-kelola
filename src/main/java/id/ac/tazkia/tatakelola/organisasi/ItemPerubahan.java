package id.ac.tazkia.tatakelola.organisasi;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Typed change instructions stored in {@code item_perubahan} (design D3). Drafts keep these as
 * JSON without touching fact tables; preview and enactment apply them inside a transaction.
 */
sealed interface ItemPerubahan permits
    ItemPerubahan.DirikanUnit,
    ItemPerubahan.UbahNamaUnit,
    ItemPerubahan.PindahUnit,
    ItemPerubahan.BubarkanUnit,
    ItemPerubahan.DirikanJabatan,
    ItemPerubahan.UbahNamaJabatan,
    ItemPerubahan.PindahJabatan,
    ItemPerubahan.UbahGarisLapor,
    ItemPerubahan.HapusJabatan,
    ItemPerubahan.AngkatPemegang,
    ItemPerubahan.BerhentikanPemegang,
    ItemPerubahan.CatatKetidakhadiran,
    ItemPerubahan.UbahGelarOrang {

    String jenis();

    record DirikanUnit(
        UUID unitId,
        UUID jenisUnitId,
        String kode,
        String nama,
        UUID indukId,
        List<UUID> pendahuluIds
    ) implements ItemPerubahan {
        @Override
        public String jenis() {
            return "dirikan_unit";
        }
    }

    record UbahNamaUnit(UUID unitId, String kode, String nama) implements ItemPerubahan {
        @Override
        public String jenis() {
            return "ubah_nama_unit";
        }
    }

    record PindahUnit(UUID unitId, UUID indukBaruId) implements ItemPerubahan {
        @Override
        public String jenis() {
            return "pindah_unit";
        }
    }

    record BubarkanUnit(UUID unitId) implements ItemPerubahan {
        @Override
        public String jenis() {
            return "bubarkan_unit";
        }
    }

    record DirikanJabatan(
        UUID jabatanId,
        UUID unitId,
        String kode,
        String nama,
        String kodeTawqi,
        UUID atasanId
    ) implements ItemPerubahan {
        @Override
        public String jenis() {
            return "dirikan_jabatan";
        }
    }

    record UbahNamaJabatan(UUID jabatanId, String kode, String nama) implements ItemPerubahan {
        @Override
        public String jenis() {
            return "ubah_nama_jabatan";
        }
    }

    record PindahJabatan(UUID jabatanId, UUID unitIdBaru) implements ItemPerubahan {
        @Override
        public String jenis() {
            return "pindah_jabatan";
        }
    }

    record UbahGarisLapor(UUID jabatanId, UUID atasanBaruId) implements ItemPerubahan {
        @Override
        public String jenis() {
            return "ubah_garis_lapor";
        }
    }

    record HapusJabatan(UUID jabatanId) implements ItemPerubahan {
        @Override
        public String jenis() {
            return "hapus_jabatan";
        }
    }

    record AngkatPemegang(
        UUID pemegangId,
        UUID jabatanId,
        UUID orangId,
        String status,
        LocalDate tanggalSelesai
    ) implements ItemPerubahan {
        @Override
        public String jenis() {
            return "angkat_pemegang";
        }
    }

    record BerhentikanPemegang(UUID pemegangId) implements ItemPerubahan {
        @Override
        public String jenis() {
            return "berhentikan_pemegang";
        }
    }

    record CatatKetidakhadiran(
        UUID ketidakhadiranId,
        UUID pemegangId,
        LocalDate tanggalSelesai
    ) implements ItemPerubahan {
        @Override
        public String jenis() {
            return "catat_ketidakhadiran";
        }
    }

    record UbahGelarOrang(
        UUID orangId,
        String gelarDepan,
        String gelarBelakang
    ) implements ItemPerubahan {
        @Override
        public String jenis() {
            return "ubah_gelar_orang";
        }
    }
}
