package com.arlen.api_user.search;

import com.arlen.api_user.search.dto.request.PublicSearchRequest;
import com.arlen.api_user.search.dto.response.SearchResultResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequiredArgsConstructor
@RequestMapping("/search")
public class PublicSearchController {
    private final PublicSearchService publicSearchService;

    @GetMapping
    public ResponseEntity<SearchResultResponse> search(
            @Valid
            @ModelAttribute
            PublicSearchRequest req
    ){
        return ResponseEntity.ok(publicSearchService.search(req));
    }
}
