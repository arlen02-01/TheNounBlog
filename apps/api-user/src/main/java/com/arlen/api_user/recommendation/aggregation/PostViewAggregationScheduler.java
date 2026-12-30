package com.arlen.api_user.recommendation.aggregation;

import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
public class PostViewAggregationScheduler {

    private static final String ZONE = "Asia/Seoul";
    private final PostViewAggregation aggregation;

    // 같은 서버에서 성공한 날의 재시도만 생략한다. 서버 간 중복 실행은 DB 잠금으로 제어한다.
    private LocalDate completedOn;

    @EventListener(ApplicationReadyEvent.class)
    public void recoverOnStartup(ApplicationReadyEvent event) {
        if (event.getApplicationContext() instanceof WebServerApplicationContext server
                && server.getWebServer() != null) {
            runAggregation(false);
        }
    }

    @Scheduled(cron = "0 5,10 0 * * *", zone = ZONE)
    public void aggregate() {
        runAggregation(false);
    }

    @Scheduled(cron = "0 15 0 * * *", zone = ZONE)
    public void retryLast() {
        runAggregation(true);
    }

    private synchronized void runAggregation(boolean finalAttempt) {
        LocalDate today = LocalDate.now(ZoneId.of(ZONE));
        if (today.equals(completedOn)) {
            return;
        }

        try {
            aggregation.aggregate();
            completedOn = today;
        } catch (RuntimeException exception) {
            if (finalAttempt) {
                log.error("게시글 조회수 집계 최종 실패. 실행일={}", today, exception);
            } else {
                log.warn("게시글 조회수 집계 실패. 실행일={}", today, exception);
            }
        }
    }

    @Scheduled(cron = "0 0 1 1 * *", zone = ZONE)
    public void verifyMonthly() {
        try {
            aggregation.verifyAll();
        } catch (RuntimeException exception) {
            log.error("게시글 조회수 월간 정합성 검증 실패", exception);
        }
    }
}
