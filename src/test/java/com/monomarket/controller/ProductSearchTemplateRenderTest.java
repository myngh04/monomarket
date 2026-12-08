package com.monomarket.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.monomarket.entity.Category;
import com.monomarket.entity.Product;
import com.monomarket.repository.CategoryRepository;
import com.monomarket.service.ProductService;

@SpringBootTest
@AutoConfigureMockMvc
class ProductSearchTemplateRenderTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private CategoryRepository categoryRepository;

    @BeforeEach
    void setUp() {
        when(categoryRepository.findRootCategoriesWithFullTree()).thenReturn(Collections.emptyList());
    }

    @Test
    void shouldRenderSearchInputAndMatchingProductsForQuery() throws Exception {
        Category switchCat = new Category();
        switchCat.setId(16);
        switchCat.setSlug("games-switch");
        switchCat.setNameEn("Nintendo Switch");
        switchCat.setNameJa("ニンテンドースイッチ");

        Product matched = new Product();
        matched.setId(1L);
        matched.setIsbnOrJan("4902370551002");
        matched.setTitleJa("Zelda Tears of the Kingdom");
        matched.setCategory(switchCat);
        matched.setAttributes(Map.of("platform", "Nintendo Switch"));
        matched.setInventoryItems(Collections.emptyList());

        when(productService.searchProducts(eq("Zelda"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(matched), PageRequest.of(0, 12), 1));

        mockMvc.perform(get("/").param("q", "  Zelda  "))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"q\"")))
                .andExpect(content().string(containsString("value=\"Zelda\"")))
                .andExpect(content().string(containsString("Zelda Tears of the Kingdom")))
                .andExpect(content().string(containsString("Search results for")));

        verify(productService).searchProducts(eq("Zelda"), any(Pageable.class));
    }

    @Test
    void shouldRenderNoResultsFoundMessageWhenSearchIsEmpty() throws Exception {
        when(productService.searchProducts(eq("nonexistent"), any(Pageable.class)))
                .thenReturn(Page.empty(PageRequest.of(0, 12)));

        mockMvc.perform(get("/").param("q", "nonexistent"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No results found")))
                .andExpect(content().string(containsString("value=\"nonexistent\"")));
    }

    @Test
    void shouldFallbackToAllProductsWhenQueryIsBlank() throws Exception {
        when(productService.getAllProducts(any(Pageable.class)))
                .thenReturn(Page.empty(PageRequest.of(0, 12)));

        mockMvc.perform(get("/").param("q", "   "))
                .andExpect(status().isOk());

        verify(productService).getAllProducts(any(Pageable.class));
    }
}
