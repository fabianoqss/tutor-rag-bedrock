# Fase 1 — RAG Básico com Spring AI 2.1 e Amazon Bedrock Knowledge Base

Guia de estudo e implementação para o **Tutor de Certificações** (`Java 25`, `Spring Boot 4.2.0`, `Spring AI 2.1.0`), alinhado à prova **AWS Certified Generative AI Developer – Professional (AIP-C01)**.

> Todas as classes, constantes e propriedades de Spring AI citadas abaixo foram verificadas diretamente no código-fonte dos artefatos `2.1.0` instalados no repositório Maven local.

---

## Mapa AIP-C01 desta fase

| Tópico do guia | Domínio AIP-C01 | Área de tarefa (Exam Guide)* |
| --- | --- | --- |
| `QuestionAnswerAdvisor` + Bedrock Knowledge Base (`Retrieve` API) | Domínio 1 (31%) e Domínio 2 (26%) | Task 1.3 (arquiteturas RAG e Knowledge Bases) e Task 2.2 (integração de FMs no código da aplicação) |
| Filtro de metadados por `cert` (`filterExpression` / `RetrievalFilter`) | Domínio 1 (31%) e Domínio 3 (20%) | Task 1.3 (metadata filtering em RAG) e Task 3.2/3.3 (isolamento de contexto e mitigação de injeção) |
| Extração e citação de fontes (`RETRIEVED_DOCUMENTS`) | Domínio 1 (31%) e Domínio 3 (20%) | Task 1.3/1.6 (rastreabilidade de fontes) e Task 3.4 (linhagem e governança) |
| Recusa quando não há trechos relevantes (`similarityThreshold`, `topK` e curto-circuito) | Domínio 1 (31%), Domínio 3 (20%) e Domínio 4 (12%) | Task 1.5/1.6 (parâmetros de inferência e prompt engineering), Task 3.1 (mitigação de alucinação) e Task 4.2 (otimização de custo) |
| Observabilidade e métricas Micrometer (latência, tokens, perguntas sem resposta) | Domínio 4 (12%) e Domínio 5 (11%) | Task 4.3 (monitoramento de tokens e latência) e Task 5.1/5.3 (avaliação, observabilidade e troubleshooting) |

\* Nota de verificação: os 5 domínios e pesos oficiais da AIP-C01 foram confirmados nas referências públicas da AWS; a numeração exata de cada *Task Statement* pode variar conforme revisões do PDF oficial do Exam Guide — confira sempre na [página oficial da certificação AIP-C01](https://aws.amazon.com/certification/certified-generative-ai-developer-professional/).

---

## 1. Fluxo da Fase 1

```mermaid
flowchart LR
    U["POST /tutor/perguntas"] --> C["TutorController"]
    C --> S["TutorService"]
    S --> CC["ChatClient"]
    CC --> QA["QuestionAnswerAdvisor"]
    QA -->|"Retrieve + RetrievalFilter (cert)"| KB["Bedrock Knowledge Base"]
    KB -->|"List&lt;Document&gt; (score &gt;= threshold)"| QA
    QA -->|"Prompt aumentado"| M["BedrockProxyChatModel (Converse API)"]
    M -->|"ChatResponse + Usage"| S
    S -->|"Resposta + fontes deduplicadas"| U
```

### Classes e artefatos envolvidos (Spring AI 2.1.0)

| Componente | Classe / Artefato verificado |
| --- | --- |
| Advisor de RAG | `org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor` (`spring-ai-vector-store-advisor`) |
| VectorStore da Knowledge Base | `org.springframework.ai.vectorstore.bedrockknowledgebase.BedrockKnowledgeBaseVectorStore` (`spring-ai-bedrock-knowledgebase-store`) |
| Propriedades da KB | `org.springframework.ai.vectorstore.bedrockknowledgebase.autoconfigure.BedrockKnowledgeBaseVectorStoreProperties` |
| Conversor de filtros | `org.springframework.ai.vectorstore.bedrockknowledgebase.BedrockKnowledgeBaseFilterExpressionConverter` |
| Modelo de chat Converse | `org.springframework.ai.bedrock.converse.BedrockProxyChatModel` (`spring-ai-bedrock-converse`) |
| Propriedades do Converse | `org.springframework.ai.model.bedrock.converse.autoconfigure.BedrockConverseProxyChatProperties` |

### Propriedades em `application.yml`

No Spring AI 2.1.0, as propriedades de chat ficaram diretamente sob `spring.ai.bedrock.converse.chat.*` (o bloco antigo `.options.*` foi depreciado desde o 2.0.0). Para o tutor RAG, vale explicitar `max-tokens` (teto de custo) e `temperature` baixa (reduz criatividade/alucinação):

```yaml
spring:
  ai:
    bedrock:
      aws:
        region: ${AWS_REGION:us-east-1}
      converse:
        chat:
          model: ${BEDROCK_CHAT_MODEL:us.amazon.nova-micro-v1:0}
          temperature: ${BEDROCK_TEMPERATURE:0.1}
          max-tokens: ${BEDROCK_MAX_TOKENS:1024}
    vectorstore:
      bedrock-knowledge-base:
        region: ${AWS_REGION:us-east-1}
        knowledge-base-id: ${BEDROCK_KNOWLEDGE_BASE_ID:}
        top-k: ${BEDROCK_KB_TOP_K:5}
        similarity-threshold: ${BEDROCK_KB_SIMILARITY_THRESHOLD:0.5}
```

Propriedades opcionais também suportadas por `BedrockKnowledgeBaseVectorStoreProperties`:
- `search-type`: `SEMANTIC` ou `HYBRID` (nem todo vector store de backend suporta `HYBRID`; se omitido, usa o padrão da Knowledge Base).
- `reranking-model-arn`: ARN de modelo de reranking no Bedrock (ex.: `arn:aws:bedrock:us-east-1::foundation-model/cohere.rerank-v3-5:0`) para reordenar chunks por relevância antes de enviá-los ao LLM (custo adicional por busca; bom tópico de **AIP-C01 Domínio 1**).

### Armadilha crítica verificada no código-fonte: `SearchRequest` padrão sobrescreve o YAML

Ao chamar `QuestionAnswerAdvisor.builder(vectorStore).build()` **sem** configurar `.searchRequest(...)`, o `Builder` inicializa internamente:
- `SearchRequest.DEFAULT_TOP_K = 4`
- `SearchRequest.SIMILARITY_THRESHOLD_ACCEPT_ALL = 0.0`

No `BedrockKnowledgeBaseVectorStore.similaritySearch(SearchRequest)`:
- `topK` usa `request.getTopK()` sempre que for `> 0`;
- `threshold` usa `request.getSimilarityThreshold()` sempre que for `>= 0`.

Resultado: `topK = 4` e `similarityThreshold = 0.0` do `SearchRequest` padrão **sobrescrevem silenciosamente** `spring.ai.vectorstore.bedrock-knowledge-base.top-k` e `similarity-threshold` definidos no `application.yml`.

Para evitar essa armadilha, injete `BedrockKnowledgeBaseVectorStoreProperties` no `ChatClientConfig` e repasse os valores explicitamente ao `SearchRequest` do `QuestionAnswerAdvisor`:

```java
@Configuration
public class ChatClientConfig {

    @Bean
    public QuestionAnswerAdvisor questionAnswerAdvisor(
            VectorStore vectorStore,
            BedrockKnowledgeBaseVectorStoreProperties kbProperties
    ) {
        SearchRequest searchRequest = SearchRequest.builder()
                .topK(kbProperties.getTopK())
                .similarityThreshold(kbProperties.getSimilarityThreshold())
                .build();

        return QuestionAnswerAdvisor.builder(vectorStore)
                .searchRequest(searchRequest)
                .promptTemplate(tutorPromptTemplate())
                .build();
    }

    @Bean
    public ChatClient tutorChatClient(
            ChatClient.Builder builder,
            QuestionAnswerAdvisor questionAnswerAdvisor
    ) {
        return builder
                .defaultSystem(SYSTEM_PROMPT)
                .defaultAdvisors(questionAnswerAdvisor)
                .build();
    }
}
```

> Atenção também às credenciais AWS: `BedrockConverseProxyChatAutoConfiguration` usa `spring.ai.bedrock.aws.*` (suporta `profile`, timeouts etc.), enquanto `BedrockKnowledgeBaseVectorStoreAutoConfiguration` cria o `BedrockAgentRuntimeClient` apenas com a cadeia padrão (`DefaultCredentialsProvider`) e `region`. Se usar um profile AWS que não seja `default`, defina `AWS_PROFILE` no ambiente ou declare um bean próprio de `BedrockAgentRuntimeClient`.

---

## 2. Filtro de metadados por `cert` (`filterExpression`)

### Como os metadados funcionam na Bedrock Knowledge Base

No S3, cada arquivo ingerido pela Knowledge Base pode ter um arquivo irmão `<arquivo>.metadata.json` com o atributo `cert`:

```json
{
  "metadataAttributes": {
    "cert": "cka"
  }
}
```

Quando a Knowledge Base executa a sincronização (*data source sync*), o atributo `cert` é indexado no vector store junto de cada chunk. Na consulta (`Retrieve` API), o filtro é aplicado **no momento da busca vetorial**, evitando misturar conteúdo de certificações diferentes e reduzindo ruído no contexto.

### Como passar `filterExpression` dinamicamente por requisição

O `QuestionAnswerAdvisor` lê a constante `QuestionAnswerAdvisor.FILTER_EXPRESSION` (`"qa_filter_expression"`) do contexto de parâmetros do advisor em cada chamada:

```java
String filtroCert = "cert == '" + pergunta.cert().getCodigo() + "'";

ChatClientResponse clientResponse = chatClient.prompt()
        .user(pergunta.pergunta())
        .advisors(spec -> spec.param(QuestionAnswerAdvisor.FILTER_EXPRESSION, filtroCert))
        .call()
        .chatClientResponse();
```

### Tradução para a API da AWS (`BedrockKnowledgeBaseFilterExpressionConverter`)

O Spring AI faz o parse da string com `FilterExpressionTextParser` e o `BedrockKnowledgeBaseFilterExpressionConverter` converte a árvore para `RetrievalFilter` do AWS SDK v2:

| Expressão Spring AI | `RetrievalFilter` enviado ao Bedrock |
| --- | --- |
| `cert == 'cka'` | `equalsValue(key="cert", value="cka")` |
| `cert != 'cka'` | `notEquals` |
| `cert in ['cka', 'aws-genai']` | `in` |
| `cert nin ['gail']` | `notIn` |
| `a > 1`, `a >= 1`, `a < 1`, `a <= 1` | `greaterThan`, `greaterThanOrEquals`, `lessThan`, `lessThanOrEquals` |
| `&&`, `\|\|`, `!` | `andAll`, `orAll`, negação via `FilterHelper.negate` |

### Boas práticas de segurança e limites AWS

- **Nunca interpole string livre do usuário na `filterExpression`**: aqui `pergunta.cert()` já foi validado pelo enum `Certificacao` (`getCodigo()` só devolve valores fixos controlados), o que elimina risco de *filter expression injection*.
- **Limitação da Knowledge Base gerenciada**: operadores de substring como `startsWith` e `stringContains` não são suportados em Knowledge Bases totalmente gerenciadas; usar `==` (`equals`) ou `in` com códigos exatos é o padrão recomendado pela AWS.

---

## 3. Extração das fontes (documentos citados)

Não use `.call().content()` quando precisar das fontes: ele retorna apenas a `String` da resposta e descarta os metadados. Use `.call().chatClientResponse()` (ou `.call().chatResponse()`).

### Onde o `QuestionAnswerAdvisor` guarda os trechos recuperados

No código-fonte do Spring AI 2.1.0:
1. Em `before(...)`, o `QuestionAnswerAdvisor` salva `List<Document>` no `context` sob a chave `QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS` (`"qa_retrieved_documents"`).
2. Em `after(...)`, ele copia essa mesma lista para `ChatResponse.getMetadata()` sob a mesma chave `QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS`.

### Metadados preenchidos pelo `BedrockKnowledgeBaseVectorStore`

Para cada `KnowledgeBaseRetrievalResult`, o método `toDocument(...)` preenche no `org.springframework.ai.document.Document`:

- `document.getText()` — texto do chunk recuperado.
- `document.getScore()` — score de similaridade retornado pela Knowledge Base.
- `document.getMetadata().get("source")` — URI S3 do documento (ex.: `s3://meu-bucket/cka/pods.md`), URL ou ID conforme o tipo de `RetrievalResultLocation`.
- `document.getMetadata().get("locationType")` — tipo de origem (ex.: `"S3"`).
- `document.getMetadata().get("distance")` — `1.0 - score` (`DocumentMetadata.DISTANCE.value()`).
- Todos os metadados retornados em `result.metadata()` pela Knowledge Base (ex.: `cert`, `x-amz-bedrock-kb-source-uri`).

### Exemplo de extração e sanitização das fontes

Remover o esquema `s3://<bucket>/` antes de devolver ao cliente evita expor o nome interno do bucket S3 na resposta HTTP (boa prática de segurança — *information hiding*) e deixa a fonte legível (ex.: `cka/pods.md`):

```java
@SuppressWarnings("unchecked")
private List<String> extrairFontes(ChatClientResponse clientResponse) {
    Object raw = clientResponse.context().get(QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS);
    if (!(raw instanceof List<?> lista)) {
        return List.of();
    }

    return ((List<Document>) lista).stream()
            .map(doc -> doc.getMetadata().get("source"))
            .filter(String.class::isInstance)
            .map(String.class::cast)
            .map(this::normalizarUriS3)
            .filter(fonte -> !fonte.isBlank())
            .distinct()
            .toList();
}

private String normalizarUriS3(String uri) {
    if (!uri.startsWith("s3://")) {
        return uri;
    }
    int barraCaminho = uri.indexOf('/', 5);
    return barraCaminho > 0 ? uri.substring(barraCaminho + 1) : uri;
}
```

---

## 4. Como fazer o tutor dizer que não sabe (sem alucinar nem desperdiçar tokens)

### Calibração de `topK` e `similarityThreshold`

- **`topK`**: define o máximo de chunks retornados pela Knowledge Base (`numberOfResults` na `Retrieve` API). Para perguntas de estudo, **4 a 6** costuma equilibrar recall e custo de tokens de entrada.
- **`similarityThreshold`**: o `BedrockKnowledgeBaseVectorStore` filtra client-side os resultados com `score >= threshold`. Valores adequados variam conforme o modelo de embeddings (ex.: Amazon Titan Text Embeddings V2) e o tipo de busca (`SEMANTIC` vs `HYBRID`). Comece em torno de `0.5` e ajuste observando a distribuição real dos scores (ver seção de métricas).

### Armadilha verificada no `QuestionAnswerAdvisor`: lista vazia ainda chama o LLM

No `QuestionAnswerAdvisor.before(...)`, mesmo quando `this.vectorStore.similaritySearch(...)` retorna uma lista **vazia** (nenhum trecho passou no `similarityThreshold`), o advisor monta o prompt com `{question_answer_context}` vazio e **envia a requisição ao Bedrock**.

Isso traz dois problemas:
1. **Custo e latência desnecessários** (paga tokens de input/output no Bedrock só para ouvir "não sei").
2. **Risco de alucinação**: modelos menores (como Nova Micro) podem responder usando conhecimento pré-treinado apesar do prompt pedir para não inventar.

### Defesa em profundidade em duas camadas

#### Camada 1 — Curto-circuito determinístico (recomendado)

Crie um `CallAdvisor` simples (ex.: `ContextoObrigatorioAdvisor`) com `order` maior que o do `QuestionAnswerAdvisor` (o padrão do `QuestionAnswerAdvisor` é `0`, logo `order = 10` executa logo depois dele na ida e antes na volta). Se `RETRIEVED_DOCUMENTS` estiver vazio, ele retorna uma resposta padrão **sem chamar** `callAdvisorChain.nextCall(...)`:

```java
public class ContextoObrigatorioAdvisor implements CallAdvisor {

    private static final String MENSAGEM_SEM_CONTEXTO =
            "Não encontrei trechos relevantes na base de estudos para responder a essa pergunta.";

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        Object retrieved = request.context().get(QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS);
        boolean semDocumentos = !(retrieved instanceof List<?> docs) || docs.isEmpty();

        if (semDocumentos) {
            ChatResponse resposta = ChatResponse.builder()
                    .generations(List.of(new Generation(new AssistantMessage(MENSAGEM_SEM_CONTEXTO))))
                    .build();
            return ChatClientResponse.builder()
                    .chatResponse(resposta)
                    .context(request.context())
                    .build();
        }

        return chain.nextCall(request);
    }

    @Override
    public String getName() {
        return getClass().getSimpleName();
    }

    @Override
    public int getOrder() {
        return 10;
    }
}
```

#### Camada 2 — PromptTemplate em português e System Prompt restritivo

O `DEFAULT_PROMPT_TEMPLATE` do `QuestionAnswerAdvisor` está em inglês. Fornecer um `PromptTemplate` em português (mantendo os placeholders obrigatórios `{query}` e `{question_answer_context}`) melhora a aderência quando existem trechos parcialmente relevantes, mas insuficientes para responder à pergunta:

```java
private static final PromptTemplate TUTOR_PROMPT_TEMPLATE = new PromptTemplate("""
        Pergunta do aluno:
        {query}

        Trechos recuperados da base de estudos:
        ---------------------
        {question_answer_context}
        ---------------------

        Responda apenas com base nos trechos acima, em português, de forma clara e objetiva.
        Se os trechos não contiverem informação suficiente para responder com segurança, diga explicitamente que não há informação suficiente na base de estudos e não invente detalhes.
        """);
```

---

## 5. Observabilidade e métricas Micrometer

### O que o Spring AI 2.1.0 já entrega automaticamente (sem código extra)

Como o projeto já tem `spring-boot-starter-actuator` e `micrometer-registry-prometheus` no `pom.xml`, o Spring AI registra automaticamente as seguintes métricas (verificadas nos jars `2.1.0`):

| Métrica | Tipo | Origem | O que mede |
| --- | --- | --- | --- |
| `gen_ai.client.operation` | Timer | `BedrockProxyChatModel` | Latência e taxa de erro das chamadas ao Bedrock Converse (tags: `gen_ai.operation.name`, `gen_ai.system`, `gen_ai.request.model`, `gen_ai.response.model`, `error`) |
| `gen_ai.client.token.usage` | Counter | `ModelUsageMetricsGenerator` | Tokens consumidos com tag `gen_ai.token.type` (`input`, `output`, `total`) |
| `spring.ai.chat.client` | Timer | `ChatClient` | Latência total do fluxo do `ChatClient` |
| `spring.ai.advisor` | Timer | Cadeia de advisors | Latência por advisor (permite observar o tempo do `QuestionAnswerAdvisor`, que inclui o `Retrieve` na KB) |

> **Verificado no código-fonte**: no Spring AI 2.1.0, `BedrockKnowledgeBaseVectorStore` implementa `VectorStore` diretamente (não `AbstractObservationVectorStore`), portanto **não** emite `db.vector.client.operation` de forma nativa.
>
> **Privacidade em observabilidade**: mantenha os defaults `false` de `spring.ai.chat.observations.log-prompt`, `spring.ai.chat.observations.log-completion` e `spring.ai.vectorstore.observations.log-query-response` para não gravar prompts/respostas em logs ou traces sem necessidade.

### Métricas customizadas de negócio recomendadas para o `TutorService`

| Métrica | Tipo Micrometer | Tags (baixa cardinalidade) | Por que vale a pena |
| --- | --- | --- | --- |
| `tutor.perguntas.total` | `Counter` | `cert`, `resultado` (`respondida`, `sem_contexto`, `erro`) | Mede volume por certificação e taxa de perguntas sem resposta (sinal direto de lacunas na base ou threshold alto demais) |
| `tutor.kb.documentos.recuperados` | `DistributionSummary` | `cert` | Mostra quantos chunks passaram no `similarityThreshold` por pergunta |
| `tutor.kb.score.maximo` | `DistributionSummary` | `cert` | Ajuda a calibrar o `similarityThreshold` com base nos scores reais retornados pela Knowledge Base |
| `tutor.kb.retrieval.duration` | `Timer` (opcional) | `cert` | Isola a latência pura da Knowledge Base caso precise separar do restante do `QuestionAnswerAdvisor` |

Exemplo de registro no `TutorService` (injetando `io.micrometer.core.instrument.MeterRegistry`):

```java
private void registrarMetricas(Certificacao cert, List<Document> documentos, String resultado) {
    String codigoCert = cert.getCodigo();

    meterRegistry.counter(
            "tutor.perguntas.total",
            "cert", codigoCert,
            "resultado", resultado
    ).increment();

    DistributionSummary.builder("tutor.kb.documentos.recuperados")
            .tag("cert", codigoCert)
            .register(meterRegistry)
            .record(documentos.size());

    documentos.stream()
            .map(Document::getScore)
            .filter(Objects::nonNull)
            .max(Double::compareTo)
            .ifPresent(maxScore -> DistributionSummary.builder("tutor.kb.score.maximo")
                    .tag("cert", codigoCert)
                    .register(meterRegistry)
                    .record(maxScore));
}
```

**Regra de ouro de cardinalidade no Prometheus**: nunca use o texto da pergunta, o caminho completo do arquivo S3 ou IDs de requisição como tag de métrica. Use apenas enums fechados (`cert`, `resultado`).

---

## 6. Checklist de implementação da Fase 1

1. Ajustar `application.yml` adicionando `temperature`, `max-tokens`, `top-k` e `similarity-threshold`.
2. Criar `com.fabiano.rag.config.ChatClientConfig` configurando `QuestionAnswerAdvisor` (com `SearchRequest` vindo de `BedrockKnowledgeBaseVectorStoreProperties` e `PromptTemplate` em português), `ContextoObrigatorioAdvisor` e o bean `ChatClient`.
3. Implementar `TutorService.responder(PerguntaRequestDTO)`:
   - passar `QuestionAnswerAdvisor.FILTER_EXPRESSION` com `pergunta.cert().getCodigo()`;
   - ler `ChatClientResponse`, extrair texto e fontes deduplicadas/normalizadas;
   - registrar métricas Micrometer (`tutor.perguntas.total`, `tutor.kb.documentos.recuperados`, `tutor.kb.score.maximo`).
4. Escrever testes unitários (com `SimpleMeterRegistry` e mocks de `ChatClient` / `VectorStore`) cobrindo:
   - resposta com fontes deduplicadas e sem prefixo `s3://<bucket>/`;
   - curto-circuito quando a KB não retorna documentos (garantindo zero chamadas ao `ChatModel` e incremento da métrica `resultado=sem_contexto`);
   - envio correto do filtro `cert == '<codigo>'`.

---

## Fontes oficiais

- [Spring AI 2.1 — Retrieval Augmented Generation (`QuestionAnswerAdvisor`)](https://docs.spring.io/spring-ai/reference/2.1/api/retrieval-augmented-generation.html)
- [Spring AI 2.1 — Amazon Bedrock Knowledge Base Vector Store](https://docs.spring.io/spring-ai/reference/2.1/api/vectordbs/bedrock-knowledge-base.html)
- [Spring AI 2.1 — Amazon Bedrock Converse API](https://docs.spring.io/spring-ai/reference/2.1/api/chat/bedrock-converse.html)
- [Spring AI — Advisors API](https://docs.spring.io/spring-ai/reference/api/advisors.html)
- [Spring AI — Observability](https://docs.spring.io/spring-ai/reference/observability/index.html)
- [AWS — Amazon Bedrock Knowledge Bases](https://docs.aws.amazon.com/bedrock/latest/userguide/knowledge-base.html)
- [AWS — Metadata Filtering in Bedrock Knowledge Bases](https://docs.aws.amazon.com/bedrock/latest/userguide/kb-metadata-filtering.html)
- [AWS — Ingest Metadata for Bedrock Knowledge Bases](https://docs.aws.amazon.com/bedrock/latest/userguide/knowledge-base-ingest-metadata.html)
- [AWS — Bedrock Agent Runtime `Retrieve` API Reference](https://docs.aws.amazon.com/bedrock/latest/APIReference/API_agent-runtime_Retrieve.html)
- [AWS — Certified Generative AI Developer – Professional (AIP-C01)](https://aws.amazon.com/certification/certified-generative-ai-developer-professional/)
