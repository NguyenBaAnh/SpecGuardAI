package vn.edu.hust.specguard.application;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.specguard.api.*;
import vn.edu.hust.specguard.domain.DiffInspector;
import vn.edu.hust.specguard.infrastructure.*;
import vn.edu.hust.specguard.security.SecretStore;
@Service
public class GitService {
    private final Database db;
    private final Access access;
    private final GitProvider git;
    private final SecretStore secrets;
    private static final String REPO="select id,project_id,provider,owner,name,active from repository_connections";
    public GitService(Database db,Access access,GitProvider git,SecretStore secrets){
        this.db=db;
        this.access=access;
        this.git=git;
        this.secrets=secrets;
    }
    public Map<String,byte[]> analysisSources(UUID analysis,UUID project) {
        var repo=db.one("""
            select r.owner,r.name,r.credential_ref,s.head_sha from analysis_results a
            join pr_snapshots s on s.id=a.snapshot_id join pull_requests p on p.id=s.pr_id
            join repository_connections r on r.id=p.repository_id
            where a.id=? and r.project_id=? and r.active and r.provider='GITHUB'
            """,analysis,project);
        var paths=db.rows("""
            select f.path from changed_files f join analysis_results a on a.snapshot_id=f.snapshot_id
            where a.id=? and f.change_status<>'removed' order by f.path
            """,analysis).stream().map(row->(String)row.get("path")).toList();
        return git.javaSources((String)repo.get("owner"),(String)repo.get("name"),(String)repo.get("headSha"),
            secrets.read("GITHUB",(String)repo.get("credentialRef")),paths);
    }

    @Transactional public Object handle(Call c){
        String op=c.operation();
        if(c.path().containsKey("projectId")){
            UUID p=c.id("projectId");
            boolean write=op.equals("connectRepository");
            access.project(p,c.user(),write,write?new String[]{
                "LEAD"
            }
            :new String[0]);
            if(!write)return db.page(REPO+" where project_id=? order by owner,name,id",c.page(),c.size(),p);
            var meta=git.repository(c.text("owner"),c.text("name"),c.nullable("readToken"));
            String token=secrets.store("GITHUB",c.nullable("readToken"));
            UUID id=db.insertId("insert into repository_connections(project_id,provider,external_id,owner,name,credential_ref) values(?,'GITHUB',?,?,?,?) returning id",p,meta.path("id").asText(),meta.path("owner").path("login").asText(),meta.path("name").asText(),token);
            access.audit(c.user(),p,"CONNECT_REPOSITORY","REPOSITORY",id,null);
            c.location("/projects/"+p+"/repositories/"+id);
            return db.one(REPO+" where id=?",id);
        }
        if(c.path().containsKey("repositoryId")){
            UUID id=c.id("repositoryId");
            boolean sync=op.equals("syncPulls");
            UUID p=access.resource("repo",id,c,sync);
            if(sync)return sync(c,p,id);
            String state=c.query("state");
            if(state!=null&&!Set.of("OPEN","CLOSED","MERGED").contains(state))throw ApiException.invalid("Invalid state");
            return state==null?db.page("select * from pull_requests where repository_id=? order by updated_at desc,id",c.page(),c.size(),id):db.page("select * from pull_requests where repository_id=? and state=? order by updated_at desc,id",c.page(),c.size(),id,state);
        }
        if(c.path().containsKey("snapshotId")){
            UUID id=c.id("snapshotId");
            access.resource("snapshot",id,c,false);
            return db.page("select id,path,previous_path,patch,additions,deletions,change_status,completeness from changed_files where snapshot_id=? order by path",c.page(),c.size(),id);
        }
        UUID id=c.id("prId");
        boolean write=op.equals("replaceSpecLinks");
        UUID p=access.resource("pull",id,c,write);
        var pr=db.one("select * from pull_requests where id=?"+(write?" for update":""),id);
        return switch(op){
            case "getPull"->{
                c.etag(pr.get("version"));
                yield pr;
            }
            case "listSnapshots"->db.page("select id,pr_id,base_sha,head_sha,complete,captured_at from pr_snapshots where pr_id=? order by captured_at desc,id",c.page(),c.size(),id);
            case "listReviewers"->db.page("select external_id,reviewer_name from pr_reviewers where pr_id=? order by reviewer_name,external_id",c.page(),c.size(),id);
            case "listExternalReviews"->db.page("select id,author,state,is_human,submitted_at from pr_reviews where pr_id=? order by submitted_at,id",c.page(),c.size(),id);
            case "getHistory"->db.page("select id,event_type,actor,occurred_at from pr_events where pr_id=? order by occurred_at desc,id",c.page(),c.size(),id);
            case "getSpecLinks"->{
                c.etag(pr.get("version"));
                yield links(id);
            }
            case "replaceSpecLinks"->{
                c.match(pr);
                var ids=c.ids("specVersionIds");
                for(UUID v:ids)db.one("select id from spec_versions where id=? and project_id=? and status='APPROVED'",v,p);
                var old=db.rows("select spec_version_id from pr_spec_links where pr_id=?",id).stream().map(r->Database.id(r.get("specVersionId"))).collect(java.util.stream.Collectors.toSet());
                if(!old.equals(new HashSet<>(ids))){
                    db.execute("delete from pr_spec_links where pr_id=?",id);
                    for(UUID v:ids)db.execute("insert into pr_spec_links(pr_id,spec_version_id,project_id) values(?,?,?)",id,v,p);
                    db.execute("update pull_requests set version=version+1 where id=?",id);
                    access.audit(c.user(),p,"REPLACE_SPEC_LINKS","PULL_REQUEST",id,null);
                }
                c.etag(db.one("select version from pull_requests where id=?",id).get("version"));
                yield links(id);
            }
            default->throw new IllegalArgumentException();
        }
        ;
    }
    private Object links(UUID id){
        return Map.of("specVersionIds",db.rows("select spec_version_id from pr_spec_links where pr_id=? order by spec_version_id",id).stream().map(r->r.get("specVersionId")).toList());
    }
    private static OffsetDateTime time(JsonNode node,String key){
        return node.hasNonNull(key)?OffsetDateTime.parse(node.get(key).asText()):null;
    }
    private Object sync(Call c,UUID p,UUID repo){
        var r=db.one("select * from repository_connections where id=? and active for update",repo);
        var bundle=git.fetch(r.get("owner").toString(),r.get("name").toString(),secrets.read("GITHUB",(String)r.get("credentialRef")));
        int count=0,snapshots=0;
        for(var b:bundle.pulls()){
            JsonNode d=b.detail();
            long n=d.path("number").asLong();
            String base=d.path("base").path("sha").asText(),head=d.path("head").path("sha").asText();
            String state=d.path("merged").asBoolean()?"MERGED":d.path("state").asText().toUpperCase(Locale.ROOT);
            var id=db.insertId("insert into pull_requests(repository_id,project_id,number,title,author,base_branch,head_branch,state,opened_at,updated_at,merged_at) values(?,?,?,?,?,?,?,?,?,?,?) on conflict(repository_id,number) do update set title=excluded.title,author=excluded.author,base_branch=excluded.base_branch,head_branch=excluded.head_branch,state=excluded.state,updated_at=excluded.updated_at,merged_at=excluded.merged_at,version=pull_requests.version+1 returning id",repo,p,n,d.path("title").asText(),d.path("user").path("login").asText("unknown"),d.path("base").path("ref").asText(),d.path("head").path("ref").asText(),state,time(d,"created_at"),time(d,"updated_at"),time(d,"merged_at"));
            var old=db.optional("select id from pr_snapshots where pr_id=? and base_sha=? and head_sha=?",id,base,head);
            UUID snap;
            if(old==null){
                snap=db.insertId("insert into pr_snapshots(pr_id,project_id,base_sha,head_sha,complete) values(?,?,?,?,?) returning id",id,p,base,head,b.complete());
                snapshots++;
                for(var f:b.files()){
                    String patch=f.hasNonNull("patch")?f.get("patch").asText():null;
                    var stats=DiffInspector.inspect(patch);
                    int a=f.path("additions").asInt(),del=f.path("deletions").asInt();
                    String completeness=patch==null?"MISSING":stats.complete()&&stats.additions()==a&&stats.deletions()==del?"COMPLETE":"PARTIAL";
                    db.execute("insert into changed_files(snapshot_id,path,previous_path,patch,additions,deletions,change_status,completeness) values(?,?,?,?,?,?,?,?)",snap,f.path("filename").asText(),f.hasNonNull("previous_filename")?f.get("previous_filename").asText():null,patch,a,del,f.path("status").asText(),completeness);
                }
            }
            else snap=Database.id(old.get("id"));
            db.execute("update pull_requests set current_snapshot_id=? where id=?",snap,id);
            db.execute("delete from pr_reviewers where pr_id=?",id);
            for(var u:d.path("requested_reviewers"))db.execute("insert into pr_reviewers(pr_id,external_id,reviewer_name) values(?,?,?) on conflict do nothing",id,u.path("id").asText(),u.path("login").asText());
            for(var rev:b.reviews())if(rev.hasNonNull("submitted_at")){
                var user=rev.path("user");
                db.execute("insert into pr_reviews(pr_id,external_id,author,state,is_human,submitted_at) values(?,?,?,?,?,?) on conflict(pr_id,external_id) do update set state=excluded.state",id,rev.path("id").asText(),user.path("login").asText("unknown"),rev.path("state").asText(),"User".equals(user.path("type").asText())&&!user.path("login").asText().endsWith("[bot]"),time(rev,"submitted_at"));
            }
            for(var commit:b.commits()){
                String sha=commit.path("sha").asText();
                var author=commit.path("commit").path("author");
                OffsetDateTime at=time(author,"date");
                if(at!=null){
                    db.execute("insert into pr_commits(pr_id,sha,author,committed_at) values(?,?,?,?) on conflict do nothing",id,sha,author.path("name").asText(),at);
                    db.execute("insert into pr_events(pr_id,external_id,event_type,actor,occurred_at) values(?,?,'COMMIT',?,?) on conflict do nothing",id,"commit:"+sha,author.path("name").asText(),at);
                }
            }
            db.execute("insert into pr_events(pr_id,external_id,event_type,actor,occurred_at) values(?,'opened','OPENED',?,?) on conflict do nothing",id,d.path("user").path("login").asText("unknown"),time(d,"created_at"));
            if(time(d,"closed_at")!=null)db.execute("insert into pr_events(pr_id,external_id,event_type,actor,occurred_at) values(?,?,?,null,?) on conflict do nothing",id,"closed:"+d.path("closed_at").asText(),"CLOSED",time(d,"closed_at"));
            if(time(d,"merged_at")!=null)db.execute("insert into pr_events(pr_id,external_id,event_type,actor,occurred_at) values(?,'merged','MERGED',?,?) on conflict do nothing",id,d.path("merged_by").path("login").asText("unknown"),time(d,"merged_at"));
            count++;
        }
        access.audit(c.user(),p,"SYNC_REPOSITORY","REPOSITORY",repo,null);
        return Map.of("upserted",count,"snapshotsCreated",snapshots,"partial",bundle.partial(),"warnings",bundle.warnings(),"syncedAt",Instant.now());
    }
}
