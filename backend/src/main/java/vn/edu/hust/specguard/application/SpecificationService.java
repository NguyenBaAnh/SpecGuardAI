package vn.edu.hust.specguard.application;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.specguard.api.*;
import vn.edu.hust.specguard.infrastructure.Database;
import vn.edu.hust.specguard.infrastructure.GitProvider;
import vn.edu.hust.specguard.security.SecretStore;
@Service
public class SpecificationService {
    private final Database db;
    private final Access access;
    private final GitProvider github;
    private final SecretStore secrets;
    private static final String SPEC="select s.id,s.project_id,s.code,s.title,(select v.id from spec_versions v where v.spec_id=s.id order by number desc limit 1) latest_version_id from specifications s";
    private static final String VERSION="select id,spec_id,number,status,content,version,created_by,approved_by,approved_at from spec_versions";
    private static final String CRITERION="select id,code,criterion_text,given_when_then,position from acceptance_criteria";
    private static final String CONTRACT="select m.id,m.signature,m.precondition,m.postcondition,m.invariant,m.exceptions,m.frame_condition,m.jml,coalesce((select jsonb_agg(cc.criterion_id order by cc.criterion_id) from contract_criteria cc where cc.contract_id=m.id),'[]'::jsonb) criterion_ids from method_contracts m";
    public SpecificationService(Database db,Access access,GitProvider github,SecretStore secrets){
        this.db=db;
        this.access=access;
        this.github=github;
        this.secrets=secrets;
    }
    @Transactional public Object handle(Call c){
        String op=c.operation();
        if(c.path().containsKey("projectId")){
            UUID p=c.id("projectId");
            access.project(p,c.user(),op.equals("createSpec"));
            if(op.equals("listSpecs"))return db.page(SPEC+" where s.project_id=? order by s.code,s.id",c.page(),c.size(),p);
            UUID id=db.insertId("insert into specifications(project_id,code,title) values(?,?,?) returning id",p,c.text("code"),c.text("title"));
            newVersion(id,p,c);
            access.audit(c.user(),p,"CREATE_SPEC","SPEC",id,null);
            c.location("/specifications/"+id);
            return db.one(SPEC+" where s.id=?",id);
        }
        if(c.path().containsKey("specId")){
            UUID id=c.id("specId");
            boolean write=Set.of("createVersion","linkIssue","unlinkIssue").contains(op);
            UUID p=access.resource("spec",id,c,write);
            return switch(op){
                case "getSpec"->db.one(SPEC+" where s.id=?",id);
                case "listVersions"->db.page(VERSION+" where spec_id=? order by number desc",c.page(),c.size(),id);
                case "createVersion"->{
                    UUID v=newVersion(id,p,c);
                    c.location("/spec-versions/"+v);
                    access.audit(c.user(),p,"CREATE_SPEC_VERSION","SPEC_VERSION",v,null);
                    yield version(c,v);
                }
                case "listIssues"->db.page("select repository_id,issue_number from issue_links where spec_id=? order by repository_id,issue_number",c.page(),c.size(),id);
                case "linkIssue"->{
                    UUID r=c.bodyId("repositoryId");
                    var repo=db.one("select * from repository_connections where id=? and project_id=? and active",r,p);
                    long num=c.body().path("issueNumber").longValue();
                    github.issue(repo.get("owner").toString(),repo.get("name").toString(),num,secrets.read("GITHUB",(String)repo.get("credentialRef")));
                    db.execute("insert into issue_links(spec_id,repository_id,project_id,issue_number) values(?,?,?,?)",id,r,p,num);
                    access.audit(c.user(),p,"LINK_ISSUE","SPEC",id,null);
                    yield Map.of("repositoryId",r,"issueNumber",num);
                }
                case "unlinkIssue"->{
                    if(db.execute("delete from issue_links where spec_id=? and repository_id=? and issue_number=?",id,c.id("repositoryId"),c.pathLong("issueNumber"))==0)throw ApiException.missing();
                    access.audit(c.user(),p,"UNLINK_ISSUE","SPEC",id,null);
                    yield null;
                }
                default->throw new IllegalArgumentException();
            }
            ;
        }
        UUID v=c.id("specVersionId");
        boolean write=!Set.of("getVersion","listCriterions","listContracts").contains(op);
        boolean lead=Set.of("approveSpec","returnSpec","archiveSpec").contains(op);
        UUID p=access.resource("version",v,c,write,lead?new String[]{
            "LEAD"
        }
        :new String[0]);
        if(!write)return switch(op){
            case "getVersion"->version(c,v);
            case "listCriterions"->db.page(CRITERION+" where spec_version_id=? order by position",c.page(),c.size(),v);
            case "listContracts"->db.page(CONTRACT+" where m.spec_version_id=? order by m.signature",c.page(),c.size(),v);
            default->throw new IllegalArgumentException();
        }
        ;
        var current=db.one("select status,version,content from spec_versions where id=? for update",v);
        c.match(current);
        String status=current.get("status").toString();
        Object result;
        switch(op){
            case "updateDraft"->{
                draft(status);
                db.execute("update spec_versions set content=?,version=version+1 where id=?",c.text("content"),v);
                result=version(c,v);
            }
            case "addCriterion","updateCriterion","removeCriterion"->{
                draft(status);
                result=criterion(c,v);
                bump(c,v);
            }
            case "addContract","updateContract","removeContract"->{
                draft(status);
                result=contract(c,v);
                bump(c,v);
            }
            case "submitSpec"->{
                draft(status);
                if(current.get("content").toString().isBlank()||db.count("select count(*) from acceptance_criteria where spec_version_id=?",v)==0)throw ApiException.conflict("Specification needs content and acceptance criteria");
                db.execute("update spec_versions set status='IN_REVIEW',version=version+1 where id=?",v);
                result=version(c,v);
            }
            case "approveSpec"->{
                state(status,"IN_REVIEW");
                db.execute("update spec_versions set status='APPROVED',approved_by=?,approved_at=now(),version=version+1 where id=?",c.user(),v);
                result=version(c,v);
            }
            case "returnSpec"->{
                state(status,"IN_REVIEW");
                db.execute("update spec_versions set status='DRAFT',version=version+1 where id=?",v);
                result=version(c,v);
            }
            case "archiveSpec"->{
                state(status,"APPROVED");
                db.execute("update spec_versions set status='ARCHIVED',version=version+1 where id=?",v);
                result=version(c,v);
            }
            default->throw new IllegalArgumentException();
        }
        access.audit(c.user(),p,op.toUpperCase(Locale.ROOT),"SPEC_VERSION",v,op.equals("returnSpec")?"Returned by Lead; reason stored separately as text":null);
        if(op.equals("returnSpec"))db.execute("insert into spec_return_reasons(spec_version_id,actor_id,reason) values(?,?,?)",v,c.user(),c.text("reason"));
        return result;
    }
    private UUID newVersion(UUID id,UUID p,Call c){
        db.one("select id from specifications where id=? for update",id);
        long n=db.count("select coalesce(max(number),0)+1 from spec_versions where spec_id=?",id);
        return db.insertId("insert into spec_versions(spec_id,project_id,number,content,created_by) values(?,?,?,?,?) returning id",id,p,n,c.text("content"),c.user());
    }
    private Object version(Call c,UUID v){
        var r=db.one(VERSION+" where id=?",v);
        c.etag(r.get("version"));
        return r;
    }
    private void bump(Call c,UUID v){
        db.execute("update spec_versions set version=version+1 where id=?",v);
        c.etag(db.one("select version from spec_versions where id=?",v).get("version"));
    }
    private void draft(String s){
        state(s,"DRAFT");
    }
    private void state(String s,String wanted){
        if(!s.equals(wanted))throw ApiException.conflict("Expected spec state "+wanted);
    }
    private Object criterion(Call c,UUID v){
        String op=c.operation();
        UUID id;
        if(op.equals("addCriterion")){
            id=db.insertId("insert into acceptance_criteria(spec_version_id,code,criterion_text,given_when_then,position) values(?,?,?,?,?) returning id",v,c.text("code"),c.text("criterionText"),c.nullable("givenWhenThen"),c.body().path("position").intValue());
        }
        else{
            id=c.id("itemId");
            db.one("select id from acceptance_criteria where id=? and spec_version_id=?",id,v);
            if(op.equals("removeCriterion")){
                db.execute("delete from acceptance_criteria where id=? and spec_version_id=?",id,v);
                return null;
            }
            db.execute("update acceptance_criteria set code=?,criterion_text=?,given_when_then=?,position=? where id=? and spec_version_id=?",c.text("code"),c.text("criterionText"),c.nullable("givenWhenThen"),c.body().path("position").intValue(),id,v);
        }
        return db.one(CRITERION+" where id=?",id);
    }
    private Object contract(Call c,UUID v){
        String op=c.operation();
        UUID id;
        if(op.equals("addContract")){
            id=db.insertId("insert into method_contracts(spec_version_id,signature,precondition,postcondition,invariant,exceptions,frame_condition,jml) values(?,?,?,?,?,?,?,?) returning id",v,c.text("signature"),c.text("precondition"),c.text("postcondition"),c.text("invariant",""),c.text("exceptions",""),c.text("frameCondition",""),c.nullable("jml"));
        }
        else{
            id=c.id("itemId");
            db.one("select id from method_contracts where id=? and spec_version_id=?",id,v);
            db.execute("delete from contract_criteria where contract_id=?",id);
            if(op.equals("removeContract")){
                db.execute("delete from method_contracts where id=?",id);
                return null;
            }
            db.execute("update method_contracts set signature=?,precondition=?,postcondition=?,invariant=?,exceptions=?,frame_condition=?,jml=? where id=?",c.text("signature"),c.text("precondition"),c.text("postcondition"),c.text("invariant",""),c.text("exceptions",""),c.text("frameCondition",""),c.nullable("jml"),id);
        }
        for(UUID ac:c.ids("criterionIds"))db.execute("insert into contract_criteria(contract_id,criterion_id,spec_version_id) values(?,?,?)",id,ac,v);
        return db.one(CONTRACT+" where m.id=?",id);
    }
}
