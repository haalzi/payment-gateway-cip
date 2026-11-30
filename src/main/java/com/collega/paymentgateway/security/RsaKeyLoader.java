package com.collega.paymentgateway.security;

import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.Key;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

@Component
public class RsaKeyLoader {

    private static final String PUBLIC_PEM_BEGIN = "-----BEGIN PUBLIC KEY-----";
    private static final String PUBLIC_PEM_END = "-----END PUBLIC KEY-----";
    private static final String PRIVATE_PEM_BEGIN = "-----BEGIN PRIVATE KEY-----";
    private static final String PRIVATE_PEM_END = "-----END PRIVATE KEY-----";

    private final ResourceLoader resourceLoader;

    public RsaKeyLoader(ResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
    }

    public RSAPublicKey loadPublicKey(String value) {
        return (RSAPublicKey) parse(value, true);
    }

    public RSAPrivateKey loadPrivateKey(String value) {
        return (RSAPrivateKey) parse(value, false);
    }

    private Key parse(String value, boolean publicKey) {
        byte[] encoded = decode(value, publicKey);
        try {
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            return publicKey
                    ? keyFactory.generatePublic(new X509EncodedKeySpec(encoded))
                    : keyFactory.generatePrivate(new PKCS8EncodedKeySpec(encoded));
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to build RSA " + (publicKey ? "public" : "private") + " key", exception);
        }
    }

    private byte[] decode(String value, boolean publicKey) {
        String name = "RSA " + (publicKey ? "public" : "private") + " key";

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is not configured. Set "
                    + (publicKey ? "JWT_PUBLIC_KEY" : "JWT_PRIVATE_KEY")
                    + " in your .env file (copy .env.example) or in the environment.");
        }

        if (value.startsWith("${")) {
            throw new IllegalStateException(name + " was not resolved. Set "
                    + (publicKey ? "JWT_PUBLIC_KEY" : "JWT_PRIVATE_KEY")
                    + " in your .env file (copy .env.example) or in the environment.");
        }

        if (value.startsWith("classpath:") || value.startsWith("file:")) {
            String pem = readResource(value);
            return decodeBase64(stripPemMarkers(pem, publicKey), name);
        }

        if (value.contains("BEGIN") || value.contains("\n")) {
            return decodeBase64(stripPemMarkers(value, publicKey), name);
        }

        return decodeBase64(value.replaceAll("\\s", ""), name);
    }

    private byte[] decodeBase64(String value, String name) {
        try {
            return Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(name
                    + " is not valid base64 or PEM. Provide either a PEM block or the raw base64 body.",
                    exception);
        }
    }

    private String readResource(String location) {
        Resource resource = resourceLoader.getResource(location);
        try (InputStream input = resource.getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to read key from " + location, exception);
        }
    }

    private String stripPemMarkers(String pem, boolean publicKey) {
        return pem.replace(publicKey ? PUBLIC_PEM_BEGIN : PRIVATE_PEM_BEGIN, "")
                .replace(publicKey ? PUBLIC_PEM_END : PRIVATE_PEM_END, "")
                .replace("\\n", "")
                .replaceAll("\\s", "");
    }
}
