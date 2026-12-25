package com.fabiano.rag.service;

import com.fabiano.rag.advisor.RespostaGuardrail;
import com.fabiano.rag.config.TutorProperties;
import com.fabiano.rag.dto.request.PerguntaRequestDTO;
import com.fabiano.rag.dto.response.FonteResponseDTO;
import com.fabiano.rag.dto.response.RespostaResponseDTO;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TutorService {

    static final String METRICA_PERGUNTAS = "tutor.perguntas";
    static final String METRICA_DOCUMENTOS_RECUPERADOS = "tutor.kb.documentos.recuperados";

    private static final String METADADO_FONTE = "source";
    private static final String METADADO_PAGINA = "x-amz-bedrock-kb-document-page-number";
    private static final String DOCUMENTO_DESCONHECIDO = "documento desconhecido";

    private final ChatClient chatClient;
    private final MeterRegistry meterRegistry;

    public TutorService(ChatClient chatClient, MeterRegistry meterRegistry) {
        this.chatClient = chatClient;
        this.meterRegistry = meterRegistry;
    }

    public RespostaResponseDTO responder(PerguntaRequestDTO dto) {
        ChatClientResponse resposta = chatClient.prompt()
                .user(dto.pergunta())
                .advisors(advisor -> advisor.param(QuestionAnswerAdvisor.FILTER_EXPRESSION, filtroPorColecao(dto.colecao())))
                .call()
                .chatClientResponse();

        List<Document> documentos = documentosRecuperados(resposta);
        boolean bloqueada = Boolean.TRUE.equals(resposta.context().get(RespostaGuardrail.BLOQUEADA));
        boolean mascarada = Boolean.TRUE.equals(resposta.context().get(RespostaGuardrail.ENTRADA_MASCARADA));
        registrarMetricas(dto.colecao(), documentos, bloqueada);

        List<FonteResponseDTO> fontes = bloqueada ? List.of() : fontesDe(documentos);
        return new RespostaResponseDTO(textoDa(resposta), fontes, bloqueada, mascarada);
    }

    private String filtroPorColecao(String colecao) {
        if (colecao == null || !colecao.matches(TutorProperties.FORMATO_COLECAO)) {
            throw new IllegalArgumentException("Coleção fora do formato permitido");
        }
        return "colecao == '" + colecao + "'";
    }

    private List<Document> documentosRecuperados(ChatClientResponse resposta) {
        if (resposta.context().get(QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS) instanceof List<?> documentos) {
            return documentos.stream()
                    .filter(Document.class::isInstance)
                    .map(Document.class::cast)
                    .toList();
        }
        return List.of();
    }

    private String textoDa(ChatClientResponse resposta) {
        if (resposta.chatResponse() == null || resposta.chatResponse().getResult() == null) {
            throw new IllegalStateException("O modelo não devolveu resposta");
        }
        return resposta.chatResponse().getResult().getOutput().getText();
    }

    private List<FonteResponseDTO> fontesDe(List<Document> documentos) {
        return documentos.stream()
                .map(documento -> new FonteResponseDTO(nomeDoDocumento(documento), paginaDo(documento)))
                .distinct()
                .toList();
    }

    private String nomeDoDocumento(Document documento) {
        if (documento.getMetadata().get(METADADO_FONTE) instanceof String fonte && !fonte.isBlank()) {
            return fonte.substring(fonte.lastIndexOf('/') + 1);
        }
        return DOCUMENTO_DESCONHECIDO;
    }

    private Integer paginaDo(Document documento) {
        if (documento.getMetadata().get(METADADO_PAGINA) instanceof Number pagina) {
            return pagina.intValue();
        }
        return null;
    }

    private void registrarMetricas(String colecao, List<Document> documentos, boolean bloqueada) {
        String resultado = documentos.isEmpty() ? "sem_contexto" : "com_contexto";
        Counter.builder(METRICA_PERGUNTAS)
                .description("Perguntas respondidas pelo tutor, por coleção e resultado")
                .tag("colecao", colecao)
                .tag("resultado", bloqueada ? "bloqueada" : resultado)
                .register(meterRegistry)
                .increment();
        DistributionSummary.builder(METRICA_DOCUMENTOS_RECUPERADOS)
                .description("Trechos da Knowledge Base usados por pergunta")
                .tag("colecao", colecao)
                .register(meterRegistry)
                .record(documentos.size());
    }
}
