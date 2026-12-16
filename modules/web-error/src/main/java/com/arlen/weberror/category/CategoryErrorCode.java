package com.arlen.weberror.category;

import com.arlen.weberror.ErrorCode;
import org.springframework.http.HttpStatus;

public enum CategoryErrorCode implements ErrorCode {
    INVALID_PARENT_CATEGORY(HttpStatus.UNPROCESSABLE_CONTENT, "이 블로그에서 상위 카테고리로 지정할 수 없는 카테고리입니다."),
    CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 카테고리를 찾을 수 없습니다."),
    CATEGORY_IN_USE(HttpStatus.CONFLICT, "하위 카테고리나 연결된 게시글이 있어 이 카테고리를 삭제할 수 없습니다.");

    private final HttpStatus status;
    private final String detail;

    CategoryErrorCode(HttpStatus status, String detail) {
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
