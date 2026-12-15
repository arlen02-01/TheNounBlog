package com.arlen.weberror.recommendation;

import com.arlen.weberror.ErrorCode;
import org.springframework.http.HttpStatus;

public enum RecommendationErrorCode implements ErrorCode {
    INVALID_RECOMMENDATION_PERIOD(HttpStatus.BAD_REQUEST, "지원하지 않는 추천 기간입니다.");

    private final HttpStatus status;
    private final String detail;

    RecommendationErrorCode(HttpStatus status, String detail) {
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
