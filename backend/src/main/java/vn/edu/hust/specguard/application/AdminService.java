package vn.edu.hust.specguard.application;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.specguard.api.*;
import vn.edu.hust.specguard.infrastructure.Database;
import vn.edu.hust.specguard.security.SecretStore;
@Service
public class AdminService {
    private final Database db;
    private final Access access;
    private final SecretStore secrets;
    private static final String CONFIG="select id,version,provider,model,timeout_seconds,quota,enabled,prompt_version from ai_configurations";
    private static final String AUDIT="select id,actor_id,project_id,action,resource_type,resource_id,outcome,created_at from audit_entries";
    public AdminService(Database db,Access access,SecretStore secrets){
        this.db=db;
        this.access=access;
        this.secrets=secrets;
    }
    @Transactional public Object handle(Call c){
        if(c.operation().equals("projectLogs")){
            UUID p=c.id("projectId");
            access.project(p,c.user(),false,"LEAD");
            return db.page(AUDIT+" where project_id=? order by created_at desc,id",c.page(),c.size(),p);
        }
        access.admin(c.user());
        return switch(c.operation()){
            case "listUsers"->db.page("select "+IdentityService.USER_COLUMNS+" from users order by email,id",c.page(),c.size());
            case "listAiConfigs"->db.page(CONFIG+" order by version desc",c.page(),c.size());
            case "audit"->db.page(AUDIT+" order by created_at desc,id",c.page(),c.size());
            case "manageAccount"->{
                UUID id=c.id("userId");
                db.jdbc().queryForList("select pg_advisory_xact_lock(811001)");
                access.admin(c.user());
                var row=db.one("select "+IdentityService.USER_COLUMNS+" from users where id=? for update",id);
                c.match(row);
                String status=c.text("status"),role=c.text("systemRole");
                if("ACTIVE".equals(row.get("status"))&&"ADMIN".equals(row.get("systemRole"))&&(!status.equals("ACTIVE")||!role.equals("ADMIN"))&&db.count("select count(*) from users where status='ACTIVE' and system_role='ADMIN'")==1)throw ApiException.conflict("Cannot remove last active admin");
                db.execute("update users set status=?,system_role=?,version=version+1 where id=?",status,role,id);
                if(!status.equals("ACTIVE")||!role.equals(row.get("systemRole")))db.execute("update refresh_sessions set revoked_at=now() where user_id=? and revoked_at is null",id);
                access.audit(c.user(),null,"MANAGE_ACCOUNT","USER",id,null);
                var updated=db.one("select "+IdentityService.USER_COLUMNS+" from users where id=?",id);
                c.etag(updated.get("version"));
                yield updated;
            }
            case "configureAi"->{
                db.jdbc().queryForList("select pg_advisory_xact_lock(811002)");
                String key=c.text("apiKey");
                if(key.isBlank())throw ApiException.invalid("API key is required");
                String ref=secrets.store("GEMINI",key);
                long version=db.count("select coalesce(max(version),0)+1 from ai_configurations");
                UUID id=db.insertId("insert into ai_configurations(version,provider,model,timeout_seconds,quota,enabled,secret_ref,prompt_version) values(?,?,?,?,?,?,?,?) returning id",version,c.text("provider"),c.text("model"),c.body().path("timeoutSeconds").intValue(),c.body().path("quota").intValue(),c.body().path("enabled").asBoolean(),ref,c.text("promptVersion"));
                access.audit(c.user(),null,"CONFIGURE_AI","AI_CONFIGURATION",id,null);
                yield db.one(CONFIG+" where id=?",id);
            }
            default->throw new IllegalArgumentException();
        }
        ;
    }
}
