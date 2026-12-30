package com.arlen.persistence.repository;

import com.arlen.persistence.entity.PostCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PostCategoryRepository extends JpaRepository<PostCategory, Long> {
    boolean existsByPostCategoryIdAndBlogId(Long postCategoryId,Long blogId);
    List<PostCategory> findAllByBlogIdOrderBySortOrderAscPostCategoryIdAsc(Long blogId);
    Optional<PostCategory> findByPostCategoryIdAndBlogId(Long postCategoryId, Long blogId);
    boolean existsByBlogIdAndParentCategoryId(Long blogId, Long parentCategoryId);
}
