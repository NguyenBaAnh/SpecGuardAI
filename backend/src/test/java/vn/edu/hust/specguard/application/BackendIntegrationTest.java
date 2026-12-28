package vn.edu.hust.specguard.application;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import java.util.*;
import jakarta.servlet.http.Cookie;
import vn.edu.hust.specguard.infrastructure.Database;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@Testcontainers(disabledWithoutDocker=true)
@SpringBootTest(properties={
    "specguard.worker-enabled=false","spring.rabbitmq.dynamic=false","specguard.secure-cookies=false","specguard.admin-email=","specguard.admin-password="
}
)
@AutoConfigureMockMvc
class BackendIntegrationTest {
    @Container static final PostgreSQLContainer<?> PG=new PostgreSQLContainer<>("postgres:16");
    @DynamicPropertySource static void config(DynamicPropertyRegistry r){
        r.add("spring.datasource.url",PG::getJdbcUrl);
        r.add("spring.datasource.username",PG::getUsername);
        r.add("spring.datasource.password",PG::getPassword);
        r.add("specguard.jwt-key",()->Base64.getEncoder().encodeToString(new byte[32]));
        r.add("specguard.encryption-key",()->Base64.getEncoder().encodeToString(new byte[32]));
        r.add("spring.rabbitmq.password",()->"test-only");
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired Database db;
    @Autowired TransactionTemplate tx;
    @Autowired WorkerTransactions worker;
    private String registerLogin(String email)throws Exception{
        mvc.perform(post("/api/v1/auth/register").contentType("application/json").content(json.writeValueAsString(Map.of("email",email,"fullName","Test User","password","LongTestPassword!123")))).andExpect(status().isCreated());
        return json.readTree(mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(json.writeValueAsString(Map.of("email",email,"password","LongTestPassword!123")))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("accessToken").asText();
    }
    @Test void specificationAndAnalysisWorkflow()throws Exception{
        String lead="Bearer "+registerLogin("lead@example.test"), outsider="Bearer "+registerLogin("outsider@example.test");
        var p=mvc.perform(post("/api/v1/projects").header("Authorization",lead).contentType("application/json").content("{\"name\":\"Wallet\"}")).andExpect(status().isCreated()).andReturn().getResponse();
        UUID project=UUID.fromString(json.readTree(p.getContentAsString()).path("id").asText());
        mvc.perform(get("/api/v1/projects/"+project).header("Authorization",outsider)).andExpect(status().isNotFound());
        var spec=mvc.perform(post("/api/v1/projects/"+project+"/specifications").header("Authorization",lead).contentType("application/json").content("{\"code\":\"SPEC-WALLET\",\"title\":\"Withdrawal\",\"content\":\"Allow full withdrawal\"}")).andExpect(status().isCreated()).andReturn().getResponse();
        UUID v=UUID.fromString(json.readTree(spec.getContentAsString()).path("latestVersionId").asText());
        String path="/api/v1/spec-versions/"+v;
        var ac=mvc.perform(post(path+"/criteria").header("Authorization",lead).header("If-Match","\"0\"").contentType("application/json").content("{\"code\":\"AC-01\",\"criterionText\":\"Full balance allowed\",\"position\":1}")).andExpect(status().isCreated()).andReturn().getResponse();
        assertEquals("\"1\"",ac.getHeader("ETag"));
        mvc.perform(patch(path).header("Authorization",lead).header("If-Match","\"0\"").contentType("application/json").content("{\"content\":\"Stale edit\"}")).andExpect(status().isPreconditionFailed());
        mvc.perform(post(path+"/submit").header("Authorization",lead).header("If-Match","\"1\"")).andExpect(status().isOk());
        mvc.perform(post(path+"/approve").header("Authorization",lead).header("If-Match","\"2\"")).andExpect(status().isOk());
        mvc.perform(patch(path).header("Authorization",lead).header("If-Match","\"3\"").contentType("application/json").content("{\"content\":\"Not allowed\"}")).andExpect(status().isConflict());
        // Explicit integration fixture, not live GitHub data or a fabricated AI result.
        UUID pr=tx.execute(s->{
            UUID repo=db.insertId("insert into repository_connections(project_id,provider,external_id,owner,name) values(?,'GITHUB','fixture','fixture','wallet') returning id",project);UUID id=db.insertId("insert into pull_requests(repository_id,project_id,number,title,author,base_branch,head_branch,state,opened_at,updated_at) values(?,?,1,'Boundary change','fixture','main','feature','OPEN',now(),now()) returning id",repo,project);UUID snap=db.insertId("insert into pr_snapshots(pr_id,project_id,base_sha,head_sha,complete) values(?,?,?,?,true) returning id",id,project,"a".repeat(40),"b".repeat(40));db.execute("insert into changed_files(snapshot_id,path,patch,additions,deletions,change_status,completeness) values(?,?,?,1,1,'modified','COMPLETE')",snap,"src/main/java/Wallet.java","@@ -1 +1 @@\n-return amount > balance;\n+return amount >= balance;");db.execute("update pull_requests set current_snapshot_id=? where id=?",snap,id);return id;
        }
        );
        mvc.perform(put("/api/v1/pulls/"+pr+"/spec-links").header("Authorization",lead).header("If-Match","\"0\"").contentType("application/json").content(json.writeValueAsString(Map.of("specVersionIds",List.of(v))))).andExpect(status().isOk());
        var req=mvc.perform(post("/api/v1/pulls/"+pr+"/analyze").header("Authorization",lead).contentType("application/json").content("{\"strategy\":\"RULE_BASED\"}")).andExpect(status().isAccepted()).andReturn().getResponse();
        UUID job=UUID.fromString(json.readTree(req.getContentAsString()).path("id").asText());
        var again=mvc.perform(post("/api/v1/pulls/"+pr+"/analyze").header("Authorization",lead).contentType("application/json").content("{\"strategy\":\"RULE_BASED\"}")).andExpect(status().isAccepted()).andReturn().getResponse();
        assertEquals(job.toString(),json.readTree(again.getContentAsString()).path("id").asText());
        assertEquals(1,db.count("select count(*) from outbox_events where job_id=?",job));
        UUID lease=worker.claim(job,1);
        assertNotNull(lease);
        assertNull(worker.claim(job,1));
        worker.complete(job,lease,null);
        var completed=mvc.perform(get("/api/v1/jobs/"+job).header("Authorization",lead)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED")).andReturn().getResponse();
        UUID analysis=UUID.fromString(json.readTree(completed.getContentAsString()).path("resultId").asText());
        mvc.perform(get("/api/v1/analyses/"+analysis+"/risk").header("Authorization",lead)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/analyses/"+analysis+"/compliance").header("Authorization",lead)).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].aiStatus").value("UNKNOWN"));
        UUID test=tx.execute(s->{
            UUID id=db.insertId("insert into test_candidates(analysis_id) values(?) returning id",analysis);db.execute("insert into test_revisions(candidate_id,number,title,code) values(?,1,'Human-authored fixture','assertEquals(0, 100-100);')",id);db.execute("insert into test_data(candidate_id,revision,input_json,expected_json,needs_confirmation) values(?,1,'{\"balance\":100,\"amount\":100}'::jsonb,'0'::jsonb,false)",id);return id;
        }
        );
        UUID pending=tx.execute(s->{
            UUID id=db.insertId("insert into test_candidates(analysis_id) values(?) returning id",analysis);
            db.execute("insert into test_revisions(candidate_id,number,title,code) values(?,1,'Pending fixture','assertTrue(true);')",id);
            db.execute("insert into test_data(candidate_id,revision,input_json,expected_json,needs_confirmation) values(?,1,'{}'::jsonb,'true'::jsonb,true)",id);
            return id;
        });
        mvc.perform(post("/api/v1/tests/"+pending+"/decisions").header("Authorization",lead).header("If-Match","\"0\"").contentType("application/json").content("{\"revision\":1,\"status\":\"ACCEPTED\"}")).andExpect(status().isConflict());
        mvc.perform(post("/api/v1/tests/"+test+"/decisions").header("Authorization",lead).header("If-Match","\"0\"").contentType("application/json").content("{\"revision\":1,\"status\":\"ACCEPTED\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACCEPTED"));
        mvc.perform(get("/api/v1/analyses/"+analysis+"/tests/export").header("Authorization",lead)).andExpect(status().isOk()).andExpect(content().contentType("application/zip"));
        tx.executeWithoutResult(s->{
            UUID snap=db.insertId("insert into pr_snapshots(pr_id,project_id,base_sha,head_sha,complete) values(?,?,?,?,true) returning id",pr,project,"a".repeat(40),"c".repeat(40));db.execute("update pull_requests set current_snapshot_id=?,version=version+1 where id=?",snap,pr);
        }
        );
        mvc.perform(get("/api/v1/analyses/"+analysis+"/tests/export").header("Authorization",lead)).andExpect(status().isConflict());
    }

    @Test void adminCannotCreateProject() throws Exception {
        String email="admin-"+UUID.randomUUID()+"@example.test";
        String bearer="Bearer "+registerLogin(email);
        db.execute("update users set system_role='ADMIN' where email=?",email);
        mvc.perform(post("/api/v1/projects").header("Authorization",bearer).contentType("application/json")
            .content("{\"name\":\"Admin project\"}")).andExpect(status().isForbidden());
    }
    @Test void authAndAuthorizationNegativeCases() throws Exception {
        mvc.perform(get("/api/v1/projects")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/projects").header("Authorization","Bearer malformed")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/register").contentType("application/json")
            .content("{\"email\":\"invalid\",\"fullName\":\"Test\",\"password\":\"short\"}")).andExpect(status().isUnprocessableEntity());
        String email="negative-"+UUID.randomUUID()+"@example.test";
        String bearer="Bearer "+registerLogin(email);
        mvc.perform(get("/api/v1/admin/users").header("Authorization",bearer)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/projects").header("Authorization",bearer).contentType("application/json")
            .content("{\"name\":\"Wallet\"}")).andExpect(status().isCreated());
        mvc.perform(get("/api/v1/auth/me").header("Authorization",bearer)).andExpect(status().isOk())
            .andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
            .content(json.writeValueAsString(Map.of("email",email,"password","WrongPassword123!")))).andExpect(status().isUnauthorized());
        var response=mvc.perform(post("/api/v1/auth/login").contentType("application/json")
            .content(json.writeValueAsString(Map.of("email",email,"password","LongTestPassword!123")))).andExpect(status().isOk()).andReturn().getResponse();
        String refresh=response.getHeaders("Set-Cookie").stream().filter(x->x.startsWith("sg_refresh=")).findFirst().orElseThrow();
        String csrf=response.getHeaders("Set-Cookie").stream().filter(x->x.startsWith("sg_csrf=")).findFirst().orElseThrow();
        assertTrue(refresh.contains("HttpOnly")); assertTrue(refresh.contains("SameSite=Strict"));
        String token=refresh.split(";",2)[0].substring("sg_refresh=".length());
        String proof=csrf.split(";",2)[0].substring("sg_csrf=".length());
        Cookie rc=new Cookie("sg_refresh",token), cc=new Cookie("sg_csrf",proof);
        String auth="Bearer "+json.readTree(response.getContentAsString()).path("accessToken").asText();
        mvc.perform(post("/api/v1/auth/refresh").cookie(rc,cc)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/auth/refresh").cookie(rc,cc).header("X-CSRF-Token","forged")).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/auth/refresh").cookie(rc,cc).header("X-CSRF-Token",proof)).andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/refresh").cookie(rc,cc).header("X-CSRF-Token",proof)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/me").header("Authorization",auth)).andExpect(status().isUnauthorized());
    }
}
