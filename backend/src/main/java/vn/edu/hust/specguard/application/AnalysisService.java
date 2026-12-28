package vn.edu.hust.specguard.application;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.specguard.api.*;
import vn.edu.hust.specguard.infrastructure.Database;
import vn.edu.hust.specguard.security.Crypto;
@Service
public class AnalysisService {
    private final Database db;
    private final Access access;
    public AnalysisService(Database db,Access access){
        this.db=db;
        this.access=access;
    }
    static final String JOB="select j.id,j.snapshot_id,j.policy_id,j.config_id,j.strategy,j.status,j.attempts,a.id result_id,j.error_message,j.created_at,j.finished_at,coalesce((select jsonb_agg(v.spec_version_id order by v.spec_version_id) from job_spec_versions v where v.job_id=j.id),'[]'::jsonb) spec_version_ids from analysis_jobs j left join analysis_results a on a.job_id=j.id";
    static final String ANALYSIS="select id,job_id,snapshot_id,summary,model,prompt_version,freshness,context_complete,created_at from analysis_results";
    @Transactional public Object handle(Call c){
        String op=c.operation();
        if(op.equals("requestAnalysis"))return request(c);
        if(op.equals("getJob")){
            UUID id=c.id("jobId");
            access.resource("job",id,c,false);
            return job(id);
        }
        if(op.equals("listAnalyses")){
            UUID pr=c.id("prId");
            access.resource("pull",pr,c,false);
            return db.page(ANALYSIS+" where snapshot_id in (select id from pr_snapshots where pr_id=?) order by created_at desc,id",c.page(),c.size(),pr);
        }
        UUID a=c.id("analysisId");
        access.resource("analysis",a,c,false);
        return switch(op){
            case "getAnalysis"->db.one(ANALYSIS+" where id=?",a);
            case "getRisk"->db.one("select r.score,r.level,r.reasons,r.feature_mask,r.features,j.policy_id from risk_assessments r join analysis_results a on a.id=r.analysis_id join analysis_jobs j on j.id=a.job_id where a.id=?",a);
            case "listFindings"->db.page("select id,message,severity,path,line_number,side,verified from review_findings where analysis_id=? order by id",c.page(),c.size(),a);
            case "getCompliance"->db.page("select s.criterion_id,s.spec_version_id,s.ai_status,s.evidence,(select h.status from human_assessments h where h.analysis_id=s.analysis_id and h.criterion_id=s.criterion_id order by h.created_at desc,h.id desc limit 1) human_status from spec_assessments s where s.analysis_id=? order by s.criterion_id",c.page(),c.size(),a);
            case "getImpactLabels"->throw new ApiException(501,"FEATURE_NOT_IMPLEMENTED","Impact labels are P1");
            default->throw new IllegalArgumentException();
        }
        ;
    }
    private Object request(Call c){
        UUID pr=c.id("prId"),project=access.resource("pull",pr,c,true);
        String strategy=c.text("strategy","HYBRID");
        if(!Set.of("RULE_BASED","HYBRID","LLM_ONLY").contains(strategy))throw ApiException.invalid("Invalid strategy");
        var pull=db.one("select current_snapshot_id from pull_requests where id=? for update",pr);
        if(pull.get("currentSnapshotId")==null)throw ApiException.conflict("Synchronize pull request first");
        UUID snapshot=Database.id(pull.get("currentSnapshotId"));
        var linked=db.rows("select l.spec_version_id,v.status from pr_spec_links l join spec_versions v on v.id=l.spec_version_id where l.pr_id=? order by l.spec_version_id",pr);
        if(linked.isEmpty()||linked.stream().anyMatch(r->!"APPROVED".equals(r.get("status"))))throw ApiException.conflict("Link an approved specification first");
        var versions=linked.stream().map(r->Database.id(r.get("specVersionId"))).toList();
        UUID policy=Database.id(db.one("select id from risk_policies where project_id=? order by version desc limit 1",project).get("id"));
        UUID config=Database.id(db.one("select id from ai_configurations order by version desc limit 1").get("id"));
        if(!strategy.equals("RULE_BASED") && db.count("select count(*) from ai_configurations where id=? and enabled and quota>0 and provider='GEMINI'",config)!=1)throw ApiException.unavailable("Configure Gemini first");
        String model=strategy.equals("RULE_BASED")?null:c.nullable("model");
        if(model!=null&&!GeminiEngine.liteModel(model))throw ApiException.invalid("Chỉ hỗ trợ lựa chọn Flash-Lite.");
        String fingerprint=Crypto.sha256(project+"|"+snapshot+"|"+versions+"|"+policy+"|"+config+"|"+strategy+(model==null?"":"|"+model));
        var previous=db.optional("select id from analysis_jobs where fingerprint=? and status in ('PENDING','RUNNING')",fingerprint);
        UUID job;
        if(previous!=null)job=Database.id(previous.get("id"));
        else{
            job=db.insertId("insert into analysis_jobs(project_id,snapshot_id,policy_id,config_id,requested_by,strategy,fingerprint,requested_model) values(?,?,?,?,?,?,?,?) returning id",project,snapshot,policy,config,c.user(),strategy,fingerprint,model);
            for(UUID v:versions)db.execute("insert into job_spec_versions(job_id,spec_version_id,project_id) values(?,?,?)",job,v,project);
            db.execute("insert into outbox_events(job_id,attempt_no) values(?,1)",job);
            access.audit(c.user(),project,"REQUEST_ANALYSIS","JOB",job,null);
        }
        c.location("/jobs/"+job);
        return job(job);
    }
    private Object job(UUID id){
        return db.one(JOB+" where j.id=?",id);
    }
}
