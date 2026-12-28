package vn.edu.hust.specguard.api;

import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.edu.hust.specguard.application.Access;
import vn.edu.hust.specguard.infrastructure.Database;

@RestController
public class ChoiceController {
    private final Database db;
    private final Access access;
    public ChoiceController(Database db, Access access) {
        this.db=db;
        this.access=access;
    }

    private static final String SNAPSHOTS="""
        from pr_snapshots s join pull_requests p on p.id=s.pr_id
        join repository_connections r on r.id=p.repository_id
        """;
    private static final String ANALYSES=SNAPSHOTS+" join analysis_results a on a.snapshot_id=s.id ";
    private static final String PR="p.id as pr_id,p.repository_id,r.owner,r.name,p.number,p.title as pull_title,";
    private static final String ANALYSIS=PR+"a.id as analysis_id,a.created_at,a.freshness,a.snapshot_id,";

    @GetMapping("/api/v1/projects/{projectId}/choices/{resource}")
    public Object choices(Authentication auth,@PathVariable UUID projectId,@PathVariable String resource) {
        access.project(projectId,UUID.fromString(auth.getName()),false);
        String query=switch(resource) {
            case "prId" -> """
                select p.id,p.repository_id,p.current_snapshot_id,p.number,p.title,p.state,r.owner,r.name
                from pull_requests p join repository_connections r on r.id=p.repository_id
                where p.project_id=? order by p.updated_at desc
                """;
            case "snapshotId" -> "select "+PR+"s.id,s.head_sha,s.captured_at "+SNAPSHOTS+
                " where p.project_id=? order by s.captured_at desc";
            case "jobId" -> "select "+PR+"j.id,j.created_at,j.status,j.strategy,j.snapshot_id "+SNAPSHOTS+
                " join analysis_jobs j on j.snapshot_id=s.id where p.project_id=? order by j.created_at desc";
            case "analysisId" -> "select "+ANALYSIS+"a.id,left(a.summary,120) as summary "+ANALYSES+
                " where p.project_id=? order by a.created_at desc";
            case "testId" -> "select "+ANALYSIS+"t.id,t.status,v.title,t.current_revision "+ANALYSES+"""
                join test_candidates t on t.analysis_id=a.id
                join test_revisions v on v.candidate_id=t.id and v.number=t.current_revision
                where p.project_id=? order by a.created_at desc,v.title
                """;
            case "findingId" -> "select "+ANALYSIS+"f.id,f.path,f.line_number,f.severity,left(f.message,150) as message "+ANALYSES+
                " join review_findings f on f.analysis_id=a.id where p.project_id=? order by a.created_at desc,f.path";
            case "criterionId","testCriteria" -> "select "+ANALYSIS+"""
                c.id,c.code,left(c.criterion_text,140) as criterion_text,sp.code as spec_code,v.number as spec_number
                """+ANALYSES+"""
                join job_spec_versions l on l.job_id=a.job_id
                join spec_versions v on v.id=l.spec_version_id join specifications sp on sp.id=v.spec_id
                join acceptance_criteria c on c.spec_version_id=v.id
                where p.project_id=?
                """+(resource.equals("criterionId")?
                " and exists(select 1 from spec_assessments x where x.analysis_id=a.id and x.criterion_id=c.id)":"")+
                " order by a.created_at desc,sp.code,c.position";
            case "specVersionId","specVersionIds" -> """
                select v.id,v.spec_id,v.number,v.status,v.version,s.code,s.title
                from spec_versions v join specifications s on s.id=v.spec_id where v.project_id=?
                """+(resource.equals("specVersionIds")?" and v.status='APPROVED'":"")+" order by s.code,v.number desc";
            default -> throw ApiException.invalid("Loại danh sách không hợp lệ.");
        };
        return db.rows(query,projectId);
    }
}
