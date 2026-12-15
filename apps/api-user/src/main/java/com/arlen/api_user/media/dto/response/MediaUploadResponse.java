package com.arlen.api_user.media.dto.response;

import com.arlen.persistence.enums.MimeType;

public record MediaUploadResponse(
        Long assetId,
        String filename,
        String mimeType,
        Long byteSize,
        String url
) {
}
