package com.fabiano.rag.advisor;

import com.fabiano.rag.domain.enums.AcaoVerificacao;
import com.fabiano.rag.domain.enums.EtapaVerificacao;
import com.fabiano.rag.domain.model.ResultadoVerificacao;
import com.fabiano.rag.port.VerificacaoDeConteudo;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.prompt.Prompt;
import software.amazon.awssdk.core.exception.SdkClientException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GuardrailAdvisorTest {

    private final VerificacaoDeConteudo porta = mock(VerificacaoDeConteudo.class);
    private final CallAdvisorChain cadeia = mock(CallAdvisorChain.class);
    private final ChatClientRequest pedido = ChatClientRequest.builder().prompt(new Prompt("original")).build();
    private final ChatClientResponse resposta = ChatClientResponse.builder()
            .chatResponse(RespostaGuardrail.criar("modelo")).build();

    @Test
    void bloqueiaAntesDeBuscar() {
        when(porta.verificar("original", EtapaVerificacao.ENTRADA))
                .thenReturn(new ResultadoVerificacao(AcaoVerificacao.BLOQUEADO, "", List.of("content")));
        var resultado = new GuardrailEntradaAdvisor(porta).adviseCall(pedido, cadeia);
        assertThat(resultado.context()).containsEntry(RespostaGuardrail.BLOQUEADA, true);
        assertThat(resultado.chatResponse().getResult().getOutput().getText())
                .isEqualTo("Sua pergunta foi bloqueada pelas políticas de uso do Tutor.");
        verifyNoInteractions(cadeia);
    }

    @Test
    void enviaApenasMascaraParaBusca() {
        when(porta.verificar("original", EtapaVerificacao.ENTRADA))
                .thenReturn(new ResultadoVerificacao(AcaoVerificacao.MASCARADO, "{EMAIL}", List.of("pii")));
        when(cadeia.nextCall(any())).thenAnswer(chamada -> {
            ChatClientRequest tratado = chamada.getArgument(0);
            assertThat(tratado.prompt().getUserMessage().getText()).isEqualTo("{EMAIL}");
            return resposta;
        });
        assertThat(new GuardrailEntradaAdvisor(porta).adviseCall(pedido, cadeia)).isSameAs(resposta);
    }

    @Test
    void mascaraSaidaSemDevolverOriginal() {
        when(cadeia.nextCall(pedido)).thenReturn(resposta);
        when(porta.verificar("modelo", EtapaVerificacao.SAIDA))
                .thenReturn(new ResultadoVerificacao(AcaoVerificacao.MASCARADO, "{PASSWORD}", List.of("pii")));
        var resultado = new GuardrailSaidaAdvisor(porta).adviseCall(pedido, cadeia);
        assertThat(resultado.chatResponse().getResult().getOutput().getText()).isEqualTo("{PASSWORD}");
    }

    @Test
    void naoLiberaRespostaQuandoVerificacaoFalha() {
        when(cadeia.nextCall(pedido)).thenReturn(resposta);
        when(porta.verificar("modelo", EtapaVerificacao.SAIDA)).thenThrow(SdkClientException.create("erro"));
        assertThatThrownBy(() -> new GuardrailSaidaAdvisor(porta).adviseCall(pedido, cadeia))
                .isInstanceOf(SdkClientException.class);
    }
}
