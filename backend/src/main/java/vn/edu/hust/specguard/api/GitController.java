package vn.edu.hust.specguard.api;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hust.specguard.application.GitService;
@RestController @RequestMapping("/api/v1")
public class GitController {
    private final GitService service;
    private final ControllerSupport support;
    public GitController(GitService service,ControllerSupport support){
        this.service=service;
        this.support=support;
    }
    @PostMapping(value="/projects/{projectId}/repositories",consumes="application/json")
    public ResponseEntity<?> connectRepository(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("connectRepository","RepositoryInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @GetMapping(value="/projects/{projectId}/repositories")
    public ResponseEntity<?> listRepositories(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listRepositories","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/pulls/{prId}/spec-links")
    public ResponseEntity<?> getSpecLinks(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("getSpecLinks","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PutMapping(value="/pulls/{prId}/spec-links",consumes="application/json")
    public ResponseEntity<?> replaceSpecLinks(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("replaceSpecLinks","SpecLinks",path,body,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/repositories/{repositoryId}/sync")
    public ResponseEntity<?> syncPulls(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("syncPulls","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/repositories/{repositoryId}/pulls")
    public ResponseEntity<?> listPulls(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listPulls","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/pulls/{prId}")
    public ResponseEntity<?> getPull(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("getPull","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/pulls/{prId}/snapshots")
    public ResponseEntity<?> listSnapshots(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listSnapshots","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/snapshots/{snapshotId}/diff")
    public ResponseEntity<?> getDiff(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("getDiff","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/pulls/{prId}/reviewers")
    public ResponseEntity<?> listReviewers(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listReviewers","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/pulls/{prId}/reviews")
    public ResponseEntity<?> listExternalReviews(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listExternalReviews","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/pulls/{prId}/history")
    public ResponseEntity<?> getHistory(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("getHistory","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
}
