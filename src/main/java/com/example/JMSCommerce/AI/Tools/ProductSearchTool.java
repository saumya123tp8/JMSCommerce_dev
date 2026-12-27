package com.example.JMSCommerce.AI.Tools;

import com.example.JMSCommerce.DTOs.product.ProductSearchResponseDTO;
import com.example.JMSCommerce.Services.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class ProductSearchTool {

    private final ProductService productService;
    private final AiProductSearchContext productSearchContext;

    @Tool(
            name = "searchProducts",
            description = """
            Search JMSCommerce products using customer requirements.
            Supports keyword search, category, brand, price range,
            minimum rating, stock availability, sale filter and sorting.

            Use this tool whenever the customer asks to find or discover
            products. Do not invent product names, prices, ratings or stock.
            """
    )
    public ProductSearchResponseDTO searchProducts(

            @ToolParam(
                    description = "Product keyword, name or search phrase",
                    required = false
            )
            String search,

            @ToolParam(
                    description = "Category ID, if known",
                    required = false
            )
            Long categoryId,

            @ToolParam(
                    description = "Brand ID, if known",
                    required = false
            )
            Long brandId,

            @ToolParam(
                    description = "Minimum product price",
                    required = false
            )
            BigDecimal minPrice,

            @ToolParam(
                    description = "Maximum product price",
                    required = false
            )
            BigDecimal maxPrice,

            @ToolParam(
                    description = "Minimum rating between 0 and 5",
                    required = false
            )
            Double minRating,

            @ToolParam(
                    description = "Return only products currently in stock",
                    required = false
            )
            Boolean inStock,

            @ToolParam(
                    description = "Return only products currently on sale",
                    required = false
            )
            Boolean sale,

            @ToolParam(
                    description = """
                Sorting option: price_asc, price_desc, rating,
                rating_desc, name, name_asc, newest or relevance.
                """
                    ,
                    required = false
            )
            String sort,

            @ToolParam(
                    description = "Page number, starting from 0. Defaults to 0.",
                    required = false
            )
            Integer page,

            @ToolParam(
                    description = "Page size, maximum 20. Defaults to 10.",
                    required = false
            )
            Integer size
    ) {

        int safePage = page == null ? 0 : Math.max(0, page);

        int safeSize = size == null
                ? 10
                : Math.max(1, Math.min(size, 20));

        ProductSearchResponseDTO searchResponse =
                productService.searchProducts(
                        search,
                        categoryId,
                        brandId,
                        minPrice,
                        maxPrice,
                        minRating,
                        inStock,
                        sale,
                        sort,
                        safePage,
                        safeSize
                );

        productSearchContext.capture(searchResponse.getContent());

        return searchResponse;
    }
}

