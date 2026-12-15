# Tutor de Certificações (RAG com Amazon Bedrock)

## O que é o projeto

Um tutor pessoal de estudos para certificações. Ele responde perguntas usando
a documentação oficial e as minhas anotações, sempre citando a fonte. Depois,
vai gerar simulados no estilo das provas e acompanhar os meus pontos fracos.

Certificações cobertas: CKA, AWS Generative AI Developer, Google PMLE,
Google Professional Agentic Architect e Google GAIL.

O projeto também é a minha prática para a prova AWS Generative AI Developer
(AIP-C01), então as escolhas técnicas devem seguir as boas práticas da AWS.

## Stack

- Java 25
- Spring Boot 4.2.0 (`spring-boot-starter-webmvc`)
- Spring AI 2.1.0
  - `spring-ai-starter-model-bedrock-converse`: chat com os modelos do Bedrock
  - `spring-ai-starter-vector-store-bedrock-knowledgebase`: busca na Knowledge Base
  - `spring-ai-vector-store-advisor`: `QuestionAnswerAdvisor` para o RAG
- AWS: Amazon Bedrock, Bedrock Knowledge Base e S3

## Como funciona

### 1. Preparação da base (de vez em quando)

```
arquivos (docs + anotações) -> bucket S3 (uma pasta por certificação) -> sync -> Knowledge Base
```

Quem quebra o texto em trechos, gera os embeddings e guarda os vetores é a
Knowledge Base. A aplicação não faz chunking nem embedding.

Cada arquivo tem metadados, pelo menos `cert` (valores: `cka`, `aws-genai`,
`pmle`, `agentic-architect`, `gail`).

### 2. Pergunta (a cada uso)

```
pergunta + cert -> ChatController -> QuestionAnswerAdvisor -> Knowledge Base (filtro por cert)
                                  -> modelo no Bedrock (pergunta + trechos) -> resposta + fontes
```

O filtro por `cert` evita misturar conteúdo de provas diferentes.

## Estrutura de pacotes (sugerida)

```
com.fabiano.rag
├── controller   # endpoints REST
├── service      # regras do tutor (montar prompt, chamar o ChatClient)
├── config       # beans do ChatClient, advisors, propriedades
└── dto          # requisições e respostas
```

## Configuração

As propriedades ficam no `application.yml`:

- `spring.ai.bedrock.aws.region`
- `spring.ai.bedrock.converse.chat.model` (modelo de chat)
- `spring.ai.vectorstore.bedrock-knowledge-base.knowledge-base-id`

As credenciais AWS vêm do perfil local (`~/.aws/credentials`), nunca do código.

## Comandos

```bash
./mvnw spring-boot:run          # sobe a aplicação
./mvnw test                     # roda os testes
./mvnw -U dependency:resolve    # força o Maven a baixar as dependências de novo
```

## Regras do projeto

- Nunca commitar credenciais, chaves ou o ID da conta AWS.
- Toda resposta do tutor deve citar de onde veio a informação.
- Se a Knowledge Base não trouxer trechos relevantes, o tutor diz que não sabe.
  Ele não inventa.
- Durante o desenvolvimento, use modelos baratos (Nova Micro/Lite, Haiku).
  Deixe os modelos maiores só para demonstração.
- A conta AWS tem alertas de custo (`consumo-creditos` e `gasto-real`).
  Recursos que cobram enquanto existem (como a Knowledge Base) devem ser
  removidos quando não estiverem em uso.
- Código e comentários simples. Prefira clareza a abstração.

## Armadilhas conhecidas

- No Spring AI 2.x, o artefato `spring-ai-advisors-vector-store` foi renomeado
  para `spring-ai-vector-store-advisor`. O nome antigo dá "not found".
- No Spring Boot 4, o "Spring Web" virou `spring-boot-starter-webmvc`.

## Roadmap

1. **Perguntas e respostas com fonte**: RAG básico com filtro por certificação.
2. **Guardrails**: checar se a pergunta está no tema e se a resposta tem apoio
   nos trechos (contextual grounding).
3. **Simulado**: gerar questões de cenário por domínio e corrigir as respostas.
   Entra um banco (JPA + PostgreSQL) para guardar questões e erros.
4. **Painel de pontos fracos e revisão espaçada**: consultas no banco,
   sem IA.
5. **Avaliação**: conjunto de perguntas de teste para medir a qualidade do RAG.
6. **Versão "na mão"** (opcional): chunking próprio + embeddings + pgvector,
   para comparar com a Knowledge Base.
7. **Agente com AgentCore** (futuro).
