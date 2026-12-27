package com.example.JMSCommerce.Services.GenAI;

import com.example.JMSCommerce.AI.Tools.AiProductSearchContext;
import com.example.JMSCommerce.AI.Tools.ProductSearchTool;
import com.example.JMSCommerce.DTOs.AI.AiChatResponseDTO;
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
    private final AiProductSearchContext productSearchContext;

    public AiChatResponseDTO chat(String message, String conversationId) {

        String ownerId = cartOwnerProvider.getOwnerId();

        String scopedConversationId = ownerId + ":" + conversationId;

        String response = chatClient.prompt()
                .user(message)
                .tools(productSearchTool)
                .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .advisors(advisor -> advisor.param(
                        ChatMemory.CONVERSATION_ID,
                        scopedConversationId
                ))
                .call()
                .content();

        return new AiChatResponseDTO(
                conversationId,
                response,
                productSearchContext.getProducts()
        );
    }

}
