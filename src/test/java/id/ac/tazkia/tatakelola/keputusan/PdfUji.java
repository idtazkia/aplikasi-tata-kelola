package id.ac.tazkia.tatakelola.keputusan;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDTextField;

/** PDF files for attachments: pages with a line of text, of any size and rotation. */
public final class PdfUji {

    private PdfUji() {
    }

    /** One page per text; {@code putar}: the pages' rotation. */
    public static byte[] halaman(PDRectangle ukuran, int putar, String... teks) {
        return buat(ukuran, putar, d -> { }, teks);
    }

    public static byte[] terkunci() {
        return buat(PDRectangle.A4, 0, d -> {
            StandardProtectionPolicy p = new StandardProtectionPolicy("pemilik", "", new AccessPermission());
            d.protect(p);
        }, "terkunci");
    }

    public static byte[] formulir() {
        return buat(PDRectangle.A4, 0, d -> {
            PDAcroForm f = new PDAcroForm(d);
            d.getDocumentCatalog().setAcroForm(f);
            PDTextField t = new PDTextField(f);
            t.setPartialName("nama");
            f.setFields(java.util.List.of(t));
        }, "formulir");
    }

    /** One page with an image resource of the given data. */
    public static byte[] denganData(byte[] data) {
        return buat(PDRectangle.A4, 0, d -> {
            org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject g = new org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject(
                d, new java.io.ByteArrayInputStream(data), org.apache.pdfbox.cos.COSName.FLATE_DECODE, 1024, data.length / 1024, 8,
                org.apache.pdfbox.pdmodel.graphics.color.PDDeviceGray.INSTANCE);
            d.getPage(0).getResources().add(g);
        }, "besar");
    }

    private interface Ubah {
        void pada(PDDocument d) throws IOException;
    }

    private static byte[] buat(PDRectangle ukuran, int putar, Ubah ubah, String... teks) {
        try (PDDocument d = new PDDocument()) {
            for (String t : teks) {
                PDPage p = new PDPage(ukuran);
                p.setRotation(putar);
                d.addPage(p);
                try (PDPageContentStream c = new PDPageContentStream(d, p)) {
                    c.beginText();
                    c.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    c.newLineAtOffset(72, 72);
                    c.showText(t);
                    c.endText();
                }
            }
            ubah.pada(d);
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            d.save(o);
            return o.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
