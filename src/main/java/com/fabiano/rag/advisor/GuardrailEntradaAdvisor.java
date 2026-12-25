package com.fabiano.rag.advisor;

import com.fabiano.rag.domain.enums.EtapaVerificacao;
import com.fabiano.rag.port.VerificacaoDeConteudo;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;

public record GuardrailEntradaAdvisor(VerificacaoDeConteudo verificacao) implements CallAdvisor {

    public static final int ORDEM = -10;

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        var prompt = request.prompt();
        var resultado = verificacao.verificar(prompt.getUserMessage().getText(), EtapaVerificacao.ENTRADA);
        return switch (resultado.acao()) {
            case PERMITIDO -> chain.nextCall(request);
            case MASCARADO -> chain.nextCall(request.mutate()
                    .context(RespostaGuardrail.ENTRADA_MASCARADA, true)
                    .prompt(prompt.augmentUserMessage(resultado.textoTratado())).build());
            case BLOQUEADO -> RespostaGuardrail.bloquear(request.context(),
                    "Sua pergunta foi bloqueada pelas políticas de uso do Tutor.");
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
