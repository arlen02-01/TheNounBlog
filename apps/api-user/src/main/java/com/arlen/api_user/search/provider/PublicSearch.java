package com.arlen.api_user.search.provider;

import com.arlen.api_user.search.SearchItemType;
import com.arlen.api_user.search.SearchScope;

import java.util.List;

public interface PublicSearch {
    List<Hit> search(String keyword, SearchScope scope, long offset, int limit);

    record Hit(
            SearchItemType type,
            Long id,
            String title,
            String subdomain,
            String slug
    ){}
}
