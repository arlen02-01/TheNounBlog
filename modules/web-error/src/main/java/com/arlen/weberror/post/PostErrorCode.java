package com.arlen.weberror.post;

import com.arlen.weberror.ErrorCode;
import org.springframework.http.HttpStatus;

public enum PostErrorCode implements ErrorCode {
    INVALID_POST_CATEGORY(HttpStatus.UNPROCESSABLE_CONTENT, "이 블로그에서 사용할 수 없는 카테고리입니다."),
    DUPLICATE_POST_SLUG(HttpStatus.CONFLICT, "이 블로그에서 이미 사용중인 게시글 주소입니다."),
    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 게시글을 찾을 수 없습니다."),
    POST_DRAFT_VERSION_CONFLICT(HttpStatus.CONFLICT, "다른 변경사항이 먼저 저장되었습니다. 게시글을 다시 불러와 주세요."),
    POST_SLUG_LOCKED(HttpStatus.CONFLICT, "발행한 게시글의 주소는 변경할 수 없습니다.");

    private final HttpStatus status;
    private final String detail;

    PostErrorCode(HttpStatus status, String detail) {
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
