package com.monomarket.controller;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

import com.monomarket.service.ProductService;
import com.monomarket.entity.Product;
import com.monomarket.repository.CategoryRepository;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
public class ProductController {
  private final ProductService productService;
  private final CategoryRepository categoryRepository;

  // Trang chủ hiển thị tất cả sản phẩm có phân trang và filter theo từ khóa,
  // danh mục hoặc nền tảng
  @GetMapping("/")
  public String viewHomePage(
      @RequestParam(value = "category", required = false) Integer categoryId,
      @RequestParam(value = "platform", required = false) String platform,
      @RequestParam(value = "q", required = false) String query,
      @RequestParam(value = "page", defaultValue = "0") int page,
      @RequestParam(value = "size", defaultValue = "12") int size,
      Model model) {

    // Load toàn bộ cây danh mục 3 cấp bằng JPQL JOIN FETCH để tránh LazyInitializationException
    model.addAttribute("categories", categoryRepository.findRootCategoriesWithFullTree());

    // Tạo đối tượng phân trang (thứ tự AVAILABILITY + ID DESC đã nằm trong native query)
    Pageable pageable = PageRequest.of(page, size);
    Page<Product> productPage;
    String trimmedQuery = query != null ? query.trim() : null;

    // Phân luồng lọc sản phẩm
    if (trimmedQuery != null && !trimmedQuery.isEmpty()) {
      productPage = productService.searchProducts(trimmedQuery, pageable);
      model.addAttribute("searchQuery", trimmedQuery);
    } else if (categoryId != null) {
      productPage = productService.getProductsByCategory(categoryId, pageable);
      model.addAttribute("activeCategoryId", categoryId);
    } else if (platform != null && !platform.isEmpty()) {
      productPage = productService.getProductsByPlatform(platform, pageable);
      model.addAttribute("activePlatform", platform);
    } else {
      productPage = productService.getAllProducts(pageable);
    }

    // Đưa dữ liệu sang thymeleaf template
    model.addAttribute("detailQuerySuffix", buildQueryString(
        trimmedQuery == null ? categoryId : null,
        (trimmedQuery == null && categoryId == null && platform != null && !platform.isEmpty()) ? platform : null,
        trimmedQuery,
        page));

    // Danh sách sản phẩm ở trang hiện tại
    model.addAttribute("products", productPage.getContent());

    // Số trang hiện tại (0-indexed)
    model.addAttribute("currentPage", page);

    // Tổng số trang tính từ DB
    model.addAttribute("totalPages", productPage.getTotalPages());

    // Tổng số sản phẩm trong DB
    model.addAttribute("totalProducts", productPage.getTotalElements());

        return "ecommerce/index";
  }

  @GetMapping("/product/{id}")
  public String getProductById(
      @PathVariable Long id,
      @RequestParam(value = "category", required = false) Integer categoryId,
      @RequestParam(value = "platform", required = false) String platform,
      @RequestParam(value = "q", required = false) String query,
      @RequestParam(value = "page", required = false) Integer page,
      Model model) {
    Optional<Product> productOptional = productService.getProductById(id);

    // Nếu tìm thấy sản phẩm, đưa dữ liệu + cây danh mục + ngữ cảnh lọc sang trang chi tiết
    if (productOptional.isPresent()) {
      Product product = productOptional.get();
      String trimmedQuery = (query != null && !query.trim().isEmpty()) ? query.trim() : null;
      String trimmedPlatform = (platform != null && !platform.trim().isEmpty()) ? platform.trim() : null;
      Integer normalizedPage = (page != null && page > 0) ? page : null;

      model.addAttribute("product", product);
      model.addAttribute("categories", categoryRepository.findRootCategoriesWithFullTree());
      model.addAttribute("activeCategoryId", categoryId);
      model.addAttribute("activePlatform", trimmedPlatform);
      model.addAttribute("searchQuery", trimmedQuery);
      model.addAttribute("currentPage", normalizedPage);
      model.addAttribute("backCatalogUrl",
          "/" + buildQueryString(categoryId, trimmedPlatform, trimmedQuery, normalizedPage));
      return "ecommerce/product-detail";
    }
    // Nếu không tìm thấy sản phẩm, chuyển hướng về trang chủ
    else {
      return "redirect:/";
    }
  }

  private String buildQueryString(Integer categoryId, String platform, String query, Integer page) {
    UriComponentsBuilder builder = UriComponentsBuilder.newInstance();
    if (categoryId != null) {
      builder.queryParam("category", categoryId);
    }
    if (platform != null && !platform.isEmpty()) {
      builder.queryParam("platform", platform);
    }
    if (query != null && !query.isEmpty()) {
      builder.queryParam("q", query);
    }
    if (page != null && page > 0) {
      builder.queryParam("page", page);
    }
    return builder.build().encode().toUriString();
  }
}
