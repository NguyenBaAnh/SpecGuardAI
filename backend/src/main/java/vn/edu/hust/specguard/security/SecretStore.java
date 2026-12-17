package vn.edu.hust.specguard.security;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.edu.hust.specguard.infrastructure.Database;
@Component
public class SecretStore {
    private final Database db;
    private final byte[] key;
    public SecretStore(Database db,@Value("${specguard.encryption-key}") String key){
        this.db=db;
        this.key=Base64.getDecoder().decode(key);
        if(this.key.length!=32)throw new IllegalArgumentException("SECRET_ENCRYPTION_KEY must be 32 bytes base64");
    }
    public String store(String purpose,String value){
        if(value==null||value.isBlank())return null;
        return "db:"+db.insertId("insert into encrypted_secrets(purpose,ciphertext) values(?,?) returning id",purpose,Crypto.encrypt(key,purpose,value));
    }
    public String read(String purpose,String reference){
        if(reference==null)return null;
        if(!reference.startsWith("db:"))return null;
        var row=db.one("select ciphertext from encrypted_secrets where id=? and purpose=?",UUID.fromString(reference.substring(3)),purpose);
        return Crypto.decrypt(key,purpose,row.get("ciphertext").toString());
    }
}
