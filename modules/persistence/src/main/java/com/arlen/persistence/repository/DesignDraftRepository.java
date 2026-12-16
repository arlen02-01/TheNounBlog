package com.arlen.persistence.repository;

import com.arlen.persistence.entity.DesignBlock;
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

    @Modifying(clearAutomatically = true)
    @Query(""" 
          update DesignDraft d 
             set d.draftVersion = d.draftVersion + 1, 
                 d.canvasPropsJson = :canvas, 
                 d.updatedAt = :updatedAt 
           where d.designDraftId = :draftId 
             and d.draftVersion = :baseVersion
    """)
    int updateDraftIfVersionMatches(
            @Param("draftId") Long draftId,
            @Param("baseVersion") Long baseVersion,
            @Param("canvas") Map<String,Object> canvas,
            @Param("updatedAt") Instant updatedAt
            );

    List<DesignDraft> findAllByDesignDocumentIdIn(List<Long> designDocumentIds);

    @Query("""
        select d as designDraft, b as designBlock
                from DesignDraft d
                left join DesignBlock b
                on b.designDraftId = d.designDraftId
                where d.designDocumentId in :documentIds
        """)
    List<DraftWithBlock> findAllWithBlocksByDocumentIds(@Param("documentIds") List<Long> documentIds);

    interface DraftWithBlock {
        DesignDraft getDesignDraft();
        DesignBlock getDesignBlock();
    }
}
