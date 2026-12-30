package com.arlen.api_user.media.url;

import com.arlen.persistence.enums.MimeType;
import java.time.Duration;

public interface MediaUrlProvider {
    String issue(String objectKey, MimeType mimeType, long byteSize, Duration validity);
}
