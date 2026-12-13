package id.ac.tazkia.tatakelola.bersama;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

/**
 * Stored files (Register design, section 4): signed documents now, evidence files later. A file is
 * stored under its SHA-256 in the directory named by {@code tatakelola.berkas.direktori}, never
 * under a name a user chose, and checked against that hash when read. The same content stored
 * twice is one file.
 */
@Component
public class PenyimpananBerkas {

    /**
     * @param direktori  directory on the server
     * @param ukuranMaks largest upload, see {@link FilterUnggahan}; both required, no default
     */
    @ConfigurationProperties("tatakelola.berkas")
    @Validated
    public record Pengaturan(@NotBlank String direktori, @NotNull DataSize ukuranMaks) {
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(Pengaturan.class)
    static class Konfigurasi {
    }

    private final Path akar;

    PenyimpananBerkas(Pengaturan pengaturan) throws IOException {
        this.akar = Files.createDirectories(Path.of(pengaturan.direktori()));
    }

    /** Stores the content and returns its SHA-256 in hex. */
    public String simpan(byte[] isi) {
        String hash = sha256(isi);
        Path tujuan = jalur(hash);
        if (Files.exists(tujuan)) {
            return hash;
        }
        try {
            Files.createDirectories(tujuan.getParent());
            Path sementara = Files.createTempFile(tujuan.getParent(), hash, ".tmp");
            Files.write(sementara, isi);
            Files.move(sementara, tujuan, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("Berkas " + hash + " tidak dapat disimpan", e);
        }
        return hash;
    }

    /** The stored content; fails when the file is missing or no longer matches its hash. */
    public byte[] baca(String hash) {
        byte[] isi;
        try {
            isi = Files.readAllBytes(jalur(hash));
        } catch (IOException e) {
            throw new UncheckedIOException("Berkas " + hash + " tidak dapat dibaca", e);
        }
        if (!sha256(isi).equals(hash)) {
            throw new IllegalStateException("Berkas " + hash + " tidak cocok dengan hash-nya");
        }
        return isi;
    }

    private Path jalur(String hash) {
        if (!hash.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Hash tidak sah: " + hash);
        }
        return akar.resolve(hash.substring(0, 2)).resolve(hash);
    }

    public static String sha256(byte[] isi) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(isi));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
