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
public class TestController {
    private final ReviewService service;
    private final ControllerSupport support;
    public TestController(ReviewService service,ControllerSupport support){
        this.service=service;
        this.support=support;
    }
    @PostMapping(value="/analyses/{analysisId}/tests",consumes="application/json")
    public ResponseEntity<?> createCandidate(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("createCandidate","TestRevisionInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @GetMapping(value="/analyses/{analysisId}/tests")
    public ResponseEntity<?> listTests(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listTests","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/tests/{testId}")
    public ResponseEntity<?> getTest(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("getTest","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/tests/{testId}/revisions")
    public ResponseEntity<?> listTestRevisions(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listTestRevisions","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/tests/{testId}/revisions",consumes="application/json")
    public ResponseEntity<?> reviseTest(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("reviseTest","TestRevisionInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @PostMapping(value="/tests/{testId}/decisions",consumes="application/json")
    public ResponseEntity<?> decideTest(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("decideTest","TestDecisionInput",path,body,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/analyses/{analysisId}/tests/export",produces="application/zip")
    public ResponseEntity<?> exportTests(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("exportTests","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
}
