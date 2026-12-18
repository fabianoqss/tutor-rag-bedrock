resource "aws_bedrockagent_knowledge_base" "main" {
  name     = var.knowledge_base_name
  role_arn = aws_iam_role.knowledge_base.arn
  knowledge_base_configuration {
    type = "VECTOR"
    vector_knowledge_base_configuration {
      embedding_model_arn = "arn:${data.aws_partition.current.partition}:bedrock:${var.aws_region}::foundation-model/${var.embedding_model_id}"
    }
  }
  storage_configuration {
    type = "S3_VECTORS"
    s3_vectors_configuration {
      vector_bucket_arn = aws_s3vectors_vector_bucket.vectors.vector_bucket_arn
      index_arn         = aws_s3vectors_index.knowledge.index_arn
      index_name        = aws_s3vectors_index.knowledge.index_name
    }
  }
  depends_on = [aws_iam_role_policy.knowledge_base]
}

resource "aws_bedrockagent_data_source" "documents" {
  name              = var.data_source_name
  knowledge_base_id = aws_bedrockagent_knowledge_base.main.id
  data_source_configuration {
    type = "S3"
    s3_configuration { bucket_arn = aws_s3_bucket.documents.arn }
  }
}

resource "aws_cloudwatch_log_group" "knowledge_base" {
  name              = "/aws/bedrock/knowledge-base/${var.knowledge_base_name}"
  retention_in_days = 14
}

resource "aws_cloudwatch_log_delivery_source" "knowledge_base" {
  name         = "${var.knowledge_base_name}-application-logs"
  log_type     = "APPLICATION_LOGS"
  resource_arn = aws_bedrockagent_knowledge_base.main.arn
}

resource "aws_cloudwatch_log_delivery_destination" "knowledge_base" {
  name                      = "${var.knowledge_base_name}-cloudwatch"
  delivery_destination_type = "CWL"
  output_format             = "json"
  delivery_destination_configuration {
    destination_resource_arn = aws_cloudwatch_log_group.knowledge_base.arn
  }
}

resource "aws_cloudwatch_log_delivery" "knowledge_base" {
  delivery_source_name     = aws_cloudwatch_log_delivery_source.knowledge_base.name
  delivery_destination_arn = aws_cloudwatch_log_delivery_destination.knowledge_base.arn
}
