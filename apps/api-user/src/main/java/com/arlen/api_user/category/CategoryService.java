package com.arlen.api_user.category;


import com.arlen.api_user.category.dto.request.CategoryCreateRequest;
import com.arlen.api_user.category.dto.request.CategoryUpdateRequest;
import com.arlen.api_user.category.dto.response.CategoryResponse;
import com.arlen.persistence.entity.Blog;
import com.arlen.persistence.entity.PostCategory;
import com.arlen.persistence.repository.BlogRepository;
import com.arlen.persistence.repository.PostCategoryRepository;
import com.arlen.persistence.repository.PostRepository;
import com.arlen.persistence.repository.UserRepository;
import com.arlen.weberror.ApiException;
import com.arlen.weberror.auth.AuthErrorCode;
import com.arlen.weberror.blog.BlogErrorCode;
import com.arlen.weberror.category.CategoryErrorCode;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class CategoryService {
    public final PostCategoryRepository postCategoryRepository;
    public final UserRepository userRepository;
    public final BlogRepository blogRepository;
    public final PostRepository postRepository;

    public List<CategoryResponse> getCategories(Long userId, Long blogId) {
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> "ACTIVE".equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        //카테고리 리스트 호출
        List<PostCategory> categoryList = postCategoryRepository
                .findAllByBlogIdOrderBySortOrderAscPostCategoryIdAsc(blogId);

        return categoryList
                .stream()
                .map(category -> new CategoryResponse(
                        category.getPostCategoryId(),
                        category.getBlogId(),
                        category.getName(),
                        category.getSortOrder(),
                        category.getParentCategoryId()
                ))
                .toList();
    }

    public CategoryResponse createCategory(Long userId, Long blogId, CategoryCreateRequest req){
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> "ACTIVE".equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        //카테고리 생성 저장
        PostCategory postCategory = new PostCategory();
        postCategory.setBlogId(blogId);
        postCategory.setName(req.name());
        if(req.sortOrder()!=null){
            postCategory.setSortOrder(req.sortOrder());
        }

        Long parentCategoryId = req.parentCategoryId();
        if (parentCategoryId != null
                && !postCategoryRepository.existsByPostCategoryIdAndBlogId(parentCategoryId, blogId)) {
            throw new ApiException(CategoryErrorCode.INVALID_PARENT_CATEGORY);
        }
        postCategory.setParentCategoryId(parentCategoryId);

        Long categoryId = postCategoryRepository.save(postCategory).getPostCategoryId();

        return new CategoryResponse(
                categoryId,
                postCategory.getBlogId(),
                postCategory.getName(),
                postCategory.getSortOrder(),
                postCategory.getParentCategoryId()
        );
    }

    @Transactional
    public CategoryResponse updateCategory(
            Long userId, Long blogId, Long categoryId, CategoryUpdateRequest req){
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> "ACTIVE".equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findForUpdateByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        //카테고리 호출 및 수정
        PostCategory postCategory = postCategoryRepository.findByPostCategoryIdAndBlogId(categoryId, blogId)
                .orElseThrow(()-> new ApiException(CategoryErrorCode.CATEGORY_NOT_FOUND));

        postCategory.setName(req.name());
        postCategory.setSortOrder(req.sortOrder());

        if(!Objects.equals(postCategory.getParentCategoryId(), req.parentCategoryId())) {
            validateParentChange(blogId, categoryId, req.parentCategoryId());
            postCategory.setParentCategoryId(req.parentCategoryId());
        }


        return new CategoryResponse(
                postCategory.getPostCategoryId(),
                postCategory.getBlogId(),
                postCategory.getName(),
                postCategory.getSortOrder(),
                postCategory.getParentCategoryId()
        );
    }

    @Transactional
    public void deleteCategory(Long userId, Long blogId, Long categoryId){
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> "ACTIVE".equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findForUpdateByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }
        //카테고리 검증
        PostCategory postCategory = postCategoryRepository.findByPostCategoryIdAndBlogId(categoryId, blogId)
                .orElseThrow(()-> new ApiException(CategoryErrorCode.CATEGORY_NOT_FOUND));

        //카테고리 하위 및 포스트 참조 검증
        if (postCategoryRepository.existsByParentCategoryId(categoryId)
                || postRepository.existsByPostCategoryId(categoryId)) {
            throw new ApiException(CategoryErrorCode.CATEGORY_IN_USE);
        }

        try {
            postCategoryRepository.delete(postCategory);
            postCategoryRepository.flush();
        } catch (DataIntegrityViolationException e) {
            if (isCategoryReferenceViolation(e)) {
                throw new ApiException(CategoryErrorCode.CATEGORY_IN_USE);
            }
            throw e;
        }
    }

    private void validateParentChange(Long blogId, Long categoryId, Long newParentId) {
        if (newParentId == null) {
            return;
        }

        Map<Long, Long> parentById = new HashMap<>();
        for (PostCategory category :
                postCategoryRepository.findAllByBlogIdOrderBySortOrderAscPostCategoryIdAsc(blogId)) {
            parentById.put(category.getPostCategoryId(), category.getParentCategoryId());
        }

        Set<Long> visited = new HashSet<>();
        Long currentId = newParentId;

        while (currentId != null) {
            if (currentId.equals(categoryId)
                    || !parentById.containsKey(currentId)
                    || !visited.add(currentId)) {
                throw new ApiException(CategoryErrorCode.INVALID_PARENT_CATEGORY);
            }
            currentId = parentById.get(currentId);
        }
    }

    private boolean isCategoryReferenceViolation(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation) {
                String name = violation.getConstraintName();
                if ("post_categories_blog_id_parent_category_id_fkey".equals(name)
                        || "posts_blog_id_post_category_id_fkey".equals(name)) {
                    return true;
                }
            }
        }
        return false;
    }
}
