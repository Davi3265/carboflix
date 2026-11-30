package com.example.demo.ia;

/**
 * Ponto único de acesso ao modelo de linguagem (LLM). O serviço de
 * recomendação depende só desta interface, então trocar de provedor
 * (Claude, OpenAI ou qualquer API compatível com a da OpenAI) é só
 * configuração, sem mexer no serviço. A implementação usada é a
 * {@link LangChain4jLlmClient}, criada em {@code config.LlmConfig}.
 */
public interface LlmClient {

    /** {@code false} quando nenhuma chave de API foi configurada: a recomendação usa só as regras. */
    boolean estaConfigurado();

    /**
     * Envia as instruções (mensagem de sistema) e os dados (mensagem do
     * usuário) e devolve o texto respondido pelo modelo. Lança exceção em
     * caso de falha (timeout, chave inválida, sem cota...).
     */
    String conversar(String instrucoes, String mensagem);
}
