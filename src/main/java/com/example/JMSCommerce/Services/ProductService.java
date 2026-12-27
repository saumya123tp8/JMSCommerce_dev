package com.example.JMSCommerce.Services;

import com.example.JMSCommerce.Adapters.ProductAdapter;
import com.example.JMSCommerce.DTOs.product.ProductCreateDTO;
import com.example.JMSCommerce.DTOs.product.ProductResponseDTO;
import com.example.JMSCommerce.DTOs.product.ProductResponseDetailsDTO;
import com.example.JMSCommerce.DTOs.product.ProductSpecificationResponseDTO;
import com.example.JMSCommerce.DTOs.product.ProductSearchResponseDTO;
import com.example.JMSCommerce.Specifications.ProductSpecification;
import com.example.JMSCommerce.DTOs.productSpecification.ProductSpecificationValueDTO;
import com.example.JMSCommerce.Exception.BadRequestException;
import com.example.JMSCommerce.Exception.ResourceNotFoundException;
import com.example.JMSCommerce.Model.*;
import com.example.JMSCommerce.Repositories.*;
import com.example.JMSCommerce.Utility.ProductHelper;
import com.example.JMSCommerce.Utility.SlugUtil;
import com.example.JMSCommerce.Utility.enums.ProductStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final BrandRepo brandRepo;
    private final ProductRepo productRepo;
    private final CategoryService categoryService;
    private final ProductAdapter productAdapter;
    private final ProductHelper productHelper;
    private final CategoryRepo categoryRepo;
    private final ProductSpecificationRepository productSpecificationRepository;
    private final SpecificationDefinitionRepository specificationDefinitionRepository;
    //    public List<Product> getAllProducts() {
//        return productRepo.findAll();
//    }
    public List<ProductResponseDTO> getAllProducts() {
        List<Product> products = productRepo.findAll();
        List<ProductResponseDTO> listProducts = products.stream().map(product->productAdapter.mapProductToResponseDTO(product)
        ).collect(Collectors.toList());
        return listProducts;
    }

    /**
     * Public, paginated product discovery endpoint. All filtering happens in
     * the database so the frontend never needs to download the full catalog.
     */
    @Transactional(readOnly = true)
    public ProductSearchResponseDTO searchProducts(
            String search,
            Long categoryId,
            Long brandId,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Double minRating,
            Boolean inStock,
            Boolean sale,
            String sort,
            int page,
            int size
    ) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BadRequestException("minPrice cannot be greater than maxPrice");
        }

        if (minRating != null && (minRating < 0 || minRating > 5)) {
            throw new BadRequestException("minRating must be between 0 and 5");
        }

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);

        List<Long> categoryIds = null;
        if (categoryId != null) {
            categoryIds = findAllChildCategoryId(categoryId);
        }

        Specification<Product> specification = ProductSpecification.active();

        if (search != null && !search.isBlank()) {
            specification = specification.and(ProductSpecification.text(search));
        }

        if (categoryIds != null && !categoryIds.isEmpty()) {
            specification = specification.and(ProductSpecification.categoryIds(categoryIds));
        }

        if (brandId != null) {
            specification = specification.and(ProductSpecification.brandId(brandId));
        }

        if (minPrice != null) {
            specification = specification.and(ProductSpecification.minPrice(minPrice));
        }

        if (maxPrice != null) {
            specification = specification.and(ProductSpecification.maxPrice(maxPrice));
        }

        if (minRating != null) {
            specification = specification.and(ProductSpecification.minRating(minRating));
        }

        if (Boolean.TRUE.equals(inStock)) {
            specification = specification.and(ProductSpecification.inStock(inStock));
        }

        if (Boolean.TRUE.equals(sale)) {
            specification = specification.and(ProductSpecification.saleOnly(sale));
        }

        Pageable pageable = PageRequest.of(safePage, safeSize, buildProductSort(sort));
        Page<Product> result = productRepo.findAll(specification, pageable);

        return ProductSearchResponseDTO.builder()
                .content(result.getContent().stream()
                        .map(productAdapter::mapProductToResponseDetailsDTO)
                        .toList())
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .first(result.isFirst())
                .last(result.isLast())
                .build();
    }

    private Sort buildProductSort(String sort) {
        String normalized = sort == null || sort.isBlank()
                ? "relevance"
                : sort.trim().toLowerCase();

        return switch (normalized) {
            case "price_asc" -> Sort.by(Sort.Direction.ASC, "sellingPrice")
                    .and(Sort.by(Sort.Direction.DESC, "id"));
            case "price_desc" -> Sort.by(Sort.Direction.DESC, "sellingPrice")
                    .and(Sort.by(Sort.Direction.DESC, "id"));
            case "rating", "rating_desc" -> Sort.by(Sort.Direction.DESC, "rating")
                    .and(Sort.by(Sort.Direction.DESC, "id"));
            case "name", "name_asc" -> Sort.by(Sort.Direction.ASC, "name")
                    .and(Sort.by(Sort.Direction.DESC, "id"));
            case "newest" -> Sort.by(Sort.Direction.DESC, "id");
            case "relevance" -> Sort.by(Sort.Direction.DESC, "id");
            default -> throw new BadRequestException(
                    "Unsupported sort. Use relevance, newest, price_asc, price_desc, rating_desc, or name_asc"
            );
        };
    }

    public List<ProductResponseDTO> getAllProductsByStatus( ProductStatus status) {
        List<Product> products = productRepo.findAllByStatus(status);
        List<ProductResponseDTO> listProducts = products.stream().map(product->productAdapter.mapProductToResponseDTO(product)
        ).collect(Collectors.toList());
        return listProducts;
    }

//    public ProductResponseDTO createProduct(ProductCreateDTO productCreateDTO) {
//        Category category = categoryService.getCategoryById(productCreateDTO.getCategoryId());
//        Product product = productAdapter.mapProductCreateDTOToProduct(productCreateDTO);
//        product.setCategory(category);
//        productRepo.save(product);
//        return productAdapter.mapProductToResponseDTO(product);
//    }

    @Transactional
    public ProductResponseDTO createProduct(
            ProductCreateDTO productCreateDTO
    ) {

        Category category = categoryService.getCategoryById(
                productCreateDTO.getCategoryId()
        );

        String normalizedName = productHelper.normalizeName(productCreateDTO.getName());
        productCreateDTO.setName(normalizedName);
        productHelper.validateDuplicateProductName(
                productCreateDTO.getName(),
                productCreateDTO.getBrandId()
        );

//        productHelper.validateSellingPrice(
//                productCreateDTO.getMrp(),
//                productCreateDTO.getSellingPrice()
//        );

//        productHelper.validateSku(
//                productCreateDTO.getSku()
//        );

//        productHelper.validateBarcode(
//                productCreateDTO.getBarcode()
//        );


        Product product = productAdapter
                .mapProductCreateDTOToProduct(productCreateDTO);

//        product.setName(normalizedName);
        product.setCategory(category);

        product.setSlug(
                SlugUtil.generateUniqueSlug(
                        productCreateDTO.getName(),
                        productRepo::existsBySlug

                )
        );
        if(productCreateDTO.getBrandId()!=null){
            long brandId = productCreateDTO.getBrandId();
            Brand brand = brandRepo.findById(brandId).orElseThrow(
              ()-> new ResourceNotFoundException("No such brand exists")
            );
            product.setBrand(brand);
        }
        product.setStatus(ProductStatus.DRAFT);//initilly set product as draft
        product = productRepo.save(product);
        if(productCreateDTO.getSpecifications()!=null){
//            //all possible - parent hirarchy
//            List<SpecificationDefinition> allowedSpecifications = productHelper.fetchAllSpecificationsThroughParent(productCreateDTO.getCategoryId());
//            Map<Long, SpecificationDefinition> allowedSpecificationMap =
//                    allowedSpecifications.stream()
//                            .collect(Collectors.toMap(
//                                    SpecificationDefinition::getId,
//                                    Function.identity()
//                            ));
//
////            if(allowedSpecificationIds.size()>0){
//                List<Long> submittedSpecificationIds = productCreateDTO.getSpecifications().stream().map(
//                        productSpecificationValueDTO-> productSpecificationValueDTO.getSpecificationId()
//                ).collect(Collectors.toList());
//            Set<Long> uniqueIds = Set.copyOf(submittedSpecificationIds);
//            Map<Long,ProductSpecificationValueDTO > mapOfsubmittedSpecification = productCreateDTO.getSpecifications()
//                    .stream()
//                    .collect(Collectors.toMap(ProductSpecificationValueDTO::getSpecificationId,Function.identity()));
//            if (uniqueIds.size() != submittedSpecificationIds.size()) {
//                throw new BadRequestException(
//                        "Duplicate specifications submitted."
//                );
//            }
//                List<SpecificationDefinition> specificationDefinitions =
//                        specificationDefinitionRepository.findAllById(submittedSpecificationIds);
//
//            for (Long id : submittedSpecificationIds) {
//
//                SpecificationDefinition definition = allowedSpecificationMap.get(id);
//                System.out.println("definition : " + definition);
//                if (definition == null) {
//                    throw new BadRequestException(
//                            "Can't add specification : " +
//                                    "" + id + " to chosen category"
//                    );
//                }
//                    productHelper.validateSpecificationValue(
//                            definition,
//                            mapOfsubmittedSpecification.get(id)
//                    );
//
//
//                // Later:
//                // definition.getDataType();
//                // definition.getRequired();
//                // definition.getDisplayName();

//
//            }
//
//                if(specificationDefinitions.size() != submittedSpecificationIds.size()){
//                    throw new ResourceNotFoundException(
//                            "One or more specifications not found."
//                    );
//                }
//
////            }
//
//            List<ProductSpecificationValue> values = new ArrayList<>();
//            for (ProductSpecificationValueDTO dto : productCreateDTO.getSpecifications()) {
//
//                SpecificationDefinition definition =
//                        allowedSpecificationMap.get(dto.getSpecificationId());
//
//                ProductSpecificationValue value = ProductSpecificationValue.builder()
//                        .product(product)
//                        .specificationDefinition(definition)
//                        .value(dto.getValue())
//                        .build();
//
//                values.add(value);
//            }
//            productSpecificationRepository.saveAll(values);

            saveProductSpecifications(
                    product,
                    category.getId(),
                    productCreateDTO.getSpecifications()
            );
        }

        return productAdapter.mapProductToResponseDTO(product);
    }


    public Void deleteProduct(Long id) {
        Product product = productRepo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product with id " + id + " not found"));


        return null;
    }
    //    public List<Product> getProductByCategory(String category) {
//
//        return productRepo.findByCategory(category);
//    }
    public List<ProductResponseDetailsDTO> getProductByCategory(Long categoryId) {

        List<Long> categoryIds = findAllChildCategoryId(categoryId);

        List<ProductResponseDetailsDTO> products =
                productRepo.findByCategory_IdIn(categoryIds)
                        .stream()
                        .map(productAdapter::mapProductToResponseDetailsDTO)
                        .toList();

        if (products.isEmpty()) {
            throw new ResourceNotFoundException(
                    "Product with Category " + categoryId + " not found"
            );
        }

        return products;
    }

    private List<Long> findAllChildCategoryId(Long categoryId) {
        Category category = categoryRepo.findById(categoryId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Category with id " + categoryId + " not found"
                        )
                );

        List<Long> categoryIds = new ArrayList<>();

        collectCategoryIds(category, categoryIds);

        return categoryIds;
    }

    private void collectCategoryIds(Category category, List<Long> categoryIds) {
        categoryIds.add(category.getId());

        if (category.getChildren() == null) {
            return;
        }

        for (Category child : category.getChildren()) {
            collectCategoryIds(child, categoryIds);
        }
    }

//    public Product getProductByID(Long id) {
//       return productRepo.findById(id).orElseThrow(
//               ()->new RuntimeException("Product with given Id not found")
//       );
//    }

    public ProductResponseDTO getProductByID(Long id) {
        ProductResponseDTO response = productRepo.findById(id).map(
                        product -> productAdapter.mapProductToResponseDTO(product)
                )
                .orElseThrow(
                        () -> new ResourceNotFoundException("Product with given Id not found")
                );
        return response;
    }

    public ProductResponseDetailsDTO findProductDetailById(Long id)
    {
        ProductResponseDetailsDTO productResponseDetailsDTO = productRepo.findProductDetailById(id).map(
                product -> productAdapter.mapProductToResponseDetailsDTO(product)
        ).orElseThrow(
                () -> new ResourceNotFoundException("Product with id " + id + " not found")
        );

        return productResponseDetailsDTO;
    }

    public List<ProductSpecificationResponseDTO>
    getProductSpecifications(Long productId) {

        if (!productRepo.existsById(productId)) {
            throw new ResourceNotFoundException(
                    "Product with id " + productId + " not found."
            );
        }

        return productSpecificationRepository
                .findByProduct_Id(productId)
                .stream()
                .map(productAdapter::mapProductSpecificationValueToResponseDTO)
                .toList();
    }


    private void saveProductSpecifications(
            Product product,
            Long categoryId,
            List<ProductSpecificationValueDTO> specifications
    ) {

        if (specifications == null || specifications.isEmpty()) {
            return;
        }

        List<SpecificationDefinition> allowedSpecifications =
                productHelper.fetchAllSpecificationsThroughParent(categoryId);

        Map<Long, SpecificationDefinition> allowedSpecificationMap =
                allowedSpecifications.stream()
                        .collect(Collectors.toMap(
                                SpecificationDefinition::getId,
                                Function.identity()
                        ));

        List<Long> submittedSpecificationIds = specifications.stream()
                .map(ProductSpecificationValueDTO::getSpecificationId)
                .toList();

        Set<Long> uniqueIds = Set.copyOf(submittedSpecificationIds);

        if (uniqueIds.size() != submittedSpecificationIds.size()) {
            throw new BadRequestException(
                    "Duplicate specifications submitted."
            );
        }

        Map<Long, ProductSpecificationValueDTO> submittedMap =
                specifications.stream()
                        .collect(Collectors.toMap(
                                ProductSpecificationValueDTO::getSpecificationId,
                                Function.identity()
                        ));

        List<SpecificationDefinition> definitions =
                specificationDefinitionRepository.findAllById(submittedSpecificationIds);

        if (definitions.size() != submittedSpecificationIds.size()) {
            throw new ResourceNotFoundException(
                    "One or more specifications not found."
            );
        }

        for (Long id : submittedSpecificationIds) {

            SpecificationDefinition definition =
                    allowedSpecificationMap.get(id);

            if (definition == null) {
                throw new BadRequestException(
                        "Can't add specification " + id +
                                " to selected category."
                );
            }

            productHelper.validateSpecificationValue(
                    definition,
                    submittedMap.get(id)
            );
        }

        List<ProductSpecificationValue> values = specifications.stream()
                .map(dto -> ProductSpecificationValue.builder()
                        .product(product)
                        .specificationDefinition(
                                allowedSpecificationMap.get(dto.getSpecificationId())
                        )
                        .value(dto.getValue())
                        .build())
                .toList();

        productSpecificationRepository.saveAll(values);
    }


    private Product getProductById ( Long id){
        Product product = productRepo.findById(id)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Product with given Id not found")
                );
        return product;
    }

    @Transactional
    public ProductResponseDTO updateProduct(
            Long id,
            ProductCreateDTO request
    ) {

        Product product = getProductById(id);

        Category category =
                categoryService.getCategoryById(
                        request.getCategoryId()
                );

        String normalizedName =
                productHelper.normalizeName(request.getName());

        request.setName(normalizedName);

        productHelper.validateDuplicateProductName(
                request.getName(),
                request.getBrandId()
        );

//        productHelper.validateSellingPrice(
//                request.getMrp(),
//                request.getSellingPrice()
//        );

//        productHelper.validateSku(
//                request.getSku()
//        );

//        productHelper.validateBarcode(
//                request.getBarcode()
//        );

        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setShortDescription(request.getShortDescription());
        product.setCurrency(request.getCurrency());
//        product.setMrp(request.getMrp());
//        product.setSellingPrice(request.getSellingPrice());
        product.setPrimaryImage(request.getPrimaryImage());
//        product.setAvailableQuantity(request.getAvailableQuantity());
//        product.setSku(request.getSku());
//        product.setBarcode(request.getBarcode());

        product.setCategory(category);

        if (request.getBrandId() != null) {

            Brand brand = brandRepo.findById(request.getBrandId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Brand not found."
                            ));

            product.setBrand(brand);

        } else {

            product.setBrand(null);
        }

        productSpecificationRepository.deleteAll(
                productSpecificationRepository.findByProduct_Id(id)
        );

        saveProductSpecifications(
                product,
                category.getId(),
                request.getSpecifications()
        );

        product = productRepo.save(product);

        return productAdapter.mapProductToResponseDTO(product);
    }
}
