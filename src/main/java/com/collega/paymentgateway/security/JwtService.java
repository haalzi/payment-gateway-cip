package com.collega.paymentgateway.security;

import com.collega.paymentgateway.config.JwtProperties;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.UUID;

import static org.springframework.security.oauth2.jose.jws.SignatureAlgorithm.RS256;

@Service
public class JwtService {

    private final JwtProperties properties;
    private final JwtEncoder encoder;

    public JwtService(JwtProperties properties, RsaKeyLoader rsaKeyLoader) {
        this.properties = properties;
        this.encoder = buildEncoder(properties, rsaKeyLoader);
    }

    public String issueToken(String subject, String account) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(properties.tokenTtlSeconds()))
                .id(UUID.randomUUID().toString());

        if (account != null && !account.isBlank()) {
            claims.claim("account", account);
        }

        JwsHeader header = JwsHeader.with(RS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    public long tokenTtlSeconds() {
        return properties.tokenTtlSeconds();
    }

    private JwtEncoder buildEncoder(JwtProperties properties, RsaKeyLoader rsaKeyLoader) {
        RSAPrivateKey privateKey = rsaKeyLoader.loadPrivateKey(properties.privateKeyLocation());
        RSAPublicKey publicKey = rsaKeyLoader.loadPublicKey(properties.publicKeyLocation());

        RSAKey rsaKey = new RSAKey.Builder(publicKey).privateKey(privateKey).build();
        JWKSource<SecurityContext> jwkSource = new ImmutableJWKSet<>(new JWKSet(rsaKey));
        return new NimbusJwtEncoder(jwkSource);
    }
}
