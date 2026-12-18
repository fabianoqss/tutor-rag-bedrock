#!/usr/bin/env bash
set -euo pipefail

if [[ $# -lt 2 || $# -gt 3 ]]; then
  printf 'Uso: %s <certificacao> <pasta> [bucket]\n' "$0" >&2
  exit 2
fi

cert="$1"
source_dir="$2"
bucket="${3:-$(terraform -chdir=infra/terraform output -raw documents_bucket_name)}"
valid_certs=(cka aws-genai pmle agentic-architect gail mongodb redis)
valid=false
for item in "${valid_certs[@]}"; do
  if [[ "$cert" == "$item" ]]; then valid=true; break; fi
done
if [[ "$valid" != true || ! -d "$source_dir" ]]; then
  printf 'Certificação inválida ou pasta inexistente.\n' >&2
  exit 2
fi

while IFS= read -r -d '' file; do
  key="${cert}/${file#"$source_dir"/}"
  metadata="${file}.metadata.json"
  if [[ ! -f "$metadata" ]]; then
    printf '{"metadataAttributes":{"cert":{"value":"%s","type":"STRING"}}}\n' "$cert" > "$metadata"
    created_metadata=true
  else
    created_metadata=false
  fi
  aws s3 cp "$file" "s3://${bucket}/${key}"
  aws s3 cp "$metadata" "s3://${bucket}/${key}.metadata.json"
  if [[ "$created_metadata" == true ]]; then rm -f "$metadata"; fi
done < <(find "$source_dir" -type f ! -name '*.metadata.json' -print0)

knowledge_base_id="$(terraform -chdir=infra/terraform output -raw knowledge_base_id)"
data_source_id="$(terraform -chdir=infra/terraform output -raw data_source_id)"
aws bedrock-agent start-ingestion-job --knowledge-base-id "$knowledge_base_id" --data-source-id "$data_source_id"
