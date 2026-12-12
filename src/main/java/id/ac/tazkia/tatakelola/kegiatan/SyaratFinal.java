package id.ac.tazkia.tatakelola.kegiatan;

import java.util.UUID;

/**
 * A condition another module sets before a document of an activity becomes final (Module 9 QC-10:
 * a monitoring report is final only when every shortfall of its period has an analysis and a
 * follow-up). Refuses with a {@code PerubahanDitolak}.
 */
public interface SyaratFinal {

    void periksa(UUID kegiatan, String jenisArtefak);
}
