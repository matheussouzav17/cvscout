package pt.cvscout.cv;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Validação e extração de texto de PDFs com Apache PDFBox. */
public final class PdfTexto {

    public static final int TAMANHO_MAXIMO = 5 * 1024 * 1024;
    static final int MINIMO_CARACTERES = 50;
    private static final byte[] ASSINATURA = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private PdfTexto() {
    }

    /** Recusa ficheiros acima de 5 MB ou que não comecem pela assinatura %PDF-. */
    public static void validar(byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > TAMANHO_MAXIMO || !temAssinatura(bytes)) {
            throw new PdfInvalidoException("ficheiro_invalido", "O ficheiro tem de ser um PDF até 5 MB.");
        }
    }

    /** Texto do PDF. Lança pdf_sem_texto se for (quase) só imagem e pdf_corrompido se não abrir. */
    public static String extrair(byte[] bytes) {
        String texto;
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            texto = new PDFTextStripper().getText(doc);
        } catch (IOException e) {
            throw new PdfInvalidoException("pdf_corrompido", "PDF corrompido");
        }
        if (texto.replaceAll("\\s", "").length() < MINIMO_CARACTERES) {
            throw new PdfInvalidoException("pdf_sem_texto", "PDF sem texto (possivelmente digitalizado)");
        }
        return texto.replace("\u0000", "").strip();
    }

    private static boolean temAssinatura(byte[] bytes) {
        if (bytes.length < ASSINATURA.length) {
            return false;
        }
        for (int i = 0; i < ASSINATURA.length; i++) {
            if (bytes[i] != ASSINATURA[i]) {
                return false;
            }
        }
        return true;
    }
}
