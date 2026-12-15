package com.arlen.persistence.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.io.IOException;
import java.util.Arrays;
import java.util.Optional;

@Getter
@RequiredArgsConstructor
public enum MimeType {
    JPEG("image/jpeg"),
    PNG("image/png"),
    WEBP("image/webp"),
    GIF("image/gif");

    private final String value;

    public static Optional<MimeType> fromValue(String value){
        return Arrays.stream(values())
                .filter(mimeType -> mimeType.value.equals(value))
                .findFirst();
    }

}
