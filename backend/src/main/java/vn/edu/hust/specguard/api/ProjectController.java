package vn.edu.hust.specguard.api;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hust.specguard.application.ProjectService;
@RestController @RequestMapping("/api/v1")
public class ProjectController {
    private final ProjectService service;
    private final ControllerSupport support;
    public ProjectController(ProjectService service,ControllerSupport support){
        this.service=service;
        this.support=support;
    }
    @GetMapping(value="/projects")
    public ResponseEntity<?> listProjects(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listProjects","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/projects",consumes="application/json")
    public ResponseEntity<?> createProject(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("createProject","ProjectInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @GetMapping(value="/projects/{projectId}")
    public ResponseEntity<?> getProject(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("getProject","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PatchMapping(value="/projects/{projectId}",consumes="application/json")
    public ResponseEntity<?> updateProject(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("updateProject","ProjectInput",path,body,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/projects/{projectId}/archive")
    public ResponseEntity<?> archiveProject(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("archiveProject","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/projects/{projectId}/members")
    public ResponseEntity<?> listMembers(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listMembers","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @RequestMapping(value="/projects/{projectId}/members/by-email",consumes="application/json",
        method={RequestMethod.POST,RequestMethod.PATCH,RequestMethod.DELETE})
    public ResponseEntity<?> memberByEmail(@PathVariable Map<String,String> path,HttpServletRequest request,
            HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        String operation=switch(request.getMethod()){
            case "POST" -> "addMember";
            case "PATCH" -> "changeRole";
            case "DELETE" -> "removeMember";
            default -> throw ApiException.invalid("Invalid method");
        };
        if(body.isObject() && body.path("email").isTextual())
            ((com.fasterxml.jackson.databind.node.ObjectNode)body).put("email",
                vn.edu.hust.specguard.application.IdentityService.email(body.path("email").asText()));
        boolean remove=operation.equals("removeMember");
        Call c=support.call(operation,remove?"MemberEmail":"MemberEmailRole",path,body,request,response,null,authentication);
        return support.respond(remove?204:operation.equals("addMember")?201:200,service.handle(c));
    }
    @PostMapping(value="/projects/{projectId}/members",consumes="application/json")
    public ResponseEntity<?> addMember(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("addMember","MemberInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @PatchMapping(value="/projects/{projectId}/members/{userId}",consumes="application/json")
    public ResponseEntity<?> changeRole(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("changeRole","RoleChange",path,body,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @DeleteMapping(value="/projects/{projectId}/members/{userId}")
    public ResponseEntity<?> removeMember(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("removeMember","",path,null,request,response,null,authentication);
        return support.respond(204,service.handle(c));
    }
    @GetMapping(value="/projects/{projectId}/risk-policies")
    public ResponseEntity<?> listPolicies(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listPolicies","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/projects/{projectId}/risk-policies",consumes="application/json")
    public ResponseEntity<?> createPolicy(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("createPolicy","RiskPolicyInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
}
