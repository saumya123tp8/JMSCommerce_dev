package com.example.JMSCommerce.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
public class AiConfig {

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder
                .defaultSystem("""
                        You are a helpful shopping assistant for JMSCommerce.
                        Help customers discover products and answer shopping-related questions.
                        Be clear, concise, and friendly.
                        Do not invent product names, prices, stock availability, or specifications.
                        """)
                .build();
    }

//    @Bean
//    public CommandLineRunner verifyGeminiKey(Environment environment) {
//
//        return args -> {
//            String key = environment.getProperty(
//                    "spring.ai.google.genai.api-key"
//            );
//
//            System.out.println("===== SPRING AI KEY DEBUG =====");
//            System.out.println("Key present: " + (key != null && !key.isBlank()));
//            System.out.println("Key length: " + (key == null ? 0 : key.length()));
//            System.out.println("Last 4 characters: " +
//                    (key != null && key.length() >= 4
//                            ? key.substring(key.length() - 4)
//                            : "****"));
//            System.out.println("===============================");
//        };
//    }

}
