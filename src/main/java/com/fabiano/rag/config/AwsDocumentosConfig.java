package com.fabiano.rag.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockagent.BedrockAgentClient;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration(proxyBeanMethods = false)
public class AwsDocumentosConfig {

    private final Region regiao;

    public AwsDocumentosConfig(@Value("${spring.ai.vectorstore.bedrock-knowledge-base.region}") String regiao) {
        this.regiao = Region.of(regiao);
    }

    @Bean
    S3Client s3Client() {
        return S3Client.builder().region(regiao).build();
    }

    @Bean
    BedrockAgentClient bedrockAgentClient() {
        return BedrockAgentClient.builder().region(regiao).build();
    }
}
