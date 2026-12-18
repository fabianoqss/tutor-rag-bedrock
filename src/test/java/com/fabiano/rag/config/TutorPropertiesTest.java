package com.fabiano.rag.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class TutorPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(PropriedadesConfig.class);

    @Test
    void deveCarregarColecoesConfiguradas() {
        contextRunner.withPropertyValues("tutor.colecoes=cka,artigos-ml")
                .run(context -> {
                    var properties = context.getBean(TutorProperties.class);
                    assertThat(properties.colecoes()).containsExactlyInAnyOrder("cka", "artigos-ml");
                    assertThat(properties.possuiColecao("artigos-ml")).isTrue();
                    assertThat(properties.possuiColecao("pmle")).isFalse();
                });
    }

    @Test
    void deveFalharSemColecoes() {
        contextRunner.run(context -> assertThat(context).hasFailed());
    }

    @Test
    void deveFalharComColecaoForaDoFormato() {
        contextRunner.withPropertyValues("tutor.colecoes=cka,Artigos_ML")
                .run(context -> assertThat(context).hasFailed());
    }

    @EnableConfigurationProperties(TutorProperties.class)
    static class PropriedadesConfig {
    }
}
