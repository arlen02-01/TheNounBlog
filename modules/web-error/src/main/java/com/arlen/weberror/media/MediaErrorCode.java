package com.arlen.weberror.media;

import com.arlen.weberror.ErrorCode;
import org.springframework.http.HttpStatus;

public enum MediaErrorCode implements ErrorCode {
    MEDIA_STORAGE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "미디어를 저장하지 못했습니다."),
    MEDIA_METADATA_SAVE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "메타데이터 저장에 실패했습니다."),
    EMPTY_MEDIA_FILE(HttpStatus.BAD_REQUEST, "업로드할 파일을 선택해주세요."),
    MEDIA_FILE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "파일크기가 너무 큽니다."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNPROCESSABLE_CONTENT, "지원하지 않는 파일형식입니다."),
    MEDIA_NOT_FOUND(HttpStatus.NOT_FOUND, "해당블로그에서 파일을 찾을 수없습니다."),
    MEDIA_READ_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "파일을 찾았지만 열지 못했습니다.");

    private final HttpStatus status;
    private final String detail;

    MediaErrorCode(HttpStatus status, String detail) {
        this.status = status;
        this.detail = detail;
    }

    @Override
    public String code() {
        return name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }

    @Override
    public String detail() {
        return detail;
    }

}
