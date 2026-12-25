# Arquitetura do Tutor RAG Bedrock

Fluxo de cada componente do sistema e como ele é usado. Itens marcados com **(a fazer)** ainda não existem no código.

## 0. Visão geral

```mermaid
flowchart TB
    subgraph Local["Máquina local"]
        DOCS["Documentos<br/>PDF, MD, TXT"]
        SYNC["scripts/sync-knowledge-base.sh"]
        TF["infra/terraform"]
        APP["Aplicação Spring Boot"]
    end
    subgraph AWS["AWS us-east-2"]
        S3["S3 documentos"]
        KB["Bedrock Knowledge Base"]
        TITAN["Titan Embeddings V2"]
        VEC["S3 Vectors"]
        LLM["Modelo de chat<br/>Nova Micro"]
        CW["CloudWatch Logs"]
    end
    CLI["Navegador (static/index.html)<br/>ou Cliente HTTP"]
    PROM["Prometheus / Grafana<br/>(a fazer)"]

    TF -->|"1. cria recursos"| AWS
    DOCS --> SYNC -->|"2. envia + metadados"| S3
    SYNC -->|"3. inicia ingestão"| KB
    CLI -->|"multipart"| APP
    APP -->|"metadados e documento"| S3
    APP -->|"inicia e consulta importação"| KB
    KB --> S3
    KB --> TITAN
    KB --> VEC
    KB --> CW
    CLI -->|"4. GET / + GET /tutor/colecoes<br/>+ POST /tutor/perguntas"| APP
    APP -->|"5. busca trechos"| KB
    APP -->|"6. gera resposta"| LLM
    PROM -->|"coleta métricas"| APP
```

## 1. Terraform: criar e destruir a infraestrutura

```mermaid
flowchart LR
    V["terraform.tfvars<br/>nomes dos buckets<br/>(fora do git)"] --> P["terraform plan<br/>mostra o que vai criar"]
    P -->|"aprovação"| A["terraform apply"]
    A --> R1["s3.tf<br/>bucket privado, TLS,<br/>versões expiram em 7 dias"]
    A --> R2["vectors.tf<br/>bucket + índice vetorial<br/>1024 dimensões, cosseno"]
    A --> R3["iam.tf<br/>role da KB com<br/>privilégio mínimo"]
    A --> R4["bedrock.tf<br/>Knowledge Base + data source<br/>+ logs 14 dias"]
    R4 --> O["output knowledge_base_id"]
    O --> ENV["BEDROCK_KNOWLEDGE_BASE_ID<br/>variável de ambiente da app"]
    A -.->|"ao parar de estudar"| D["terraform destroy<br/>apaga tudo, custo zero"]
```

## 2. Script de sincronização: os documentos entram na base

```mermaid
sequenceDiagram
    actor F as Usuário
    participant SH as sync-knowledge-base.sh
    participant TMP as Pasta temporária
    participant S3 as S3 documentos
    participant KB as Knowledge Base
    participant T as Titan Embeddings
    participant VEC as S3 Vectors
    participant CW as CloudWatch

    F->>SH: sync-knowledge-base.sh artigos-ml ~/artigos
    SH->>SH: valida nome da coleção<br/>(minúsculas, números, hífens)
    loop cada arquivo
        SH->>TMP: gera arquivo.metadata.json<br/>{colecao: artigos-ml}
        SH->>S3: artigos-ml/arquivo.pdf
        SH->>S3: artigos-ml/arquivo.pdf.metadata.json
    end
    SH->>KB: start-ingestion-job
    SH->>TMP: apaga a pasta temporária
    KB->>S3: lê arquivos novos
    KB->>KB: quebra em trechos (chunking)
    KB->>T: converte cada trecho em vetor
    KB->>VEC: grava vetor + texto + colecao
    KB->>CW: log de sucesso ou falha por arquivo
```

### Upload pela API

`DocumentoController` recebe o arquivo e usa `DocumentoRequestDTO` para criar um `Documento` com fluxo de leitura reaberto a cada tentativa. `DocumentoService` verifica a coleção em `TutorProperties`, tamanho, nome, extensão e assinatura PDF antes de acessar as portas.

1. `ArmazenamentoDeDocumentos` usa `ArmazenamentoS3`. Jackson gera `{"metadataAttributes":{"colecao":"cka"}}` para o exemplo `cka`. O adaptador grava `cka/guia.pdf.metadata.json` antes de transmitir `cka/guia.pdf`, reduzindo o risco de uma sincronização concorrente ler um arquivo sem filtro.
2. `ImportacaoDeDocumentos` usa `ImportacaoBedrock` para iniciar a sincronização. O POST retorna 202 com o ID. As gravações e o início da importação são independentes. Uma falha pode deixar apenas metadados ou um documento aguardando sincronização. Um conflito retorna 409 e não agenda nova tentativa.
3. O GET consulta um resumo por ordem decrescente de início. Soma documentos novos e modificados indexados, usa zero para contadores pendentes e omite motivos de falha que possam identificar o bucket.

`DocumentosProperties` exige bucket, base e fonte na inicialização. `AwsDocumentosConfig` compartilha a região da busca e usa a cadeia padrão de credenciais. O serviço registra coleção, nome sanitizado e tamanho, sem conteúdo. Os contadores `tutor.documentos.enviados` e `tutor.importacoes.iniciadas` distinguem armazenamento de início da importação.

## 3. Inicialização da aplicação

```mermaid
flowchart TB
    START["./mvnw spring-boot:run"] --> YML["application.yml<br/>+ variáveis de ambiente"]
    YML --> TP{"TutorProperties<br/>tutor.colecoes"}
    TP -->|"vazia ou fora do padrão"| FAIL["Aplicação NÃO sobe<br/>erro claro no log"]
    TP -->|"ok"| BEANS["Spring cria os beans"]
    BEANS --> B1["BedrockKnowledgeBaseVectorStore<br/>auto-configuração Spring AI"]
    BEANS --> B2["Modelo Bedrock Converse<br/>auto-configuração Spring AI"]
    BEANS --> B3["ChatClientConfig<br/>ChatClient + QuestionAnswerAdvisor<br/>(a fazer - fase 1)"]
    BEANS --> B4["Actuator<br/>health, prometheus"]
    B1 & B2 --> CRED["Credenciais do ~/.aws<br/>nunca no código"]
    BEANS --> READY["Pronta na porta 8080"]
```

## 4. Uma pergunta, do começo ao fim

```mermaid
sequenceDiagram
    actor U as Cliente
    participant C as TutorController
    participant VAL as Bean Validation<br/>+ ColecaoPermitidaValidator
    participant TP as TutorProperties
    participant S as TutorService<br/>(a fazer - fase 1)
    participant QA as QuestionAnswerAdvisor
    participant KB as Knowledge Base
    participant M as Nova Micro

    U->>C: POST /tutor/perguntas<br/>{pergunta, colecao}
    C->>VAL: @Valid PerguntaRequestDTO
    VAL->>TP: possuiColecao(colecao)?
    alt pergunta vazia, > 2000 caracteres ou coleção desconhecida
        VAL-->>U: 400 Bad Request<br/>sem chamar a AWS, sem custo
    end
    C->>S: responder(dto)
    S->>QA: pergunta + filtro colecao == "artigos-ml"
    QA->>KB: Retrieve (topK, similarityThreshold)
    KB-->>QA: trechos + fonte de cada um
    alt nenhum trecho relevante
        QA-->>S: lista vazia
        S-->>U: "Não encontrei isso na base"<br/>sem chamar o modelo
    end
    QA->>M: prompt = instruções + trechos + pergunta
    M-->>QA: resposta
    QA-->>S: resposta + documentos usados
    S->>S: extrai fontes<br/>(sem expor nome do bucket)
    S-->>C: RespostaResponseDTO
    C-->>U: 200 {resposta, fontes}
```

## 5. Guardrails (fase 2)

```mermaid
flowchart LR
    Q["Pergunta validada"] --> G1{"ApplyGuardrail INPUT<br/>tema permitido?"}
    G1 -->|"fora do tema"| X1["Recusa<br/>sem custo de KB e modelo"]
    G1 -->|"ok"| RAG["Fluxo 4<br/>KB + modelo"]
    RAG --> G2{"ApplyGuardrail OUTPUT<br/>contextual grounding:<br/>resposta tem apoio nos trechos?"}
    G2 -->|"não"| X2["Descarta e diz que não sabe"]
    G2 -->|"sim"| OK["Responde com fontes"]
```

## 6. Observabilidade

```mermaid
flowchart LR
    APP["Aplicação"] --> H["/actuator/health<br/>liveness e readiness"]
    APP --> PM["/actuator/prometheus"]
    PM --> M1["Spring AI:<br/>gen_ai.client.token.usage<br/>gen_ai.client.operation"]
    PM --> M2["Negócio (a fazer):<br/>tutor.perguntas.total por coleção<br/>tutor.perguntas.sem_resposta<br/>tutor.kb.documentos.recuperados"]
    PM --> PROM["Prometheus → Grafana<br/>(a fazer)"]
    KB["Knowledge Base"] --> CW["CloudWatch<br/>logs de ingestão"]
    AWSB["AWS Budgets<br/>consumo-creditos, gasto-real"] --> ALERT["Alerta de custo"]
```

## Resumo por componente

| Componente | Quando é usado | Responsável | Estado |
|---|---|---|---|
| Terraform | Antes de estudar (`apply`) e depois (`destroy`) | Aprovação manual | Pronto |
| Script de sync | Sempre que entra um documento novo | Execução manual | Pronto |
| S3, Titan e S3 Vectors | Durante a importação dos documentos | AWS | Pronto, não provisionado |
| `TutorProperties` + validador | Ao subir a app e a cada pergunta | Spring | Pronto |
| `TutorController` + `ColecaoController` + DTOs | Ao carregar coleções e a cada pergunta | Spring | Pronto |
| `CabecalhosSegurancaFilter` | Em todas as respostas HTTP (CSP, `nosniff`, `no-referrer`) | Spring | Pronto |
| Interface web estática (`src/main/resources/static/`) | Acesso via navegador em `http://127.0.0.1:8080/` | Frontend (HTML/CSS/ES modules) | Pronto |
| `ChatClientConfig` + `TutorService` | A cada pergunta válida | Fase 1 | A fazer |
| Guardrails | Antes e depois do modelo | Fase 2 | A fazer |
| Segurança do endpoint (chave de API, limite de chamadas) | A cada pergunta | A decidir | A fazer |
| Métricas de negócio e Grafana | Contínuo | Fase 1 | A fazer |
