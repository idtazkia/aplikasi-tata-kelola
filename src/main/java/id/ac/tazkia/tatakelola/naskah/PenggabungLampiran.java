package id.ac.tazkia.tatakelola.naskah;

import id.ac.tazkia.tatakelola.organisasi.PerubahanDitolak;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.multipdf.LayerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.util.Matrix;
import org.springframework.stereotype.Component;

/**
 * Joins the attachments of a decree or a letter to it, so the signature covers both (DEC-18; Module 4
 * design section 3). The decree comes first, which keeps the page number of its signature box.
 * Pages are taken as they are, landscape ones included. Each is made taller by a strip that names
 * the decree, so nothing printed on the page is covered.
 */
@Component
public class PenggabungLampiran {

    /** Height of the strip above an attachment page, in points. */
    private static final float TINGGI = 20;

    private final PenyusunNaskah penyusun;

    PenggabungLampiran(PenyusunNaskah penyusun) {
        this.penyusun = penyusun;
    }

    /** Refuses a file that cannot be joined without losing something, when it is added to a draft. */
    public static void periksa(String nama, byte[] isi) {
        try (PDDocument d = Loader.loadPDF(isi)) {
            if (d.getNumberOfPages() == 0) {
                throw new PerubahanDitolak("lampiran_tidak_terbaca", "Berkas " + nama + " tidak memuat halaman.");
            }
            if (d.isEncrypted()) {
                throw terkunci(nama);
            }
            PDAcroForm formulir = d.getDocumentCatalog().getAcroForm(null);
            if (formulir != null && (formulir.hasXFA() || !formulir.getFields().isEmpty())) {
                throw new PerubahanDitolak("lampiran_formulir", "Berkas " + nama + " memuat kolom isian atau tanda tangan "
                    + "digital, yang hilang bila digabungkan. Cetak berkas itu ke PDF, lalu unggah hasilnya.");
            }
        } catch (org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException e) {
            throw terkunci(nama);
        } catch (IOException e) {
            throw new PerubahanDitolak("lampiran_tidak_terbaca", "Berkas " + nama + " rusak: " + e.getMessage());
        }
    }

    private static PerubahanDitolak terkunci(String nama) {
        return new PerubahanDitolak("lampiran_terkunci",
            "Berkas " + nama + " dikunci dengan kata sandi atau pembatasan. Simpan ulang tanpa kunci, lalu unggah hasilnya.");
    }

    /**
     * {@code utama} followed by {@code lampiran} in order, each page named after it and marked while it is a
     * draft. {@code naskah}: the kind and the signing position, such as "Keputusan Ketua".
     */
    public byte[] gabung(byte[] utama, List<byte[]> lampiran, String naskah, String nomor, String tanggal, boolean draf) {
        if (lampiran.isEmpty()) {
            return utama;
        }
        List<PDDocument> sumber = new ArrayList<>();
        try (PDDocument hasil = Loader.loadPDF(utama)) {
            List<PDPage> halaman = new ArrayList<>();
            List<Map<String, Object>> baris = new ArrayList<>();
            for (int i = 0; i < lampiran.size(); i++) {
                PDDocument d = Loader.loadPDF(lampiran.get(i));
                sumber.add(d);
                hasil.setVersion(Math.max(hasil.getVersion(), d.getVersion()));
                int n = 0;
                for (PDPage asal : d.getPages()) {
                    PDPage p = hasil.importPage(asal);
                    // Links lead to pages of the attachment's own file; its structure tree stays behind.
                    List<PDAnnotation> tetap = p.getAnnotations().stream().filter(a -> !(a instanceof PDAnnotationLink)).toList();
                    p.setAnnotations(new ArrayList<>(tetap));
                    p.getCOSObject().removeItem(COSName.STRUCT_PARENTS);
                    halaman.add(p);
                    Map<String, Object> b = new LinkedHashMap<>();
                    b.put("lebar", tegak(p) ? p.getCropBox().getWidth() : p.getCropBox().getHeight());
                    b.put("urutan", lampiran.size() == 1 ? null : i + 1);
                    b.put("nomor", ++n);
                    b.put("jumlah", d.getNumberOfPages());
                    baris.add(b);
                }
            }
            PDDocument pita = Loader.loadPDF(penyusun.susunTanpaTanda("identitas_lampiran",
                Map.of("tinggi", TINGGI, "naskah", naskah, "nomor", nomor, "tanggal", tanggal, "halaman", baris), draf));
            sumber.add(pita);
            if (pita.getNumberOfPages() != halaman.size()) {
                throw new IllegalStateException("pita lampiran %d halaman untuk %d halaman lampiran"
                    .formatted(pita.getNumberOfPages(), halaman.size()));
            }
            LayerUtility lapis = new LayerUtility(hasil);
            for (int i = 0; i < halaman.size(); i++) {
                pasang(hasil, halaman.get(i), lapis.importPageAsForm(pita, i));
            }
            ByteArrayOutputStream keluar = new ByteArrayOutputStream();
            hasil.save(keluar);
            return keluar.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            // Imported pages read from their own files until the result is written.
            for (PDDocument d : sumber) {
                org.apache.pdfbox.io.IOUtils.closeQuietly(d);
            }
        }
    }

    private static boolean tegak(PDPage p) {
        return p.getRotation() % 180 == 0;
    }

    /** Extends the page at the edge shown on top, which depends on its rotation, and draws the strip there. */
    private static void pasang(PDDocument d, PDPage p, PDFormXObject pita) throws IOException {
        PDRectangle k = p.getCropBox();
        float x0 = k.getLowerLeftX();
        float y0 = k.getLowerLeftY();
        float x1 = k.getUpperRightX();
        float y1 = k.getUpperRightY();
        Matrix m;
        switch (p.getRotation()) {
            case 0 -> {
                m = new Matrix(1, 0, 0, 1, x0, y1);
                y1 += TINGGI;
            }
            case 90 -> {
                m = new Matrix(0, 1, -1, 0, x0, y0);
                x0 -= TINGGI;
            }
            case 180 -> {
                m = new Matrix(-1, 0, 0, -1, x1, y0);
                y0 -= TINGGI;
            }
            case 270 -> {
                m = new Matrix(0, -1, 1, 0, x1, y1);
                x1 += TINGGI;
            }
            default -> throw new IllegalStateException("putaran halaman tidak dikenal: " + p.getRotation());
        }
        PDRectangle luas = new PDRectangle(x0, y0, x1 - x0, y1 - y0);
        p.setMediaBox(luas);
        p.setCropBox(luas);
        for (COSName kotak : List.of(COSName.TRIM_BOX, COSName.BLEED_BOX, COSName.ART_BOX)) {
            p.getCOSObject().removeItem(kotak);
        }
        try (PDPageContentStream c = new PDPageContentStream(d, p, PDPageContentStream.AppendMode.APPEND, true, true)) {
            c.transform(m);
            c.drawForm(pita);
        }
    }
}
