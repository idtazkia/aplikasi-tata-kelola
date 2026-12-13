package id.ac.tazkia.tatakelola.naskah;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Client of Tawqi's application API and, for position holders, its admin API (Tawqi developer
 * guide, "Request contract" and "Admin API"). Every failure is a
 * {@link TawqiGagal} carrying Tawqi's status and detail; nothing is retried here (DEC-15).
 */
@Component
public class KlienTawqi {

    private static final Logger LOG = LoggerFactory.getLogger(KlienTawqi.class);

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Penanda(String username, String name, String status, String signedAt, String rejectionKind,
                          String rejectionReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Dokumen(String id, String documentCode, String externalReference, String status,
                          String verificationUrl, List<Penanda> signers) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Pemegang(String name, String email, String nip, String nidn, LocalDate termStart, LocalDate termEnd,
                           boolean activated) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Posisi(String code, String title, Pemegang holder, Pemegang actingHolder) {
    }

    /** A holder as the admin API returns it; {@code status}: PENDING_ACTIVATION, ACTIVE, ENDED. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PemegangAdmin(UUID id, String position, String email, LocalDate termStart, LocalDate termEnd,
                                boolean acting, String status) {
    }

    /** What appoints a holder; the component names are Tawqi's. */
    public record Pengangkatan(String position, String email, String displayName, String nip, String nidn, String skNumber,
                               LocalDate skDate, LocalDate termStart, LocalDate termEnd, boolean emailNamedInSk,
                               boolean acting) {
    }

    /** A change of holders made on Tawqi's admin pages with an emergency reason. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PerubahanDarurat(OffsetDateTime at, String actor, String change, String entityType, UUID entityId, String reason) {
    }

    /** The signature box, in PDF points from the bottom-left of the page; {@code page} 1-based. */
    public record Kotak(int page, double x, double y, double width, double height) {
    }

    /**
     * Whom or what a document is about, as Tawqi's public page shows it; {@code pengenal} (a student
     * number, say) and its label come together or not at all.
     */
    public record Subjek(String nama, String pengenal, String labelPengenal) {

        /** A document about no person is named by its number, or by its kind when it has none. */
        public static Subjek naskah(String nomor) {
            return new Subjek(nomor, null, null);
        }
    }

    /** One signer of a submission: a Tawqi position code, whether its Plh signs, and the box. */
    public record PenandaKirim(String kode, boolean plh, Kotak kotak) {
    }

    /** A failed call: Tawqi's HTTP status (0 when Tawqi could not be reached) and its detail. */
    public static final class TawqiGagal extends RuntimeException {
        private final int status;

        TawqiGagal(int status, String pesan) {
            super(pesan);
            this.status = status;
        }

        public int status() {
            return status;
        }
    }

    private final RestClient http;
    private final RestClient admin;
    private final PengaturanNaskah.Tawqi pengaturan;

    KlienTawqi(PengaturanNaskah.Tawqi pengaturan) {
        this.pengaturan = pengaturan;
        this.http = RestClient.builder().baseUrl(pengaturan.url()).defaultHeader("X-API-Key", pengaturan.kunciApi()).build();
        this.admin = RestClient.builder().baseUrl(pengaturan.url() + "/admin")
            .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + pengaturan.kunciPemegang()).build();
    }

    /**
     * {@code POST /documents}, pattern A: {@code SINGLE} for one signer, {@code ANY_ORDER} for more
     * (DEC-10, ACT-72). {@code jenis}: the kind of document, mapped to Tawqi's document type.
     */
    public Dokumen ajukan(byte[] pdf, String referensi, String judul, Subjek subjek, LocalDate tanggal, String jenis,
                          List<PenandaKirim> penanda) {
        if (penanda.isEmpty()) {
            throw new IllegalArgumentException("pengajuan tanpa penanda tangan");
        }
        List<Map<String, Object>> daftar = penanda.stream().map(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("username", p.kode());
            m.put("acting", p.plh());
            m.put("signaturePlacement", Map.of("page", p.kotak().page(), "x", p.kotak().x(), "y", p.kotak().y(),
                "width", p.kotak().width(), "height", p.kotak().height()));
            return m;
        }).toList();
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("externalReference", referensi);
        metadata.put("documentType", pengaturan.jenisDokumen(jenis));
        metadata.put("title", judul);
        metadata.put("subject", subjek.pengenal() == null ? Map.of("name", subjek.nama())
            : Map.of("name", subjek.nama(), "identifier", subjek.pengenal(), "identifierLabel", subjek.labelPengenal()));
        metadata.put("issueDate", tanggal.toString());
        metadata.put("signers", daftar);
        metadata.put("workflow", daftar.size() == 1 ? "SINGLE" : "ANY_ORDER");
        metadata.put("callbackUrl", pengaturan.urlCallback());
        return panggil(() -> http.post().uri("/documents").contentType(MediaType.MULTIPART_FORM_DATA)
            .body(bagian("file", jenis + ".pdf", pdf, metadata)).retrieve().body(Dokumen.class));
    }

    private static MultiValueMap<String, Object> bagian(String nama, String berkas, byte[] pdf, Object metadata) {
        HttpHeaders kepalaBerkas = new HttpHeaders();
        kepalaBerkas.setContentType(MediaType.APPLICATION_PDF);
        kepalaBerkas.setContentDisposition(ContentDisposition.formData().name(nama).filename(berkas).build());
        HttpHeaders kepalaMetadata = new HttpHeaders();
        kepalaMetadata.setContentType(MediaType.APPLICATION_JSON);
        MultiValueMap<String, Object> isi = new LinkedMultiValueMap<>();
        isi.add(nama, new HttpEntity<>(pdf, kepalaBerkas));
        isi.add("metadata", new HttpEntity<>(metadata, kepalaMetadata));
        return isi;
    }

    // --- Position holders (admin API)

    /** {@code POST /admin/appointments}; the existing holder when this PDF already appointed one to the position. */
    public PemegangAdmin angkat(Pengangkatan p, byte[] sk) {
        return panggil(() -> admin.post().uri("/appointments").contentType(MediaType.MULTIPART_FORM_DATA)
            .body(bagian("skFile", "pengangkatan.pdf", sk, p)).retrieve().body(PemegangAdmin.class));
    }

    public PemegangAdmin pemegang(UUID id) {
        return panggil(() -> admin.get().uri("/holders/{id}", id).retrieve().body(PemegangAdmin.class));
    }

    public PemegangAdmin akhiri(UUID id, String alasan) {
        return panggil(() -> admin.post().uri("/holders/{id}/end", id).contentType(MediaType.APPLICATION_JSON)
            .body(Map.of("reason", alasan)).retrieve().body(PemegangAdmin.class));
    }

    /** {@code nidn} null for a holder who is not a lecturer. */
    public PemegangAdmin koreksiNomorInduk(UUID id, String nip, String nidn, String alasan) {
        Map<String, Object> isi = new LinkedHashMap<>();
        isi.put("nip", nip);
        isi.put("nidn", nidn);
        isi.put("reason", alasan);
        return panggil(() -> admin.post().uri("/holders/{id}/identifiers", id).contentType(MediaType.APPLICATION_JSON)
            .body(isi).retrieve().body(PemegangAdmin.class));
    }

    /** Changes made on Tawqi's admin pages since {@code sejak}, oldest first. */
    public List<PerubahanDarurat> perubahanDarurat(Instant sejak) {
        return panggil(() -> List.of(admin.get().uri("/manual-overrides?since={t}", sejak.toString()).retrieve()
            .body(PerubahanDarurat[].class)));
    }

    public Dokumen dokumen(String id) {
        return panggil(() -> http.get().uri("/documents/{id}", id).retrieve().body(Dokumen.class));
    }

    public byte[] unduh(String id) {
        return panggil(() -> http.get().uri("/documents/{id}/signed.pdf", id).retrieve().body(byte[].class));
    }

    public void cabut(String id, String alasan) {
        panggil(() -> http.post().uri("/documents/{id}/revoke", id).contentType(MediaType.APPLICATION_JSON)
            .body(Map.of("reason", alasan)).retrieve().toBodilessEntity());
    }

    public List<Posisi> posisi() {
        return panggil(() -> List.of(http.get().uri("/positions").retrieve().body(Posisi[].class)));
    }

    /** {@code GET /positions/{code}}; empty when Tawqi has no holder in term today ({@code 409}). */
    public Optional<Posisi> posisi(String kode) {
        try {
            return Optional.of(panggil(() -> http.get().uri("/positions/{code}", kode).retrieve().body(Posisi.class)));
        } catch (TawqiGagal e) {
            if (e.status() == 409) {
                return Optional.empty();
            }
            throw e;
        }
    }

    private static <T> T panggil(java.util.function.Supplier<T> kerja) {
        try {
            return kerja.get();
        } catch (RestClientResponseException e) {
            throw new TawqiGagal(e.getStatusCode().value(), uraian(e.getStatusCode(), e.getResponseBodyAsString()));
        } catch (RestClientException e) {
            LOG.error("Tawqi tidak dapat dihubungi", e);
            throw new TawqiGagal(0, "Tawqi tidak dapat dihubungi.");
        }
    }

    private static String uraian(HttpStatusCode status, String isi) {
        return "Tawqi menjawab " + status.value() + (isi == null || isi.isBlank() ? "" : ": " + isi);
    }
}
