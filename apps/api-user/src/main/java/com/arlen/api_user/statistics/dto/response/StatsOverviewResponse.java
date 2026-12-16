package com.arlen.api_user.statistics.dto.response;

import java.time.LocalDate;
import java.util.List;

public record StatsOverviewResponse(
        LocalDate from,
        LocalDate to,
        long totalPageViews,
        List<DailyPageViewResponse> daily
) {
}
