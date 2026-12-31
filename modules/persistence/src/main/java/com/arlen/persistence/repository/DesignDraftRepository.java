package com.arlen.persistence.repository;

import com.arlen.persistence.entity.DesignDraft;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface DesignDraftRepository extends JpaRepository<DesignDraft, Long>{
    Optional<DesignDraft> findDesignDraftByDesignDocumentId(Long designDocumentId);

    @Query("select d.designDraftId from DesignDraft d where d.designDocumentId = :documentId")
    Optional<Long> findDraftId(@Param("documentId") Long documentId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
          update DesignDraft d
             set d.draftVersion = d.draftVersion + 1,
                 d.canvasPropsJson = :canvas,
                 d.blocksJson = :blocks,
                 d.updatedAt = :updatedAt
           where d.designDraftId = :draftId
             and d.draftVersion = :baseVersion
    """)
    int updateDraftIfVersionMatches(
            @Param("draftId") Long draftId,
            @Param("baseVersion") Long baseVersion,
            @Param("canvas") Map<String,Object> canvas,
            @Param("blocks") List<Map<String, Object>> blocks,
            @Param("updatedAt") Instant updatedAt
            );

    List<DesignDraft> findAllByDesignDocumentIdIn(List<Long> designDocumentIds);

    @Query(value = """
            select exists (
                select 1
                from design_documents source
                join design_drafts d on d.design_document_id = source.design_document_id
                cross join lateral jsonb_array_elements(d.blocks_json) as b(block)
                where source.blog_id = :blogId
                  and source.deleted_at is null
                  and source.design_document_id <> :documentId
                  and b.block -> 'action' ->> 'type' in ('OPEN_MODAL', 'NAVIGATE')
                  and b.block -> 'action' ->> 'targetDocumentId' = cast(:documentId as text)
            )
            """, nativeQuery = true)
    boolean existsActiveDocumentReference(@Param("blogId") Long blogId,
                                          @Param("documentId") Long documentId);
}
