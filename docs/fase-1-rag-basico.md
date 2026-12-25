# Fase 1 — RAG Básico com Spring AI 2.1 e Amazon Bedrock Knowledge Base

Guia de estudo e implementação para o **Tutor RAG Bedrock** (`Java 25`, `Spring Boot 4.2.0`, `Spring AI 2.1.0`), cobrindo coleções genéricas de conhecimento (certificações como `cka`/`aws-genai` ou acervos de artigos científicos como `artigos-ml`), alinhado à prova **AWS Certified Generative AI Developer – Professional (AIP-C01)**.

> Todas as classes, constantes e propriedades de Spring AI citadas abaixo foram verificadas diretamente no código-fonte dos artefatos `2.1.0` instalados no repositório Maven local.

---

## Mapa AIP-C01 desta fase

| Tópico do guia | Domínio AIP-C01 | Área de tarefa (Exam Guide)* |
| --- | --- | --- |
| `QuestionAnswerAdvisor` + Bedrock Knowledge Base (`Retrieve` API) | Domínio 1 (31%) e Domínio 2 (26%) | Task 1.3 (arquiteturas RAG e Knowledge Bases) e Task 2.2 (integração de FMs no código da aplicação) |
| Filtro de metadados por `colecao` (`filterExpression` / `RetrievalFilter`) | Domínio 1 (31%) e Domínio 3 (20%) | Task 1.3 (metadata filtering em RAG) e Task 3.2/3.3 (isolamento de contexto e mitigação de injeção) |
| Extração e citação de fontes (`RETRIEVED_DOCUMENTS`) | Domínio 1 (31%) e Domínio 3 (20%) | Task 1.3/1.6 (rastreabilidade de fontes) e Task 3.4 (linhagem e governança) |
| Recusa quando não há trechos relevantes (`similarityThreshold`, `topK` e curto-circuito) | Domínio 1 (31%), Domínio 3 (20%) e Domínio 4 (12%) | Task 1.5/1.6 (parâmetros de inferência e prompt engineering), Task 3.1 (mitigação de alucinação) e Task 4.2 (otimização de custo) |
| Ingestão de artigos científicos (parsing avançado, chunking e metadados de citação) | Domínio 1 (31%) e Domínio 4 (12%) | Task 1.3/1.4 (pipelines de ingestão, parsing multimodal e chunking) e Task 4.2 (controle de custo de ingestão) |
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
    QA -->|"Retrieve + RetrievalFilter (colecao)"| KB["Bedrock Knowledge Base"]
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

No Spring AI 2.1.0, as propriedades de chat ficam diretamente sob `spring.ai.bedrock.converse.chat.*` (o bloco antigo `.options.*` foi depreciado desde o 2.0.0). As coleções válidas passam a ser configuradas em `tutor.colecoes` (sem enum fixo no código):

```yaml
spring:
  ai:
    bedrock:
      aws:
        region: ${AWS_REGION:us-east-2}
      converse:
        chat:
          model: ${BEDROCK_CHAT_MODEL:us.amazon.nova-micro-v1:0}
          temperature: ${BEDROCK_TEMPERATURE:0.1}
          max-tokens: ${BEDROCK_MAX_TOKENS:1024}
    vectorstore:
      bedrock-knowledge-base:
        region: ${AWS_REGION:us-east-2}
        knowledge-base-id: ${BEDROCK_KNOWLEDGE_BASE_ID:}
        top-k: ${BEDROCK_KB_TOP_K:5}
        similarity-threshold: ${BEDROCK_KB_SIMILARITY_THRESHOLD:0.5}

tutor:
  colecoes:
    - cka
    - aws-genai
    - pmle
    - agentic-architect
    - gail
    - artigos-ml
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

## 2. Filtro de metadados por `colecao` (`filterExpression`)

### Como os metadados funcionam na Bedrock Knowledge Base

No S3, cada arquivo ingerido pela Knowledge Base pode ter um arquivo irmão `<arquivo>.metadata.json` com o atributo `colecao`:

```json
{
  "metadataAttributes": {
    "colecao": "cka"
  }
}
```

Quando a Knowledge Base executa a sincronização (*data source sync*), o atributo `colecao` é indexado no vector store junto de cada chunk. Na consulta (`Retrieve` API), o filtro é aplicado **no momento da busca vetorial**, evitando misturar conteúdo de coleções diferentes (por exemplo, documentação CKA misturada com artigos de Machine Learning).

### Como validar `colecao` e passar `filterExpression` dinamicamente

Com a saída do enum fixo, a coleção chega como `String` na requisição e precisa ser validada contra a *allowlist* configurada em `tutor.colecoes` (por exemplo via `@ConfigurationProperties(prefix = "tutor")` com `Set<String> colecoes`) **antes** de montar a expressão de filtro:

```java
String colecaoNormalizada = pergunta.colecao().trim().toLowerCase(Locale.ROOT);
if (!tutorProperties.colecoes().contains(colecaoNormalizada)) {
    throw new ColecaoInvalidaException(colecaoNormalizada);
}

String filtroColecao = "colecao == '" + colecaoNormalizada + "'";

ChatClientResponse clientResponse = chatClient.prompt()
        .user(pergunta.pergunta())
        .advisors(spec -> spec.param(QuestionAnswerAdvisor.FILTER_EXPRESSION, filtroColecao))
        .call()
        .chatClientResponse();
```

### Tradução para a API da AWS (`BedrockKnowledgeBaseFilterExpressionConverter`)

O Spring AI faz o parse da string passada em `QuestionAnswerAdvisor.FILTER_EXPRESSION` (`"qa_filter_expression"`) com `FilterExpressionTextParser` e o `BedrockKnowledgeBaseFilterExpressionConverter` converte a árvore para `RetrievalFilter` do AWS SDK v2:

| Expressão Spring AI | `RetrievalFilter` enviado ao Bedrock |
| --- | --- |
| `colecao == 'cka'` | `equalsValue(key="colecao", value="cka")` |
| `colecao != 'cka'` | `notEquals` |
| `colecao in ['cka', 'artigos-ml']` | `in` |
| `colecao nin ['gail']` | `notIn` |
| `a > 1`, `a >= 1`, `a < 1`, `a <= 1` | `greaterThan`, `greaterThanOrEquals`, `lessThan`, `lessThanOrEquals` |
| `&&`, `\|\|`, `!` | `andAll`, `orAll`, negação via `FilterHelper.negate` |

### Boas práticas de segurança e limites AWS

- **Nunca interpole string livre do usuário na `filterExpression`**: sem o enum, validar contra `tutor.colecoes` (e restringir os nomes de coleção no YAML ao padrão `^[a-z0-9-]+$`) é o que impede *filter expression injection* (por exemplo, um cliente enviar `' || colecao != '` para burlar o isolamento de coleções).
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
- `document.getMetadata().get("source")` — URI S3 do documento (ex.: `s3://meu-bucket/artigos-ml/attention.pdf`), URL ou ID conforme o tipo de `RetrievalResultLocation`.
- `document.getMetadata().get("locationType")` — tipo de origem (ex.: `"S3"`).
- `document.getMetadata().get("distance")` — `1.0 - score` (`DocumentMetadata.DISTANCE.value()`).
- Todos os metadados retornados em `result.metadata()` pela Knowledge Base (ex.: `colecao`, `titulo`, `autores`, `doi`, `x-amz-bedrock-kb-source-uri`, `x-amz-bedrock-kb-document-page-number`).

### Exemplo de extração e sanitização das fontes

Remover o esquema `s3://<bucket>/` antes de devolver ao cliente evita expor o nome interno do bucket S3 na resposta HTTP (*information hiding*) e deixa a fonte legível (ex.: `cka/pods.md` ou `artigos-ml/attention.pdf`):

```java
@SuppressWarnings("unchecked")
private List<String> extrairFontes(ChatClientResponse clientResponse) {
    Object raw = clientResponse.context().get(QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS);
    if (!(raw instanceof List<?> lista)) {
        return List.of();
    }

    return ((List<Document>) lista).stream()
            .map(this::formatarFonte)
            .filter(fonte -> !fonte.isBlank())
            .distinct()
            .toList();
}

private String formatarFonte(Document doc) {
    Object titulo = doc.getMetadata().get("titulo");
    Object pagina = doc.getMetadata().get("x-amz-bedrock-kb-document-page-number");
    if (titulo instanceof String t && !t.isBlank()) {
        return pagina != null ? t + " (p. " + pagina + ")" : t;
    }

    Object source = doc.getMetadata().get("source");
    if (source instanceof String uri) {
        return normalizarUriS3(uri);
    }
    return "";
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

- **`topK`**: define o máximo de chunks retornados pela Knowledge Base (`numberOfResults` na `Retrieve` API). Para perguntas técnicas e de estudo, **4 a 6** costuma equilibrar recall e custo de tokens de entrada.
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
            "Não encontrei trechos relevantes na coleção selecionada para responder a essa pergunta.";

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
        Pergunta:
        {query}

        Trechos recuperados da base de conhecimento:
        ---------------------
        {question_answer_context}
        ---------------------

        Responda apenas com base nos trechos acima, em português, de forma clara e objetiva.
        Se os trechos não contiverem informação suficiente para responder com segurança, diga explicitamente que não há informação suficiente na base de conhecimento e não invente detalhes.
        """);
```

---

## 5. Ingestão de artigos científicos na Knowledge Base

Artigos científicos em PDF costumam ter duas colunas, tabelas densas, fórmulas matemáticas e figuras/gráficos — cenários em que o parser padrão de texto puro degrada a qualidade do RAG (**AIP-C01 Domínio 1 e Domínio 4**).

### 5.1 Parsing avançado (tabelas, fórmulas e figuras)

| Parser da Knowledge Base | Como funciona | Melhor uso em artigos | Modelo de custo AWS |
| --- | --- | --- | --- |
| **Bedrock Default Parser** | Extrai apenas texto plano (`.pdf`, `.md`, `.txt`, `.docx`, etc.) | Anotações em Markdown e PDFs só de texto (certificações) | **Sem custo extra** de parsing |
| **Amazon Bedrock Data Automation (BDA)** (`BEDROCK_DATA_AUTOMATION`) | Serviço gerenciado multimodal; extrai texto estruturado, tabelas e gera descrições de figuras/gráficos sem prompt manual | Lotes de PDFs científicos com gráficos, figuras e tabelas em escala | Cobrado **por página** processada (ou imagem)* |
| **Foundation Model Parser** (`BEDROCK_FOUNDATION_MODEL`) | Usa um FM multimodal (ex.: Claude/Nova) e permite **prompt customizado de extração** | Artigos com **equações/fórmulas** (pedir saída em Markdown + LaTeX) e layouts muito irregulares | Cobrado por **tokens de entrada e saída** do FM durante a ingestão |

\* Nota de verificação: na documentação oficial (`kb-advanced-parsing.html`), a AWS confirma que BDA cobra por página/imagem e o FM parser cobra por tokens; o valor unitário exato de BDA por página não pôde ser extraído diretamente da página `aws.amazon.com/bedrock/pricing/` na consulta automatizada (referências de terceiros citam ~$0,010/página para standard output — confira sempre na [tabela oficial de preços do Bedrock](https://aws.amazon.com/bedrock/pricing/) antes de ingerir grandes volumes).

> **Armadilha de custo confirmada na doc oficial da AWS**: quando você habilita **BDA** ou **Foundation Model** como parser em um *data source*, ele é aplicado a **todos os arquivos `.pdf` daquele data source**, mesmo PDFs só de texto. Para controlar custo, crie **um data source separado** apontando apenas para o prefixo S3 de artigos científicos (ex.: `artigos-ml/`) com parsing avançado, mantendo os demais prefixos (ex.: `cka/`, `aws-genai/`) no parser padrão gratuito.

### 5.2 Estratégias de chunking e custo

| Estratégia (`ChunkingConfiguration`) | Como funciona | Benefício para papers | Impacto de custo |
| --- | --- | --- | --- |
| **Hierárquico (`HIERARCHICAL`)** | Divide em chunks **pais** maiores e chunks **filhos** pequenos (com overlap); busca vetorial ocorre nos filhos, mas o **pai** é retornado ao LLM | Mantém o contexto completo de uma seção, experimento ou demonstração sem perder precisão na busca | Ingestão barata (embeddings dos filhos + armazenamento dos pais); custo de inferência um pouco maior porque envia o chunk pai ao LLM |
| **Semântico (`SEMANTIC`)** | Usa o modelo de embeddings para medir similaridade entre sentenças e só quebra o chunk quando há mudança de assunto | Evita cortar argumentos, provas ou explicações de metodologia no meio de um parágrafo | **Maior custo e tempo na ingestão** (chamadas extras ao modelo de embeddings para calcular os pontos de quebra); sem custo extra em tempo de consulta |

Observação oficial da AWS (`kb-chunking.html`): quando o conteúdo é processado em Markdown (inclusive saída de parsers avançados), a Knowledge Base tenta manter tabelas e figuras agrupadas no mesmo bloco de contexto durante o chunking.

### 5.3 Metadados de citação (título, autores, DOI e página)

Adicione metadados bibliográficos no arquivo irmão `<artigo>.pdf.metadata.json` no S3:

```json
{
  "metadataAttributes": {
    "colecao": "artigos-ml",
    "titulo": "Attention Is All You Need",
    "autores": "Vaswani et al.",
    "ano": 2017,
    "doi": "10.48550/arXiv.1706.03762"
  }
}
```

- **Número da página (`x-amz-bedrock-kb-document-page-number`)**: é um metadado reservado gerado automaticamente pela Bedrock Knowledge Base para PDFs quando **há chunking ativo** (com *No chunking*, o número de página não é gerado nem filtrável). *Atenção*: ao usar parsers avançados como BDA, valide após o primeiro *sync* se `x-amz-bedrock-kb-document-page-number` é preenchido no seu vector store ou se o parser retorna atributos próprios no `result.metadata()`.
- Todos os atributos customizados (`titulo`, `autores`, `ano`, `doi`) chegam automaticamente em `Document.getMetadata()` via `BedrockKnowledgeBaseVectorStore.toDocument(...)`, permitindo montar citações acadêmicas completas sem alterar o pipeline do `QuestionAnswerAdvisor`.

### 5.4 Fontes de artigos científicos de acesso aberto (*open-access*)

Para montar coleções legais e reproduzíveis sem violar direitos autorais:

- **[arXiv](https://arxiv.org/)**: preprints de acesso aberto em Ciência da Computação, IA/ML, Matemática e Física (fornece PDF e fonte LaTeX — útil para testes sem precisar de OCR em fórmulas).
- **[PubMed Central (PMC)](https://pmc.ncbi.nlm.nih.gov/)**: acervo open-access de artigos biomédicos e ciências da vida mantido pelo NIH/NLM, com XML estruturado e PDFs.
- **[Semantic Scholar](https://www.semanticscholar.org/)**: busca e API acadêmica com metadados de citação (DOI, autores, resumo) e links para PDFs open-access.
- **OpenAlex** (`openalex.org`) e **DOAJ** (`doaj.org`): diretórios abertos de metadados bibliográficos e periódicos revisados por pares de acesso aberto *(URLs não verificadas via requisição automatizada por bloqueio HTTP 403 anti-bot; confira no navegador)*.

---

## 6. Observabilidade e métricas Micrometer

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
| `tutor.perguntas.total` | `Counter` | `colecao`, `resultado` (`respondida`, `sem_contexto`, `erro`) | Mede volume por coleção e taxa de perguntas sem resposta (sinal direto de lacunas na base ou threshold alto demais) |
| `tutor.kb.documentos.recuperados` | `DistributionSummary` | `colecao` | Mostra quantos chunks passaram no `similarityThreshold` por pergunta |
| `tutor.kb.score.maximo` | `DistributionSummary` | `colecao` | Ajuda a calibrar o `similarityThreshold` com base nos scores reais retornados pela Knowledge Base |
| `tutor.kb.retrieval.duration` | `Timer` (opcional) | `colecao` | Isola a latência pura da Knowledge Base caso precise separar do restante do `QuestionAnswerAdvisor` |

Exemplo de registro no `TutorService` (injetando `io.micrometer.core.instrument.MeterRegistry`):

```java
private void registrarMetricas(String colecao, List<Document> documentos, String resultado) {
    meterRegistry.counter(
            "tutor.perguntas.total",
            "colecao", colecao,
            "resultado", resultado
    ).increment();

    DistributionSummary.builder("tutor.kb.documentos.recuperados")
            .tag("colecao", colecao)
            .register(meterRegistry)
            .record(documentos.size());

    documentos.stream()
            .map(Document::getScore)
            .filter(Objects::nonNull)
            .max(Double::compareTo)
            .ifPresent(maxScore -> DistributionSummary.builder("tutor.kb.score.maximo")
                    .tag("colecao", colecao)
                    .register(meterRegistry)
                    .record(maxScore));
}
```

**Regra de ouro de cardinalidade no Prometheus**: nunca use o texto da pergunta, o caminho completo do arquivo S3 ou um valor de `colecao` não validado como tag de métrica. Registre a tag `colecao` apenas após validar contra `tutor.colecoes`.

---

## 7. Checklist de implementação da Fase 1

1. Ajustar `application.yml` adicionando `temperature`, `max-tokens`, `top-k`, `similarity-threshold` e `tutor.colecoes`.
2. Trocar `Certificacao` por validação contra `tutor.colecoes` (via `@ConfigurationProperties(prefix = "tutor")`) no DTO/serviço.
3. Criar `com.fabiano.rag.config.ChatClientConfig` configurando `QuestionAnswerAdvisor` (com `SearchRequest` vindo de `BedrockKnowledgeBaseVectorStoreProperties` e `PromptTemplate` em português), `ContextoObrigatorioAdvisor` e o bean `ChatClient`.
4. Implementar `TutorService.responder(PerguntaRequestDTO)`:
   - validar `colecao` contra `tutor.colecoes` e passar `QuestionAnswerAdvisor.FILTER_EXPRESSION` com `"colecao == '" + colecao + "'"`;
   - ler `ChatClientResponse`, extrair texto e fontes deduplicadas/normalizadas (incluindo `titulo`/`x-amz-bedrock-kb-document-page-number` quando presentes);
   - registrar métricas Micrometer (`tutor.perguntas.total`, `tutor.kb.documentos.recuperados`, `tutor.kb.score.maximo`).
5. Escrever testes unitários (com `SimpleMeterRegistry` e mocks de `ChatClient` / `VectorStore`) cobrindo:
   - resposta com fontes deduplicadas e sem prefixo `s3://<bucket>/`;
   - rejeição de `colecao` fora da allowlist `tutor.colecoes` (prevenindo *filter injection*);
   - curto-circuito quando a KB não retorna documentos (garantindo zero chamadas ao `ChatModel` e incremento da métrica `resultado=sem_contexto`);
   - envio correto do filtro `colecao == '<codigo>'`.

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
- [AWS — Parsing Options for Your Data Source (Default, BDA, Foundation Models)](https://docs.aws.amazon.com/bedrock/latest/userguide/kb-advanced-parsing.html)
- [AWS — How Content Chunking Works (Fixed-size, Hierarchical, Semantic)](https://docs.aws.amazon.com/bedrock/latest/userguide/kb-chunking.html)
- [AWS — Amazon Bedrock Data Automation](https://docs.aws.amazon.com/bedrock/latest/userguide/bda.html)
- [AWS — `ParsingConfiguration` API Reference](https://docs.aws.amazon.com/bedrock/latest/APIReference/API_agent_ParsingConfiguration.html)
- [AWS — `ChunkingConfiguration` API Reference](https://docs.aws.amazon.com/bedrock/latest/APIReference/API_agent_ChunkingConfiguration.html)
- [AWS — Bedrock Agent Runtime `Retrieve` API Reference](https://docs.aws.amazon.com/bedrock/latest/APIReference/API_agent-runtime_Retrieve.html)
- [AWS — Amazon Bedrock Pricing](https://aws.amazon.com/bedrock/pricing/)
- [AWS — Certified Generative AI Developer – Professional (AIP-C01)](https://aws.amazon.com/certification/certified-generative-ai-developer-professional/)
- [arXiv](https://arxiv.org/) | [PubMed Central (PMC)](https://pmc.ncbi.nlm.nih.gov/) | [Semantic Scholar](https://www.semanticscholar.org/)
