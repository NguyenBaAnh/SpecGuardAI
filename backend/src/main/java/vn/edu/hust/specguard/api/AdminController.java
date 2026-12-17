package vn.edu.hust.specguard.api;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hust.specguard.application.AdminService;
@RestController @RequestMapping("/api/v1")
public class AdminController {
    private final AdminService service;
    private final ControllerSupport support;
    public AdminController(AdminService service,ControllerSupport support){
        this.service=service;
        this.support=support;
    }
    @GetMapping(value="/admin/users")
    public ResponseEntity<?> listUsers(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listUsers","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PatchMapping(value="/admin/users/{userId}",consumes="application/json")
    public ResponseEntity<?> manageAccount(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("manageAccount","AccountUpdate",path,body,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/admin/ai-configurations")
    public ResponseEntity<?> listAiConfigs(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listAiConfigs","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/admin/ai-configurations",consumes="application/json")
    public ResponseEntity<?> configureAi(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("configureAi","AiConfigInput",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @GetMapping(value="/admin/audit")
    public ResponseEntity<?> audit(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("audit","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/projects/{projectId}/audit")
    public ResponseEntity<?> projectLogs(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("projectLogs","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
}
