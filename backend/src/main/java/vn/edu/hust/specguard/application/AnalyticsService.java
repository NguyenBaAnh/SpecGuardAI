package vn.edu.hust.specguard.application;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.specguard.api.*;
import vn.edu.hust.specguard.domain.JacocoReader;
import vn.edu.hust.specguard.infrastructure.*;
import vn.edu.hust.specguard.security.SecretStore;
@Service
public class AnalyticsService {
    private final Database db;
    private final Access access;
    private final GitProvider git;
    private final SecretStore secrets;
    private static final String COVERAGE="select id,repository_id,commit_sha,line_covered,line_missed,branch_covered,branch_missed,line_coverage*100 line_coverage,branch_coverage*100 branch_coverage,imported_at from v_coverage_ratios";
    public AnalyticsService(Database db,Access access,GitProvider git,SecretStore secrets){
        this.db=db;
        this.access=access;
        this.git=git;
        this.secrets=secrets;
    }
    @Transactional public Object handle(Call c){
        if(c.operation().equals("dashboard"))return dashboard(c);
        UUID repo=c.id("repositoryId");
        boolean write=c.operation().equals("importCoverage");
        UUID p=access.resource("repo",repo,c,write,write?new String[]{
            "LEAD"
        }
        :new String[0]);
        String sha=c.query("commitSha");
        if(sha!=null&&!sha.matches("[0-9a-f]{40}"))throw ApiException.invalid("Invalid commit SHA");
        if(!write)return sha==null?db.page(COVERAGE+" where repository_id=? order by imported_at desc,id",c.page(),c.size(),repo):db.page(COVERAGE+" where repository_id=? and commit_sha=? order by imported_at desc,id",c.page(),c.size(),repo,sha);
        if(sha==null||c.file()==null||c.file().isEmpty()||c.file().getSize()>5*1024*1024)throw ApiException.invalid("Provide commitSha and JaCoCo XML <=5 MiB");
        var r=db.one("select * from repository_connections where id=? and active",repo);
        git.commit(r.get("owner").toString(),r.get("name").toString(),sha,secrets.read("GITHUB",(String)r.get("credentialRef")));
        JacocoReader.Counts counts;
        try(var in=c.file().getInputStream()){
            counts=JacocoReader.parse(in);
        }
        catch(Exception e){
            throw ApiException.invalid("Invalid JaCoCo report");
        }
        UUID id=db.insertId("insert into coverage_reports(repository_id,commit_sha,line_covered,line_missed,branch_covered,branch_missed,imported_by) values(?,?,?,?,?,?,?) returning id",repo,sha,counts.lineCovered(),counts.lineMissed(),counts.branchCovered(),counts.branchMissed(),c.user());
        access.audit(c.user(),p,"IMPORT_COVERAGE","COVERAGE",id,null);
        return db.one(COVERAGE+" where id=?",id);
    }
    private Object dashboard(Call c){
        UUID p=c.id("projectId");
        access.project(p,c.user(),false);
        OffsetDateTime from,to;
        try{
            from=OffsetDateTime.parse(c.query("from"));
            to=OffsetDateTime.parse(c.query("to"));
        }
        catch(Exception e){
            throw ApiException.invalid("Provide from/to as RFC3339 timestamps");
        }
        if(!from.isBefore(to))throw ApiException.invalid("from must precede to");
        String filter=c.query("repositoryId");
        UUID repo=filter==null?null:UUID.fromString(filter);
        if(repo!=null)db.one("select id from repository_connections where id=? and project_id=?",repo,p);
        String f=" where project_id=? and opened_at>=? and opened_at<?"+(repo==null?"":" and repository_id=?");
        Object[] args=repo==null?new Object[]{
            p,from,to
        }
        :new Object[]{
            p,from,to,repo
        }
        ;
        var m=db.one("select count(*) filter(where first_human_review_at is not null) reviewed_pr_count,count(*) filter(where first_human_review_at is not null and changes_requested) rework_pr_count,avg(extract(epoch from first_human_review_at-opened_at)/3600) average_first_review_hours,100.0*count(*) filter(where first_human_review_at is not null and changes_requested)/nullif(count(*) filter(where first_human_review_at is not null),0) rework_rate from v_pr_review_metrics"+f,args);
        var dist=new LinkedHashMap<String,Object>();
        for(String s:List.of("LOW","MEDIUM","HIGH","CRITICAL","unanalysed"))dist.put(s,0L);
        String rf=" where p.project_id=? and p.opened_at>=? and p.opened_at<?"+(repo==null?"":" and p.repository_id=?");
        for(var row:db.rows("select coalesce(r.level,'unanalysed') level,count(*) n from pull_requests p left join v_latest_current_risk r on r.pr_id=p.id"+rf+" group by r.level",args))dist.put(row.get("level").toString(),row.get("n"));
        String cq=COVERAGE+" where repository_id in (select id from repository_connections where project_id=?"+(repo==null?"":" and id=?")+") and imported_at>=? and imported_at<? order by imported_at,id";
        var trend=db.rows(cq,repo==null?new Object[]{
            p,from,to
        }
        :new Object[]{
            p,repo,from,to
        }
        );
        var out=new LinkedHashMap<>(m);
        out.put("from",from);
        out.put("to",to);
        out.put("riskDistribution",dist);
        out.put("coverageTrend",trend);
        return out;
    }
}
