package vn.edu.hust.specguard.application;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.specguard.api.*;
import vn.edu.hust.specguard.infrastructure.Database;
@Service
public class ProjectService {
    private final Database db;
    private final Access access;
    public static final String PROJECT="id,name,description,archived,created_by,created_at,version";
    public static final String MEMBER="select m.user_id,u.full_name,u.email,m.role from project_members m join users u on u.id=m.user_id";
    public ProjectService(Database db,Access access){
        this.db=db;
        this.access=access;
    }
    @Transactional public Object handle(Call c){
        if(c.operation().equals("listProjects"))return db.page("select p.* from projects p join project_members m on m.project_id=p.id where m.user_id=? order by p.created_at desc,p.id",c.page(),c.size(),c.user());
        if(c.operation().equals("createProject"))return create(c);
        UUID p=c.id("projectId");
        boolean write=Set.of("updateProject","archiveProject","addMember","changeRole","removeMember","createPolicy").contains(c.operation());
        access.project(p,c.user(),write,write?new String[]{
            "LEAD"
        }
        :new String[0]);
        return switch(c.operation()){
            case "getProject"->project(c,p);
            case "updateProject"->{
                c.match(db.one("select version from projects where id=?",p));
                db.execute("update projects set name=?,description=?,version=version+1 where id=?",c.text("name").strip(),c.text("description",""),p);
                access.audit(c.user(),p,"UPDATE_PROJECT","PROJECT",p,null);
                yield project(c,p);
            }
            case "archiveProject"->{
                c.match(db.one("select version from projects where id=?",p));
                db.execute("update projects set archived=true,version=version+1 where id=?",p);
                access.audit(c.user(),p,"ARCHIVE_PROJECT","PROJECT",p,null);
                yield project(c,p);
            }
            case "listMembers"->db.page("""
                select m.user_id,u.full_name,m.role,
                  case when viewer.role='LEAD' then u.email end as email
                from project_members m join users u on u.id=m.user_id
                join project_members viewer on viewer.project_id=m.project_id and viewer.user_id=?
                where m.project_id=? order by u.full_name,m.user_id
                """,c.page(),c.size(),c.user(),p);
            case "addMember"->{
                UUID u=memberId(c,p,true);
                if(db.count("select count(*) from project_members where project_id=? and user_id=?",p,u)>0)
                    throw ApiException.conflict("Tài khoản này đã là thành viên dự án.");
                db.execute("insert into project_members(project_id,user_id,role) values(?,?,?)",p,u,c.text("role"));
                access.audit(c.user(),p,"ADD_MEMBER","USER",u,null);
                yield member(p,u);
            }
            case "changeRole"->{
                UUID u=memberId(c,p,false);
                guardLead(p,u,c.text("role"));
                db.execute("update project_members set role=? where project_id=? and user_id=?",c.text("role"),p,u);
                access.audit(c.user(),p,"CHANGE_ROLE","USER",u,null);
                yield member(p,u);
            }
            case "removeMember"->{
                UUID u=memberId(c,p,false);
                guardLead(p,u,"");
                db.execute("delete from project_members where project_id=? and user_id=?",p,u);
                access.audit(c.user(),p,"REMOVE_MEMBER","USER",u,null);
                yield null;
            }
            case "listPolicies"->policyPage(c,p);
            case "createPolicy"->createPolicy(c,p);
            default->throw new IllegalArgumentException();
        }
        ;
    }
    private Object create(Call c){
        if(db.count("select count(*) from users where id=? and status='ACTIVE' and system_role='USER'",c.user())==0)
            throw ApiException.denied();
        UUID p=db.insertId("insert into projects(name,description,created_by) values(?,?,?) returning id",c.text("name").strip(),c.text("description",""),c.user());
        db.execute("insert into project_members(project_id,user_id,role) values(?,?,'LEAD')",p,c.user());
        db.execute("insert into risk_policies(project_id,version,w_size,w_criticality,w_test_gap,w_complexity,w_spec,w_llm) values(?,1,.15,.20,.20,.10,.20,.15)",p);
        access.audit(c.user(),p,"CREATE_PROJECT","PROJECT",p,null);
        c.location("/projects/"+p);
        return project(c,p);
    }
    private Object project(Call c,UUID p){
        var r=db.one("select "+PROJECT+" from projects where id=?",p);
        c.etag(r.get("version"));
        return r;
    }
    private UUID memberId(Call c,UUID project,boolean adding){
        if(!c.body().has("email")){
            if(!adding)return c.id("userId");
            UUID user=c.bodyId("userId");
            db.one("select id from users where id=? and status='ACTIVE'",user);
            return user;
        }
        String email=IdentityService.email(c.text("email"));
        var user=adding
            ?db.optional("select id from users where email=? and status='ACTIVE'",email)
            :db.optional("select u.id from users u join project_members m on m.user_id=u.id where u.email=? and m.project_id=?",email,project);
        if(user==null)throw new ApiException(404,"NOT_FOUND",adding
            ?"Không tìm thấy tài khoản đang hoạt động với email này."
            :"Email này không thuộc thành viên của dự án.");
        return Database.id(user.get("id"));
    }
    private Object member(UUID p,UUID u){
        return db.one(MEMBER+" where m.project_id=? and m.user_id=?",p,u);
    }
    private void guardLead(UUID p,UUID u,String role){
        var row=db.one("select role from project_members where project_id=? and user_id=?",p,u);
        if("LEAD".equals(row.get("role"))&&!role.equals("LEAD")&&db.count("select count(*) from project_members where project_id=? and role='LEAD'",p)==1)throw ApiException.conflict("Dự án phải có ít nhất một LEAD.");
    }
    private static final String POLICY="select id,version,jsonb_build_object('size',w_size,'criticality',w_criticality,'testGap',w_test_gap,'complexity',w_complexity,'spec',w_spec,'llm',w_llm) weights,medium_at,high_at,critical_at,critical_modules from risk_policies";
    private Object policyPage(Call c,UUID p){
        return db.page(POLICY+" where project_id=? order by version desc",c.page(),c.size(),p);
    }
    private Object createPolicy(Call c,UUID p){
        var w=c.body().path("weights");
        var keys=List.of("size","criticality","testGap","complexity","spec","llm");
        var sum=java.math.BigDecimal.ZERO;
        for(String k:keys)sum=sum.add(w.path(k).decimalValue());
        if(sum.compareTo(java.math.BigDecimal.ONE)!=0)throw ApiException.invalid("Weights must sum to 1");
        long n=db.count("select coalesce(max(version),0)+1 from risk_policies where project_id=?",p);
        UUID id=db.insertId("insert into risk_policies(project_id,version,w_size,w_criticality,w_test_gap,w_complexity,w_spec,w_llm,medium_at,high_at,critical_at,critical_modules) values(?,?,?,?,?,?,?,?,?,?,?,?::jsonb) returning id",p,n,w.path("size").decimalValue(),w.path("criticality").decimalValue(),w.path("testGap").decimalValue(),w.path("complexity").decimalValue(),w.path("spec").decimalValue(),w.path("llm").decimalValue(),c.body().path("mediumAt").decimalValue(),c.body().path("highAt").decimalValue(),c.body().path("criticalAt").decimalValue(),db.json(c.body().has("criticalModules")?c.body().get("criticalModules"):List.of()));
        access.audit(c.user(),p,"CREATE_RISK_POLICY","POLICY",id,null);
        return db.one(POLICY+" where id=?",id);
    }
}
