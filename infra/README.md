# Infraestrutura da Knowledge Base

Usa `hashicorp/aws` na série 6; a versão exata selecionada está fixada em `.terraform.lock.hcl`. A infraestrutura cria bucket S3 privado, criptografado, versionado, com bloqueio TLS e expiração de versões antigas em 7 dias; S3 Vectors; Knowledge Base com logs de ingestão no CloudWatch por 14 dias. O script aceita prefixos `cka`, `aws-genai`, `pmle`, `agentic-architect`, `gail`, `mongodb` e `redis`.

Configure `infra/terraform/terraform.tfvars` local com nomes globais únicos para `documents_bucket_name` e `vector_bucket_name`. Docker substitui a instalação local do Terraform:

```bash
docker run --rm -v "$PWD/infra/terraform:/workspace" -w /workspace hashicorp/terraform:1.11.4 init -backend=false
docker run --rm -v "$PWD/infra/terraform:/workspace" -w /workspace hashicorp/terraform:1.11.4 fmt -recursive
docker run --rm -v "$PWD/infra/terraform:/workspace" -w /workspace hashicorp/terraform:1.11.4 validate
docker run --rm -v "$PWD/infra/terraform:/workspace" -w /workspace hashicorp/terraform:1.11.4 plan
docker run --rm -v "$PWD/infra/terraform:/workspace" -w /workspace hashicorp/terraform:1.11.4 apply
docker run --rm -v "$PWD/infra/terraform:/workspace" -w /workspace hashicorp/terraform:1.11.4 destroy
```

O output `knowledge_base_id` deve ser fornecido como `BEDROCK_KNOWLEDGE_BASE_ID`. Envie documentos e inicie a ingestão:

```bash
scripts/sync-knowledge-base.sh artigos-ml ./documentos/ml
```

O custo vetorial parado é armazenamento por GB-mês; S3, requests, ingestão e chamadas ao modelo são cobrados conforme região e volume. S3 Vectors evita capacidade provisionada ociosa. Consulte [preços S3](https://aws.amazon.com/s3/pricing/) e [preços Bedrock](https://aws.amazon.com/bedrock/pricing/).

`force_destroy` permite que `terraform destroy` remova os vetores e documentos versionados. O bucket de documentos contém cópia versionada; mantenha os originais fora da AWS. Nunca execute `apply` ou `destroy` sem autorização do responsável pela conta.
