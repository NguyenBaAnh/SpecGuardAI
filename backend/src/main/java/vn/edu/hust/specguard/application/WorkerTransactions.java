package vn.edu.hust.specguard.application;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.specguard.infrastructure.*;
import vn.edu.hust.specguard.domain.*;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.concurrent.TimeUnit;
@Service
public class WorkerTransactions {
    private final Database db;
    private final RabbitTemplate rabbit;
    private final RiskStrategy risk=new RuleBasedRiskStrategy();
    public WorkerTransactions(Database db,RabbitTemplate rabbit){
        this.db=db;
        this.rabbit=rabbit;
    }
    @Transactional public void publishOne(){
        var row=db.optional("select o.id,o.job_id,o.attempt_no from outbox_events o join analysis_jobs j on j.id=o.job_id where o.published_at is null and j.status='PENDING' and o.attempt_no=j.attempts+1 order by o.created_at limit 1 for update of o skip locked");
        if(row==null)return;
        try{
            var correlation=new CorrelationData(row.get("id").toString());
            rabbit.setMandatory(true);
            rabbit.convertAndSend("",QueueConfiguration.QUEUE,row.get("jobId")+":"+row.get("attemptNo"),correlation);
            var confirm=correlation.getFuture().get(5,TimeUnit.SECONDS);
            if(confirm.isAck()&&correlation.getReturned()==null)db.execute("update outbox_events set published_at=now() where id=?",row.get("id"));
        }
        catch(InterruptedException e){
            Thread.currentThread().interrupt();
        }
        catch(Exception e){
            /* Outbox stays unpublished; retry next cycle. */
        }
    }
    @Transactional public UUID claim(UUID job,int attempt){
        UUID lease=UUID.randomUUID();
        int n=db.execute("update analysis_jobs set status='RUNNING',attempts=attempts+1,lease_token=?,lease_until=now()+interval '3 minutes',error_message=null where id=? and status='PENDING' and attempts=? and attempts<3",lease,job,attempt-1);
        return n==1?lease:null;
    }
    @Transactional public void complete(UUID job,UUID lease,JsonNode output){
        var initial=db.one("select project_id from analysis_jobs where id=?",job);
        db.one("select id from projects where id=? for update",initial.get("projectId"));
        var j=db.optional("select * from analysis_jobs where id=? and status='RUNNING' and lease_token=? and lease_until>now() for update",job,lease);
        if(j==null)return;
        UUID snapshot=Database.id(j.get("snapshotId"));
        var snap=db.one("select * from pr_snapshots where id=?",snapshot);
        var files=db.rows("select path,patch,additions,deletions,completeness from changed_files where snapshot_id=? order by path",snapshot);
        var policy=db.one("select * from risk_policies where id=?",j.get("policyId"));
        var weights=new LinkedHashMap<String,BigDecimal>();
        for(String k:List.of("Size","Criticality","TestGap","Complexity","Spec","Llm"))weights.put(Character.toLowerCase(k.charAt(0))+k.substring(1),decimal(policy.get("w"+k)));
        var features=new LinkedHashMap<String,BigDecimal>();
        long churn=files.stream().mapToLong(f->((Number)f.get("additions")).longValue()+((Number)f.get("deletions")).longValue()).sum();
        boolean complete=Boolean.TRUE.equals(snap.get("complete"));
        boolean source=files.stream().anyMatch(f->isJavaSource(f.get("path").toString()));
        boolean tests=files.stream().anyMatch(f->isJavaTest(f.get("path").toString()));
        features.put("size",BigDecimal.valueOf(Math.min(100,100.0*churn/500)));
        if(complete&&source)features.put("testGap",BigDecimal.valueOf(tests?30:80));
        var patterns=(JsonNode)policy.get("criticalModules");
        if(complete&&!patterns.isEmpty()){
            boolean critical=files.stream().anyMatch(f->{
                for(var path:patterns)if(f.get("path").toString().startsWith(path.asText()))return true;return false;
            }
            );
            features.put("criticality",BigDecimal.valueOf(critical?100:0));
        }
        if(output!=null){
            features.put("llm",BigDecimal.valueOf(output.path("risk").asInt()));
            if("LLM_ONLY".equals(j.get("strategy"))){features.keySet().retainAll(Set.of("llm"));weights.replaceAll((k,v)->k.equals("llm")?BigDecimal.ONE:BigDecimal.ZERO);}
        }
        var result=risk.calculate(weights,features,decimal(policy.get("mediumAt")),decimal(policy.get("highAt")),decimal(policy.get("criticalAt")));
        var reasons=new ArrayList<String>();
        reasons.add("Rule-based: observed churn "+churn+" lines in "+files.size()+" files.");
        if(source&&!tests)reasons.add("No changed Java test file detected; heuristic, not code coverage.");
        if(!complete)reasons.add("Diff incomplete; observed features may underestimate risk.");
        if(output==null)reasons.add("No LLM or semantic compliance assessment in rule-only mode.");
        else reasons.add("LLM risk is advisory, not a calibrated probability.");
        boolean current=db.count("select count(*) from pull_requests p where p.id=? and p.current_snapshot_id=? and not exists(select spec_version_id from job_spec_versions where job_id=? except select spec_version_id from pr_spec_links where pr_id=p.id) and not exists(select spec_version_id from pr_spec_links where pr_id=p.id except select spec_version_id from job_spec_versions where job_id=?)",snap.get("prId"),snapshot,job,job)==1;
        UUID analysis=db.insertId("insert into analysis_results(job_id,snapshot_id,summary,model,prompt_version,freshness,context_complete,test_gaps) values(?,?,?,?,?,?,?,?::jsonb) returning id",job,snapshot,output==null?String.join(" ",reasons):output.path("summary").asText(),output==null?"rule-based":j.get("requestedModel")!=null?j.get("requestedModel"):db.one("select model from ai_configurations where id=?",j.get("configId")).get("model"),output==null?"rules-v1":"gemini-v13",current?"CURRENT":"STALE",complete,db.json(source&&!tests?List.of(Map.of("kind","NO_CHANGED_TEST","heuristic",true)):List.of()));
        db.execute("insert into risk_assessments(analysis_id,score,level,reasons,feature_mask,features) values(?,?,?,?::jsonb,?::jsonb,?::jsonb)",analysis,result.score(),result.level(),db.json(reasons),db.json(result.featureMask()),db.json(features));
        for(var c:db.rows("select c.id,c.spec_version_id from acceptance_criteria c join job_spec_versions v on v.spec_version_id=c.spec_version_id where v.job_id=?",job)){
            String status="UNKNOWN", evidence=null;
            if(output!=null&&complete)for(JsonNode a:output.path("compliance")){
                if(!c.get("id").toString().equals(a.path("criterionId").asText()))continue;
                String st=a.path("status").asText(),ev=a.path("evidence").asText();
                if(Set.of("SATISFIED","PARTIAL","NOT_SATISFIED").contains(st)&&!ev.isBlank()&&ev.length()<=4000){status=st;evidence=db.json(Map.of("claim",ev,"verified",false)).toString();}break;
            }
            db.execute("insert into spec_assessments(analysis_id,job_id,criterion_id,spec_version_id,ai_status,evidence) values(?,?,?,?,?,?::jsonb)",analysis,job,c.get("id"),c.get("specVersionId"),status,evidence);
        }
        if(source&&!tests)db.execute("insert into review_findings(analysis_id,message,severity,category,verified) values(?,?,'MEDIUM','TEST_GAP',false)",analysis,"No changed test file observed; inspect existing tests and actual coverage.");
        if(output!=null)persistAi(analysis,job,output,files,complete);
        db.execute("update analysis_jobs set status='COMPLETED',finished_at=now(),lease_token=null,lease_until=null where id=? and lease_token=?",job,lease);
    }
    private void persistAi(UUID analysis,UUID job,JsonNode out,List<Map<String,Object>> files,boolean complete){
        int n=0;
        for(JsonNode f:out.path("findings")){
            if(n++>=10)break;
            String severity=f.path("severity").asText(),side=f.path("side").asText(),path=f.path("path").asText(),message=f.path("message").asText();
            int line=f.path("line").asInt(-1);
            if(!Set.of("LOW","MEDIUM","HIGH","CRITICAL").contains(severity)||!Set.of("BASE","HEAD").contains(side)||message.isBlank()||message.length()>4000)continue;
            if(files.stream().noneMatch(x->path.equals(x.get("path"))&&DiffInspector.hasLine((String)x.get("patch"),side,line)))continue;
            db.execute("insert into review_findings(analysis_id,message,severity,path,line_number,side,verified,category) values(?,?,?,?,?,?,false,'AI')",analysis,message,severity,path,line,side);
        }
        // Initial compliance rows are immutable: insert AI assessments instead of updating them.
        n=0;
        for(JsonNode t:out.path("tests")){
            if(n++>=5)break;
            UUID criterion;try{criterion=UUID.fromString(t.path("criterionId").asText());}catch(Exception e){continue;}
            if(db.count("select count(*) from spec_assessments where analysis_id=? and criterion_id=?",analysis,criterion)!=1)continue;
            String code=t.path("code").asText(),title=t.path("title").asText();
            if(title.isBlank()||title.length()>300||code.length()>16000||!code.contains("@Test")||!code.contains("org.junit.jupiter")||code.matches("(?s).*(Runtime|ProcessBuilder|java\\.io|java\\.net|java\\.nio|System\\.|reflect|ClassLoader).*" )||!t.has("input")||!t.hasNonNull("expected"))continue;
            UUID id=db.insertId("insert into test_candidates(analysis_id) values(?) returning id",analysis);
            db.execute("insert into test_revisions(candidate_id,number,title,code) values(?,1,?,?)",id,title,code);
            String exception=expectedException(code,t.get("expected"));
            db.execute("insert into test_data(candidate_id,revision,input_json,expected_json,exception_type,needs_confirmation) values(?,1,?::jsonb,?::jsonb,?,true)",id,db.json(t.get("input").isObject()?t.get("input"):Map.of("value",t.get("input"))),exception==null?db.json(t.get("expected")):null,exception);
            db.execute("insert into test_revision_criteria(candidate_id,revision,analysis_id,criterion_id) values(?,1,?,?)",id,analysis,criterion);
        }
    }
    // The PR prompt puts exception names in expected. Require a matching JUnit assertion.
    static String expectedException(String code,JsonNode expected){
        if(!expected.isTextual())return null;
        String name=expected.textValue().strip();
        if(name.length()>255||!name.matches("[\\w$]+(?:\\.[\\w$]+)*"))return null;
        var assertion=java.util.regex.Pattern.compile("\\bassertThrows(?:Exactly)?\\s*\\(\\s*([\\w.$]+)\\s*\\.class\\s*,").matcher(code);
        while(assertion.find()){
            String type=assertion.group(1);
            if(type.equals(name)||type.endsWith("."+name))return type;
        }
        return null;
    }
    private static BigDecimal decimal(Object v){
        return new BigDecimal(v.toString());
    }
    private static boolean isJavaSource(String p){
        return p.endsWith(".java")&&!isJavaTest(p);
    }
    private static boolean isJavaTest(String p){
        return p.endsWith(".java")&&(p.contains("/src/test/")||p.startsWith("src/test/")||p.endsWith("Test.java")||p.endsWith("Tests.java"));
    }
    @Transactional public void fail(UUID job,UUID lease,String message){fail(job,lease,message,true);}
    @Transactional public void fail(UUID job,UUID lease,String message,boolean retry){
        var row=db.optional("select attempts from analysis_jobs where id=? and status='RUNNING' and lease_token=? for update",job,lease);
        if(row==null)return;
        int attempts=((Number)row.get("attempts")).intValue();
        if(!retry||attempts>=3)db.execute("update analysis_jobs set status='FAILED',error_message=?,finished_at=now(),lease_token=null,lease_until=null where id=?",message,job);
        else{
            db.execute("update analysis_jobs set status='PENDING',error_message=?,lease_token=null,lease_until=null where id=?",message,job);
            db.execute("insert into outbox_events(job_id,attempt_no) values(?,?) on conflict do nothing",job,attempts+1);
        }
    }
    @Transactional public void recover(){
        for(var row:db.rows("select id,lease_token from analysis_jobs where status='RUNNING' and lease_until<now() order by lease_until limit 20 for update skip locked"))fail(Database.id(row.get("id")),Database.id(row.get("leaseToken")),"Worker lease expired");
        db.execute("update outbox_events o set published_at=null from analysis_jobs j where o.job_id=j.id and j.status='PENDING' and o.attempt_no=j.attempts+1 and o.published_at<now()-interval '5 minutes'");
    }
}
