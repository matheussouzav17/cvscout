package pt.cvscout.ia;

/**
 * Acesso a uma LLM. Isolado numa interface para poder trocar de fornecedor
 * e para os testes usarem uma implementação falsa (nunca chamam uma LLM real).
 */
public interface LlmClient {

    /**
     * Envia instruções (prompt de sistema) e conteúdo, e devolve o texto da resposta, que se espera ser JSON.
     *
     * @throws LlmIndisponivelException em falha de rede, timeout ou erro do fornecedor
     */
    String completarJson(String instrucoes, String conteudo);
}
