package pt.cvscout.cv;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Gera PDFs de teste em memória (CVs fictícios), sem ficheiros binários no repositório. */
public final class TestPdfs {

    private TestPdfs() {
    }

    /** CV fictício de exemplo, com texto suficiente para ser lido. */
    public static byte[] cvNormal() {
        return comTexto(
                "Ana Sousa - Programadora",
                "ana.sousa@exemplo.pt | 912 345 678",
                "Experiencia: Programadora Java na Empresa Ficticia, 2023-03 ate hoje.",
                "Competencias: Java, Spring Boot, SQL, Git.",
                "Formacao: Licenciatura em Engenharia Informatica, 2022.",
                "Idiomas: Portugues nativo, Ingles C1.");
    }

    /** PDF com as linhas de texto dadas (fonte Helvetica, sem acentos). */
    public static byte[] comTexto(String... linhas) {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                cs.setLeading(14);
                cs.newLineAtOffset(50, 740);
                for (String linha : linhas) {
                    cs.showText(linha);
                    cs.newLine();
                }
                cs.endText();
            }
            return guardar(doc);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** PDF só com uma imagem, como um CV digitalizado: não tem texto extraível. */
    public static byte[] soImagem() {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            PDImageXObject img = LosslessFactory.createFromImage(doc, new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB));
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.drawImage(img, 50, 600);
            }
            return guardar(doc);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Ficheiro de texto simples, como alguém que renomeia um .txt ou .exe para .pdf. */
    public static byte[] falso() {
        return "isto nao e um pdf, apenas texto".getBytes();
    }

    private static byte[] guardar(PDDocument doc) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        doc.save(out);
        return out.toByteArray();
    }
}
