package com.arlen.persistence.repository;

import com.arlen.persistence.entity.DesignReleaseDocument;
import com.arlen.persistence.enums.DesignDocumentType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DesignReleaseDocumentRepository extends JpaRepository<DesignReleaseDocument, Long> {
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
