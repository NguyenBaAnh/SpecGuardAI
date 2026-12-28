package vn.edu.hust.specguard.api;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.util.FileSystemUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hust.specguard.application.Access;
import vn.edu.hust.specguard.infrastructure.Database;

@RestController
@RequestMapping("/api/v1/junit/{kind}/{id}")
public class JunitController {
    private final Database db;
    private final Access access;
    private final vn.edu.hust.specguard.application.GitService git;
    private final String directory;
    private final Semaphore slot = new Semaphore(1);

    public JunitController(Database db, Access access, vn.edu.hust.specguard.application.GitService git, @Value("${JUNIT_JOBS:}") String directory) {
        this.db=db;
        this.access=access;
        this.git=git;
        this.directory=directory;
    }

    private record Target(UUID project, String code) {}

    private Target resolve(UUID user,String kind,UUID id,int position,int revision,boolean write) {
        if (kind.equals("direct")) {
            UUID project=Database.id(db.one("select project_id from direct_reviews where id=?",id).get("projectId"));
            access.project(project,user,write,"LEAD","DEVELOPER","REVIEWER");
            var t=db.one("""
                select version,status,candidate->>'code' as code from direct_test_versions
                where review_id=? and position=? order by version desc limit 1
                """,id,position);
            if (!"ACCEPTED".equals(t.get("status")) || (int)t.get("version")!=revision)
                throw ApiException.conflict("Chỉ chạy được phiên bản hiện hành đã duyệt.");
            return new Target(project,(String)t.get("code"));
        }
        if (!kind.equals("pr") || position!=0) throw ApiException.missing();
        UUID project=access.projectOf("test",id);
        access.project(project,user,write,"LEAD","DEVELOPER","REVIEWER");
        var t=db.optional("""
            select r.code,t.analysis_id from test_candidates t
            join test_revisions r on r.candidate_id=t.id and r.number=t.current_revision
            join test_decisions d on d.candidate_id=t.id and d.revision=r.number
            where t.id=? and r.number=? and t.status='ACCEPTED' and d.status='ACCEPTED'
            """,id,revision);
        if (t==null) throw ApiException.conflict("Test PR chưa được duyệt hoặc đã đổi phiên bản.");
        if (write) access.currentAnalysis(Database.id(t.get("analysisId")),true);
        return new Target(project,(String)t.get("code"));
    }

    @GetMapping("/{position}/{revision}")
    public Object history(Authentication auth,@PathVariable String kind,@PathVariable UUID id,
            @PathVariable int position,@PathVariable int revision) {
        var target=resolve(UUID.fromString(auth.getName()),kind,id,position,revision,false);
        return db.rows("""
            select status,details,duration_ms,created_at,source_kind from junit_runs
            where project_id=? and kind=? and resource_id=? and position=? and revision=?
            order by created_at desc limit 5
            """,target.project(),kind,id,position,revision);
    }

    @PostMapping(value="/{position}/{revision}",consumes="multipart/form-data")
    public Object run(Authentication auth,@PathVariable String kind,@PathVariable UUID id,
            @PathVariable int position,@PathVariable int revision,
            @RequestParam(required=false) MultipartFile file) {
        UUID user=UUID.fromString(auth.getName());
        var target=resolve(user,kind,id,position,revision,true);
        var files=sources(kind,id,file);
        acquire();
        try {
            runOne(user,kind,id,position,revision,target,files,file==null?"SAVED":"UPLOAD",null,null);
            return history(auth,kind,id,position,revision);
        } finally {
            slot.release();
        }
    }

    private Map<String,String> sources(String kind,UUID id,MultipartFile file) {
        if (directory.isBlank()) throw ApiException.unavailable("Chưa bật dịch vụ JUnit.");
        Map<String,String> files=new LinkedHashMap<>();
        if (file!=null) files.putAll(DirectReviewController.sources(file));
        else if (kind.equals("direct")) {
            var row=db.optional("select sources from direct_review_sources where review_id=?",id);
            if (row!=null) ((JsonNode)row.get("sources")).fields().forEachRemaining(e->files.put(e.getKey(),e.getValue().asText()));
        }
        if (files.isEmpty()) throw ApiException.invalid("Hãy đính kèm mã nguồn Java cần kiểm thử.");
        return files;
    }

    private void acquire() {
        if (!slot.tryAcquire()) throw new ApiException(429,"RUNNER_BUSY","Đang chạy test khác. Hãy thử lại sau.");
    }

    private void runOne(UUID user,String kind,UUID id,int position,int revision,Target target,
                        Map<String,String> files,String source,UUID batch,String title) {
        try {
            long start=System.nanoTime();
            String output=execute(files,target.code());
            String[] parts=output.split("\n",2);
            long ms=(System.nanoTime()-start)/1_000_000;
            String details=parts.length>1?parts[1].replace("\u0000",""):"";
            recordRun(target.project(),user,kind,id,position,revision,source,parts[0],details,ms,batch,title);
            access.audit(user,target.project(),"RUN_JUNIT",kind.equals("pr")?"TEST":"DIRECT_REVIEW",id,parts[0]);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw ApiException.unavailable("Đã gián đoạn lượt chạy.");
        } catch (IOException e) {
            throw ApiException.unavailable("Không kết nối được môi trường JUnit.");
        }
    }

    private void recordRun(UUID project,UUID user,String kind,UUID id,int position,int revision,
                           String source,String status,String details,long ms,UUID batch,String title) {
        db.execute("""
            insert into junit_runs(project_id,actor_id,kind,resource_id,position,revision,source_kind,status,details,duration_ms,batch_id,test_title)
            values(?,?,?,?,?,?,?,?,?,?,?,?)
            """,project,user,kind,id,position,revision,source,status,details,ms,batch,title);
    }

    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void recoverBatches() {
        db.execute("update junit_batches set status='INTERRUPTED' where status='RUNNING'");
    }

    private UUID project(UUID user,String kind,UUID id,boolean write) {
        UUID project=switch(kind) {
            case "direct" -> Database.id(db.one("select project_id from direct_reviews where id=?",id).get("projectId"));
            case "pr" -> access.projectOf("analysis",id);
            default -> throw ApiException.missing();
        };
        access.project(project,user,write,"LEAD","DEVELOPER","REVIEWER");
        if (write && kind.equals("pr")) access.currentAnalysis(id,true);
        return project;
    }

    @GetMapping("/batch")
    public Object reports(Authentication auth,@PathVariable String kind,@PathVariable UUID id,
                          @RequestParam(required=false) UUID batchId) {
        UUID project=project(UUID.fromString(auth.getName()),kind,id,false);
        var batches=db.rows("""
            select id,total,status,created_at from junit_batches where project_id=? and kind=? and analysis_id=?
            order by created_at desc limit 20
            """,project,kind,id);
        if (batches.isEmpty()) return Map.of("batches",batches);
        UUID selected=batchId==null?Database.id(batches.getFirst().get("id")):batchId;
        var header=db.one("""
            select id,total,status,created_at,
              (select s.head_sha from analysis_results a join pr_snapshots s on s.id=a.snapshot_id
               where a.id=junit_batches.analysis_id and exists (select 1 from junit_runs j where j.batch_id=junit_batches.id and j.source_kind='GITHUB')) as head_sha
            from junit_batches where id=? and project_id=? and kind=? and analysis_id=?
            """,selected,project,kind,id);
        var rows=db.rows("""
            select test_title,revision,status,details,source_kind,duration_ms,position,resource_id
            from junit_runs where batch_id=? order by created_at
            """,selected);
        return Map.of("batches",batches,"report",JunitSummary.report(header,rows),"runs",rows);
    }

    @PostMapping(value="/batch/preview",consumes="multipart/form-data")
    public Object preview(Authentication auth,@PathVariable String kind,@PathVariable UUID id,
                          @RequestParam MultipartFile file) {
        project(UUID.fromString(auth.getName()),kind,id,false);
        var paths=DirectReviewController.sources(file).keySet().stream()
            .filter(path->!path.matches("(.*/)?src/test/.*")).toList();
        if (paths.isEmpty()) throw ApiException.invalid("Tệp chỉ chứa mã test. Hãy chọn mã Java cần kiểm thử.");
        return Map.of("paths",paths);
    }

    @PostMapping(value="/batch",consumes="multipart/form-data")
    @ResponseStatus(org.springframework.http.HttpStatus.ACCEPTED)
    public Object startBatch(Authentication auth,@PathVariable String kind,@PathVariable UUID id,
                             @RequestParam(required=false) MultipartFile file) {
        UUID user=UUID.fromString(auth.getName());
        UUID project=project(user,kind,id,true);
        var tests=kind.equals("direct")?db.rows("""
            select * from (
              select distinct on (position) review_id as resource_id,position,version as revision,
                     candidate->>'title' as title,status
              from direct_test_versions where review_id=? order by position,version desc
            ) latest where status='ACCEPTED' order by position
            """,id):db.rows("""
            select t.id as resource_id,0 as position,r.number as revision,r.title
            from test_candidates t join test_revisions r on r.candidate_id=t.id and r.number=t.current_revision
            join test_decisions d on d.candidate_id=t.id and d.revision=r.number
            where t.analysis_id=? and t.status='ACCEPTED' and d.status='ACCEPTED' order by t.id
            """,id);
        if (tests.isEmpty()) throw ApiException.conflict("Không có test đã duyệt.");
        boolean github=kind.equals("pr") && file==null;
        String source=github?"GITHUB":file==null?"SAVED":"UPLOAD";
        acquire();
        try {
            Map<String,String> files;
            if (github) {
                files=new LinkedHashMap<>();
                try {
                    for (var entry:git.analysisSources(id,project).entrySet())
                        DirectReviewController.add(files,entry.getKey(),entry.getValue());
                } catch(IOException e) {
                    throw ApiException.invalid("Mã Java trên GitHub cần dùng UTF-8.");
                }
                project(user,kind,id,true);
            } else files=sources(kind,id,file);
            UUID batch=db.insertId("""
                insert into junit_batches(project_id,actor_id,kind,analysis_id,total,status)
                values(?,?,?,?,?,'RUNNING') returning id
                """,project,user,kind,id,tests.size());
            Thread.startVirtualThread(()->processBatch(batch,project,user,kind,source,files,tests));
            return Map.of("batchId",batch);
        } catch (RuntimeException e) {
            slot.release();
            throw e;
        }
    }

    private void processBatch(UUID batch,UUID project,UUID user,String kind,String source,
                              Map<String,String> files,List<Map<String,Object>> tests) {
        String state="INTERRUPTED";
        try {
            for (var test:tests) {
                UUID resource=Database.id(test.get("resourceId"));
                int pos=((Number)test.get("position")).intValue();
                int rev=((Number)test.get("revision")).intValue();
                String title=Objects.toString(test.get("title"),"JUnit");
                try {
                    var target=resolve(user,kind,resource,pos,rev,true);
                    runOne(user,kind,resource,pos,rev,target,files,source,batch,title);
                } catch (ApiException e) {
                    recordRun(project,user,kind,resource,pos,rev,source,"ERROR",e.getMessage(),0,batch,title);
                }
            }
            state="DONE";
        } finally {
            try { db.execute("update junit_batches set status=? where id=?",state,batch); }
            finally { slot.release(); }
        }
    }

    private static final Pattern PACKAGE=Pattern.compile("(?m)^\\s*package\\s+([\\w.$]+)\\s*;");
    private static final Pattern TYPE=Pattern.compile("(?m)^\\s*(?:public\\s+)?(?:final\\s+)?class\\s+([\\w$]+)");
    // Gemini can place several imports and the class declaration on one line.
    private static final Pattern IMPORT=Pattern.compile("(?m)(?:^|\\G)\\s*import\\s+[^;]+;");
    static String wrapSnippet(String body) {
        // Some model responses contain only a JUnit assertion statement.
        if (body.matches("(?s)(?:(?:org\\.junit\\.jupiter\\.api\\.)?Assertions\\.)?(?:assert[A-Z]\\w*|fail)\\s*\\(.*\\)\\s*;")) {
            body="@Test void generatedAssertion() throws Exception {\n"+body+"\n}";
        }
        return "class SpecGuardGeneratedTest {\n"+body+"\n}";
    }

    private static String packageOf(String source) {
        var match=PACKAGE.matcher(source);
        return match.find()?match.group(1):"";
    }

    private String execute(Map<String,String> files,String code) throws IOException,InterruptedException {
        String token=UUID.randomUUID().toString();
        Path staging=Path.of(directory,token),ready=Path.of(directory,token+".ready");
        try {
            Path input=Files.createDirectories(staging.resolve("input"));
            int index=0;
            Set<String> packages=new HashSet<>();
            for (var f:files.entrySet()) {
                if (f.getKey().matches("(.*/)?src/test/.*")) continue;
                packages.add(packageOf(f.getValue()));
                String name=Path.of(f.getKey()).getFileName().toString();
                Files.writeString(Files.createDirectory(input.resolve("s"+index++)).resolve(name),f.getValue());
            }
            String pkg=packageOf(code);
            if (pkg.isEmpty() && packages.size()==1) pkg=packages.iterator().next();
            String body=PACKAGE.matcher(code).replaceFirst("");
            var imports=IMPORT.matcher(body);
            StringBuilder header=new StringBuilder(pkg.isEmpty()?"":"package "+pkg+";\n");
            while (imports.find()) header.append(imports.group()).append('\n');
            body=imports.replaceAll("").strip();
            var type=TYPE.matcher(body);
            String name;
            if (type.find()) name=type.group(1);
            else {
                name="SpecGuardGeneratedTest";
                body=wrapSnippet(body);
            }
            header.append("import org.junit.jupiter.api.*;\nimport static org.junit.jupiter.api.Assertions.*;\n");
            Files.writeString(Files.createDirectory(input.resolve("test")).resolve(name+".java"),header+body);
            Files.writeString(staging.resolve("target"),pkg.isEmpty()?name:pkg+"."+name);
            Files.move(staging,ready,StandardCopyOption.ATOMIC_MOVE);
            for (int i=0;i<320;i++) {
                Path out=ready.resolve("output");
                if (Files.exists(out)) return new String(Files.readAllBytes(out),java.nio.charset.StandardCharsets.UTF_8);
                Thread.sleep(100);
            }
            throw ApiException.unavailable("Dịch vụ JUnit không phản hồi. Kiểm tra container junit-runner.");
        } finally {
            FileSystemUtils.deleteRecursively(staging);
            FileSystemUtils.deleteRecursively(ready);
        }
    }
}
