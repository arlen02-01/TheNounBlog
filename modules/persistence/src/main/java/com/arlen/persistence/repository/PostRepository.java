package com.arlen.persistence.repository;

import com.arlen.persistence.entity.Post;
import com.arlen.persistence.enums.PostStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Long> {
    Boolean existsBySlugAndBlogId(String slug,Long blogId);
    Optional<Post> findByBlogIdAndPostIdAndDeletedAtIsNull(Long blogId, Long postId);
    Optional<Post> findByBlogIdAndSlugAndDeletedAtIsNull(Long blogId, String slug);
    // Keep the blog row to distinguish BLOG_NOT_FOUND from POST_NOT_FOUND.
    @Query("""
        select b.blogId as blogId, r.postId as postId, r.titleSnapshot as title,
               r.bodyJson as body, p.publishedAt as publishedAt
          from Blog b
          left join Post p on p.blogId = b.blogId and p.slug = :slug
                          and p.deletedAt is null and p.publishedAt is not null
                          and p.visibility = com.arlen.persistence.enums.PostVisibility.PUBLIC
                          and p.postStatus = com.arlen.persistence.enums.PostStatus.PUBLISHED
          left join PostPublication pub on pub.postId = p.postId
          left join PostRevision r on r.postRevisionId = pub.currentRevisionId
                                  and r.postId = p.postId
         where b.subdomain = :subdomain and b.deletedAt is null
           and b.visibility = com.arlen.persistence.enums.BlogVisibility.PUBLIC
           and b.lifecycleStatus = com.arlen.persistence.enums.BlogLifecycleStatus.ACTIVE
        """)
    Optional<PublishedPostDetail> findPublishedPostDetail(
            @Param("subdomain") String subdomain, @Param("slug") String slug);

    interface PublishedPostDetail {
        Long getBlogId();
        Long getPostId();
        String getTitle();
        Map<String, Object> getBody();
        Instant getPublishedAt();
    }

    List<Post> findAllByBlogIdAndDeletedAtIsNull(Long blogId);

    @Query(
            value = """ 
              select p.postId as postId, 
                     r.titleSnapshot as title, 
                     p.slug as slug, 
                     p.publishedAt as publishedAt 
                from Post p 
                join PostPublication pub on pub.postId = p.postId 
                join PostRevision r on r.postRevisionId = pub.currentRevisionId 
                                   and r.postId = p.postId 
               where p.blogId = :blogId 
                 and p.deletedAt is null 
                 and p.visibility = com.arlen.persistence.enums.PostVisibility.PUBLIC
                 and p.postStatus = com.arlen.persistence.enums.PostStatus.PUBLISHED
                 and p.publishedAt is not null 
               order by p.publishedAt desc, p.postId desc 
              """,
            countQuery = """
              select count(p.postId) 
                from Post p 
                join PostPublication pub on pub.postId = p.postId 
                join PostRevision r on r.postRevisionId = pub.currentRevisionId 
                                   and r.postId = p.postId 
               where p.blogId = :blogId 
                 and p.deletedAt is null 
                 and p.visibility = com.arlen.persistence.enums.PostVisibility.PUBLIC
                 and p.postStatus = com.arlen.persistence.enums.PostStatus.PUBLISHED
                 and p.publishedAt is not null 
              """
    )
    Page<PublishedPostSummary> findPublishedPostSummaries(
            @Param("blogId") Long blogId,
            Pageable pageable
    );
    interface PublishedPostSummary {
        Long getPostId();
        String getTitle();
        String getSlug();
        Instant getPublishedAt();
    }


    @Modifying(clearAutomatically = true)
    @Query(""" 
      update Post p 
         set p.title = :title, 
             p.summary = :summary, 
             p.postCategoryId = :categoryId, 
             p.slug = :slug, 
             p.draftBodyJson = :body, 
             p.updatedAt = :updatedAt, 
             p.draftVersion = p.draftVersion + 1 
       where p.postId = :postId 
         and p.blogId = :blogId 
         and p.deletedAt is null 
         and p.draftVersion = :baseVersion 
         and (p.slug = :slug or p.publishedAt is null) 
      """)
    int updateDraftIfVersionMatches(
            @Param("postId") Long postId,
            @Param("blogId") Long blogId,
            @Param("baseVersion") Long baseVersion,
            @Param("title") String title,
            @Param("summary") String summary,
            @Param("categoryId") Long categoryId,
            @Param("slug") String slug,
            @Param("body") Map<String, Object> body,
            @Param("updatedAt") Instant updatedAt
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(""" 
      select p 
      from Post p 
      where p.blogId = :blogId 
        and p.postId = :postId 
        and p.deletedAt is null 
      """)
    Optional<Post> findForPublish(
            @Param("blogId") Long blogId,
            @Param("postId") Long postId
    );

    @Query("""
        select p.postId as postId,
               p.title as title,
               p.slug as slug,
               p.publishedAt as publishedAt,
               p.postStatus as postStatus
        from Post p
        where p.blogId = :blogId
        and p.deletedAt is null
        and (:status is null or p.postStatus = :status)
        and (:keyword is null or lower(p.title) like lower(concat('%', :keyword, '%')))
        order by updatedAt DESC, p.postId DESC
        """)
    Page<ManagementPostSummary> findPostsForManagement(
            @Param("blogId") Long blogId,
            @Param("status") PostStatus status,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    interface ManagementPostSummary {
        Long getPostId();
        String getTitle();
        String getSlug();
        Instant getPublishedAt();
        PostStatus getPostStatus();
    }

    boolean existsByBlogIdAndPostCategoryId(Long blogId, Long postCategoryId);

}
