package im.kagami.security.jwt;

import com.nimbusds.jwt.JWTClaimsSet;
import im.kagami.common.time.Clock;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private static RSAPrivateKey privateKey;
    private static RSAPublicKey publicKey;

    @BeforeAll
    static void generateKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        privateKey = (RSAPrivateKey) pair.getPrivate();
        publicKey = (RSAPublicKey) pair.getPublic();
    }

    @Test
    void signsAndValidatesUsingInjectedClock() {
        OffsetDateTime base = OffsetDateTime.of(2026, 12, 10, 12, 0, 0, 0, ZoneOffset.UTC);
        MutableClock clock = new MutableClock(base);
        JwtProperties properties = new JwtProperties("kagami", "Authorization", "Bearer ", 60);
        JwtTokenProvider provider = new JwtTokenProvider(privateKey, publicKey, properties, clock);

        String token = provider.generateToken(42L, "alice");
        JWTClaimsSet claims = provider.parseAndValidate(token);

        assertThat(claims.getSubject()).isEqualTo("alice");
        assertThat(claims.getIssuer()).isEqualTo("kagami");
        assertThat(claims.getClaim(JwtTokenProvider.CLAIM_USER_ID)).isEqualTo(42L);

        clock.now = base.plusSeconds(61);
        assertThatThrownBy(() -> provider.parseAndValidate(token))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void rejectsTokenWithMismatchedIssuer() {
        OffsetDateTime base = OffsetDateTime.of(2026, 12, 10, 12, 0, 0, 0, ZoneOffset.UTC);
        Clock clock = new MutableClock(base);
        JwtTokenProvider issuerA = new JwtTokenProvider(
                privateKey, publicKey, new JwtProperties("issuer-a", "Authorization", "Bearer ", 300), clock);
        JwtTokenProvider issuerB = new JwtTokenProvider(
                privateKey, publicKey, new JwtProperties("issuer-b", "Authorization", "Bearer ", 300), clock);

        String token = issuerA.generateToken(1L, "alice");

        assertThatThrownBy(() -> issuerB.parseAndValidate(token))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("issuer");
    }

    private static final class MutableClock extends Clock {
        OffsetDateTime now;

        MutableClock(OffsetDateTime initial) {
            this.now = initial;
        }

        @Override
        public OffsetDateTime now() {
            return now;
        }
    }
}
