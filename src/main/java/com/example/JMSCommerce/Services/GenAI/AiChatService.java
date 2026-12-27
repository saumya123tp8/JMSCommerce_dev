package com.example.JMSCommerce.Services.GenAI;

import com.example.JMSCommerce.AI.Tools.ProductSearchTool;
import com.example.JMSCommerce.Services.cart.CartOwnerProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AiChatService {

    private final ChatClient chatClient;
    private final ProductSearchTool productSearchTool;
    private final ChatMemory chatMemory;
    private final CartOwnerProvider cartOwnerProvider;


    public String chat(String message, String conversationId) {

        if (conversationId == null || conversationId.isBlank()) {
            throw new IllegalArgumentException(
                    "Conversation ID is required"
            );
        }

        String ownerId = cartOwnerProvider.getOwnerId();

        String scopedConversationId =
                ownerId + ":" + conversationId;

        return chatClient.prompt()
                .user(message)
                .tools(productSearchTool)
                .advisors(
                        MessageChatMemoryAdvisor.builder(chatMemory).build()
                )
                .advisors(a -> a.param(
                        ChatMemory.CONVERSATION_ID,
                        scopedConversationId
                ))
                .call()
                .content();
    }

}
