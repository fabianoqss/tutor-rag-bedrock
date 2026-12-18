variable "aws_region" {
  type    = string
  default = "us-east-1"
}

variable "documents_bucket_name" {
  type = string
}

variable "vector_bucket_name" {
  type = string
}

variable "vector_index_name" {
  type    = string
  default = "tutor-certificacoes"
}

variable "knowledge_base_name" {
  type    = string
  default = "tutor-certificacoes"
}

variable "knowledge_base_role_name" {
  type    = string
  default = "tutor-certificacoes-bedrock-kb"
}

variable "data_source_name" {
  type    = string
  default = "documentos-s3"
}

variable "embedding_model_id" {
  type    = string
  default = "amazon.titan-embed-text-v2:0"
}
