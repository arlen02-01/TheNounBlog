package com.arlen.api_user.category;

import com.arlen.api_user.category.dto.request.CategoryCreateRequest;
import com.arlen.api_user.category.dto.request.CategoryUpdateRequest;
import com.arlen.api_user.category.dto.response.CategoryResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/blogs/{blogId}/categories")
@RequiredArgsConstructor
public class CategoryController {
    private final CategoryService categoryService;

    @GetMapping()
    public ResponseEntity<List<CategoryResponse>> getCategories(
        @AuthenticationPrincipal
        Long userId,
        @PathVariable(name = "blogId")
        Long blogId
    ) {
        List<CategoryResponse> categoryListResponse = categoryService.getCategories(userId, blogId);
        return ResponseEntity.status(200).body(categoryListResponse);
    }

    @PostMapping
    public ResponseEntity<CategoryResponse> createCategory(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @Valid
            @RequestBody
            CategoryCreateRequest req
    ){
        CategoryResponse categoryResponse = categoryService.createCategory(userId, blogId, req);
        return ResponseEntity.status(201).body(categoryResponse);
    }

    @PutMapping("/{categoryId}")
    public ResponseEntity<CategoryResponse> updateCategory(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @PathVariable(name = "categoryId")
            Long categoryId,
            @Valid
            @RequestBody
            CategoryUpdateRequest req
    ){
        CategoryResponse categoryResponse = categoryService.updateCategory(userId, blogId, categoryId, req);
        return ResponseEntity.status(200).body(categoryResponse);
    }

    @DeleteMapping("/{categoryId}")
    public ResponseEntity<Void> deleteCategory(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @PathVariable(name = "categoryId")
            Long categoryId
    ){
        categoryService.deleteCategory(userId, blogId, categoryId);
        return ResponseEntity.noContent().build();
    }
}
