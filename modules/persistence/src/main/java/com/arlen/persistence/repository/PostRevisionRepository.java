package com.arlen.persistence.repository;

import com.arlen.persistence.entity.PostRevision;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PostRevisionRepository extends JpaRepository<PostRevision, Long> {

    @Query(""" 
      select max(r.revisionNumber) 
      from PostRevision r 
      where r.postId = :postId 
      """)
    Optional<Integer> findMaxRevisionNumber(@Param("postId") Long postId);

    @Query("""
        select r.postRevisionId from PostRevision r
        where r.postId = :postId and r.draftVersion = :draftVersion
        """)
    Optional<Long> findRevisionId(@Param("postId") Long postId, @Param("draftVersion") Long draftVersion);
}
