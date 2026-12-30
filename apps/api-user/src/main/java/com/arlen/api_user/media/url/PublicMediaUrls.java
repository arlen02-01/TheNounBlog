package com.arlen.api_user.media.url;

import com.arlen.persistence.repository.MediaAssetRepository;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PublicMediaUrls {
    private static final Duration VALIDITY = Duration.ofMinutes(5);
    private final MediaAssetRepository assets;
    private final MediaUrlProvider provider;

    public Map<Long, String> issue(Long blogId, List<Map<String, Object>> blocks) {
        var ids = new HashSet<Long>();
        for (var block : blocks) {
            if ("IMAGE".equals(block.get("type")) && block.get("mediaAssetId") instanceof Number id
                    && id.longValue() > 0 && Long.toString(id.longValue()).equals(id.toString())) {
                ids.add(id.longValue());
            }
        }
        if (ids.isEmpty()) return Map.of();
        Map<Long, String> urls = new HashMap<>();
        for (var asset : assets.findPublicImages(blogId, ids)) {
            urls.put(asset.getMediaAssetId(), provider.issue(
                    asset.getObjectKey(), asset.getMimeType(), asset.getByteSize(), VALIDITY));
        }
        return urls;
    }
}
