package com.fabiano.rag.config;

import com.fabiano.rag.adapter.aws.GuardrailBedrock;
import com.fabiano.rag.port.VerificacaoDeConteudo;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "tutor.guardrail.habilitado", havingValue = "true", matchIfMissing = true)
public class AwsGuardrailConfig {

    @Bean
    BedrockRuntimeClient clienteGuardrail(@Value("${spring.ai.bedrock.aws.region}") String regiao) {
        return BedrockRuntimeClient.builder().region(Region.of(regiao)).build();
    }

    @Bean
    VerificacaoDeConteudo guardrailBedrock(BedrockRuntimeClient clienteGuardrail, GuardrailProperties config,
                                          MeterRegistry metricas) {
        return new GuardrailBedrock(clienteGuardrail, config, metricas);
    }
}
