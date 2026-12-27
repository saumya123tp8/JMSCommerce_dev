package com.example.JMSCommerce.AI.Tools;

import com.example.JMSCommerce.DTOs.product.ProductResponseDTO;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequestScope
public class AiProductSearchContext {

    private final Map<Long, ProductResponseDTO> products =
            new LinkedHashMap<>();

    public void capture(List<? extends ProductResponseDTO> results) {
        if (results == null) {
            return;
        }

        for (ProductResponseDTO product : results) {
            products.put(product.getId(), product);
        }
    }

    public List<ProductResponseDTO> getProducts() {
        return new ArrayList<>(products.values());
    }
}