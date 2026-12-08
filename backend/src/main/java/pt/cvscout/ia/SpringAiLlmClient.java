package pt.cvscout.ia;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Implementação real com Spring AI (API compatível com OpenAI: OpenAI, Gemini, Groq, OpenRouter, Ollama...). */
@Component
@Profile("!test")
public class SpringAiLlmClient implements LlmClient {

    static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final ChatClient chatClient;

    public SpringAiLlmClient(ChatClient.Builder builder) {
        this.chatClient = builder
                .defaultOptions(ChatOptions.builder().temperature(0.0))
                .build();
    }

    @Override
    public String completarJson(String instrucoes, String conteudo) {
        try {
            String resposta = CompletableFuture
                    .supplyAsync(() -> chatClient.prompt().system(instrucoes).user(conteudo).call().content())
                    .get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            if (resposta == null || resposta.isBlank()) {
                throw new LlmIndisponivelException("A LLM devolveu uma resposta vazia", null);
            }
            return resposta;
        } catch (TimeoutException e) {
            throw new LlmIndisponivelException("A LLM não respondeu em " + TIMEOUT.toSeconds() + " s", e);
        } catch (ExecutionException e) {
            throw new LlmIndisponivelException("Erro ao chamar a LLM: " + e.getCause().getMessage(), e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmIndisponivelException("Chamada à LLM interrompida", e);
        }
    }
}
