package com.arlen.persistence.repository;

import com.arlen.persistence.entity.DesignBlock;
import com.arlen.persistence.enums.DesignBlockActionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Set;

public interface DesignBlockRepository extends JpaRepository<DesignBlock, Long> {
    List<DesignBlock> findAllByDesignDraftId(Long draftId);
    List<DesignBlock> findAllByDesignDraftIdIn(List<Long> draftIds);

    @Query(""" 
      select case when count(block) > 0 then true else false end 
        from DesignBlock block 
        join DesignDraft draft 
          on draft.designDraftId = block.designDraftId 
        join DesignDocument source 
          on source.designDocumentId = draft.designDocumentId 
       where source.blogId = :blogId 
         and source.deletedAt is null 
         and source.designDocumentId <> :documentId 
         and block.targetDocumentId = :documentId 
         and block.actionType in :actionTypes 
      """)
    boolean existsActiveDocumentReference(
            @Param("blogId") Long blogId,
            @Param("documentId") Long documentId,
            @Param("actionTypes") Set<DesignBlockActionType> actionTypes
    );
}
