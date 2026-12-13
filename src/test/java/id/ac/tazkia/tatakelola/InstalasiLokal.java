package id.ac.tazkia.tatakelola;

import id.ac.tazkia.tatakelola.akses.LayananAkses;
import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Peran;
import id.ac.tazkia.tatakelola.integrasi.LayananAplikasi;
import id.ac.tazkia.tatakelola.kegiatan.PortalTawqi;
import id.ac.tazkia.tatakelola.organisasi.ImporSejarah;
import id.ac.tazkia.tatakelola.register.ImporRegister;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Runs this application with the fabricated institution, against the Tawqi sandbox, for the
 * developers of an application that calls its API (docs/api/uji-lokal.md). On an empty database it
 * loads the history and the code lists, registers the calling application, and writes its key and
 * callback secret to a file only the owner can read. On a filled one it only starts. The database and
 * the files are its own, beside those of {@code spring-boot:run}; {@code drop database
 * tatakelola_lokal} starts over.
 *
 * <pre>./mvnw -q test-compile exec:java -Dexec.classpathScope=test \
 *   -Dexec.mainClass=id.ac.tazkia.tatakelola.InstalasiLokal -Dexec.args="siakad http://localhost:3000/callback"</pre>
 */
public final class InstalasiLokal {

    /** Which issuers may use each type, in the sample code lists, among those students and lecturers meet. */
    private static final Map<String, List<String>> IZIN = Map.of("S", List.of("KET", "WK1", "WK2", "AAK", "SI", "TI"),
        "MEMO", List.of("KET", "WK1", "WK2", "AAK", "SI", "TI"), "ST", List.of("KET", "WK1", "WK2"), "SK", List.of("KET"));

    /** The PostgreSQL of compose.yml, with the development account of application-dev.yml. */
    private static final String SERVER = "jdbc:postgresql://localhost:5433/";
    private static final String BASIS_DATA = "tatakelola_lokal";

    private InstalasiLokal() {
    }

    private static void siapkanBasisData() {
        JdbcClient server = JdbcClient.create(new DriverManagerDataSource(SERVER + "tatakelola", "tatakelola", "tatakelola"));
        if (!server.sql("select exists (select 1 from pg_database where datname = ?)").param(BASIS_DATA).query(Boolean.class).single()) {
            server.sql("create database " + BASIS_DATA).update();
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Dua argumen: kode aplikasi pemanggil, dan alamat callback-nya.");
        }
        Path rahasia = Path.of("data", "lokal", args[0] + ".env");
        siapkanBasisData();
        Map.of("spring.profiles.active", "dev",
            "spring.datasource.url", SERVER + BASIS_DATA,
            "tatakelola.berkas.direktori", "./data/lokal/berkas",
            "tatakelola.tawqi.url", PortalTawqi.API,
            "tatakelola.tawqi.kunci-api", PortalTawqi.KUNCI_API,
            "tatakelola.tawqi.kunci-pemegang", PortalTawqi.TOKEN_ADMIN,
            "tatakelola.tawqi.rahasia-webhook", PortalTawqi.RAHASIA_WEBHOOK,
            "tatakelola.tawqi.url-callback", "http://host.docker.internal:8180/tawqi/webhook",
            // The sandbox follows the real clock, so numbers are given in the year of the run.
            "tatakelola.register.tahun-awal", String.valueOf(LocalDate.now().getYear())).forEach(System::setProperty);
        ConfigurableApplicationContext app = SpringApplication.run(TataKelolaApplication.class);
        JdbcClient db = app.getBean(JdbcClient.class);
        if (db.sql("select exists (select 1 from perubahan)").query(Boolean.class).single()) {
            System.out.println("Basis data sudah berisi; kunci yang dibuat saat pengisian ada di " + rahasia.toAbsolutePath());
            return;
        }
        DataUji.pasangPelaku(db);
        try {
            isi(app, args[0], args[1], rahasia);
        } finally {
            Pelaku.hapus();
        }
        System.out.println("Siap di http://localhost:8180. Kunci dan rahasia callback: " + rahasia.toAbsolutePath());
    }

    private static void isi(ConfigurableApplicationContext app, String kode, String callback, Path rahasia) throws IOException {
        // In the sample only some positions sign in Tawqi; student letters need the head of academic administration too.
        String tanpa = "kode: KABAG-AAK,";
        String sejarah = teks("/organisasi/sejarah-contoh.yaml");
        if (!sejarah.contains(tanpa)) {
            throw new IllegalStateException("sejarah-contoh.yaml tidak lagi memuat " + tanpa);
        }
        ImporSejarah.Hasil h = app.getBean(ImporSejarah.class).impor(new ByteArrayInputStream(
            sejarah.replace(tanpa, tanpa + " kode_tawqi: kabag.aak,").getBytes(StandardCharsets.UTF_8)));
        app.getBean(ImporRegister.class).impor(new ByteArrayInputStream(
            teks("/register/register-contoh.yaml").getBytes(StandardCharsets.UTF_8)));
        LayananAkses akses = app.getBean(LayananAkses.class);
        akses.beriPeran(h.id("wati"), Peran.ADMIN_ORGANISASI, "Instalasi lokal");
        akses.beriPeran(h.id("wati"), Peran.ADMIN_SISTEM, "Instalasi lokal");

        LayananAplikasi aplikasi = app.getBean(LayananAplikasi.class);
        UUID id = aplikasi.daftarkan(new LayananAplikasi.Isian(kode, "Aplikasi " + kode, h.id("wati"), callback, true, true));
        List<String> klas = app.getBean(JdbcClient.class).sql("select kode from klasifikasi").query(String.class).list();
        IZIN.forEach((jenis, penerbit) -> penerbit.forEach(p -> klas.forEach(k -> aplikasi.beriIzin(id, jenis, p, k))));
        Files.createDirectories(rahasia.getParent());
        Files.deleteIfExists(rahasia);
        Files.createFile(rahasia, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        Files.writeString(rahasia, """
            TATA_KELOLA_URL=http://localhost:8180/api/v1/integrasi
            TATA_KELOLA_KUNCI=%s
            TATA_KELOLA_RAHASIA_CALLBACK=%s
            """.formatted(aplikasi.buatKunci(id, "Lokal", LocalDate.now().plusDays(180)), aplikasi.rahasiaCallback(id)));
    }

    private static String teks(String jalur) throws IOException {
        try (InputStream in = InstalasiLokal.class.getResourceAsStream(jalur)) {
            if (in == null) {
                throw new IOException("Tidak ada " + jalur);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
