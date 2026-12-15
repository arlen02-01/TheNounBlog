package com.arlen.persistence.repository;

import com.arlen.persistence.entity.Blog;
import com.arlen.persistence.enums.BlogVisibility;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BlogRepository extends JpaRepository<Blog, Long> {
    Long countByOwnerUserIdAndDeletedAtIsNull(Long userId);
    boolean existsBySubdomain(String subdomain);
    List<Blog> findAllByOwnerUserIdAndDeletedAtIsNull(Long userId);
    Optional<Blog> findByBlogIdAndDeletedAtIsNull(Long blogId);
    Optional<Blog> findBySubdomainAndDeletedAtIsNull(String subdomain);

    @Query("""
        select b.blogId as blogId,
               b.name as name,
               b.subdomain as subdomain,
               b.visibility as visibility,
               d.designDocumentId as homeDocumentId
        from Blog b
        left join DesignDocument d
               on d.blogId = b.blogId
               and d.isHome = true
               and d.deletedAt is null
        where b.ownerUserId = :userId
        and b.deletedAt is null
        """)
    List<BlogWithHomeDocumentId> findBlogWithHomeDocumentIdByOwnerUserId(@Param("userId") Long userId);

    interface BlogWithHomeDocumentId{
        Long getBlogId();
        String getName();
        String getSubdomain();
        BlogVisibility getVisibility();
        Long getHomeDocumentId();
    }


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Blog> findForUpdateByBlogIdAndDeletedAtIsNull(Long blogId);
}
