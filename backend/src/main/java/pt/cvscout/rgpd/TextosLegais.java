package pt.cvscout.rgpd;

/** Textos mostrados ao candidato. Ficam guardados com o consentimento para provar o que foi aceite. */
public final class TextosLegais {

    private TextosLegais() {
    }

    public static final String AVISO_IA = "Este processo usa inteligência artificial para apoiar o recrutador. "
            + "A decisão final é sempre tomada por uma pessoa.";

    public static final String CONSENTIMENTO = "Autorizo o tratamento dos meus dados pessoais, incluindo o meu "
            + "currículo, por %s, para efeitos de recrutamento. Os dados são guardados durante %d meses e depois "
            + "apagados. Posso pedir a remoção a qualquer momento através do link que recebo por e-mail. "
            + AVISO_IA;

    public static String consentimento(String nomeEmpresa, int retencaoMeses) {
        return CONSENTIMENTO.formatted(nomeEmpresa, retencaoMeses);
    }
}
