package vn.edu.hust.specguard.application;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.specguard.api.*;
import vn.edu.hust.specguard.infrastructure.Database;
import vn.edu.hust.specguard.domain.DiffInspector;
@Service
public class ReviewService {
    private final Database db;
    private final Access access;
    private static final String REVISION="select r.number,(select d.reason from test_decisions d where d.candidate_id=r.candidate_id and d.revision=r.number and d.status='REJECTED') rejection_reason,(select d.reason from test_decisions d where d.candidate_id=r.candidate_id and d.revision=r.number-1 and d.status='REJECTED') previous_rejection_reason,r.editor_id,r.created_at,r.title,r.code,coalesce((select jsonb_agg(x.criterion_id order by x.criterion_id) from test_revision_criteria x where x.candidate_id=r.candidate_id and x.revision=r.number),'[]'::jsonb) criterion_ids,coalesce((select jsonb_agg(jsonb_build_object('input',d.input_json,'expected',d.expected_json,'exceptionType',d.exception_type,'needsConfirmation',d.needs_confirmation) order by d.id) from test_data d where d.candidate_id=r.candidate_id and d.revision=r.number),'[]'::jsonb) data from test_revisions r";
    private static final String TEST="select id,analysis_id,status,current_revision,version from test_candidates";
    public ReviewService(Database db,Access access){
        this.db=db;
        this.access=access;
    }
    @Transactional public Object handle(Call c){
        String op=c.operation();
        if(c.path().containsKey("findingId")){
            UUID f=c.id("findingId"),p=access.resource("finding",f,c,true,"REVIEWER","LEAD");
            UUID a=Database.id(db.one("select analysis_id from review_findings where id=?",f).get("analysisId"));
            access.currentAnalysis(a,true);
            UUID id=db.insertId("insert into finding_decisions(finding_id,actor_id,status,comment) values(?,?,?,?) returning id",f,c.user(),c.text("status"),c.text("comment"));
            access.audit(c.user(),p,"CONFIRM_FINDING","FINDING",f,null);
            return db.one("select id,finding_id,actor_id,status,comment,created_at from finding_decisions where id=?",id);
        }
        if(c.path().containsKey("snapshotId")){
            UUID s=c.id("snapshotId");
            boolean write=op.equals("comment");
            UUID p=access.resource("snapshot",s,c,write,write?new String[]{
                "REVIEWER","LEAD"
            }
            :new String[0]);
            String columns="select id,snapshot_id,author_id,created_at,comment_text,path,line_number,side from manual_comments";
            if(!write){
                var pg=db.page(columns+" where snapshot_id=? order by created_at,id",c.page(),c.size(),s);
                var items=new ArrayList<Object>();
                for(Object v:(List<?>)pg.get("items")){
                    @SuppressWarnings("unchecked") var item=(Map<String,Object>)v;
                    items.add(cleanComment(item));
                }
                pg=new LinkedHashMap<>(pg);
                pg.put("items",items);
                return pg;
            }
            String path=c.nullable("path"),side=c.nullable("side");
            Integer line=c.body().hasNonNull("lineNumber")?c.body().path("lineNumber").intValue():null;
            if(path!=null||side!=null||line!=null){
                if(path==null||side==null||line==null)throw ApiException.invalid("Provide path, lineNumber and side together");
                var row=db.optional("select patch from changed_files where snapshot_id=? and path=?",s,path);
                if(row==null||!DiffInspector.hasLine((String)row.get("patch"),side,line))throw ApiException.invalid("Line is not present in this snapshot diff");
            }
            UUID id=db.insertId("insert into manual_comments(snapshot_id,author_id,comment_text,path,line_number,side) values(?,?,?,?,?,?) returning id",s,c.user(),c.text("commentText"),path,line,side);
            access.audit(c.user(),p,"COMMENT","SNAPSHOT",s,null);
            return cleanComment(db.one(columns+" where id=?",id));
        }
        if(c.path().containsKey("testId"))return test(c);
        UUID a=c.id("analysisId");
        boolean write=Set.of("assessCriterion","decideReview").contains(op);
        boolean export=op.equals("exportTests");
        boolean create=op.equals("createCandidate");
        UUID p=access.resource("analysis",a,c,write||export||create,write?new String[]{
            "REVIEWER","LEAD"
        }
        :new String[0]);
        if(write||export||create)access.currentAnalysis(a,true);
        return switch(op){
            case "assessCriterion"->{
                UUID ac=c.id("criterionId");
                db.one("select criterion_id from spec_assessments where analysis_id=? and criterion_id=?",a,ac);
                UUID id=db.insertId("insert into human_assessments(analysis_id,criterion_id,actor_id,status,reason) values(?,?,?,?,?) returning id",a,ac,c.user(),c.text("status"),c.text("reason"));
                access.audit(c.user(),p,"ASSESS_CRITERION","ANALYSIS",a,null);
                yield db.one("select id,criterion_id,actor_id,status,reason,created_at from human_assessments where id=?",id);
            }
            case "decideReview"->{
                UUID id=db.insertId("insert into review_decisions(analysis_id,reviewer_id,decision,note) values(?,?,?,?) returning id",a,c.user(),c.text("decision"),c.text("note"));
                access.audit(c.user(),p,"REVIEW_DECISION","ANALYSIS",a,null);
                yield db.one("select id,reviewer_id,created_at,decision,note from review_decisions where id=?",id);
            }
            case "listReviewDecisions"->db.page("select id,reviewer_id,created_at,decision,note from review_decisions where analysis_id=? order by created_at desc,id",c.page(),c.size(),a);
            case "createCandidate"->{
                if(c.body().path("data").isEmpty())throw ApiException.invalid("Cần nhập dữ liệu kiểm thử.");
                UUID id=db.insertId("insert into test_candidates(analysis_id) values(?) returning id",a);
                saveRevision(c,id,1,a);
                access.audit(c.user(),p,"CREATE_TEST","TEST",id,null);
                var row=db.one(TEST+" where id=?",id);
                c.etag(row.get("version"));
                c.location("/tests/"+id);
                yield attach(row);
            }
            case "listTests"->{
                var pg=db.page(TEST+" where analysis_id=? order by id",c.page(),c.size(),a);
                var list=new ArrayList<Map<String,Object>>();
                for(Object r:(List<?>)pg.get("items")){
                    @SuppressWarnings("unchecked") Map<String,Object> row=(Map<String,Object>)r;
                    list.add(attach(row));
                }
                var output=new LinkedHashMap<>(pg);
                output.put("items",list);
                yield output;
            }
            case "exportTests"->export(c,a,p);
            default->throw new IllegalArgumentException();
        }
        ;
    }
    private Map<String,Object> cleanComment(Map<String,Object> row){
        var out=new LinkedHashMap<>(row);
        for(String k:List.of("path","lineNumber","side"))if(out.get(k)==null)out.remove(k);
        return out;
    }
    private void saveRevision(Call c,UUID id,int next,UUID analysis){
        db.execute("insert into test_revisions(candidate_id,number,title,code,editor_id) values(?,?,?,?,?)",id,next,c.text("title"),c.text("code"),c.user());
        for(UUID ac:c.ids("criterionIds"))db.execute("insert into test_revision_criteria(candidate_id,revision,analysis_id,criterion_id) values(?,?,?,?)",id,next,analysis,ac);
        for(var item:c.body().path("data"))db.execute("insert into test_data(candidate_id,revision,input_json,expected_json,exception_type,needs_confirmation) values(?,?,?::jsonb,?::jsonb,?,?)",id,next,db.json(item.path("input")),item.has("expected")?db.json(item.get("expected")):null,item.hasNonNull("exceptionType")?item.path("exceptionType").asText():null,item.path("needsConfirmation").asBoolean());
    }
    private Object test(Call c){
        UUID id=c.id("testId");
        String op=c.operation();
        boolean write=Set.of("reviseTest","decideTest").contains(op);
        UUID p=op.equals("decideTest")
            ? access.resource("test",id,c,true,"LEAD","REVIEWER")
            : access.resource("test",id,c,write);
        var row=db.one(TEST+" where id=?"+(write?" for update":""),id);
        UUID analysis=Database.id(row.get("analysisId"));
        int revision=((Number)row.get("currentRevision")).intValue();
        if(op.equals("getTest")){
            c.etag(row.get("version"));
            return attach(row);
        }
        if(op.equals("listTestRevisions"))return cleanRevisionPage(db.page(REVISION+" where r.candidate_id=? order by r.number desc",c.page(),c.size(),id));
        access.currentAnalysis(analysis,true);
        c.match(row);
        if(op.equals("reviseTest")){
            int next=revision+1;
            saveRevision(c,id,next,analysis);
            db.execute("update test_candidates set current_revision=?,status='PENDING',version=version+1 where id=?",next,id);
            c.location("/tests/"+id+"/revisions");
        }
        else if(op.equals("decideTest")){
            if(c.body().path("revision").asInt()!=revision||!"PENDING".equals(row.get("status")))throw ApiException.conflict("Decision requires pending current revision");
            String status=c.text("status");
            if(status.equals("REJECTED")&&c.text("reason","").isBlank())throw ApiException.invalid("Hãy ghi lý do từ chối.");
            if(status.equals("ACCEPTED")&&(db.count("select count(*) from test_data where candidate_id=? and revision=?",id,revision)==0||db.count("select count(*) from test_data where candidate_id=? and revision=? and needs_confirmation",id,revision)>0))throw ApiException.conflict("Verify expected test data before acceptance");
            db.execute("insert into test_decisions(candidate_id,revision,actor_id,status,reason) values(?,?,?,?,?)",id,revision,c.user(),status,c.nullable("reason"));
            db.execute("update test_candidates set status=?,version=version+1 where id=?",status,id);
        }
        else throw new IllegalArgumentException();
        access.audit(c.user(),p,op.toUpperCase(Locale.ROOT),"TEST",id,null);
        var current=db.one(TEST+" where id=?",id);
        c.etag(current.get("version"));
        return attach(current);
    }
    private Map<String,Object> attach(Map<String,Object> r){
        var out=new LinkedHashMap<>(r);
        out.put("revision",cleanRevision(db.one(REVISION+" where r.candidate_id=? and r.number=?",r.get("id"),r.get("currentRevision"))));
        return out;
    }
    private Map<String,Object> cleanRevision(Map<String,Object> r){
        var out=new LinkedHashMap<>(r);
        if(out.get("rejectionReason")==null)out.remove("rejectionReason");
        if(out.get("previousRejectionReason")==null)out.remove("previousRejectionReason");
        var data=new ArrayList<Object>();
        var original=(com.fasterxml.jackson.databind.JsonNode)r.get("data");
        for(var item:original){
            var copy=(com.fasterxml.jackson.databind.node.ObjectNode)item.deepCopy();
            if(copy.path("exceptionType").isNull())copy.remove("exceptionType");
            else copy.remove("expected");
            if(!copy.has("exceptionType")&&copy.path("expected").isNull()&&copy.path("needsConfirmation").asBoolean())copy.remove("expected");
            data.add(copy);
        }
        out.put("data",data);
        return out;
    }
    private Map<String,Object> cleanRevisionPage(Map<String,Object> pg){
        var out=new LinkedHashMap<>(pg);
        var data=new ArrayList<Object>();
        for(Object r:(List<?>)pg.get("items")){
            @SuppressWarnings("unchecked") Map<String,Object> item=(Map<String,Object>)r;
            data.add(cleanRevision(item));
        }
        out.put("items",data);
        return out;
    }
    private byte[] export(Call c,UUID a,UUID p){
        var tests=db.rows("select t.id,r.number,r.code from test_candidates t join test_revisions r on r.candidate_id=t.id and r.number=t.current_revision join test_decisions d on d.candidate_id=t.id and d.revision=r.number where t.analysis_id=? and t.status='ACCEPTED' and d.status='ACCEPTED' order by t.id",a);
        if(tests.isEmpty())throw ApiException.conflict("No accepted tests to export");
        try{
            var bytes=new ByteArrayOutputStream();
            try(var zip=new ZipOutputStream(bytes,StandardCharsets.UTF_8)){
                zip.putNextEntry(new ZipEntry("README.txt"));
                zip.write("Human-approved candidate snippets only. Inspect, rename and integrate manually. No code was executed.\n".getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
                for(var t:tests){
                    zip.putNextEntry(new ZipEntry("candidate-"+t.get("id")+"-r"+t.get("number")+".java"));
                    zip.write(t.get("code").toString().getBytes(StandardCharsets.UTF_8));
                    zip.closeEntry();
                }
            }
            c.response().setContentType("application/zip");
            c.response().setHeader("Content-Disposition","attachment; filename=specguard-tests.zip");
            access.audit(c.user(),p,"EXPORT_TESTS","ANALYSIS",a,null);
            return bytes.toByteArray();
        }
        catch(IOException e){
            throw new IllegalStateException(e);
        }
    }
}
