package com.arlen.weberror.blog;

import com.arlen.weberror.ErrorCode;
import org.springframework.http.HttpStatus;

public enum BlogErrorCode implements ErrorCode {
    DUPLICATE_SUBDOMAIN(HttpStatus.CONFLICT, "이미 사용 중인 서브도메인입니다."),
    BLOG_LIMIT_REACHED(HttpStatus.CONFLICT, "생성할 수 있는 블로그 수의 한도에 도달했습니다."),
    BLOG_NOT_FOUND(HttpStatus.NOT_FOUND, "블로그를 찾을 수 없습니다."),
    BLOG_ACCESS_DENIED(HttpStatus.FORBIDDEN, "이 블로그에 접근할 권한이 없습니다."),
    BLOG_SETTINGS_NOT_FOUND(HttpStatus.NOT_FOUND, "블로그 설정을 찾을 수 없습니다."),
    INVALID_TIMEZONE(HttpStatus.BAD_REQUEST, "유효한 시간대를 입력해 주세요.");

    private final HttpStatus status;
    private final String detail;

    BlogErrorCode(HttpStatus status, String detail) {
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
