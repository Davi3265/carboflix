package com.example.demo.config;

import com.example.demo.ia.LangChain4jLlmClient;
import com.example.demo.ia.LlmClient;
import dev.langchain4j.model.anthropic.AnthropicChatModel;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import java.time.Duration;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cria o cliente de IA a partir das variáveis de ambiente (veja o
 * {@code application.properties}):
 *
 * <ul>
 *   <li>{@code LLM_PROVIDER}: {@code claude} (padrão) ou {@code openai}. O
 *       {@code openai} também atende qualquer API compatível com a da OpenAI
 *       (Gemini, Ollama...) informando {@code LLM_BASE_URL}.</li>
 *   <li>{@code LLM_API_KEY}: a chave. <b>Sem ela a aplicação sobe normalmente</b>
 *       e a recomendação responde só pelas regras.</li>
 *   <li>{@code LLM_MODEL}: opcional; padrão {@code claude-haiku-5-5} ou {@code gpt-4o-mini}.</li>
 *   <li>{@code LLM_TIMEOUT_SEGUNDOS}: opcional; padrão 10.</li>
 * </ul>
 *
 * <p>A chave nunca vai para o front nem para o repositório: só existe na
 * variável de ambiente do servidor (no Render, em Environment).
 */
@Configuration
public class LlmConfig {

    private static final Logger log = LoggerFactory.getLogger(LlmConfig.class);

    @Bean
    public LlmClient llmClient(@Value("${llm.provider:claude}") String provedor,
                               @Value("${llm.api-key:}") String apiKey,
                               @Value("${llm.model:}") String modelo,
                               @Value("${llm.base-url:}") String baseUrl,
                               @Value("${llm.timeout-segundos:10}") int timeoutSegundos) {
        if (apiKey == null || apiKey.isBlank()) {
            log.info("LLM_API_KEY não configurada: a recomendação vai usar só as regras.");
            return new LangChain4jLlmClient(null);
        }

        Duration timeout = Duration.ofSeconds(timeoutSegundos);
        String provedorNormalizado = provedor == null ? "" : provedor.trim().toLowerCase(Locale.ROOT);
        ChatModel chatModel = switch (provedorNormalizado) {
            case "claude", "anthropic" -> criarClaude(apiKey, modelo, baseUrl, timeout);
            case "openai" -> criarOpenAi(apiKey, modelo, baseUrl, timeout);
            default -> null;
        };

        if (chatModel == null) {
            log.warn("LLM_PROVIDER '{}' não reconhecido (use claude ou openai): a recomendação vai usar só as regras.",
                    provedor);
            return new LangChain4jLlmClient(null);
        }

        log.info("Recomendação com IA ativada: provedor {}.", provedorNormalizado);
        return new LangChain4jLlmClient(chatModel);
    }

    private ChatModel criarClaude(String apiKey, String modelo, String baseUrl, Duration timeout) {
        // Sem temperature: os modelos atuais do Claude recusam esse parâmetro
        // ("temperature is deprecated for this model").
        AnthropicChatModel.AnthropicChatModelBuilder builder = AnthropicChatModel.builder()
                .apiKey(apiKey)
                .modelName(modelo.isBlank() ? "claude-haiku-5-5" : modelo)
                .maxTokens(800)
                .timeout(timeout)
                // Sem novas tentativas: se a API falhar, o fallback responde na hora
                // em vez de o usuário esperar várias vezes o timeout.
                .maxRetries(0);
        if (!baseUrl.isBlank()) {
            builder.baseUrl(baseUrl);
        }
        return builder.build();
    }

    private ChatModel criarOpenAi(String apiKey, String modelo, String baseUrl, Duration timeout) {
        OpenAiChatModel.OpenAiChatModelBuilder builder = OpenAiChatModel.builder()
                .apiKey(apiKey)
                .modelName(modelo.isBlank() ? "gpt-4o-mini" : modelo)
                .temperature(0.2)
                .maxTokens(800)
                .timeout(timeout)
                .maxRetries(0);
        if (!baseUrl.isBlank()) {
            builder.baseUrl(baseUrl);
        }
        return builder.build();
    }
}
