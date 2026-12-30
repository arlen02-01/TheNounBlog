package com.arlen.api_user.media.url;

import com.arlen.persistence.enums.MimeType;
import com.arlen.persistence.repository.MediaAssetRepository;
import com.arlen.weberror.ApiException;
import com.arlen.weberror.media.MediaErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MediaUrlTest {
    private final String key = Base64.getEncoder().encodeToString(new byte[32]);

    private LocalMediaUrlProvider provider(long second) {
        return new LocalMediaUrlProvider(key, Clock.fixed(Instant.ofEpochSecond(second), ZoneOffset.UTC));
    }

    @Test
    void bindsFileAndExpiresExactlyAtFiveMinutes() {
        var url = provider(0).issue("blogs/1/file", MimeType.PNG, 68, Duration.ofMinutes(5));
        String token = url.substring(url.indexOf('=') + 1);
        assertEquals(new LocalMediaUrlProvider.Image("blogs/1/file", MimeType.PNG, 68),
                provider(299).verify(token));
        assertEquals(MediaErrorCode.MEDIA_NOT_FOUND,
                assertThrows(ApiException.class, () -> provider(300).verify(token)).errorCode());
        var verifier = provider(1);
        assertThrows(ApiException.class, () -> verifier.verify(null));
        assertThrows(ApiException.class, () -> verifier.verify("invalid"));
        assertThrows(ApiException.class, () -> verifier.verify("x".repeat(4097)));
        assertThrows(ApiException.class, () -> verifier.verify("x" + token.substring(1)));
        assertThrows(ApiException.class, () -> new LocalMediaUrlProvider("").verify(token));
        assertThrows(IllegalArgumentException.class, () -> new LocalMediaUrlProvider("YQ=="));
    }

    @Test
    void skipsNonImagesAndIssuesOnceForEachResolvedAsset() {
        var assets = mock(MediaAssetRepository.class);
        var signer = mock(MediaUrlProvider.class);
        var service = new PublicMediaUrls(assets, signer);
        assertTrue(service.issue(7L, List.of(Map.of("type","TEXT","mediaAssetId",1),
                Map.of("type","IMAGE","mediaAssetId","2"), Map.of("type","IMAGE"))).isEmpty());
        verifyNoInteractions(assets, signer);
        var image = mock(MediaAssetRepository.PublicImage.class);
        when(image.getMediaAssetId()).thenReturn(1L);
        when(image.getObjectKey()).thenReturn("blogs/7/image");
        when(image.getMimeType()).thenReturn(MimeType.PNG);
        when(image.getByteSize()).thenReturn(68L);
        when(assets.findPublicImages(7L, Set.of(1L, 2L))).thenReturn(List.of(image));
        when(signer.issue("blogs/7/image", MimeType.PNG, 68L, Duration.ofMinutes(5))).thenReturn("/signed");
        var result = service.issue(7L, List.of(Map.of("type","IMAGE","mediaAssetId",1),
                Map.of("type","IMAGE","mediaAssetId",1L), Map.of("type","IMAGE","mediaAssetId",2)));
        assertEquals(Map.of(1L, "/signed"), result);
        verify(assets).findPublicImages(7L, Set.of(1L, 2L));
        verify(signer).issue("blogs/7/image", MimeType.PNG, 68L, Duration.ofMinutes(5));
        verifyNoMoreInteractions(assets, signer);
    }
}
