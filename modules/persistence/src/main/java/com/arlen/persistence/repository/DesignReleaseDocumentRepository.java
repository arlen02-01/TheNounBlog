package com.arlen.persistence.repository;

import com.arlen.persistence.entity.DesignReleaseDocument;
import com.arlen.persistence.enums.DesignDocumentType;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface DesignReleaseDocumentRepository extends JpaRepository<DesignReleaseDocument, Long> {

    interface PublicDesign {
        Long getBlogId();
        String getSubdomain();
        String getBlogName();
        Integer getReleaseNumber();
        Long getDocumentId();
        Integer getSchemaVersion();
        Map<String, Object> getCanvas();
        List<Map<String, Object>> getBlocks();
    }

    // Keep the blog row even if the current release or document is missing.
    String PUBLIC_DESIGN = """
            select b.blogId as blogId, b.subdomain as subdomain, b.name as blogName,
                   r.releaseNumber as releaseNumber, d.designDocumentId as documentId,
                   d.schemaVersion as schemaVersion, d.canvasJson as canvas, d.blockJson as blocks
            from Blog b
            left join BlogPublication p on p.blogId = b.blogId
            left join DesignRelease r on r.designReleaseId = p.currentReleaseId and r.blogId = b.blogId
            left join DesignReleaseDocument d on d.designReleaseId = r.designReleaseId
            """;

    String PUBLIC_BLOG = """
            where b.subdomain = :subdomain and b.deletedAt is null
              and b.visibility = com.arlen.persistence.enums.BlogVisibility.PUBLIC
              and b.lifecycleStatus = com.arlen.persistence.enums.BlogLifecycleStatus.ACTIVE
            """;

    @Query(PUBLIC_DESIGN + """
              and d.documentType = com.arlen.persistence.enums.DesignDocumentType.PAGE
              and ((:slug = 'home' and d.isHome = true)
                or (:slug <> 'home' and d.isHome = false and d.routeSlug = :slug))
            """ + PUBLIC_BLOG)
    Optional<PublicDesign> findPublicPage(@Param("subdomain") String subdomain, @Param("slug") String slug);

    @Query(PUBLIC_DESIGN + """
              and d.documentType = com.arlen.persistence.enums.DesignDocumentType.MODAL
              and d.designDocumentId = :documentId
            """ + PUBLIC_BLOG)
    Optional<PublicDesign> findPublicModal(@Param("subdomain") String subdomain, @Param("documentId") Long documentId);

    Optional<DesignReleaseDocument> findByDesignReleaseIdAndDocumentTypeAndIsHomeTrue(
            Long releaseId, DesignDocumentType documentType
    );

    Optional<DesignReleaseDocument> findByDesignReleaseIdAndDocumentTypeAndIsHomeFalseAndRouteSlug(
            Long releaseId, DesignDocumentType documentType, String routeSlug
    );

    Optional<DesignReleaseDocument> findByDesignReleaseIdAndDesignDocumentIdAndDocumentType(
            Long releaseId, Long documentId, DesignDocumentType documentType
    );
}
