package com.arlen.api_user.search.provider;

import com.arlen.api_user.search.SearchItemType;
import com.arlen.api_user.search.SearchScope;

import java.util.List;

public interface PublicSearch {
    Result search(String keyword, SearchScope scope, int page, int size);

    record Result(List<Hit> items, long totalElements){

    }

    record Hit(
            SearchItemType type,
            Long id,
            String title,
            String subdomain,
            String slug
    ){}
}
