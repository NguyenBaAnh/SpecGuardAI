package vn.edu.hust.specguard.application;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.specguard.api.ApiException;
import vn.edu.hust.specguard.infrastructure.Database;

@Service
public class DirectHistory {
    private final Database db;
    private final Access access;

    public DirectHistory(Database db, Access access) {
        this.db = db;
        this.access = access;
    }

    @Transactional
    public UUID save(UUID project, UUID actor, Map<String,String> files, boolean retainSource, String spec, String model, JsonNode result) {
        access.project(project,actor,true,"LEAD","DEVELOPER","REVIEWER");
        UUID id = db.insertId("""
            insert into direct_reviews(project_id,author_id,paths,specification,model,summary,risk,findings)
            values(?,?,?::jsonb,?,?,?,?,?::jsonb) returning id
            """,project,actor,db.json(files.keySet()),spec,model,result.path("summary").asText(),
            result.path("risk").asInt(),db.json(result.path("findings")));
        if (retainSource) db.execute("insert into direct_review_sources(review_id,sources) values(?,?::jsonb)",id,db.json(files));
        int index = 0;
        for (var test : result.path("tests")) {
            append(id,index++,1,actor,test,"PENDING","");
        }
        access.audit(actor,project,"SAVE_DIRECT_REVIEW","DIRECT_REVIEW",id,null);
        return id;
    }

    private void append(UUID id,int position,int version,UUID actor,JsonNode test,String status,String reason) {
        db.execute("""
            insert into direct_test_versions(review_id,position,version,actor_id,candidate,status,reason)
            values(?,?,?,?,?::jsonb,?,?)
            """,id,position,version,actor,db.json(test),status,reason);
    }

    public Map<String,Object> list(UUID project,UUID actor,int page) {
        access.project(project,actor,false);
        if (page<0) throw ApiException.invalid("Trang không hợp lệ.");
        return db.page("""
            select r.id,r.created_at,r.paths,r.risk,u.full_name as author,
              (select count(*) from direct_test_versions t where t.review_id=r.id and version=1) as test_count
            from direct_reviews r join users u on u.id=r.author_id
            where project_id=? order by r.created_at desc,r.id desc
            """,page,10,project);
    }

    public Map<String,Object> detail(UUID project,UUID actor,UUID id) {
        access.project(project,actor,false);
        var review = db.one("""
            select r.*,u.full_name as author,exists(select 1 from direct_review_sources s where s.review_id=r.id) has_source from direct_reviews r join users u on u.id=r.author_id
            where r.id=? and r.project_id=?
            """,id,project);
        review.put("versions", db.rows("""
            select t.position,t.version,t.candidate,t.status,t.reason,t.created_at,u.full_name as actor
            from direct_test_versions t join users u on u.id=t.actor_id
            where t.review_id=? order by t.position,t.version desc
            """,id));
        return review;
    }

    @Transactional
    public Map<String,Object> update(UUID project, UUID actor, UUID id, int position, JsonNode body) {
        String status = body.path("status").asText();
        if ("PENDING".equals(status)) access.project(project,actor,true,"LEAD","DEVELOPER","REVIEWER");
        else access.project(project,actor,true,"LEAD","REVIEWER");
        var row = db.one("""
            select t.* from direct_test_versions t join direct_reviews r on r.id=t.review_id
            where r.project_id=? and r.id=? and t.position=? order by version desc limit 1
            """,project,id,position);
        int version = (int)row.get("version");
        if (body.path("version").asInt()!=version)
            throw ApiException.conflict("Test đã thay đổi. Hãy tải lại trước khi sửa.");
        String reason = body.path("reason").asText("").strip();
        JsonNode test = (JsonNode)row.get("candidate");
        if (reason.length()>2000) throw ApiException.invalid("Lý do tối đa 2.000 ký tự.");
        switch (status) {
            case "PENDING" -> {
                test = body.path("candidate");
                if (!test.path("title").isTextual() || test.path("title").asText().isBlank()
                    || !test.path("code").isTextual() || test.path("code").asText().isBlank()
                    || !test.has("input") || !test.has("expected") || test.toString().length()>100000)
                    throw ApiException.invalid("Kiểm tra tiêu đề, mã JUnit và dữ liệu kiểm thử.");
            }
            case "ACCEPTED","REJECTED" -> {
                if (!"PENDING".equals(row.get("status"))) throw ApiException.conflict("Test đã được xử lý.");
                if (status.equals("ACCEPTED") && !body.path("verified").asBoolean())
                    throw ApiException.invalid("Cần xác nhận dữ liệu kiểm thử.");
                if (status.equals("REJECTED") && reason.isBlank())
                    throw ApiException.invalid("Hãy ghi lý do từ chối.");
            }
            default -> throw ApiException.invalid("Trạng thái không hợp lệ.");
        }
        append(id,position,version+1,actor,test,status,reason);
        access.audit(actor,project,"DIRECT_TEST_"+status,"DIRECT_REVIEW",id,"Test "+(position+1));
        return detail(project,actor,id);
    }
}
