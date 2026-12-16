package com.arlen.persistence.repository;

import com.arlen.persistence.entity.DesignReleaseDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DesignReleaseDocumentRepository extends JpaRepository<DesignReleaseDocument, Long> {
    Optional<DesignReleaseDocument> findByDesignReleaseIdAndDocumentTypeAndIsHomeTrue(
            Long releaseId, String documentType
    );

    Optional<DesignReleaseDocument> findByDesignReleaseIdAndDocumentTypeAndIsHomeFalseAndRouteSlug(
            Long releaseId, String documentType, String routeSlug
    );

    Optional<DesignReleaseDocument> findByDesignReleaseIdAndDesignDocumentIdAndDocumentType(
            Long releaseId, Long documentId, String documentType
    );
}
