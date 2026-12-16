package com.arlen.api_user.media.strorage;

import java.io.IOException;
import java.io.InputStream;

public interface MediaStorage {
    void put(String ObjectKey, InputStream content, long byteSize, String mimeType) throws IOException;
    void delete(String ObjectKey) throws IOException;
    InputStream open(String ObjectKey) throws IOException;
}
