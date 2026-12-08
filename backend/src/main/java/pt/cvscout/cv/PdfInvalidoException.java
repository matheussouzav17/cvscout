package pt.cvscout.cv;

/** PDF recusado ou ilegível. Códigos: ficheiro_invalido, pdf_sem_texto, pdf_corrompido. */
public class PdfInvalidoException extends RuntimeException {

    private final String codigo;

    public PdfInvalidoException(String codigo, String mensagem) {
        super(mensagem);
        this.codigo = codigo;
    }

    public String getCodigo() {
        return codigo;
    }
}
