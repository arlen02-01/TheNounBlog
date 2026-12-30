package com.arlen.api_user.recommendation;

import java.time.LocalDate;

public enum RecommendationPeriod {
    TODAY(1),
    LAST_7_DAYS(7),
    LAST_30_DAYS(30),
    ALL_TIME(null);

    private final Integer days;
    RecommendationPeriod(Integer days){
        this.days = days;
    }

    public LocalDate resolveFrom(LocalDate today){
        return days == null ? null : today.minusDays(days - 1L);
    }
}
