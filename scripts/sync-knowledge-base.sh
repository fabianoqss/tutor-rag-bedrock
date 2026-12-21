#!/usr/bin/env bash
set -euo pipefail

script_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
repo_root="$(cd -- "$script_dir/.." && pwd)"
tf_dir="$repo_root/infra/terraform"

if [[ $# -lt 2 || $# -gt 3 ]]; then
  printf 'Uso: %s <colecao> <pasta> [bucket]\n' "$0" >&2
  exit 2
fi

collection="$1"
source_dir="$(cd -- "$2" && pwd)"
bucket="${3:-$(terraform -chdir="$tf_dir" output -raw documents_bucket_name)}"
if [[ ! "$collection" =~ ^[a-z0-9]+(-[a-z0-9]+)*$ || ${#collection} -gt 50 || ! -d "$source_dir" ]]; then
  printf 'Coleção inválida ou pasta inexistente. Use até 50 caracteres: letras minúsculas, números e hífens internos.\n' >&2
  exit 2
fi

tmp_dir="$(mktemp -d)"
trap 'rm -rf -- "$tmp_dir"' EXIT

while IFS= read -r -d '' file; do
  relative_path="${file#"$source_dir"/}"
  key="${collection}/${relative_path}"
  existing_metadata="${file}.metadata.json"
  metadata="$tmp_dir/metadata.json"
  if [[ -f "$existing_metadata" ]]; then
    existing_collection="$(python3 -I -c 'import json,sys; v=json.load(open(sys.argv[1]))["metadataAttributes"]["colecao"]; print(v["value"]["stringValue"] if isinstance(v, dict) else v)' "$existing_metadata")"
    if [[ "$existing_collection" != "$collection" ]]; then
      printf 'Metadados de %s declaram colecao=%s, mas o argumento é %s.\n' "$file" "$existing_collection" "$collection" >&2
      exit 2
    fi
    cp -- "$existing_metadata" "$metadata"
  else
    printf '{"metadataAttributes":{"colecao":"%s"}}\n' "$collection" > "$metadata"
  fi
  aws s3 cp "$file" "s3://${bucket}/${key}"
  aws s3 cp "$metadata" "s3://${bucket}/${key}.metadata.json"
done < <(find "$source_dir" -type f ! -name '*.metadata.json' -print0)

knowledge_base_id="$(terraform -chdir="$tf_dir" output -raw knowledge_base_id)"
data_source_id="$(terraform -chdir="$tf_dir" output -raw data_source_id)"
aws bedrock-agent start-ingestion-job --knowledge-base-id "$knowledge_base_id" --data-source-id "$data_source_id"
