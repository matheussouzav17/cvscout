package pt.cvscout.cv;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PdfTextoTest {

    @Test
    void extraiTextoDeUmPdfNormal() {
        byte[] pdf = TestPdfs.cvNormal();

        assertThatCode(() -> PdfTexto.validar(pdf)).doesNotThrowAnyException();
        assertThat(PdfTexto.extrair(pdf)).contains("Ana Sousa").contains("Spring Boot");
    }

    @Test
    void pdfSoComImagemNaoTemTexto() {
        assertThatThrownBy(() -> PdfTexto.extrair(TestPdfs.soImagem()))
                .isInstanceOf(PdfInvalidoException.class)
                .extracting("codigo").isEqualTo("pdf_sem_texto");
    }

    @Test
    void ficheiroSemAssinaturaPdfEInvalido() {
        assertThatThrownBy(() -> PdfTexto.validar(TestPdfs.falso()))
                .isInstanceOf(PdfInvalidoException.class)
                .extracting("codigo").isEqualTo("ficheiro_invalido");
    }

    @Test
    void ficheiroAcimaDe5MbEInvalido() {
        byte[] grande = new byte[5 * 1024 * 1024 + 1];
        Arrays.fill(grande, (byte) ' ');
        System.arraycopy("%PDF-".getBytes(), 0, grande, 0, 5);

        assertThatThrownBy(() -> PdfTexto.validar(grande))
                .isInstanceOf(PdfInvalidoException.class)
                .extracting("codigo").isEqualTo("ficheiro_invalido");
    }

    @Test
    void assinaturaPdfMasConteudoCorrompido() {
        byte[] corrompido = "%PDF-1.7 lixo lixo lixo".getBytes();

        assertThatCode(() -> PdfTexto.validar(corrompido)).doesNotThrowAnyException();
        assertThatThrownBy(() -> PdfTexto.extrair(corrompido))
                .isInstanceOf(PdfInvalidoException.class)
                .extracting("codigo").isEqualTo("pdf_corrompido");
    }
}
