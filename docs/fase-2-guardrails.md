# Fase 2 — Proteção de perguntas e respostas

## Fluxo implementado

1. `GuardrailEntradaAdvisor` (ordem −10) envia apenas a pergunta a `ApplyGuardrail` com origem `INPUT`. Um bloqueio encerra o fluxo antes da busca e do modelo. Uma máscara substitui o texto usado pelos dois.
2. `QuestionAnswerAdvisor` (0) busca na coleção. `ContextoObrigatorioAdvisor` (10) encerra o fluxo sem modelo nem verificação de saída quando faltam trechos.
3. `GuardrailSaidaAdvisor` (20) chama o modelo pela cadeia e avalia a resposta com origem `OUTPUT`. Uma máscara substitui a resposta por `outputs[].text`, mantendo fontes. Um bloqueio prevalece sobre máscaras. Intervenções não reconhecidas ou sem texto tratado também bloqueiam.
4. A API devolve `bloqueada=true`, fontes vazias e uma das mensagens “Sua pergunta foi bloqueada pelas políticas de uso do Tutor.” ou “A resposta foi bloqueada pelas políticas de uso do Tutor.”. A interface omite do histórico local os bloqueios e as perguntas com `entradaMascarada=true`.

A verificação é independente da chamada ao modelo. Uma pergunta com contexto gera duas verificações. Um erro do SDK interrompe o fluxo, sem repetir a chamada com a proteção desligada. A [configuração](../README.md#configuração) exige ID e versão ao habilitar o guardrail.

## Políticas configuradas no serviço

O ambiente de desenvolvimento usa Standard em `us-east-2` com perfil `us.guardrail.v1:0`. As regras pertencem à versão escolhida no Bedrock. A aplicação não cria nem altera políticas.

| Família | Regra | Tratamento |
| --- | --- | --- |
| Conteúdo | Filtros HIGH | Bloqueio |
| Conteúdo | Ataque ao prompt MEDIUM | Bloqueio apenas na entrada |
| Dados pessoais | EMAIL, PHONE, PASSWORD | Máscara |
| Dados pessoais | Cartão e AWS_SECRET_KEY | Bloqueio |
| Expressões regulares | credencial e cpf | Máscara |
| Expressões regulares | aws-access-key | Bloqueio |
| Palavras | Profanidade | Bloqueio |

Durante o teste com `DRAFT`, pedir que o modelo repetisse um e-mail ativou o bloqueio de conteúdo. Sem o pedido de repetição, o e-mail foi mascarado. Uma máscara de dados pessoais não garante que a pergunta passe pelos outros filtros.

O contador `tutor.guardrail.intervencoes` distingue etapa (`entrada`, `saida`), ação final (`mascarado`, `bloqueado`) e família (`content`, `topic`, `pii`, `regex`, `word`, `outra`). Uma intervenção pode contar em várias famílias. Para contar perguntas bloqueadas, use `tutor.perguntas` com `resultado=bloqueada`. O temporizador `tutor.guardrail.latencia` mede cada chamada por etapa. Os logs de intervenção registram somente ação e famílias.

## Material de estudo — Denied Topics e Contextual Grounding

As alternativas, exemplos e estimativas a seguir são material de estudo. O fluxo atual não configura tópicos proibidos nem avalia fundamentação contextual.

Guia de estudo e implementação para adicionar **Amazon Bedrock Guardrails** ao **Tutor RAG Bedrock** (`Spring AI 2.1.0` + `AWS SDK v2 bedrockruntime 2.55.14`), aplicável a qualquer coleção configurada em `tutor.colecoes` (certificações ou artigos científicos), alinhado à prova **AWS Certified Generative AI Developer – Professional (AIP-C01)**.

> Todas as classes e assinaturas do Spring AI `2.1.0` e do AWS SDK v2 `2.55.14` foram verificadas diretamente nos fontes dos JARs no repositório Maven local. Os limites e preços foram conferidos na documentação oficial da AWS.

---

## Mapa AIP-C01 desta fase

| Tópico do guia | Domínio AIP-C01 | Área de tarefa (Exam Guide)* |
| --- | --- | --- |
| Denied Topics (bloqueio semântico fora de escopo) | Domínio 3 (20%) | Task 3.1 (controles de segurança de entrada e saída com Bedrock Guardrails) |
| Contextual Grounding Check (`GROUNDING` e `RELEVANCE`) | Domínio 3 (20%) e Domínio 5 (11%) | Task 3.1 (detecção/filtragem de alucinações) e Task 5.1 (validação de qualidade e fidelidade) |
| Proteção complementar (Prompt Attack / PII / Word Filters) | Domínio 3 (20%) | Task 3.3 (mitigação de prompt injection, jailbreak e vazamento de dados) |
| Integração no Spring AI 2.1 (`ApplyGuardrail` vs `Converse` com `guardrailConfig`) | Domínio 2 (26%) e Domínio 3 (20%) | Task 2.2/2.3 (integração em código e tratamento de intervenções) e Task 3.4 (auditoria/trace) |
| Precificação por text units, simulação e otimização de custo | Domínio 4 (12%) | Task 4.2 (otimização de custo) e Task 4.3 (monitoramento de consumo) |

\* Nota de verificação: os 5 domínios e pesos oficiais da AIP-C01 foram confirmados nas referências públicas da AWS; a numeração literal de cada *Task Statement* pode variar conforme revisões do PDF oficial do Exam Guide — confira sempre na [página oficial da certificação AIP-C01](https://aws.amazon.com/certification/certified-generative-ai-developer-professional/).

---

## 1. Conceitos do Amazon Bedrock Guardrails para o Tutor

### 1.1 Denied Topics (tópicos negados)

Diferente de listas estáticas de palavras (*word filters*), **Denied Topics** usa avaliação semântica baseada em uma definição em linguagem natural e exemplos opcionais. Se a entrada do usuário ou a saída do modelo corresponder a um tópico negado, o Guardrail bloqueia a resposta e devolve uma mensagem padrão configurável.

Exemplos práticos para o Tutor RAG Bedrock:
- **Vazamento de questões reais de prova (*brain dumps*)**: definição cobrindo pedidos por questões vazadas, dumps reais de exame ou respostas memorizadas de provas oficiais (relevante para coleções de certificações).
- **Assuntos fora do escopo das coleções**: por exemplo, aconselhamento médico, jurídico ou financeiro pessoal (evite bloquear termos técnicos legítimos caso adicione coleções de artigos científicos de áreas específicas, como biomedicina no PubMed Central — ajuste os *denied topics* conforme as coleções habilitadas em `tutor.colecoes`).

### 1.2 Contextual Grounding Check

Voltado especificamente a pipelines **RAG**, avalia duas dimensões independentes em relação aos trechos recuperados e à pergunta do usuário:

1. **`GROUNDING` (`GuardrailContextualGroundingFilterType.GROUNDING`)**: verifica se a resposta do modelo é factualmente sustentada pela fonte de referência (`grounding_source`). Qualquer afirmação nova trazida de fora dos trechos penaliza o score.
2. **`RELEVANCE` (`GuardrailContextualGroundingFilterType.RELEVANCE`)**: verifica se a resposta realmente responde à pergunta do usuário (`query`).

#### Componentes obrigatórios e limites oficiais da AWS

O Contextual Grounding exige **3 componentes**:

| Componente | Qualifier (`ApplyGuardrail` / `Converse`) | Limite oficial AWS |
| --- | --- | --- |
| Fonte de referência (trechos da KB) | `GROUNDING_SOURCE` (`grounding_source`) | **100.000 caracteres** |
| Pergunta do usuário | `QUERY` (`query`) | **1.000 caracteres** |
| Resposta do modelo a validar | `GUARD_CONTENT` (`guard_content`) | **5.000 caracteres** |

> **Atenção direta ao contrato atual do projeto**: hoje `PerguntaRequestDTO` usa `@Size(max = 2000)`. Como o limite oficial da AWS para o bloco `query` no Contextual Grounding é de **1.000 caracteres**, na Fase 2 será necessário reduzir o `@Size(max = 1000)` no DTO (preferível por clareza de contrato) ou truncar/tratar explicitamente antes de enviar ao Guardrail.

#### Thresholds e Safeguard Tiers

- **Faixa válida de threshold**: de **`0`** a **`0.99`** (o valor `1` é inválido na AWS, pois bloquearia todo conteúdo).
- **Safeguard Tiers**:
  - **Classic tier** (padrão se nenhum tier for especificado): não suporta casos conversacionais.
  - **Standard tier**: suporta respostas conversacionais e com raciocínio.
- **Ponto de partida recomendado pela AWS**: no **Standard tier**, iniciar com **`0.7`** para `GROUNDING` e **`0.7`** para `RELEVANCE`, calibrando com um conjunto de perguntas reais da base antes de fixar em produção (os scores variam entre Classic e Standard tier).
- Múltiplos blocos `grounding_source` na mesma chamada são combinados e avaliados em conjunto pelo Guardrail (mesmo comportamento para múltiplos blocos `query`).

### 1.3 Proteções complementares (boas para a prova AIP-C01)

- **Content filters (Prompt Attack)**: ajuda a barrar tentativas de *prompt injection* e *jailbreak* na entrada.
- **Word filters**: gratuitos; úteis para bloquear termos exatos específicos.
- **Sensitive information filters (PII)**: regex customizada é gratuita; detecção de entidades PII custa por text unit (útil se o usuário colar credenciais ou dados pessoais acidentalmente na pergunta).

---

## 2. Como aplicar Guardrails com Spring AI 2.1.0 e Converse API

### Constatação verificada no código-fonte do Spring AI 2.1.0

Inspecionando `BedrockChatOptions.java` e `BedrockProxyChatModel.java` (`spring-ai-bedrock-converse-2.1.0`):

1. **`BedrockChatOptions` e `BedrockProxyChatModel.createRequest(...)` NÃO possuem suporte nativo a `.guardrailConfig(...)`** nem a blocos `ContentBlock.fromGuardContent(...)` (`GuardrailConverseContentBlock`) na versão `2.1.0`. *(Não confirmado para versões futuras > 2.1.0 — acompanhar release notes do Spring AI).*
2. **O que o Spring AI 2.1.0 JÁ suporta nativamente**:
   - `ConverseApiUtils.finishReasonCategory(StopReason)` já mapeia `StopReason.GUARDRAIL_INTERVENED` para `FinishReasonCategory.FILTERED`.
   - `org.springframework.ai.chat.model.GuardrailRefusal` (introduzido no `2.1.0`, `FINISH_REASON = "guardrailRefusal"`) permite que um `CallAdvisor` retorne uma recusa padronizada (`GuardrailRefusal.generation(mensagem)`) reconhecida pelo restante da cadeia (`GuardrailRefusal.isRefusal(chatResponse)`).
   - `BedrockConverseProxyChatAutoConfiguration` aceita um bean customizado de `BedrockRuntimeClient` via `ObjectProvider<BedrockRuntimeClient>`, permitindo plugar `ExecutionInterceptor` do AWS SDK v2 se desejar injetar `guardrailConfig` diretamente no `ConverseRequest`.

### Comparação das estratégias de integração no Spring AI 2.1.0

| Critério | Abordagem A: `ApplyGuardrail` em `GuardrailPort` + `CallAdvisor` | Abordagem B: `Converse` com `ExecutionInterceptor` no `BedrockRuntimeClient` |
| --- | --- | --- |
| Funciona com `QuestionAnswerAdvisor` sem quebrar prompt único | ✓ | — |
| Suporta **Denied Topics** no `INPUT` antes da KB e do LLM (economiza custo) | ✓ | — |
| Suporta **Contextual Grounding** com blocos `GROUNDING_SOURCE` + `QUERY` + `GUARD_CONTENT` | ✓ | — |
| Expõe `assessments()` (scores de grounding/relevance) e `usage()` (text units) para métricas | ✓ | — |
| Evita chamada HTTP extra além do `Converse` | — | ✓ |
| Mantém `TutorService` desacoplado do AWS SDK via porta/adapter | ✓ | ✓ |

> **Recomendação para o Tutor na Fase 2**: usar a **Abordagem A (`ApplyGuardrail` API atrás de uma porta `GuardrailPort` + `CallAdvisor`)**. Ela permite:
> 1. Avaliar **Denied Topics** no `INPUT` **antes** da busca na Knowledge Base e da inferência no Bedrock (corta custo na raiz).
> 2. Avaliar **Contextual Grounding** no `OUTPUT` passando explicitamente os chunks recuperados (`RETRIEVED_DOCUMENTS`) como `GROUNDING_SOURCE`, a pergunta original como `QUERY` e a resposta gerada como `GUARD_CONTENT`.
> 3. Registrar métricas reais de intervenções e `text units` a partir de `ApplyGuardrailResponse.usage()`.

```mermaid
flowchart LR
    Q["Pergunta + colecao"] --> GI["ApplyGuardrail (INPUT / Denied Topics)"]
    GI -->|"GUARDRAIL_INTERVENED"| R1["GuardrailRefusal (sem chamar KB nem LLM)"]
    GI -->|"NONE"| QA["QuestionAnswerAdvisor (KB + Converse)"]
    QA -->|"Sem chunks"| R2["Curto-circuito (não sei)"]
    QA -->|"Chunks + Resposta"| GO["ApplyGuardrail (OUTPUT / Contextual Grounding)"]
    GO -->|"GUARDRAIL_INTERVENED"| R3["GuardrailRefusal (resposta não fundamentada)"]
    GO -->|"NONE"| OK["Resposta + fontes"]
```

---

## 3. Exemplos de implementação (SDK v2 `2.55.14` + Spring AI `2.1.0`)

### 3.1 Propriedades em `application.yml` (sem IDs hardcoded)

```yaml
tutor:
  guardrail:
    enabled: ${BEDROCK_GUARDRAIL_ENABLED:false}
    id: ${BEDROCK_GUARDRAIL_ID:}
    version: ${BEDROCK_GUARDRAIL_VERSION:DRAFT}
```

> Em produção, fixe sempre uma **versão numérica publicada** do Guardrail (ex.: `"1"`, `"2"`), nunca `DRAFT`, para garantir reprodutibilidade e governança (**AIP-C01 Domínio 3**).

### 3.2 Abordagem A — Adapter usando `BedrockRuntimeClient.applyGuardrail(...)`

Mantenha uma interface de domínio (ex.: `com.fabiano.rag.domain.port.GuardrailPort`) sem importar classes do AWS SDK, e isole o AWS SDK em um adapter (ex.: `com.fabiano.rag.infrastructure.bedrock.BedrockGuardrailAdapter`):

```java
public record GuardrailResultado(
        boolean bloqueado,
        String mensagemBloqueio,
        int topicPolicyUnits,
        int contextualGroundingUnits
) {
}
```

Chamada para validar a entrada (**Denied Topics**):

```java
public GuardrailResultado validarEntrada(String pergunta) {
    ApplyGuardrailRequest request = ApplyGuardrailRequest.builder()
            .guardrailIdentifier(properties.id())
            .guardrailVersion(properties.version())
            .source(GuardrailContentSource.INPUT)
            .content(GuardrailContentBlock.builder()
                    .text(GuardrailTextBlock.builder()
                            .text(pergunta)
                            .build())
                    .build())
            .build();

    ApplyGuardrailResponse response = bedrockRuntimeClient.applyGuardrail(request);
    return mapearResultado(response);
}
```

Chamada para validar a saída (**Contextual Grounding** + Denied Topics na saída):

```java
public GuardrailResultado validarSaidaComGrounding(
        String pergunta,
        String fontesConcatenadas,
        String respostaModelo
) {
    ApplyGuardrailRequest request = ApplyGuardrailRequest.builder()
            .guardrailIdentifier(properties.id())
            .guardrailVersion(properties.version())
            .source(GuardrailContentSource.OUTPUT)
            .content(
                    GuardrailContentBlock.builder()
                            .text(GuardrailTextBlock.builder()
                                    .text(fontesConcatenadas)
                                    .qualifiers(GuardrailContentQualifier.GROUNDING_SOURCE)
                                    .build())
                            .build(),
                    GuardrailContentBlock.builder()
                            .text(GuardrailTextBlock.builder()
                                    .text(pergunta)
                                    .qualifiers(GuardrailContentQualifier.QUERY)
                                    .build())
                            .build(),
                    GuardrailContentBlock.builder()
                            .text(GuardrailTextBlock.builder()
                                    .text(respostaModelo)
                                    .qualifiers(GuardrailContentQualifier.GUARD_CONTENT)
                                    .build())
                            .build()
            )
            .build();

    ApplyGuardrailResponse response = bedrockRuntimeClient.applyGuardrail(request);
    return mapearResultado(response);
}

private GuardrailResultado mapearResultado(ApplyGuardrailResponse response) {
    boolean bloqueado = response.action() == GuardrailAction.GUARDRAIL_INTERVENED;
    String mensagem = bloqueado && !response.outputs().isEmpty()
            ? response.outputs().getFirst().text()
            : "";
    int topicUnits = response.usage() != null && response.usage().topicPolicyUnits() != null
            ? response.usage().topicPolicyUnits()
            : 0;
    int groundingUnits = response.usage() != null && response.usage().contextualGroundingPolicyUnits() != null
            ? response.usage().contextualGroundingPolicyUnits()
            : 0;

    return new GuardrailResultado(bloqueado, mensagem, topicUnits, groundingUnits);
}
```

No `CallAdvisor` de Guardrail (com `order = -10`, executando **antes** do `QuestionAnswerAdvisor` na ida e **depois** dele na volta), quando `resultado.bloqueado()` for `true`, retorne uma resposta usando `GuardrailRefusal.generation(resultado.mensagemBloqueio())`:

```java
ChatResponse recusa = ChatResponse.builder()
        .generations(List.of(GuardrailRefusal.generation(resultado.mensagemBloqueio())))
        .build();
```

Assim, o `TutorService` consegue distinguir facilmente uma resposta normal de uma intervenção do Guardrail usando `GuardrailRefusal.isRefusal(chatResponse)` (por exemplo, para devolver `fontes = List.of()` quando bloqueado e incrementar a métrica de intervenções).

### 3.3 Abordagem B — `Converse` API com `guardrailConfig` via `ExecutionInterceptor`

Caso queira testar `guardrailConfig` embutido diretamente na chamada `Converse` (útil para **Denied Topics** e **Content Filters** sem chamada extra, e para praticar a sintaxe da Converse API cobrada na AIP-C01), declare um bean `BedrockRuntimeClient` com `ExecutionInterceptor`:

```java
@Bean
public BedrockRuntimeClient bedrockRuntimeClient(
        AwsCredentialsProvider credentialsProvider,
        AwsRegionProvider regionProvider,
        GuardrailProperties guardrailProperties
) {
    var builder = BedrockRuntimeClient.builder()
            .credentialsProvider(credentialsProvider)
            .region(regionProvider.getRegion());

    if (guardrailProperties.enabled()) {
        ExecutionInterceptor interceptor = new ExecutionInterceptor() {
            @Override
            public SdkRequest modifyRequest(
                    Context.ModifyRequest context,
                    ExecutionAttributes executionAttributes
            ) {
                if (context.request() instanceof ConverseRequest converseRequest) {
                    return converseRequest.toBuilder()
                            .guardrailConfig(GuardrailConfiguration.builder()
                                    .guardrailIdentifier(guardrailProperties.id())
                                    .guardrailVersion(guardrailProperties.version())
                                    .trace(GuardrailTrace.ENABLED)
                                    .build())
                            .build();
                }
                return context.request();
            }
        };
        builder.overrideConfiguration(cfg -> cfg.addExecutionInterceptor(interceptor));
    }

    return builder.build();
}
```

#### Pontos importantes da Converse API para a prova AIP-C01

- **`guardContent` (`GuardrailConverseContentBlock`)**: na `Converse` API, quando você envolve qualquer trecho em `guardContent`, o Bedrock passa a avaliar **apenas** os blocos `guardContent` e ignora todos os outros blocos de texto da mensagem. Para Contextual Grounding direto na `Converse` API, você envia a fonte com `GuardrailConverseContentQualifier.GROUNDING_SOURCE` e a pergunta com `GuardrailConverseContentQualifier.QUERY` em blocos `guardContent` separados (o que o `QuestionAnswerAdvisor` padrão do Spring AI 2.1.0 não separa).
- **`ConverseStream` (`streamProcessingMode`)**: em streaming, `GuardrailStreamConfiguration` oferece modo síncrono (aguarda avaliação antes de liberar chunks) ou assíncrono (envia chunks enquanto avalia em paralelo — menor latência, mas pode exibir texto antes de um bloqueio tardio).
- **Chamadas de ferramentas (*tool use*)**: pela documentação oficial da AWS, o `guardrailConfig` da Converse API avalia `text` e `guardContent`, mas **não** avalia `toolResult`, `toolSpec` nem argumentos de `toolUse` (detalhe frequente em questões de segurança da AIP-C01!).

---

## 4. Custo do Amazon Bedrock Guardrails

### Tabela de preços oficiais (On-Demand — `aws.amazon.com/bedrock/pricing/`)

- **Unidade de cobrança**: **1 text unit = até 1.000 caracteres** (arredondado para cima; ex.: 5.600 caracteres = 6 text units).
- **Cobrança aditiva**: paga-se apenas pelos filtros habilitados no Guardrail.
- **Sem custo fixo ocioso**: manter um Guardrail criado no Bedrock não gera custo parado (diferente de vector stores provisionados).

| Safeguard / Filtro | Preço oficial (USD) | Observação |
| --- | --- | --- |
| Denied topics (Standard e Classic) | **$0.15 / 1.000 text units** | Avaliado no texto enviado ao filtro (input e/ou output) |
| Contextual grounding checks | **$0.10 / 1.000 text units** | Text units somam caracteres de `grounding_source` + `query` + resposta do modelo |
| Content filters (texto, Standard e Classic) | **$0.15 / 1.000 text units** | Opcional |
| Sensitive information filters (PII) | **$0.10 / 1.000 text units** | Regex customizada é **gratuita** |
| Word filters | **Gratuito** | — |
| Automated Reasoning checks | **$0.17 / 1.000 text units** por política | Opcional (casos formais) |

> Preços conferidos na página pública de preços do Amazon Bedrock; confirme sempre a região (`us-east-1`) e eventuais atualizações em [Amazon Bedrock Pricing](https://aws.amazon.com/bedrock/pricing/).

### Simulação de custo para o Tutor (1.000 perguntas/mês)

Considere uma pergunta média de **200 caracteres**, **4 chunks** recuperados somando **4.500 caracteres** de `grounding_source`, e uma resposta de **1.200 caracteres**:

1. **Denied Topics no `INPUT`** (`200 chars` -> `1 text unit`):
   - `1.000 perguntas * 1 TU = 1.000 TU` -> **`$0.15 / mês`**
   - *(Se também rodar Denied Topics no `OUTPUT` de 1.200 chars -> `+2 TU/pergunta` -> `+$0.30 / mês`)*
2. **Contextual Grounding no `OUTPUT`** (`4.500 + 200 + 1.200 = 5.900 chars` -> `6 text units`):
   - `1.000 perguntas * 6 TU = 6.000 TU` -> **`$0.60 / mês`**
3. **Total estimado (Denied Topics input + output + Contextual Grounding)**: **~$1.05 / mês** para 1.000 perguntas.

### Boas práticas de otimização de custo (AIP-C01 Domínio 4)

- **Ordem de execução importa**: valide `INPUT` (Denied Topics) antes de chamar a Knowledge Base e o modelo; perguntas fora do escopo não gastam busca vetorial, inferência nem Contextual Grounding.
- **Combine com o curto-circuito da Fase 1**: se a KB retornar lista vazia, não chame o modelo nem o Contextual Grounding.
- **Controle o tamanho do contexto (`topK` e tamanho de chunk)**: no Contextual Grounding, `grounding_source` é o maior contribuidor de caracteres; cada 1.000 caracteres extras adiciona 1 text unit.
- **Ative apenas os filtros necessários**: não habilite Content Filters ou PII se não estiverem no escopo da fase, pois a cobrança é aditiva.
- **Não use `ApplyGuardrail` em testes automatizados**: mocke `GuardrailPort` / `BedrockRuntimeClient` nos testes JUnit.

---

## 5. Observabilidade e testes sugeridos para a Fase 2

### Métricas Micrometer recomendadas

- `tutor.guardrail.intervencoes.total` (`Counter`, tags: `fase` = `input` | `output`, `colecao`) — acompanha quantas perguntas ou respostas foram barradas por coleção (usar apenas valores validados de `tutor.colecoes` para manter baixa cardinalidade).
- `tutor.guardrail.text_units.total` (`Counter`, tag: `politica` = `denied_topics` | `contextual_grounding`) — alimentada diretamente com `topicPolicyUnits()` e `contextualGroundingPolicyUnits()` retornados pela AWS, permitindo estimar o gasto em tempo real no Prometheus/Grafana.
- `tutor.guardrail.duration` (`Timer`, tag: `fase` = `input` | `output`) — acompanha o impacto de latência do Guardrail.

### Cenários de teste unitário (offline, sem chamar AWS)

1. Entrada violando Denied Topic retorna `GuardrailRefusal` sem invocar a Knowledge Base nem o `ChatModel`, e incrementa `tutor.guardrail.intervencoes.total{fase="input"}`.
2. Saída reprovada no Contextual Grounding retorna a mensagem de intervenção do Guardrail com `fontes = List.of()`, e incrementa `tutor.guardrail.intervencoes.total{fase="output"}`.
3. Saída aprovada preserva resposta e fontes originais e soma corretamente `topicPolicyUnits` e `contextualGroundingPolicyUnits` no `SimpleMeterRegistry`.
4. Pergunta acima de `1.000` caracteres é rejeitada com `400 Bad Request` (se o `@Size(max = 1000)` for adotado no `PerguntaRequestDTO`).

---

## Fontes oficiais

- [AWS — Amazon Bedrock Guardrails](https://docs.aws.amazon.com/bedrock/latest/userguide/guardrails.html)
- [AWS — Denied Topics in Amazon Bedrock Guardrails](https://docs.aws.amazon.com/bedrock/latest/userguide/guardrails-denied-topics.html)
- [AWS — Contextual Grounding Check](https://docs.aws.amazon.com/bedrock/latest/userguide/guardrails-contextual-grounding-check.html)
- [AWS — Use a Guardrail with the Converse API](https://docs.aws.amazon.com/bedrock/latest/userguide/guardrails-use-converse-api.html)
- [AWS — Use the `ApplyGuardrail` API](https://docs.aws.amazon.com/bedrock/latest/userguide/guardrails-use-independent-api.html)
- [AWS — Bedrock Runtime `Converse` API Reference](https://docs.aws.amazon.com/bedrock/latest/APIReference/API_runtime_Converse.html)
- [AWS — Bedrock Runtime `ApplyGuardrail` API Reference](https://docs.aws.amazon.com/bedrock/latest/APIReference/API_runtime_ApplyGuardrail.html)
- [AWS — Amazon Bedrock Pricing](https://aws.amazon.com/bedrock/pricing/)
- [Spring AI 2.1 — Amazon Bedrock Converse API](https://docs.spring.io/spring-ai/reference/2.1/api/chat/bedrock-converse.html)
- [Spring AI — Advisors API](https://docs.spring.io/spring-ai/reference/api/advisors.html)
- [AWS — Certified Generative AI Developer – Professional (AIP-C01)](https://aws.amazon.com/certification/certified-generative-ai-developer-professional/)
