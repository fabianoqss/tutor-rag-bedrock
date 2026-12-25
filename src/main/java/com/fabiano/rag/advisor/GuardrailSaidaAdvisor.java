package com.fabiano.rag.advisor;

import com.fabiano.rag.domain.enums.EtapaVerificacao;
import com.fabiano.rag.port.VerificacaoDeConteudo;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;

public record GuardrailSaidaAdvisor(VerificacaoDeConteudo verificacao) implements CallAdvisor {

    public static final int ORDEM = ContextoObrigatorioAdvisor.ORDEM + 10;

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        var resposta = chain.nextCall(request);
        String texto = resposta.chatResponse().getResult().getOutput().getText();
        var resultado = verificacao.verificar(texto, EtapaVerificacao.SAIDA);
        return switch (resultado.acao()) {
            case PERMITIDO -> resposta;
            case MASCARADO -> resposta.mutate().chatResponse(RespostaGuardrail.criar(resultado.textoTratado())).build();
            case BLOQUEADO -> RespostaGuardrail.bloquear(resposta.context(),
                    "A resposta foi bloqueada pelas políticas de uso do Tutor.");
        };
    }

    @Override
    public String getName() {
        return getClass().getSimpleName();
    }

    @Override
    public int getOrder() {
        return ORDEM;
    }
}
