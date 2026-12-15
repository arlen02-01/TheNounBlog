package com.arlen.api_user.statistics.dto.response;

import java.time.LocalDate;

public record DailyPageViewResponse(
        LocalDate date,
        long pageViews
) {
}
