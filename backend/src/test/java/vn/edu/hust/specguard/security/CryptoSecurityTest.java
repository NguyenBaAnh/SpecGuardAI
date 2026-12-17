package vn.edu.hust.specguard.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import vn.edu.hust.specguard.api.ApiException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CryptoSecurityTest {
    private final byte[] key = new byte[32]; // deterministic test fixture only
    private final ObjectMapper mapper = new ObjectMapper();
    private final JwtService jwt = new JwtService(Base64.getEncoder().encodeToString(key), mapper);
    private static String b64(byte[] b) {return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}

    @Test void gcmAuthenticatesCiphertextAndPurpose() {
        var c = Crypto.encrypt(key, "GEMINI", "fixture-secret");
        assertEquals("fixture-secret", Crypto.decrypt(key, "GEMINI", c));
        assertNotEquals(c, Crypto.encrypt(key, "GEMINI", "fixture-secret"));
        assertThrows(IllegalStateException.class, ()->Crypto.decrypt(key, "GITHUB", c));
        String[] parts=c.split(":");
        byte[] payload=Base64.getDecoder().decode(parts[1]); payload[0]^=1;
        assertThrows(IllegalStateException.class, ()->Crypto.decrypt(key, "GEMINI",
                parts[0]+":"+Base64.getEncoder().encodeToString(payload)));
    }

    @Test void tokenHashAndCsrfAreDifferentFromRawToken() {
        String a=Crypto.randomToken(), b=Crypto.randomToken();
        assertNotEquals(a,b);
        assertEquals(64,Crypto.sha256(a).length());
        assertNotEquals(a,Crypto.sha256(a));
        assertNotEquals(jwt.csrf(a),jwt.csrf(b));
        assertTrue(Crypto.equal(jwt.csrf(a),jwt.csrf(a)));
        assertFalse(Crypto.equal(jwt.csrf(a),null));
    }

    @Test void jwtRejectsTamperingAndMalformedToken() {
        UUID user=UUID.randomUUID(), session=UUID.randomUUID();
        String t=jwt.issue(user,session);
        assertEquals(user,jwt.verify(t).user());
        assertEquals(session,jwt.verify(t).session());
        String[] p=t.split("\\.");
        String bad=(p[2].startsWith("A")?"B":"A")+p[2].substring(1);
        assertThrows(ApiException.class,()->jwt.verify(p[0]+"."+p[1]+"."+bad));
        assertThrows(ApiException.class,()->jwt.verify("not-a-jwt"));
        assertThrows(ApiException.class,()->jwt.verify(b64("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8))+"."+p[1]+"."));
    }

    @Test void expiredSignedJwtIsRejected() throws Exception {
        long now=Instant.now().getEpochSecond();
        String header=jwt.issue(UUID.randomUUID(),UUID.randomUUID()).split("\\.")[0];
        String claims=b64(mapper.writeValueAsBytes(Map.of("iss","specguard","sub",UUID.randomUUID().toString(),
                "sid",UUID.randomUUID().toString(),"iat",now-1000,"exp",now-1)));
        String signed=header+"."+claims;
        assertThrows(ApiException.class,()->jwt.verify(signed+"."+b64(Crypto.hmac(key,signed))));
    }

    @Test void argon2SaltAndPasswordVerification(){
        var encoder=org.springframework.security.crypto.argon2.Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        var a=encoder.encode("FixturePassword123!");
        var b=encoder.encode("FixturePassword123!");
        assertTrue(a.startsWith("$argon2id$"));assertNotEquals(a,b);
        assertTrue(encoder.matches("FixturePassword123!",a));
        assertFalse(encoder.matches("WrongPassword123!",a));
    }
}
