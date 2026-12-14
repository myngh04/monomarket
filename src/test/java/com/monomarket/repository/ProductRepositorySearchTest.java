package com.monomarket.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.monomarket.entity.InventoryItem;
import com.monomarket.entity.Product;
import com.monomarket.service.ProductService;

@DataJpaTest
class ProductRepositorySearchTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Test
    void shouldSearchByTitleCaseInsensitivelyAndIsbnOrJanWithAvailabilityFirst() {
        Product outOfStockMatch = new Product();
        outOfStockMatch.setIsbnOrJan("4902370551001");
        outOfStockMatch.setTitleJa("The Legend of Zelda Breath of the Wild");
        outOfStockMatch.setTitleEn("The Legend of Zelda Breath of the Wild");
        outOfStockMatch = productRepository.saveAndFlush(outOfStockMatch);

        Product inStockMatch = new Product();
        inStockMatch.setIsbnOrJan("4902370551002");
        inStockMatch.setTitleJa("Zelda Tears of the Kingdom");
        inStockMatch.setTitleEn("Zelda Tears of the Kingdom");
        inStockMatch = productRepository.saveAndFlush(inStockMatch);

        Product unrelated = new Product();
        unrelated.setIsbnOrJan("9784088820001");
        unrelated.setTitleJa("One Piece Vol. 1");
        unrelated.setTitleEn("One Piece Vol. 1");
        productRepository.saveAndFlush(unrelated);

        InventoryItem availableCopy = new InventoryItem();
        availableCopy.setProduct(inStockMatch);
        availableCopy.setInstoreCode("ZELDA-TOTK-001");
        availableCopy.setPrice(new BigDecimal("4980"));
        availableCopy.setConditionRank("A");
        availableCopy.setStatus("AVAILABLE");
        inventoryItemRepository.saveAndFlush(availableCopy);

        // Title ILIKE search + availability-first ordering
        Page<Product> titleMatches = productRepository.searchByKeyword("zelda", PageRequest.of(0, 10));
        assertThat(titleMatches.getTotalElements()).isEqualTo(2);
        assertThat(titleMatches.getContent())
                .extracting(Product::getIsbnOrJan)
                .containsExactly("4902370551002", "4902370551001");

        // Barcode search
        Page<Product> barcodeMatches = productRepository.searchByKeyword("551001", PageRequest.of(0, 10));
        assertThat(barcodeMatches.getTotalElements()).isEqualTo(1);
        assertThat(barcodeMatches.getContent().get(0).getTitleJa())
                .isEqualTo("The Legend of Zelda Breath of the Wild");

        // Empty result
        Page<Product> emptyMatches = productRepository.searchByKeyword("nonexistent-item-xyz", PageRequest.of(0, 10));
        assertThat(emptyMatches.isEmpty()).isTrue();

        // Regression: sorted Pageable via ProductService must not append a duplicate ORDER BY
        ProductService productService = new ProductService(productRepository);
        Page<Product> sortedPageableMatches = productService.searchProducts(
                "zelda",
                PageRequest.of(0, 10, Sort.by("id").descending()));
        assertThat(sortedPageableMatches.getTotalElements()).isEqualTo(2);
        assertThat(sortedPageableMatches.getContent())
                .extracting(Product::getIsbnOrJan)
                .containsExactly("4902370551002", "4902370551001");
    }
}
