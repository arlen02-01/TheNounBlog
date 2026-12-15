package com.arlen.api_user.search;

import com.arlen.api_user.search.dto.request.PublicSearchRequest;
import com.arlen.api_user.search.dto.response.SearchItemResponse;
import com.arlen.api_user.search.dto.response.SearchResultResponse;
import com.arlen.api_user.search.provider.PublicSearch;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PublicSearchService {
    private final PublicSearch publicSearch;

    @Value("${app.blog.public-domain}")
    private String publicDomain;

    public SearchResultResponse search(PublicSearchRequest req) {
        PublicSearch.Result result = publicSearch.search(
                req.q(), req.type(), req.page(),req.size()
        );

        List<SearchItemResponse> items = result.items().stream()
                .map(hit -> new SearchItemResponse(
                        hit.type(),
                        hit.id(),
                        hit.title(),
                        publicUrl(hit)
                )).toList();

        long total = result.totalElements();
        long totalPages = total == 0? 0 : (total-1)/req.size() + 1;

        return new SearchResultResponse(items, req.page(), req.size(), total, totalPages);
    }

    private String publicUrl(PublicSearch.Hit hit) {
        var url = UriComponentsBuilder.newInstance()
                .scheme("https")
                .host(hit.subdomain() + "." + publicDomain);

        if (hit.type() == SearchItemType.POST) {
            url.pathSegment("posts", hit.slug());
        } else {
            url.pathSegment("home");
        }

        return url.build().encode().toUriString();
    }
}
