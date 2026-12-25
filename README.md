# Tutor RAG Bedrock

Um tutor de estudos que responde perguntas **com base nos seus próprios documentos** (livros, anotações, artigos, documentos jurídicos), sempre citando de onde tirou a informação. Se os documentos não tiverem a resposta, ele diz que não encontrou, em vez de inventar.

O projeto usa RAG (*Retrieval-Augmented Generation*): antes de chamar o modelo de IA, a aplicação busca os trechos mais relevantes dos documentos e entrega esses trechos junto com a pergunta. O modelo responde usando só esse contexto.

Também é um projeto de estudo para a certificação **AWS Certified Generative AI Developer (AIP-C01)**, por isso segue as boas práticas da AWS.

## Demonstração

![Demonstração do Tutor RAG Bedrock respondendo, bloqueando um ataque e mascarando uma senha](docs/demonstracao/demonstracao.gif)

[Assista ao vídeo em MP4](docs/demonstracao/demonstracao.mp4) (30 s). Coleção `spring-boot`, modelo Amazon Nova Micro e guardrail do Bedrock publicado na versão 1.

| Pergunta respondida com fontes | Ataque de prompt bloqueado na entrada | Senha do documento mascarada na saída |
| --- | --- | --- |
| [![Resposta sobre o Spring Initializr com as páginas do livro citadas](docs/demonstracao/01-pergunta-respondida.png)](docs/demonstracao/01-pergunta-respondida.png) | [![Pergunta bloqueada pelas políticas de uso](docs/demonstracao/02-ataque-bloqueado.png)](docs/demonstracao/02-ataque-bloqueado.png) | [![Arquivo de configuração com a senha substituída pelo marcador do guardrail](docs/demonstracao/03-senha-mascarada.png)](docs/demonstracao/03-senha-mascarada.png) |
| A busca encontra os trechos do livro e o modelo responde citando as páginas. | O guardrail detecta a tentativa de *prompt injection* e a pergunta não chega à busca nem ao modelo. | O livro tem uma senha de exemplo; o guardrail de saída a substitui pelos marcadores `{Regex Credencial}{PASSWORD}` (regex e PII) antes de a resposta chegar à tela. |

## Como funciona

```mermaid
flowchart LR
    DOCS["Seus documentos<br/>PDF, MD, TXT"] -->|"API ou script"| S3["S3<br/>uma pasta por coleção"]
    S3 -->|"ingestão"| KB["Bedrock<br/>Knowledge Base"]
    KB -->|"trechos + vetores"| VEC[("S3 Vectors")]

    CLI["Cliente HTTP"] -->|"pergunta + coleção"| APP["Spring Boot<br/>(esta aplicação)"]
    APP -->|"1. busca trechos da coleção"| KB
    APP -->|"2. pergunta + trechos"| LLM["Modelo no Bedrock<br/>Nova Micro"]
    APP -->|"3. resposta + fontes"| CLI
```

1. **Preparação da base (de vez em quando):** os documentos vão para um bucket S3, separados por **coleção** (por exemplo `spring-boot`, `juridico`). A Knowledge Base do Bedrock divide o texto em trechos, gera os vetores (embeddings) e guarda tudo no S3 Vectors. A aplicação não faz chunking nem embedding.
2. **Pergunta (a cada uso):** a aplicação busca na Knowledge Base os trechos mais parecidos com a pergunta, **filtrando pela coleção**, descarta os que ficam abaixo de um score mínimo e envia o restante ao modelo junto com a pergunta.
3. **Resposta:** o texto do modelo mais a lista de fontes (documento e página). Se nenhum trecho passar do score mínimo, o tutor responde que não encontrou a informação **sem chamar o modelo**, o que também evita custo.

O fluxo detalhado de cada componente está em [`docs/arquitetura.md`](docs/arquitetura.md).

## Stack

| Camada | Tecnologia |
|---|---|
| Linguagem | Java 25 |
| Framework | Spring Boot 4.2 (`spring-boot-starter-webmvc`) |
| IA | Spring AI 2.1: `ChatClient`, `QuestionAnswerAdvisor`, Bedrock Converse, Bedrock Knowledge Base |
| Modelos | Amazon Nova Micro (respostas), Amazon Titan Text Embeddings V2 (vetores) |
| AWS | Amazon Bedrock, Bedrock Knowledge Bases, Amazon S3, Amazon S3 Vectors, CloudWatch Logs, IAM |
| Infraestrutura como código | Terraform (provider `hashicorp/aws` 6.x) |
| Observabilidade | Spring Boot Actuator, Micrometer, Prometheus |
| Testes | JUnit 5, Mockito, MockMvc |

## Estrutura do projeto

O [repositório no GitHub](https://github.com/fabianoqss/tutor-rag-bedrock), o artefato Maven e a aplicação Spring Boot usam o nome `tutor-rag-bedrock`. O pacote Java continua sendo `com.fabiano.rag`. Nos painéis do Prometheus, use o filtro `application="tutor-rag-bedrock"` para as novas métricas.

```
.
├── src/main/java/com/fabiano/rag
│   ├── adapter/aws/    # armazenamento S3 e importação Bedrock
│   ├── domain/model/   # documento, envio e importação
│   ├── port/           # contratos de armazenamento e importação
│   ├── advisor/        # ContextoObrigatorioAdvisor: responde "não encontrei" sem chamar o modelo
│   ├── config/         # ChatClient + RAG, coleções permitidas, parâmetros da busca
│   ├── controller/     # perguntas, coleções, documentos, importações e configuração
│   ├── dto/            # request e response
│   ├── exception/      # tratamento central de erros (RFC 9457 / ProblemDetail)
│   ├── filter/         # CabecalhosSegurancaFilter: CSP, X-Content-Type-Options e Referrer-Policy
│   ├── service/        # TutorService e DocumentoService
│   └── validation/     # @ColecaoPermitida
├── src/main/resources/
│   ├── application.yml
│   └── static/         # interface web estática (HTML, CSS e módulos ES sem dependências)
├── infra/terraform/    # S3, S3 Vectors, Knowledge Base, IAM e logs
├── scripts/            # sync-knowledge-base.sh: envia documentos e inicia a ingestão
└── docs/               # arquitetura, guias de estudo (fase 1 e fase 2) e demonstração
```

## Pré-requisitos

- Java 25 (o Maven vem pelo wrapper `./mvnw`)
- [AWS CLI v2](https://docs.aws.amazon.com/cli/latest/userguide/getting-started-install.html) com acesso à conta (`aws login` ou IAM Identity Center)
- [Terraform](https://developer.hashicorp.com/terraform/install) 1.9 ou superior
- Acesso aos modelos Amazon Nova Micro e Titan Text Embeddings V2 no Bedrock, na região usada (padrão `us-east-2`)

As credenciais AWS vêm do perfil local (`~/.aws`). **Nunca** coloque chaves no código, no `application.yml` ou na configuração da IDE.

## Como rodar

### 1. Login na AWS

```bash
aws login
aws sts get-caller-identity
```

### 2. Criar a infraestrutura

Crie `infra/terraform/terraform.tfvars` (fica fora do git) com nomes globalmente únicos para os buckets:

```hcl
documents_bucket_name = "tutor-rag-documentos-<sufixo>"
vector_bucket_name    = "tutor-rag-vetores-<sufixo>"
```

Depois:

```bash
terraform -chdir=infra/terraform init
terraform -chdir=infra/terraform plan
terraform -chdir=infra/terraform apply
terraform -chdir=infra/terraform output knowledge_base_id
```

A aplicação usa três saídas do Terraform, listadas na etapa 4. Mais detalhes em [`infra/README.md`](infra/README.md).

### 3. Enviar documentos pelo script (opcional se usar a API)

Mantenha os documentos **fora do repositório**, uma pasta por coleção:

```
~/tutor-rag-documentos/
├── spring-boot/
└── juridico/
```

Envie uma coleção e inicie a ingestão:

```bash
scripts/sync-knowledge-base.sh spring-boot ~/tutor-rag-documentos/spring-boot
```

O script grava junto de cada arquivo um `<arquivo>.metadata.json` com o atributo `colecao`, que é o que permite filtrar a busca. O nome da coleção usa letras minúsculas, números e hífens. Ela também precisa estar em `tutor.colecoes` no `application.yml`.

Para conferir a ingestão:

```bash
aws bedrock-agent list-ingestion-jobs --knowledge-base-id <knowledge_base_id> --data-source-id <data_source_id> \
  --query 'ingestionJobSummaries[0].{status:status,stats:statistics}'
```

PDFs precisam ter texto selecionável. PDFs escaneados (imagem) exigem *advanced parsing* na Knowledge Base, com custo extra.

### 4. Subir a aplicação

Configure o identificador e a versão do guardrail na região do modelo. Use `DRAFT` apenas para desenvolvimento e uma versão publicada para obter comportamento reproduzível. O perfil da aplicação precisa de acesso a `bedrock:ApplyGuardrail` para o guardrail configurado e o perfil regional utilizado. Veja o [fluxo e as políticas](docs/fase-2-guardrails.md).

```bash
export BEDROCK_KNOWLEDGE_BASE_ID="$(terraform -chdir=infra/terraform output -raw knowledge_base_id)"
export BEDROCK_DATA_SOURCE_ID="$(terraform -chdir=infra/terraform output -raw data_source_id)"
export TUTOR_DOCUMENTOS_BUCKET="$(terraform -chdir=infra/terraform output -raw documents_bucket_name)"
export BEDROCK_GUARDRAIL_ID='substitua-pelo-identificador'
export BEDROCK_GUARDRAIL_VERSION='DRAFT'
./mvnw spring-boot:run
```

Na IDE, rode `RagApplication` com as cinco variáveis de ambiente acima. A aplicação escuta apenas em `http://127.0.0.1:8080`.

### 5. Enviar um documento pela API

Escolha uma coleção existente em `tutor.colecoes`. Envie um único campo multipart `arquivo` com PDF, MD ou TXT não vazio de até 50 MB. A requisição inteira pode ter até 51 MB. O PDF precisa começar com `%PDF-`.

```bash
curl -i -F "arquivo=@$HOME/tutor-rag-documentos/spring-boot/guia.pdf" http://127.0.0.1:8080/tutor/colecoes/spring-boot/documentos
curl -i http://127.0.0.1:8080/tutor/importacoes/atual
```

O POST retorna 202 quando a importação começa. Exemplo de resposta

```json
{"colecao":"spring-boot","documento":"guia.pdf","importacaoId":"abc"}
```

O GET retorna 204 sem histórico ou 200 com a última importação de toda a fonte. Confira o ID antes de atribuir o resultado ao envio. Exemplo

```json
{"id":"abc","status":"COMPLETE","iniciadaEm":"2026-12-21T12:00:00Z","documentosAnalisados":1,"documentosIndexados":1,"documentosComFalha":0}
```

O serviço remove diretórios e pontos iniciais, substitui sequências de dois ou mais pontos e caracteres fora de `[A-Za-z0-9._-]` por hífen e rejeita nomes acima de 200 caracteres após a limpeza. Nomes que resultam na mesma chave na coleção substituem a versão atual. Use nomes distintos.

### 6. Interface web

Com a aplicação rodando, abra `http://127.0.0.1:8080/` no navegador. A interface estática (SPA com navegação por hash, sem dependências externas e protegida pela CSP) oferece cinco páginas:

- **Nova Pergunta** (`#/pergunta`): seletor de coleção carregado de `GET /tutor/colecoes`, campo de pergunta com contador até 2000 caracteres e atalho `Ctrl + Enter`, sugestões fixas, renderização segura de Markdown (sem HTML inline) e citação das fontes.
- **Minhas Coleções** (`#/colecoes`): lista as coleções configuradas com atalhos para perguntar ou enviar documentos.
- **Histórico de Perguntas** (`#/historico`): perguntas bloqueadas ou mascaradas na entrada ficam fora do histórico. As demais são salvas apenas no navegador (`localStorage`, até 50 perguntas, sem armazenar respostas), com botão para limpar e reabertura rápida na tela de perguntas.
- **Documentos** (`#/documentos`): envio de arquivos PDF, MD ou TXT (até 50 MB) via `POST /tutor/colecoes/{colecao}/documentos` e acompanhamento automático da importação via `GET /tutor/importacoes/atual`.
- **Configurações** (`#/configuracoes`): visualização somente leitura de modelo, `topK` e score mínimo retornados por `GET /tutor/configuracao`, além do status do backend via `GET /actuator/health`.

### 7. Fazer uma pergunta pela linha de comando

```bash
curl -s -X POST http://127.0.0.1:8080/tutor/perguntas \
  -H 'Content-Type: application/json' \
  -d '{"pergunta": "Como criar um projeto usando o Spring Initializr?", "colecao": "spring-boot"}'
```

Resposta:

```json
{
  "resposta": "Para criar um projeto usando o Spring Initializr, acesse start.spring.io ...",
  "bloqueada": false,
  "entradaMascarada": false,
  "fontes": [
    { "documento": "Livro-Spring-Boot.pdf", "pagina": 20 },
    { "documento": "Livro-Spring-Boot.pdf", "pagina": 23 }
  ]
}
```

Quando os documentos não tratam do assunto:

```json
{ "resposta": "Não encontrei essa informação nos documentos desta coleção.", "fontes": [], "bloqueada": false, "entradaMascarada": false }
```

## Configuração

| Variável de ambiente | Padrão | Para que serve |
|---|---|---|
| `TUTOR_DOCUMENTOS_BUCKET` | — (obrigatória) | Bucket de documentos |
| `BEDROCK_GUARDRAIL_ENABLED` | `true` | Verifica entrada e saída. Desativar remove as duas verificações |
| `BEDROCK_GUARDRAIL_ID` | Obrigatório quando habilitado | Identificador do guardrail |
| `BEDROCK_GUARDRAIL_VERSION` | Obrigatória quando habilitado | Versão publicada ou `DRAFT` |
| `BEDROCK_DATA_SOURCE_ID` | — (obrigatória) | Fonte de dados da Knowledge Base |
| `BEDROCK_KNOWLEDGE_BASE_ID` | — (obrigatória) | ID da Knowledge Base criada pelo Terraform |
| `AWS_REGION` | `us-east-2` | Região do Bedrock e da Knowledge Base |
| `BEDROCK_CHAT_MODEL` | `us.amazon.nova-micro-v1:0` | Modelo que escreve as respostas |
| `BEDROCK_MAX_TOKENS` | `1024` | Tamanho máximo de cada resposta (limita o custo por pergunta) |
| `BEDROCK_TEMPERATURE` | `0.1` | Baixa, para a resposta ficar próxima dos trechos |
| `TUTOR_BUSCA_TOP_K` | `4` | Quantos trechos buscar por pergunta |
| `TUTOR_BUSCA_SCORE_MINIMO` | `0.7` | Score mínimo para um trecho ser usado; abaixo disso, "não encontrei" |
| `SERVER_ADDRESS` | `127.0.0.1` | Endereço em que a aplicação escuta |

As coleções aceitas ficam em `tutor.colecoes`, no `application.yml`. A aplicação não sobe se a lista estiver vazia ou com nomes fora do formato.

## Erros

Bloqueios de política retornam HTTP 200 com `bloqueada=true`, mensagem em português e fontes vazias. Se a verificação falhar, a API interrompe a requisição e retorna 429 por limite, 502 por recusa do serviço ou 503 por falha de comunicação. Nenhum texto sem verificação é liberado.

Os erros seguem o formato `ProblemDetail` (RFC 9457) e nunca expõem mensagens internas da AWS, ARNs ou o ID da conta.

| Situação | Status |
|---|---|
| Pergunta vazia, longa demais ou coleção não configurada | 400 (com a lista de campos inválidos) |
| Documento ausente, inválido ou coleção desconhecida | 400 |
| Importação em andamento após armazenamento. Aguarde e reenvie para iniciar nova sincronização | 409 |
| Limite multipart excedido | 413 |
| JSON inválido | 400 |
| Bedrock limitou as requisições | 429 |
| Bedrock recusou a requisição (permissão, modelo) | 502 |
| Bedrock inacessível (credenciais expiradas, rede) | 503 |
| Erro inesperado | 500 |

Se aparecer 503, normalmente a sessão do `aws login` expirou: rode `aws login` de novo.

## Observabilidade

| Endpoint | Conteúdo |
|---|---|
| `/actuator/health` | Health check, com `liveness` e `readiness` |
| `/actuator/prometheus` | Métricas no formato Prometheus |

Métricas principais:

| Métrica | O que mostra |
|---|---|
| `tutor_perguntas_total{colecao, resultado}` | Perguntas por coleção, com contexto (`com_contexto`), sem contexto (`sem_contexto`) ou bloqueadas (`bloqueada`) |
| `tutor_kb_documentos_recuperados` | Trechos usados por pergunta |
| `tutor_documentos_enviados_total{colecao, extensao}` | Documentos armazenados, inclusive antes de um conflito |
| `tutor_importacoes_iniciadas_total` | Importações iniciadas pela API |
| `tutor_guardrail_intervencoes_total{etapa, acao, politica}` | Uma ocorrência por família de política acionada em cada verificação |
| `tutor_guardrail_latencia_seconds_count` e `tutor_guardrail_latencia_seconds_sum` | Total de verificações e duração acumulada por etapa, incluindo falhas |
| `tutor_erros_total{tipo}` | Erros devolvidos pela API, por tipo |
| `gen_ai_client_token_usage_total` | Tokens de entrada e saída (custo do modelo) |

## Testes

```bash
./mvnw test
```

Os testes não chamam a AWS: o modelo e a Knowledge Base são simulados (mocks).

## Custos

- Durante o desenvolvimento, use modelos baratos (Nova Micro ou Nova Lite).
- A Knowledge Base com S3 Vectors não tem custo fixo por hora; paga-se armazenamento, ingestão (embeddings) e uso.
- **Remova a infraestrutura quando não estiver estudando:**

```bash
terraform -chdir=infra/terraform destroy
```

Os documentos originais continuam na sua máquina.

## Segurança

- Credenciais apenas pelo perfil AWS local, nunca no código.
- Para o upload e a consulta, restrinja o perfil da aplicação a `s3:PutObject` nos prefixos permitidos e `bedrock:StartIngestionJob` e `bedrock:ListIngestionJobs` na base usada. Mantenha as permissões de consulta e de geração do tutor.
- Use apenas documentos confiáveis. A verificação de extensão e assinatura não detecta conteúdo malicioso. Antes de disponibilizar o upload a navegadores, proteja também contra requisições de outros sites (CSRF).
- A aplicação escuta só em `127.0.0.1`. O endpoint **ainda não tem autenticação nem limite de requisições**: não exponha a aplicação na rede antes de adicionar esses controles.
- Bucket de documentos privado, criptografado e acessível só por HTTPS. A Knowledge Base usa uma role IAM de privilégio mínimo.
- A coleção é validada contra uma lista permitida antes de virar filtro de busca.
- Todas as respostas incluem `Content-Security-Policy` restritiva (`script-src 'self'`, `style-src 'self'`, `frame-ancestors 'none'`), `X-Content-Type-Options: nosniff` e `Referrer-Policy: no-referrer`; a interface web renderiza respostas do modelo apenas via nós DOM seguros (`createTextNode`/`textContent`), sem `innerHTML`.
- Não envie documentos com dados pessoais ou sigilosos (LGPD); prefira conteúdo público ou anonimizado.

## Roadmap

1. ✓ Perguntas e respostas com fonte (RAG com filtro por coleção)
2. ✓ Guardrails de entrada e saída. Próximas políticas incluem tema permitido e *contextual grounding* (resposta apoiada nos trechos)
3. Simulado: gerar e corrigir questões (JPA + PostgreSQL)
4. Painel de pontos fracos e revisão espaçada
5. Avaliação: conjunto de perguntas de teste para medir a qualidade do RAG
6. Versão "na mão": chunking, embeddings e pgvector próprios, para comparar com a Knowledge Base
7. Agente com Amazon Bedrock AgentCore
