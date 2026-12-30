package com.arlen.api_user.search;

import com.arlen.api_user.search.dto.request.PublicSearchRequest;
import com.arlen.api_user.search.dto.response.SearchItemResponse;
import com.arlen.api_user.search.dto.response.SearchResultResponse;
import com.arlen.api_user.search.provider.PublicSearch;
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
        int page = req.page();
        int size = req.size();
        int startPage = Math.max(0, page - 2);
        int pagesAhead = (int) Math.min((long) startPage + 4, Integer.MAX_VALUE) - page;
        // Only the first row of the last visible page is needed.
        int limit = pagesAhead == 0 ? size : pagesAhead * size + 1;
        List<PublicSearch.Hit> hits = publicSearch.search(req.q(), req.type(), (long) page * size, limit);
        if (hits.isEmpty()) {
            return new SearchResultResponse(List.of(), page, size, 0, -1, false);
        }

        List<SearchItemResponse> items = hits.stream()
                .limit(size)
                .map(hit -> new SearchItemResponse(
                        hit.type(),
                        hit.id(),
                        hit.title(),
                        publicUrl(hit)
                )).toList();

        int endPage = page + (hits.size() - 1) / size;
        return new SearchResultResponse(items, page, size, startPage, endPage, hits.size() > size);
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
