package vn.edu.hust.specguard.security;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class Crypto {
    private static final SecureRandom RANDOM=new SecureRandom();
    private Crypto(){
    }
    public static String randomToken(){
        byte[] b=new byte[32];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }
    public static String sha256(String s){
        try{
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        }
        catch(Exception e){
            throw new IllegalStateException(e);
        }
    }
    public static byte[] hmac(byte[] key,String s){
        try{
            Mac m=Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(key,"HmacSHA256"));
            return m.doFinal(s.getBytes(StandardCharsets.UTF_8));
        }
        catch(Exception e){
            throw new IllegalStateException(e);
        }
    }
    public static boolean equal(String a,String b){
        return a!=null&&b!=null&&MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8),b.getBytes(StandardCharsets.UTF_8));
    }
    public static String encrypt(byte[] key,String purpose,String clear){
        try{
            byte[] iv=new byte[12];
            RANDOM.nextBytes(iv);
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
            c.updateAAD(purpose.getBytes(StandardCharsets.UTF_8));
            byte[] encrypted=c.doFinal(clear.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(iv)+":"+Base64.getEncoder().encodeToString(encrypted);
        }
        catch(Exception e){
            throw new IllegalStateException("Secret encryption failed");
        }
    }
    public static String decrypt(byte[] key,String purpose,String ciphertext){
        try{
            String[] parts=ciphertext.split(":",2);
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,Base64.getDecoder().decode(parts[0])));
            c.updateAAD(purpose.getBytes(StandardCharsets.UTF_8));
            return new String(c.doFinal(Base64.getDecoder().decode(parts[1])),StandardCharsets.UTF_8);
        }
        catch(Exception e){
            throw new IllegalStateException("Secret decryption failed");
        }
    }
}
