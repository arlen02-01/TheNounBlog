package com.arlen.api_user.recommendation.aggregation;

import com.arlen.persistence.entity.AggregationStatus;
import com.arlen.persistence.enums.AggregationType;
import com.arlen.persistence.repository.AggregationStatusRepository;
import com.arlen.persistence.repository.BlogViewAggregationHistoryRepository;
import com.arlen.persistence.repository.BlogViewSummaryRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class BlogViewAggregation {

    private static final int REPAIR_BATCH_SIZE = 1000;

    private final AggregationStatusRepository aggregationStatusRepository;
    private final BlogViewSummaryRepository blogViewSummaryRepository;
    private final BlogViewAggregationHistoryRepository blogViewAggregationHistoryRepository;

    @Transactional
    public void aggregate() {
        AggregationStatus status = lockStatus();
        LocalDate yesterday = LocalDate.now(ZoneId.of("Asia/Seoul")).minusDays(1);
        LocalDate lastDate = status.getLastAggregationDate();

        if (lastDate == null) {
            initialize(yesterday);
            status.setLastAggregationDate(yesterday);
            return;
        }

        for (LocalDate date = lastDate.plusDays(1); !date.isAfter(yesterday); date = date.plusDays(1)) {
            aggregateDaily(date);
            status.setLastAggregationDate(date);
        }
    }

    private AggregationStatus lockStatus() {
        return aggregationStatusRepository.findByIdForUpdate(AggregationType.BLOG_VIEW)
                .orElseThrow(() -> new IllegalStateException("블로그 조회수 집계 상태가 존재하지 않습니다."));
    }

    private void initialize(LocalDate targetDate) {
        blogViewSummaryRepository.initializeSummary(targetDate);
        blogViewAggregationHistoryRepository.initializeHistory(targetDate);
    }

    private void aggregateDaily(LocalDate targetDate) {
        verifyHistory(targetDate);
        blogViewSummaryRepository.aggregateDaily(targetDate);
        blogViewAggregationHistoryRepository.saveDailyHistory(targetDate);
        blogViewAggregationHistoryRepository.deleteExpiredHistory(targetDate);
    }

    private void verifyHistory(LocalDate targetDate) {
        List<Long> mismatches = blogViewAggregationHistoryRepository.findMismatchedBlogIds(targetDate);
        // 당일 증분이 중복 반영되지 않도록 직전 집계일까지만 복구한다.
        recalculate(targetDate.minusDays(1), mismatches);
    }

    @Transactional
    public void verifyAll() {
        LocalDate lastDate = lockStatus().getLastAggregationDate();
        if (lastDate == null) {
            return;
        }

        recalculate(lastDate, blogViewSummaryRepository.findInconsistentBlogIds(lastDate));
    }

    private void recalculate(LocalDate throughDate, List<Long> blogIds) {
        if (blogIds.isEmpty()) {
            return;
        }

        log.warn("블로그 조회수 집계 불일치 감지. 기준일={}, 블로그 수={}", throughDate, blogIds.size());
        // IN 절에 전달하는 파라미터 수를 제한한다.
        for (int start = 0; start < blogIds.size(); start += REPAIR_BATCH_SIZE) {
            List<Long> batch = blogIds.subList(start, Math.min(start + REPAIR_BATCH_SIZE, blogIds.size()));
            blogViewSummaryRepository.recalculateBlogs(throughDate, batch);
            blogViewAggregationHistoryRepository.refreshHistory(throughDate, batch);
        }
    }
}
