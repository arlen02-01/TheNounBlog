package com.arlen.weberror.statistics;

import com.arlen.weberror.ErrorCode;
import org.springframework.http.HttpStatus;

public enum StatisticsErrorCode implements ErrorCode {
    INVALID_STATS_DATE_RANGE(HttpStatus.BAD_REQUEST, "조회 시작일은 종료일보다 늦을 수 없습니다."),;

    private final HttpStatus status;
    private final String detail;

    StatisticsErrorCode(HttpStatus status, String detail) {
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
