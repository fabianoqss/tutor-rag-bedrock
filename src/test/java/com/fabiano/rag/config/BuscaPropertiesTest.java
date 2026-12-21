package com.fabiano.rag.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class BuscaPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(PropriedadesConfig.class);

    @Test
    void deveCarregarParametrosDaBusca() {
        contextRunner.withPropertyValues("tutor.busca.top-k=4", "tutor.busca.score-minimo=0.7")
                .run(context -> {
                    var properties = context.getBean(BuscaProperties.class);
                    assertThat(properties.topK()).isEqualTo(4);
                    assertThat(properties.scoreMinimo()).isEqualTo(0.7);
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"tutor.busca.top-k=0", "tutor.busca.top-k=21", "tutor.busca.score-minimo=1.5", "tutor.busca.score-minimo=-0.1"})
    void deveFalharComParametroForaDoLimite(String propriedadeInvalida) {
        contextRunner.withPropertyValues("tutor.busca.top-k=4", "tutor.busca.score-minimo=0.7", propriedadeInvalida)
                .run(context -> assertThat(context).hasFailed());
    }

    @EnableConfigurationProperties(BuscaProperties.class)
    static class PropriedadesConfig {
    }
}
