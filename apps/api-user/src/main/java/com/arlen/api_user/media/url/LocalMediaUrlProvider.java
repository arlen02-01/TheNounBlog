package com.arlen.api_user.media.url;

import com.arlen.persistence.enums.MimeType;
import com.arlen.weberror.ApiException;
import com.arlen.weberror.media.MediaErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "media.storage.type", havingValue = "local")
public class LocalMediaUrlProvider implements MediaUrlProvider {
    public static final String PATH = "/public/blogs/media/content";
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private final SecretKeySpec key;
    private final Clock clock;

    @Autowired
    public LocalMediaUrlProvider(@Value("${media.signing-key:}") String encodedKey) {
        this(encodedKey, Clock.systemUTC());
    }

    LocalMediaUrlProvider(String encodedKey, Clock clock) {
        byte[] secret;
        if (encodedKey.isEmpty()) {
            secret = new byte[32];
            new SecureRandom().nextBytes(secret);
        } else {
            secret = Base64.getDecoder().decode(encodedKey);
            if (secret.length < 32) throw new IllegalArgumentException("Media signing key must be at least 32 bytes");
        }
        this.key = new SecretKeySpec(secret, "HmacSHA256");
        this.clock = clock;
    }

    @Override
    public String issue(String objectKey, MimeType mimeType, long byteSize, Duration validity) {
        long expires = clock.instant().plus(validity).getEpochSecond();
        String claims = expires + ":" + mimeType.name() + ":" + byteSize + ":" + objectKey;
        String payload = ENCODER.encodeToString(claims.getBytes(StandardCharsets.UTF_8));
        return PATH + "?token=" + payload + "." + signature(payload);
    }

    record Image(String objectKey, MimeType type, long byteSize) {}

    Image verify(String token) {
        if (token == null || token.length() > 4096) throw missing();
        int separator = token.indexOf('.');
        if (separator < 1 || separator != token.length() - 44) throw missing();
        String payload = token.substring(0, separator);
        if (!MessageDigest.isEqual(signature(payload).getBytes(StandardCharsets.UTF_8),
                token.substring(separator + 1).getBytes(StandardCharsets.UTF_8))) {
            throw missing();
        }
        String[] claims = new String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8).split(":", 4);
        if (clock.instant().getEpochSecond() >= Long.parseLong(claims[0])) throw missing();
        return new Image(claims[3], MimeType.valueOf(claims[1]), Long.parseLong(claims[2]));
    }

    private String signature(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return ENCODER.encodeToString(mac.doFinal(("media-read-v1:" + payload).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Media signing unavailable", e);
        }
    }

    private ApiException missing() {
        return new ApiException(MediaErrorCode.MEDIA_NOT_FOUND);
    }
}
