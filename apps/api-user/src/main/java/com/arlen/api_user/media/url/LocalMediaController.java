package com.arlen.api_user.media.url;

import com.arlen.api_user.media.strorage.MediaStorage;
import com.arlen.weberror.ApiException;
import com.arlen.weberror.media.MediaErrorCode;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@ConditionalOnProperty(name = "media.storage.type", havingValue = "local")
public class LocalMediaController {
    private final LocalMediaUrlProvider urls;
    private final MediaStorage storage;

    @GetMapping(LocalMediaUrlProvider.PATH)
    public ResponseEntity<InputStreamResource> read(@RequestParam(value = "token", required = false) String token) {
        var image = urls.verify(token);
        try {
            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .contentType(MediaType.parseMediaType(image.type().getValue()))
                    .contentLength(image.byteSize())
                    .body(new InputStreamResource(storage.open(image.objectKey())));
        } catch (IOException e) {
            throw new ApiException(MediaErrorCode.MEDIA_NOT_FOUND);
        }
    }
}
