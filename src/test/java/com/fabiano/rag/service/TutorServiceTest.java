package com.fabiano.rag.service;

import com.fabiano.rag.advisor.ContextoObrigatorioAdvisor;
import com.fabiano.rag.config.BuscaProperties;
import com.fabiano.rag.config.ChatClientConfig;
import com.fabiano.rag.config.GuardrailProperties;
import com.fabiano.rag.domain.enums.AcaoVerificacao;
import com.fabiano.rag.domain.enums.EtapaVerificacao;
import com.fabiano.rag.domain.model.ResultadoVerificacao;
import com.fabiano.rag.port.VerificacaoDeConteudo;
import com.fabiano.rag.dto.request.PerguntaRequestDTO;
import com.fabiano.rag.dto.response.FonteResponseDTO;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

class TutorServiceTest {

    private static final String LIVRO = "s3://tutor-rag-documentos/spring-boot/Livro-Spring-Boot.pdf";

    private final VerificacaoDeConteudo porta = mock(VerificacaoDeConteudo.class);
    private ChatModel chatModel;
    private VectorStore vectorStore;
    private MeterRegistry meterRegistry;
    private TutorService tutorService;

    @BeforeEach
    void setUp() {
        chatModel = mock(ChatModel.class);
        vectorStore = mock(VectorStore.class);
        meterRegistry = new SimpleMeterRegistry();
        given(chatModel.getOptions()).willReturn(ChatOptions.builder().build());
        given(chatModel.call(any(Prompt.class)))
                .willReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("Use o Spring Initializr.")))));

        given(porta.verificar(any(), any())).willAnswer(chamada ->
                new ResultadoVerificacao(AcaoVerificacao.PERMITIDO, chamada.getArgument(0), List.of()));
        var chatClient = new ChatClientConfig()
                .tutorChatClient(ChatClient.builder(chatModel), vectorStore, new BuscaProperties(4, 0.7),
                        new GuardrailProperties(true, "teste", "1"), Optional.of(porta));
        tutorService = new TutorService(chatClient, meterRegistry);
    }

    @Test
    void deveResponderComFontesSemRepetirMesmaPagina() {
        given(vectorStore.similaritySearch(any(SearchRequest.class))).willReturn(List.of(
                trecho("Acesse start.spring.io.", 20.0),
                trecho("Escolha Maven Project.", 20.0),
                trecho("Instale o JDK.", 5.0)));

        var resposta = tutorService.responder(new PerguntaRequestDTO("Como criar um projeto?", "spring-boot"));

        assertThat(resposta.resposta()).isEqualTo("Use o Spring Initializr.");
        assertThat(resposta.fontes()).containsExactly(
                new FonteResponseDTO("Livro-Spring-Boot.pdf", 20),
                new FonteResponseDTO("Livro-Spring-Boot.pdf", 5));
    }

    @Test
    void deveBuscarSomenteNaColecaoComTopKEScoreMinimoConfigurados() {
        given(vectorStore.similaritySearch(any(SearchRequest.class))).willReturn(List.of(trecho("Acesse start.spring.io.", 20.0)));

        tutorService.responder(new PerguntaRequestDTO("Como criar um projeto?", "spring-boot"));

        var busca = ArgumentCaptor.forClass(SearchRequest.class);
        then(vectorStore).should().similaritySearch(busca.capture());
        assertThat(busca.getValue().getQuery()).isEqualTo("Como criar um projeto?");
        assertThat(busca.getValue().getTopK()).isEqualTo(4);
        assertThat(busca.getValue().getSimilarityThreshold()).isEqualTo(0.7);
        assertThat(busca.getValue().getFilterExpression())
                .isEqualTo(new FilterExpressionBuilder().eq("colecao", "spring-boot").build());
    }

    @Test
    void deveEnviarTrechosRecuperadosNoPromptDoModelo() {
        given(vectorStore.similaritySearch(any(SearchRequest.class))).willReturn(List.of(trecho("Acesse start.spring.io.", 20.0)));

        tutorService.responder(new PerguntaRequestDTO("Como criar um projeto?", "spring-boot"));

        var prompt = ArgumentCaptor.forClass(Prompt.class);
        then(chatModel).should().call(prompt.capture());
        assertThat(prompt.getValue().getUserMessage().getText())
                .contains("Como criar um projeto?")
                .contains("Acesse start.spring.io.");
        assertThat(contagemDePerguntas("com_contexto")).isEqualTo(1.0);
    }

    @Test
    void deveDizerQueNaoSabeSemChamarModeloQuandoNaoHaTrechos() {
        given(vectorStore.similaritySearch(any(SearchRequest.class))).willReturn(List.of());

        var resposta = tutorService.responder(new PerguntaRequestDTO("Qual a capital da França?", "spring-boot"));

        assertThat(resposta.resposta()).isEqualTo(ContextoObrigatorioAdvisor.RESPOSTA_SEM_CONTEXTO);
        assertThat(resposta.fontes()).isEmpty();
        then(chatModel).should(never()).call(any(Prompt.class));
        assertThat(contagemDePerguntas("sem_contexto")).isEqualTo(1.0);
    }

    @Test
    void deveRecusarColecaoForaDoFormatoAntesDeBuscar() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> tutorService.responder(new PerguntaRequestDTO("oi", "x' || colecao != '")));

        then(vectorStore).shouldHaveNoInteractions();
    }

    @Test
    void bloqueioDeEntradaEvitaBuscaEModelo() {
        given(porta.verificar("teste", EtapaVerificacao.ENTRADA))
                .willReturn(new ResultadoVerificacao(AcaoVerificacao.BLOQUEADO, "", List.of("content")));
        var resposta = tutorService.responder(new PerguntaRequestDTO("teste", "spring-boot"));
        assertThat(resposta.bloqueada()).isTrue();
        then(vectorStore).shouldHaveNoInteractions();
        then(chatModel).should(never()).call(any(Prompt.class));
        assertThat(contagemDePerguntas("bloqueada")).isOne();
    }

    @Test
    void protegeBuscaEModeloComMesmaMascara() {
        given(porta.verificar("original", EtapaVerificacao.ENTRADA))
                .willReturn(new ResultadoVerificacao(AcaoVerificacao.MASCARADO, "{EMAIL}", List.of("pii")));
        given(vectorStore.similaritySearch(any(SearchRequest.class))).willReturn(List.of(trecho("texto", 1)));
        var resposta = tutorService.responder(new PerguntaRequestDTO("original", "spring-boot"));
        assertThat(resposta.entradaMascarada()).isTrue();
        var busca = ArgumentCaptor.forClass(SearchRequest.class);
        then(vectorStore).should().similaritySearch(busca.capture());
        assertThat(busca.getValue().getQuery()).isEqualTo("{EMAIL}");
        var prompt = ArgumentCaptor.forClass(Prompt.class);
        then(chatModel).should().call(prompt.capture());
        assertThat(prompt.getValue().getUserMessage().getText()).contains("{EMAIL}").doesNotContain("original");
    }

    @Test
    void bloqueioDeSaidaOcultaFontes() {
        given(vectorStore.similaritySearch(any(SearchRequest.class))).willReturn(List.of(
                trecho("primeiro", 1), trecho("segundo", 1)));
        given(porta.verificar("Use o Spring Initializr.", EtapaVerificacao.SAIDA))
                .willReturn(new ResultadoVerificacao(AcaoVerificacao.BLOQUEADO, "", List.of("word")));
        var resposta = tutorService.responder(new PerguntaRequestDTO("teste", "spring-boot"));
        assertThat(resposta.bloqueada()).isTrue();
        assertThat(resposta.resposta()).isEqualTo("A resposta foi bloqueada pelas políticas de uso do Tutor.");
        assertThat(resposta.fontes()).isEmpty();
        assertThat(contagemDePerguntas("bloqueada")).isOne();
        var recuperados = meterRegistry.get(TutorService.METRICA_DOCUMENTOS_RECUPERADOS)
                .tag("colecao", "spring-boot").summary();
        assertThat(recuperados.count()).isOne();
        assertThat(recuperados.totalAmount()).isEqualTo(2.0);
    }

    private Document trecho(String texto, double pagina) {
        return new Document(texto, Map.of("source", LIVRO, "x-amz-bedrock-kb-document-page-number", pagina));
    }

    private double contagemDePerguntas(String resultado) {
        var contador = meterRegistry.find(TutorService.METRICA_PERGUNTAS)
                .tag("colecao", "spring-boot")
                .tag("resultado", resultado)
                .counter();
        return contador == null ? 0.0 : contador.count();
    }
}
