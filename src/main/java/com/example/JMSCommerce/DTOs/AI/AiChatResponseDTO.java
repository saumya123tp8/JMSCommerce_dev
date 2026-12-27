package com.example.JMSCommerce.DTOs.AI;

import com.example.JMSCommerce.DTOs.product.ProductResponseDTO;

import java.util.List;

public record AiChatResponseDTO(
        String conversationId,
        String response,
        List<ProductResponseDTO> products
) {
    public AiChatResponseDTO {
        products = products == null ? List.of() : List.copyOf(products);
    }
}