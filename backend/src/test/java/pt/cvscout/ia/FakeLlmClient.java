package pt.cvscout.ia;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** LLM falsa para os testes: devolve respostas programadas por ordem e regista o que lhe foi enviado. */
public class FakeLlmClient implements LlmClient {

    public record Chamada(String instrucoes, String conteudo) {
    }

    private static final String FALHA = "\u0000FALHA";

    private final Deque<String> respostas = new ArrayDeque<>();
    private final List<Chamada> chamadas = new ArrayList<>();

    public synchronized FakeLlmClient responder(String json) {
        respostas.addLast(json);
        return this;
    }

    public synchronized FakeLlmClient falhar() {
        respostas.addLast(FALHA);
        return this;
    }

    public synchronized List<Chamada> chamadas() {
        return List.copyOf(chamadas);
    }

    public synchronized void limpar() {
        respostas.clear();
        chamadas.clear();
    }

    @Override
    public synchronized String completarJson(String instrucoes, String conteudo) {
        chamadas.add(new Chamada(instrucoes, conteudo));
        String resposta = respostas.pollFirst();
        if (resposta == null) {
            throw new IllegalStateException("FakeLlmClient sem resposta programada");
        }
        if (FALHA.equals(resposta)) {
            throw new LlmIndisponivelException("falha simulada", null);
        }
        return resposta;
    }
}
