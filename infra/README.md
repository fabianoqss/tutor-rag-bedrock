# Infraestrutura da Knowledge Base

A configuração usa o provider `hashicorp/aws` 6.44.0 ou superior na série 6, que documenta `aws_s3vectors_vector_bucket`, `aws_s3vectors_index` e suporte `S3 VECTORS` em `aws_bedrockagent_knowledge_base`. O bucket de documentos é privado, versionado e criptografado com SSE-S3. Os prefixos aceitos pelo script são `cka`, `aws-genai`, `pmle`, `agentic-architect`, `gail`, `mongodb` e `redis`.

Configure `infra/terraform/terraform.tfvars` localmente com nomes globais únicos para `documents_bucket_name` e `vector_bucket_name`. O backend padrão é local. Execute:

```bash
terraform -chdir=infra/terraform init
terraform -chdir=infra/terraform fmt -recursive
terraform -chdir=infra/terraform validate
terraform -chdir=infra/terraform plan
terraform -chdir=infra/terraform apply
```

A saída `knowledge_base_id` deve ser fornecida à aplicação como `BEDROCK_KNOWLEDGE_BASE_ID`. Para enviar arquivos e iniciar a ingestão:

```bash
scripts/sync-knowledge-base.sh cka ./documentos/cka
```

Ao terminar os estudos, remova bucket, versões e Knowledge Base para evitar custos de armazenamento:

```bash
terraform -chdir=infra/terraform destroy
```

O custo parado da camada vetorial é baseado em armazenamento S3 Vectors (AWS anuncia US$ 0,06/GB-mês); ingestão, consultas, armazenamento dos documentos, requests S3 e embeddings acrescentam custo conforme volume e região. Não há custo mensal de capacidade provisionada como no OpenSearch Serverless. Valores: [preços do S3](https://aws.amazon.com/s3/pricing/) e [preços do Bedrock](https://aws.amazon.com/bedrock/pricing/).
