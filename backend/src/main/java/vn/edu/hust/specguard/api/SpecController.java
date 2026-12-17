package vn.edu.hust.specguard.api;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hust.specguard.application.SpecificationService;
@RestController @RequestMapping("/api/v1")
public class SpecController {
    private final SpecificationService service;
    private final ControllerSupport support;
    public SpecController(SpecificationService service,ControllerSupport support){
        this.service=service;
        this.support=support;
    }
    @PostMapping(value="/projects/{projectId}/specifications",consumes="application/json")
    public ResponseEntity<?> createSpec(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("createSpec","SpecInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @GetMapping(value="/projects/{projectId}/specifications")
    public ResponseEntity<?> listSpecs(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listSpecs","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/specifications/{specId}")
    public ResponseEntity<?> getSpec(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("getSpec","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/specifications/{specId}/versions")
    public ResponseEntity<?> listVersions(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listVersions","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/specifications/{specId}/versions",consumes="application/json")
    public ResponseEntity<?> createVersion(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("createVersion","VersionInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @GetMapping(value="/spec-versions/{specVersionId}")
    public ResponseEntity<?> getVersion(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("getVersion","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PatchMapping(value="/spec-versions/{specVersionId}",consumes="application/json")
    public ResponseEntity<?> updateDraft(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("updateDraft","VersionInput",path,body,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/spec-versions/{specVersionId}/criteria")
    public ResponseEntity<?> listCriterions(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listCriterions","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/spec-versions/{specVersionId}/criteria",consumes="application/json")
    public ResponseEntity<?> addCriterion(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("addCriterion","CriterionInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @PutMapping(value="/spec-versions/{specVersionId}/criteria/{itemId}",consumes="application/json")
    public ResponseEntity<?> updateCriterion(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("updateCriterion","CriterionInput",path,body,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @DeleteMapping(value="/spec-versions/{specVersionId}/criteria/{itemId}")
    public ResponseEntity<?> removeCriterion(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("removeCriterion","",path,null,request,response,null,authentication);
        return support.respond(204,service.handle(c));
    }
    @GetMapping(value="/spec-versions/{specVersionId}/contracts")
    public ResponseEntity<?> listContracts(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listContracts","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/spec-versions/{specVersionId}/contracts",consumes="application/json")
    public ResponseEntity<?> addContract(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("addContract","ContractInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @PutMapping(value="/spec-versions/{specVersionId}/contracts/{itemId}",consumes="application/json")
    public ResponseEntity<?> updateContract(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("updateContract","ContractInput",path,body,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @DeleteMapping(value="/spec-versions/{specVersionId}/contracts/{itemId}")
    public ResponseEntity<?> removeContract(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("removeContract","",path,null,request,response,null,authentication);
        return support.respond(204,service.handle(c));
    }
    @PostMapping(value="/spec-versions/{specVersionId}/submit")
    public ResponseEntity<?> submitSpec(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("submitSpec","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/spec-versions/{specVersionId}/approve")
    public ResponseEntity<?> approveSpec(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("approveSpec","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/spec-versions/{specVersionId}/return",consumes="application/json")
    public ResponseEntity<?> returnSpec(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("returnSpec","Reason",path,body,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/spec-versions/{specVersionId}/archive")
    public ResponseEntity<?> archiveSpec(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("archiveSpec","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/specifications/{specId}/issues")
    public ResponseEntity<?> listIssues(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listIssues","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/specifications/{specId}/issues",consumes="application/json")
    public ResponseEntity<?> linkIssue(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("linkIssue","IssueLink",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @DeleteMapping(value="/specifications/{specId}/issues/{repositoryId}/{issueNumber}")
    public ResponseEntity<?> unlinkIssue(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("unlinkIssue","",path,null,request,response,null,authentication);
        return support.respond(204,service.handle(c));
    }
}
