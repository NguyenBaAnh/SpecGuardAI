package vn.edu.hust.specguard.api;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hust.specguard.application.ReviewService;
@RestController @RequestMapping("/api/v1")
public class ReviewController {
    private final ReviewService service;
    private final ControllerSupport support;
    public ReviewController(ReviewService service,ControllerSupport support){
        this.service=service;
        this.support=support;
    }
    @PostMapping(value="/findings/{findingId}/decisions",consumes="application/json")
    public ResponseEntity<?> confirmFinding(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("confirmFinding","FindingDecisionInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @PostMapping(value="/analyses/{analysisId}/compliance/{criterionId}/decisions",consumes="application/json")
    public ResponseEntity<?> assessCriterion(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("assessCriterion","AssessmentInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @PostMapping(value="/snapshots/{snapshotId}/comments",consumes="application/json")
    public ResponseEntity<?> comment(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("comment","ManualCommentInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @GetMapping(value="/snapshots/{snapshotId}/comments")
    public ResponseEntity<?> listComments(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listComments","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/analyses/{analysisId}/reviews",consumes="application/json")
    public ResponseEntity<?> decideReview(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("decideReview","ReviewInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @GetMapping(value="/analyses/{analysisId}/reviews")
    public ResponseEntity<?> listReviewDecisions(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listReviewDecisions","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
}
