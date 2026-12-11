package id.ac.tazkia.tatakelola.naskah;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
 * Client of Tawqi's application API (Tawqi developer guide, "Request contract"). Every failure is a
 * {@link TawqiGagal} carrying Tawqi's status and detail; nothing is retried here (DEC-15).
 */
@Component
public class KlienTawqi {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Penanda(String username, String name, String status, String signedAt, String rejectionKind,
                          String rejectionReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Dokumen(String id, String documentCode, String externalReference, String status,
                          List<Penanda> signers) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Pemegang(String name, String email, String nip, String nidn, LocalDate termStart, LocalDate termEnd,
                           boolean activated) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Posisi(String code, String title, Pemegang holder) {
    }

    /** The signature box, in PDF points from the bottom-left of the page; {@code page} 1-based. */
    public record Kotak(int page, double x, double y, double width, double height) {
    }

    /** One signer of a submission: a Tawqi position code and its box. */
    public record PenandaKirim(String kode, Kotak kotak) {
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
    private final PengaturanNaskah.Tawqi pengaturan;

    KlienTawqi(PengaturanNaskah.Tawqi pengaturan) {
        this.pengaturan = pengaturan;
        this.http = RestClient.builder().baseUrl(pengaturan.url()).defaultHeader("X-API-Key", pengaturan.kunciApi()).build();
    }

    /**
     * {@code POST /documents}, pattern A: {@code SINGLE} for one signer, {@code ANY_ORDER} for more
     * (DEC-10, ACT-72). {@code jenis}: the kind of document, mapped to Tawqi's document type.
     */
    public Dokumen ajukan(byte[] pdf, String referensi, String judul, LocalDate tanggal, String jenis,
                          List<PenandaKirim> penanda) {
        if (penanda.isEmpty()) {
            throw new IllegalArgumentException("pengajuan tanpa penanda tangan");
        }
        List<Map<String, Object>> daftar = penanda.stream().map(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("username", p.kode());
            m.put("signaturePlacement", Map.of("page", p.kotak().page(), "x", p.kotak().x(), "y", p.kotak().y(),
                "width", p.kotak().width(), "height", p.kotak().height()));
            return m;
        }).toList();
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("externalReference", referensi);
        metadata.put("documentType", pengaturan.jenisDokumen(jenis));
        metadata.put("title", judul);
        metadata.put("subject", Map.of("name", judul));
        metadata.put("issueDate", tanggal.toString());
        metadata.put("signers", daftar);
        metadata.put("workflow", daftar.size() == 1 ? "SINGLE" : "ANY_ORDER");
        metadata.put("callbackUrl", pengaturan.urlCallback());
        HttpHeaders kepalaBerkas = new HttpHeaders();
        kepalaBerkas.setContentType(MediaType.APPLICATION_PDF);
        kepalaBerkas.setContentDisposition(ContentDisposition.formData().name("file").filename(jenis + ".pdf").build());
        HttpHeaders kepalaMetadata = new HttpHeaders();
        kepalaMetadata.setContentType(MediaType.APPLICATION_JSON);
        MultiValueMap<String, Object> isi = new LinkedMultiValueMap<>();
        isi.add("file", new HttpEntity<>(pdf, kepalaBerkas));
        isi.add("metadata", new HttpEntity<>(metadata, kepalaMetadata));
        return panggil(() -> http.post().uri("/documents").contentType(MediaType.MULTIPART_FORM_DATA)
            .body(isi).retrieve().body(Dokumen.class));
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
            throw new TawqiGagal(0, "Tawqi tidak dapat dihubungi: " + e.getMessage());
        }
    }

    private static String uraian(HttpStatusCode status, String isi) {
        return "Tawqi menjawab " + status.value() + (isi == null || isi.isBlank() ? "" : ": " + isi);
    }
}
