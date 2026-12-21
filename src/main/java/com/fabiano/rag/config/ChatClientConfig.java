package com.fabiano.rag.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ChatClientConfig {

    @Bean
    ChatClient tutorChatClient(ChatClient.Builder builder){
        return builder
                .defaultSystem("""
                    Você é um tutor de estudos. Responda em português, de forma objetiva.
                    Se não souber a resposta, diga que não sabe.
                    """)
                .build();
    }

}
