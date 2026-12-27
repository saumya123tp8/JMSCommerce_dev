package com.example.JMSCommerce.Controller.GenAI;

import com.example.JMSCommerce.DTOs.AI.AiChatResponseDTO;
import com.example.JMSCommerce.Services.GenAI.AiChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/ai")
public class AiChatController {

    private final AiChatService aiChatService;

    @PostMapping("/chat")
    public ResponseEntity<AiChatResponseDTO> chat(
            @RequestBody ChatRequest request
    ) {

        String conversationId = request.conversationId();

        // Generate ID for a new conversation
        if (conversationId == null || conversationId.isBlank()) {
            conversationId = UUID.randomUUID().toString();
        }

        AiChatResponseDTO response = aiChatService.chat(
                request.message(),
                conversationId
        );

        return ResponseEntity.ok(response);
    }

    public record ChatRequest(
            String message,
            String conversationId
    ) {}

    public record ChatResponse(
            String conversationId,
            String response
    ) {}
}
