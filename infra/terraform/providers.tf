provider "aws" {
  region = var.aws_region
  default_tags {
    tags = {
      Project   = "tutor-certificacoes"
      ManagedBy = "terraform"
    }
  }
}

data "aws_caller_identity" "current" {}
data "aws_partition" "current" {}
