output "knowledge_base_id" { value = aws_bedrockagent_knowledge_base.main.id }
output "data_source_id" { value = aws_bedrockagent_data_source.documents.data_source_id }
output "documents_bucket_name" { value = aws_s3_bucket.documents.bucket }
