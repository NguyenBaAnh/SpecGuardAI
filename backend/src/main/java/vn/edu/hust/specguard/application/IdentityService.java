package vn.edu.hust.specguard.application;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.specguard.api.*;
import vn.edu.hust.specguard.infrastructure.Database;
import vn.edu.hust.specguard.security.*;
@Service
public class IdentityService {
    public static final String USER_COLUMNS="id,email,full_name,status,system_role,version";
    private final Database db;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final Access access;
    private final ObjectProvider<JavaMailSender> mail;
    private final boolean secure;
    private final String resetUrl,from,dummyHash;
    public IdentityService(Database db,PasswordEncoder encoder,JwtService jwt,Access access,ObjectProvider<JavaMailSender> mail,@Value("${specguard.secure-cookies}") boolean secure,@Value("${specguard.reset-url}") String resetUrl,@Value("${specguard.mail-from}") String from){
        this.db=db;
        this.encoder=encoder;
        this.jwt=jwt;
        this.access=access;
        this.mail=mail;
        this.secure=secure;
        this.resetUrl=resetUrl;
        this.from=from;
        dummyHash=encoder.encode(Crypto.randomToken());
    }
    public static String email(String s){
        return s.strip().toLowerCase(Locale.ROOT);
    }
    public Map<String,Object> user(UUID id){
        return db.one("select "+USER_COLUMNS+" from users where id=?",id);
    }
    @Transactional public Object handle(Call c){
        return switch(c.operation()){
            case "register"->register(c);
            case "login"->login(c);
            case "refresh"->refresh(c);
            case "logout"->logout(c);
            case "requestReset"->requestReset(c);
            case "resetPassword"->reset(c);
            case "getProfile"->profile(c);
            case "updateProfile"->update(c);
            case "changePassword"->change(c);
            default->throw new IllegalArgumentException();
        }
        ;
    }
    private Object register(Call c){
        if(c.text("fullName").isBlank())throw ApiException.invalid("Name required");
        UUID id=db.insertId("insert into users(email,password_hash,full_name) values(?,?,?) returning id",email(c.text("email")),encoder.encode(c.text("password")),c.text("fullName").strip());
        access.audit(id,null,"REGISTER","USER",id,null);
        var u=user(id);
        c.etag(u.get("version"));
        return u;
    }
    private Object login(Call c){
        var row=db.optional("select id,password_hash,status from users where email=? for update",email(c.text("email")));
        boolean valid=encoder.matches(c.text("password"),row==null?dummyHash:row.get("passwordHash").toString());
        if(row==null||!valid||!"ACTIVE".equals(row.get("status")))throw ApiException.unauthorized();
        UUID id=Database.id(row.get("id"));
        access.audit(id,null,"LOGIN","USER",id,null);
        return newSession(c,id);
    }
    private Object newSession(Call c,UUID id){
        String token=Crypto.randomToken();
        UUID sid=db.insertId("insert into refresh_sessions(user_id,token_hash,expires_at) values(?,?,now()+interval '7 days') returning id",id,Crypto.sha256(token));
        cookies(c,token,Duration.ofDays(7));
        return Map.of("accessToken",jwt.issue(id,sid),"tokenType","Bearer","expiresIn",JwtService.TTL);
    }
    private void cookies(Call c,String token,Duration max){
        String csrf=token.isEmpty()?"":jwt.csrf(token);
        c.response().addHeader("Set-Cookie",ResponseCookie.from("sg_refresh",token).httpOnly(true).secure(secure).sameSite("Strict").path("/api/v1/auth").maxAge(max).build().toString());
        c.response().addHeader("Set-Cookie",ResponseCookie.from("sg_csrf",csrf).httpOnly(false).secure(secure).sameSite("Strict").path("/").maxAge(max).build().toString());
        c.response().setHeader("Cache-Control","no-store");
    }
    private String checkCsrf(Call c,boolean optional){
        String token=c.cookie("sg_refresh");
        if(token==null||token.isEmpty()){
            if(optional)return null;
            throw ApiException.unauthorized();
        }
        String h=c.request().getHeader("X-CSRF-Token");
        if(!Crypto.equal(h,jwt.csrf(token))||!Crypto.equal(h,c.cookie("sg_csrf")))throw ApiException.denied();
        return token;
    }
    private Object refresh(Call c){
        String token=checkCsrf(c,false);
        var row=db.optional("select s.id,s.user_id from refresh_sessions s join users u on u.id=s.user_id where s.token_hash=? and s.revoked_at is null and s.expires_at>now() and u.status='ACTIVE' for update of s,u",Crypto.sha256(token));
        if(row==null)throw ApiException.unauthorized();
        db.execute("update refresh_sessions set revoked_at=now() where id=?",row.get("id"));
        return newSession(c,Database.id(row.get("userId")));
    }
    private Object logout(Call c){
        String t=checkCsrf(c,true);
        if(t!=null)db.execute("update refresh_sessions set revoked_at=now() where token_hash=? and revoked_at is null",Crypto.sha256(t));
        cookies(c,"",Duration.ZERO);
        return null;
    }
    private Object requestReset(Call c){
        JavaMailSender sender=mail.getIfAvailable();
        if(sender==null||from.isBlank())throw ApiException.unavailable("Password reset email is not configured");
        var row=db.optional("select id,email from users where email=? and status='ACTIVE' for update",email(c.text("email")));
        if(row!=null){
            String token=Crypto.randomToken();
            db.execute("update password_reset_tokens set used_at=now() where user_id=? and used_at is null",row.get("id"));
            db.execute("insert into password_reset_tokens(user_id,token_hash,expires_at) values(?,?,now()+interval '15 minutes')",row.get("id"),Crypto.sha256(token));
            var message=new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(row.get("email").toString());
            message.setSubject("SpecGuard password reset");
            message.setText("Reset within 15 minutes: "+resetUrl+"?token="+token);
            try{
                sender.send(message);
            }
            catch(Exception e){
                /* Generic response prevents account enumeration; retry reset if mail was not received. */
            }
        }
        return null;
    }
    private Object reset(Call c){
        var row=db.optional("select t.id,t.user_id from password_reset_tokens t join users u on u.id=t.user_id where token_hash=? and used_at is null and expires_at>now() and u.status='ACTIVE' for update of t,u",Crypto.sha256(c.text("token")));
        if(row==null)throw ApiException.invalid("Invalid or expired reset token");
        UUID id=Database.id(row.get("userId"));
        setPassword(id,c.text("newPassword"));
        db.execute("update password_reset_tokens set used_at=now() where user_id=? and used_at is null",id);
        return null;
    }
    private Object change(Call c){
        var row=db.one("select password_hash from users where id=? for update",c.user());
        if(!encoder.matches(c.text("currentPassword"),row.get("passwordHash").toString()))throw ApiException.unauthorized();
        setPassword(c.user(),c.text("newPassword"));
        db.execute("update password_reset_tokens set used_at=now() where user_id=? and used_at is null",c.user());
        cookies(c,"",Duration.ZERO);
        return null;
    }
    private void setPassword(UUID id,String pass){
        db.execute("update users set password_hash=?,version=version+1 where id=?",encoder.encode(pass),id);
        db.execute("update refresh_sessions set revoked_at=now() where user_id=? and revoked_at is null",id);
        access.audit(id,null,"CHANGE_PASSWORD","USER",id,null);
    }
    private Object profile(Call c){
        var u=user(c.user());
        c.etag(u.get("version"));
        return u;
    }
    private Object update(Call c){
        if(c.text("fullName").isBlank())throw ApiException.invalid("Name required");
        var u=db.one("select version from users where id=? for update",c.user());
        c.match(u);
        db.execute("update users set full_name=?,version=version+1 where id=?",c.text("fullName").strip(),c.user());
        return profile(c);
    }
}
