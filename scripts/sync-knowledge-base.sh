#!/usr/bin/env bash
set -euo pipefail

script_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
repo_root="$(cd -- "$script_dir/.." && pwd)"
tf_dir="$repo_root/infra/terraform"

if [[ $# -lt 2 || $# -gt 3 ]]; then
  printf 'Uso: %s <certificacao> <pasta> [bucket]\n' "$0" >&2
  exit 2
fi

cert="$1"
source_dir="$(cd -- "$2" && pwd)"
bucket="${3:-$(terraform -chdir="$tf_dir" output -raw documents_bucket_name)}"
valid_certs=(cka aws-genai pmle agentic-architect gail mongodb redis)
valid=false
for item in "${valid_certs[@]}"; do
  if [[ "$cert" == "$item" ]]; then
    valid=true
    break
  fi
done
if [[ "$valid" != true || ! -d "$source_dir" ]]; then
  printf 'Certificação inválida ou pasta inexistente.\n' >&2
  exit 2
fi

tmp_dir="$(mktemp -d)"
trap 'rm -rf -- "$tmp_dir"' EXIT

while IFS= read -r -d '' file; do
  relative_path="${file#"$source_dir"/}"
  key="${cert}/${relative_path}"
  existing_metadata="${file}.metadata.json"
  metadata="$tmp_dir/metadata.json"
  if [[ -f "$existing_metadata" ]]; then
    existing_cert="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["metadataAttributes"]["cert"]["value"])' "$existing_metadata")"
    if [[ "$existing_cert" != "$cert" ]]; then
      printf 'Metadados de %s declaram cert=%s, mas o argumento é %s.\n' "$file" "$existing_cert" "$cert" >&2
      exit 2
    fi
    cp -- "$existing_metadata" "$metadata"
  else
    printf '{"metadataAttributes":{"cert":{"value":"%s","type":"STRING"}}}\n' "$cert" > "$metadata"
  fi
  aws s3 cp "$file" "s3://${bucket}/${key}"
  aws s3 cp "$metadata" "s3://${bucket}/${key}.metadata.json"
done < <(find "$source_dir" -type f ! -name '*.metadata.json' -print0)

knowledge_base_id="$(terraform -chdir="$tf_dir" output -raw knowledge_base_id)"
data_source_id="$(terraform -chdir="$tf_dir" output -raw data_source_id)"
aws bedrock-agent start-ingestion-job --knowledge-base-id "$knowledge_base_id" --data-source-id "$data_source_id"
