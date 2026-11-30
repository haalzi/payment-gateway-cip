package com.collega.paymentgateway.security;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RsaKeyLoaderTest {

    private final RsaKeyLoader loader = new RsaKeyLoader(new DefaultResourceLoader());

    @Test
    void loadsKeysFromClasspathResource() {
        RSAPublicKey publicKey = loader.loadPublicKey("classpath:keys/test-jwt-public.pem");
        RSAPrivateKey privateKey = loader.loadPrivateKey("classpath:keys/test-jwt-private.pem");

        assertThat(publicKey.getAlgorithm()).isEqualTo("RSA");
        assertThat(privateKey.getAlgorithm()).isEqualTo("RSA");
        assertThat(publicKey.getModulus()).isEqualTo(privateKey.getModulus());
    }

    @Test
    void loadsKeyFromRawBase64() {
        RSAPublicKey fromResource = loader.loadPublicKey("classpath:keys/test-jwt-public.pem");
        String rawBase64 = Base64.getEncoder().encodeToString(fromResource.getEncoded());

        assertThat(loader.loadPublicKey(rawBase64)).isEqualTo(fromResource);
    }

    @Test
    void loadsKeyFromPemWithEscapedNewlines() {
        RSAPublicKey expected = loader.loadPublicKey("classpath:keys/test-jwt-public.pem");
        String body = Base64.getEncoder().encodeToString(expected.getEncoded());
        String escapedPem = "-----BEGIN PUBLIC KEY-----\\n" + body + "\\n-----END PUBLIC KEY-----";

        assertThat(loader.loadPublicKey(escapedPem)).isEqualTo(expected);
    }

    @Test
    void loadsKeyFromPemWithRealNewlines() {
        RSAPublicKey expected = loader.loadPublicKey("classpath:keys/test-jwt-public.pem");
        String body = Base64.getEncoder().encodeToString(expected.getEncoded());
        String pem = "-----BEGIN PUBLIC KEY-----\n" + body + "\n-----END PUBLIC KEY-----";

        assertThat(loader.loadPublicKey(pem)).isEqualTo(expected);
    }

    @Test
    void explainsMissingKey() {
        assertThatThrownBy(() -> loader.loadPrivateKey(""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_PRIVATE_KEY")
                .hasMessageContaining(".env");
    }

    @Test
    void explainsUnresolvedPlaceholder() {
        assertThatThrownBy(() -> loader.loadPublicKey("${JWT_PUBLIC_KEY}"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("was not resolved")
                .hasMessageContaining("JWT_PUBLIC_KEY");
    }

    @Test
    void explainsInvalidBase64() {
        assertThatThrownBy(() -> loader.loadPublicKey("not-a-key!"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not valid base64");
    }
}
