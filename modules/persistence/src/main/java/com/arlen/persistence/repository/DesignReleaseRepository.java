package com.arlen.persistence.repository;

import com.arlen.persistence.entity.DesignRelease;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DesignReleaseRepository extends JpaRepository<DesignRelease,Long> {
    Optional<DesignRelease> findByBlogIdAndDesignVersion(Long blogId, Long designVersion);

    @Query("""
    select max(r.releaseNumber)
    from DesignRelease r
    where r.blogId = :blogId
    """)
    Optional<Integer> findMaxReleaseNumberByBlogId(@Param("blogId") Long blogId);
}
