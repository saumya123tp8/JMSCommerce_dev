package com.example.JMSCommerce.Services.GenAI;

import com.example.JMSCommerce.AI.Tools.ProductSearchTool;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AiChatService {

    private final ChatClient chatClient;
    private final ProductSearchTool productSearchTool;

    public String chat(String message) {

        return chatClient.prompt()
                .user(message)
                .tools(productSearchTool)
                .call()
                .content();
    }
}