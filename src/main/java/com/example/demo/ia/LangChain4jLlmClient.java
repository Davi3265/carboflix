package com.example.demo.ia;

import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import java.util.List;

/**
 * {@link LlmClient} sobre o {@link ChatModel} do LangChain4j. O
 * {@code ChatModel} já tem uma implementação por provedor
 * ({@code AnthropicChatModel}, {@code OpenAiChatModel}); a escolha é feita
 * em {@code config.LlmConfig} pela variável {@code LLM_PROVIDER}.
 *
 * <p>Com {@code chatModel == null} (sem chave de API) o cliente fica
 * desligado e a recomendação responde só com as regras.
 */
public class LangChain4jLlmClient implements LlmClient {

    private final ChatModel chatModel;

    public LangChain4jLlmClient(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public boolean estaConfigurado() {
        return chatModel != null;
    }

    @Override
    public String conversar(String instrucoes, String mensagem) {
        if (chatModel == null) {
            throw new IllegalStateException("Nenhum provedor de IA configurado.");
        }
        return chatModel.chat(List.of(SystemMessage.from(instrucoes), UserMessage.from(mensagem)))
                .aiMessage()
                .text();
    }
}
