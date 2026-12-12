package id.ac.tazkia.tatakelola.integrasi;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** The callback address of an application, over HTTP: keeps what arrives, answers what the test sets. */
public final class PenerimaUji implements AutoCloseable {

    public record Kiriman(String id, String waktu, String tanda, String badan) {
    }

    private final HttpServer server;
    private final List<Kiriman> diterima = new CopyOnWriteArrayList<>();
    private volatile int jawaban = 200;

    public PenerimaUji() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext("/callback", x -> {
            diterima.add(new Kiriman(x.getRequestHeaders().getFirst("X-TataKelola-Delivery"),
                x.getRequestHeaders().getFirst("X-TataKelola-Timestamp"),
                x.getRequestHeaders().getFirst("X-TataKelola-Signature"),
                new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            x.sendResponseHeaders(jawaban, -1);
            x.close();
        });
        server.start();
    }

    public String url() {
        return "http://localhost:" + server.getAddress().getPort() + "/callback";
    }

    public void jawab(int status) {
        jawaban = status;
    }

    public List<Kiriman> diterima() {
        return List.copyOf(diterima);
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
