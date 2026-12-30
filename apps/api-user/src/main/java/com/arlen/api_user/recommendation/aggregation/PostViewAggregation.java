package com.arlen.api_user.recommendation.aggregation;

import com.arlen.persistence.entity.AggregationStatus;
import com.arlen.persistence.enums.AggregationType;
import com.arlen.persistence.repository.AggregationStatusRepository;
import com.arlen.persistence.repository.PostViewAggregationHistoryRepository;
import com.arlen.persistence.repository.PostViewSummaryRepository;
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
public class PostViewAggregation {

    private static final int REPAIR_BATCH_SIZE = 1000;

    private final AggregationStatusRepository aggregationStatusRepository;
    private final PostViewSummaryRepository postViewSummaryRepository;
    private final PostViewAggregationHistoryRepository postViewAggregationHistoryRepository;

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
        return aggregationStatusRepository.findByIdForUpdate(AggregationType.POST_VIEW)
                .orElseThrow(() -> new IllegalStateException("게시글 조회수 집계 상태가 존재하지 않습니다."));
    }

    private void initialize(LocalDate targetDate) {
        postViewSummaryRepository.initializeSummary(targetDate);
        postViewAggregationHistoryRepository.initializeHistory(targetDate);
    }

    private void aggregateDaily(LocalDate targetDate) {
        verifyHistory(targetDate);
        postViewSummaryRepository.aggregateDaily(targetDate);
        postViewAggregationHistoryRepository.saveDailyHistory(targetDate);
        postViewAggregationHistoryRepository.deleteExpiredHistory(targetDate);
    }

    private void verifyHistory(LocalDate targetDate) {
        List<Long> mismatches = postViewAggregationHistoryRepository.findMismatchedPostIds(targetDate);
        // 당일 증분이 중복 반영되지 않도록 직전 집계일까지만 복구한다.
        recalculate(targetDate.minusDays(1), mismatches);
    }

    @Transactional
    public void verifyAll() {
        LocalDate lastDate = lockStatus().getLastAggregationDate();
        if (lastDate == null) {
            return;
        }

        recalculate(lastDate, postViewSummaryRepository.findInconsistentPostIds(lastDate));
    }

    private void recalculate(LocalDate throughDate, List<Long> postIds) {
        if (postIds.isEmpty()) {
            return;
        }

        log.warn("게시글 조회수 집계 불일치 감지. 기준일={}, 게시글 수={}", throughDate, postIds.size());
        // IN 절에 전달하는 파라미터 수를 제한한다.
        for (int start = 0; start < postIds.size(); start += REPAIR_BATCH_SIZE) {
            List<Long> batch = postIds.subList(start, Math.min(start + REPAIR_BATCH_SIZE, postIds.size()));
            postViewSummaryRepository.recalculatePosts(throughDate, batch);
            postViewAggregationHistoryRepository.refreshHistory(throughDate, batch);
        }
    }
}
