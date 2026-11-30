package com.collega.paymentgateway.security;

import com.collega.paymentgateway.config.JwtProperties;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private JwtService jwtService() {
        JwtProperties properties = new JwtProperties(
                "payment-gateway-test",
                3600,
                "classpath:keys/test-jwt-private.pem",
                "classpath:keys/test-jwt-public.pem");
        return new JwtService(properties, new RsaKeyLoader(new DefaultResourceLoader()));
    }

    @Test
    void issuesSignedTokenWithIssuerAndExpiry() throws Exception {
        JwtService service = jwtService();

        String token = service.issueToken("demo-user", "1234567890");
        JWTClaimsSet claims = SignedJWT.parse(token).getJWTClaimsSet();

        assertThat(SignedJWT.parse(token).getHeader().getAlgorithm().getName()).isEqualTo("RS256");
        assertThat(claims.getIssuer()).isEqualTo("payment-gateway-test");
        assertThat(claims.getSubject()).isEqualTo("demo-user");
        assertThat(claims.getStringClaim("account")).isEqualTo("1234567890");
        assertThat(claims.getExpirationTime()).isNotNull();
        assertThat(claims.getJWTID()).isNotBlank();
    }

    @Test
    void omitsAccountClaimWhenAccountIsBlank() throws Exception {
        JwtService service = jwtService();

        String token = service.issueToken("demo-user", " ");
        JWTClaimsSet claims = SignedJWT.parse(token).getJWTClaimsSet();

        assertThat(claims.getClaim("account")).isNull();
    }

    @Test
    void exposesConfiguredTtl() {
        assertThat(jwtService().tokenTtlSeconds()).isEqualTo(3600);
    }
}
