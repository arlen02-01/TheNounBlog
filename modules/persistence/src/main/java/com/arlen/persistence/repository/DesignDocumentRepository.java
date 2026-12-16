package com.arlen.persistence.repository;


import com.arlen.persistence.entity.DesignDocument;
import com.arlen.persistence.enums.DesignDocumentType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface DesignDocumentRepository extends JpaRepository<DesignDocument,Long> {
    Optional<DesignDocument> findByDesignDocumentIdAndBlogIdAndDeletedAtIsNull(Long designDocumentId, Long blogId);
    List<DesignDocument>  findAllByBlogIdAndDeletedAtIsNullAndDesignDocumentIdIn(Long blogId, Set<Long> designDocumentIds);
    List<DesignDocument> findAllByBlogIdAndDeletedAtIsNull(Long blogId);

    @Query(""" 
      select doc.designDocumentId as documentId, 
             doc.blogId as blogId, 
             doc.documentType as type, 
             doc.title as title, 
             doc.slug as slug, 
             doc.isHome as isHome, 
             draft.draftVersion as draftVersion 
        from DesignDocument doc 
        left join DesignDraft draft 
          on draft.designDocumentId = doc.designDocumentId 
       where doc.blogId = :blogId 
         and doc.deletedAt is null 
         and (:type is null or doc.documentType = :type) 
       order by doc.isHome desc, doc.designDocumentId asc 
      """)
    List<DocumentSummary> findDocumentSummaries(
            @Param("blogId") Long blogId,
            @Param("type") DesignDocumentType type
    );

    interface DocumentSummary {
        Long getDocumentId();
        Long getBlogId();
        DesignDocumentType getType();
        String getTitle();
        String getSlug();
        boolean getIsHome();
        Long getDraftVersion();
    }

    boolean existsByBlogIdAndDocumentTypeAndSlugAndDeletedAtIsNull(
            Long blogId,
            DesignDocumentType documentType,
            String slug
    );
}
