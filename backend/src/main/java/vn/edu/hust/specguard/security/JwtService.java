package vn.edu.hust.specguard.security;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.edu.hust.specguard.api.ApiException;
@Component
public class JwtService {
    private final byte[] key;
    private final ObjectMapper mapper;
    private static final String HEADER=encode("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
    public static final int TTL=900;
    public JwtService(@Value("${specguard.jwt-key}") String secret,ObjectMapper mapper){
        key=Base64.getDecoder().decode(secret);
        if(key.length<32)throw new IllegalArgumentException("JWT_SECRET must contain at least 32 random bytes in base64");
        this.mapper=mapper;
    }
    private static String encode(byte[] x){
        return Base64.getUrlEncoder().withoutPadding().encodeToString(x);
    }
    public String issue(UUID user,UUID session){
        try{
            long now=Instant.now().getEpochSecond();
            String claims=encode(mapper.writeValueAsBytes(Map.of("iss","specguard","sub",user.toString(),"sid",session.toString(),"iat",now,"exp",now+TTL)));
            String s=HEADER+"."+claims;
            return s+"."+encode(Crypto.hmac(key,s));
        }
        catch(Exception e){
            throw new IllegalStateException(e);
        }
    }
    public record Claims(UUID user,UUID session){
    }
    public Claims verify(String token){
        try{
            String[] p=token.split("\\.",-1);
            if(p.length!=3||!p[0].equals(HEADER)||!Crypto.equal(p[2],encode(Crypto.hmac(key,p[0]+"."+p[1]))))throw ApiException.unauthorized();
            var x=mapper.readTree(Base64.getUrlDecoder().decode(p[1]));
            long now=Instant.now().getEpochSecond();
            if(!x.path("iss").asText().equals("specguard")||x.path("exp").asLong(0)<=now||x.path("iat").asLong(Long.MAX_VALUE)>now+5)throw ApiException.unauthorized();
            return new Claims(UUID.fromString(x.path("sub").asText()),UUID.fromString(x.path("sid").asText()));
        }
        catch(Exception e){
            throw ApiException.unauthorized();
        }
    }
    public String csrf(String refresh){
        return encode(Crypto.hmac(key,"csrf:"+refresh));
    }
}
