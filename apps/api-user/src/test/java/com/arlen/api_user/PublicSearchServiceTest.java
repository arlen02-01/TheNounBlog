package com.arlen.api_user;

import com.arlen.api_user.search.PublicSearchService;
import com.arlen.api_user.search.SearchItemType;
import com.arlen.api_user.search.SearchScope;
import com.arlen.api_user.search.dto.request.PublicSearchRequest;
import com.arlen.api_user.search.provider.PublicSearch;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class PublicSearchServiceTest {
    @ParameterizedTest
    @CsvSource({
            // page, size, available from offset, limit, start, end, next
            "0,20,0,81,0,-1,false",
            "0,20,1,81,0,0,false",
            "0,20,20,81,0,0,false",
            "0,20,21,81,0,1,true",
            "0,20,80,81,0,3,true",
            "0,20,81,81,0,4,true",
            "1,20,100,61,0,4,true",
            "2,20,100,41,0,4,true",
            "3,20,100,41,1,5,true",
            "4,20,41,41,2,6,true",
            "4,20,40,41,2,5,true",
            "5,20,20,41,3,5,false",
            "6,20,0,41,0,-1,false",
            "0,1,5,5,0,4,true",
            "0,100,401,401,0,4,true",
            "2147483646,100,101,101,2147483644,2147483647,true",
            "2147483647,100,100,100,2147483645,2147483647,false"
    })
    void returnsOnlyRequestedPage(int page, int size, int available, int expectedLimit,
                                  int start, int end, boolean next) {
        var service = new PublicSearchService((keyword, scope, offset, limit) -> {
            assertEquals("term", keyword);
            assertEquals(SearchScope.ALL, scope);
            assertEquals((long) page * size, offset);
            assertEquals(expectedLimit, limit);
            return IntStream.range(0, Math.min(available, limit))
                    .mapToObj(i -> new PublicSearch.Hit(i == 0 ? SearchItemType.BLOG : SearchItemType.POST,
                            offset + i, "Title", "sample", i == 0 ? null : "post"))
                    .toList();
        });
        ReflectionTestUtils.setField(service, "publicDomain", "example.org");
        var response = service.search(new PublicSearchRequest(" term ", null, page, size));
        assertEquals(page, response.page());
        assertEquals(size, response.size());
        assertEquals(start, response.startPage());
        assertEquals(end, response.endPage());
        assertEquals(next, response.hasNext());
        assertEquals(Math.min(size, available), response.items().size());
        for (int i = 0; i < response.items().size(); i++) {
            var item = response.items().get(i);
            assertEquals((long) page * size + i, item.id().longValue());
            assertEquals("https://sample.example.org/" + (i == 0 ? "home" : "posts/post"), item.url());
        }
    }

    @Test
    void defaultsAndExplicitScope() {
        var defaults = new PublicSearchRequest(null, null, null, null);
        assertEquals(new PublicSearchRequest(null, SearchScope.ALL, 0, 20), defaults);
        assertEquals(SearchScope.POST, new PublicSearchRequest(" x ", SearchScope.POST, 1, 1).type());
    }
}
