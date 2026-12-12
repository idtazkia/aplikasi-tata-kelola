package id.ac.tazkia.tatakelola.organisasi;

/**
 * Rules another module adds to the organization's own ({@link AturanOrganisasi}): run at the end
 * of every change set, in its transaction. An implementation refuses with {@link PerubahanDitolak}.
 */
public interface PemeriksaOrganisasi {

    void periksa();
}
