package com.arlen.api_user.statistics;

import com.arlen.api_user.statistics.dto.response.StatsOverviewResponse;
import com.arlen.api_user.statistics.dto.response.StatsPostItemResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequiredArgsConstructor
@RequestMapping("/blogs/{blogId}/stats")
public class StatisticsController {
    private final ViewService viewService;

    @GetMapping("/overview")
    public ResponseEntity<StatsOverviewResponse> getStatsOverview(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @RequestParam(name = "from")
            LocalDate from,
            @RequestParam(name = "to")
            LocalDate to
    ){
        StatsOverviewResponse statsOverview = viewService.getStatsOverview(userId, blogId, from, to);
        return ResponseEntity.ok(statsOverview);
    }

    @GetMapping("/posts")
    public ResponseEntity<List<StatsPostItemResponse>> getPostStats(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @RequestParam(name = "from")
            LocalDate from,
            @RequestParam(name = "to")
            LocalDate to
    ){
        List<StatsPostItemResponse> statsPostItemList = viewService.getPostStats(userId, blogId, from, to);
        return ResponseEntity.ok(statsPostItemList);
    }
}
