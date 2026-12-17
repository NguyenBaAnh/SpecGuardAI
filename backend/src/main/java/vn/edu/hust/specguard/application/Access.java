package vn.edu.hust.specguard.application;
import java.util.*;
import org.springframework.stereotype.Component;
import vn.edu.hust.specguard.api.*;
import vn.edu.hust.specguard.infrastructure.Database;
@Component
public class Access {
    private final Database db;
    public Access(Database db){
        this.db=db;
    }
    public void admin(UUID user){
        if(user==null||db.count("select count(*) from users where id=? and status='ACTIVE' and system_role='ADMIN'",user)!=1)throw ApiException.denied();
    }
    public void project(UUID project,UUID user,boolean write,String...roles){
        if(write)db.one("select id from projects where id=? for update",project);
        var p=db.optional("select p.archived,m.role from projects p join project_members m on m.project_id=p.id join users u on u.id=m.user_id where p.id=? and m.user_id=? and u.status='ACTIVE'",project,user);
        if(p==null)throw ApiException.missing();
        if(roles.length>0&&!Arrays.asList(roles).contains(p.get("role")))throw ApiException.denied();
        if(write&&Boolean.TRUE.equals(p.get("archived")))throw ApiException.conflict("Project archived");
    }
    public UUID projectOf(String resource,UUID id){
        String q=switch(resource){
            case "spec"->"select project_id from specifications where id=?";
            case "version"->"select project_id from spec_versions where id=?";
            case "repo"->"select project_id from repository_connections where id=?";
            case "pull"->"select project_id from pull_requests where id=?";
            case "snapshot"->"select project_id from pr_snapshots where id=?";
            case "job"->"select project_id from analysis_jobs where id=?";
            case "analysis"->"select j.project_id from analysis_results a join analysis_jobs j on j.id=a.job_id where a.id=?";
            case "finding"->"select j.project_id from review_findings f join analysis_results a on a.id=f.analysis_id join analysis_jobs j on j.id=a.job_id where f.id=?";
            case "test"->"select j.project_id from test_candidates t join analysis_results a on a.id=t.analysis_id join analysis_jobs j on j.id=a.job_id where t.id=?";
            default->throw new IllegalArgumentException("Unknown resource");
        }
        ;
        return Database.id(db.one(q,id).get("projectId"));
    }
    public UUID resource(String kind,UUID id,Call call,boolean write,String...roles){
        UUID p=projectOf(kind,id);
        project(p,call.user(),write,roles);
        return p;
    }
    public void audit(UUID actor,UUID project,String action,String resource,UUID id,String detail){
        db.execute("insert into audit_entries(actor_id,project_id,action,resource_type,resource_id,outcome,detail) values(?,?,?,?,?,'SUCCESS',?)",actor,project,action,resource,id,detail);
    }
    public Map<String,Object> currentAnalysis(UUID id,boolean requireCurrent){
        var row=db.one("select a.* from analysis_results a where a.id=?",id);
        if(requireCurrent&&(!"CURRENT".equals(row.get("freshness"))||db.count("select count(*) from analysis_results a join pr_snapshots s on s.id=a.snapshot_id join pull_requests p on p.id=s.pr_id where a.id=? and p.current_snapshot_id=s.id and not exists (select spec_version_id from job_spec_versions where job_id=a.job_id except select spec_version_id from pr_spec_links where pr_id=p.id) and not exists (select spec_version_id from pr_spec_links where pr_id=p.id except select spec_version_id from job_spec_versions where job_id=a.job_id)",id)!=1))throw ApiException.conflict("Analysis is stale");
        return row;
    }
}
