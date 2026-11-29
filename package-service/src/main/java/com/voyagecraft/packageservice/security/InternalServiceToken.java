package com.voyagecraft.packageservice.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
public class InternalServiceToken {
    @Value("${services.internal-token:local-only-change-me}")
    private String expected;

    public void requireValid(String supplied) {
        if (supplied == null || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8))) {
            throw new AccessDeniedException("Internal service authentication required");
        }
    }
}
