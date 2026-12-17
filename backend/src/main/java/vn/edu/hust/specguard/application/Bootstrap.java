package vn.edu.hust.specguard.application;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.specguard.infrastructure.Database;
@Component
public class Bootstrap implements ApplicationRunner {
    private final Database db;
    private final PasswordEncoder encoder;
    private final String email,password;
    public Bootstrap(Database db,PasswordEncoder encoder,@Value("${specguard.admin-email}") String email,@Value("${specguard.admin-password}") String password){
        this.db=db;
        this.encoder=encoder;
        this.email=email;
        this.password=password;
    }
    @Override @Transactional public void run(ApplicationArguments args){
        if(email.isBlank()&&password.isBlank())return;
        if(email.isBlank()||password.length()<12)throw new IllegalStateException("Bootstrap admin requires email and >=12 character password");
        db.jdbc().queryForList("select pg_advisory_xact_lock(811001)");
        if(db.count("select count(*) from users where system_role='ADMIN'")==0){
            if(db.count("select count(*) from users where email=?",IdentityService.email(email))!=0)throw new IllegalStateException("Bootstrap admin email already registered; no automatic elevation");
            db.execute("insert into users(email,password_hash,full_name,system_role) values(?,?,?,'ADMIN')",IdentityService.email(email),encoder.encode(password),"System Administrator");
        }
    }
}
