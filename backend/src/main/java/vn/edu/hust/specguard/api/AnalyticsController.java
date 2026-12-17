package vn.edu.hust.specguard.api;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hust.specguard.application.AnalyticsService;
@RestController @RequestMapping("/api/v1")
public class AnalyticsController {
    private final AnalyticsService service;
    private final ControllerSupport support;
    public AnalyticsController(AnalyticsService service,ControllerSupport support){
        this.service=service;
        this.support=support;
    }
    @PostMapping(value="/repositories/{repositoryId}/coverage",consumes="multipart/form-data")
    public ResponseEntity<?> importCoverage(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestParam("file") MultipartFile file){
        Call c=support.call("importCoverage","",path,null,request,response,file,authentication);
        return support.respond(201,service.handle(c));
    }
    @GetMapping(value="/repositories/{repositoryId}/coverage")
    public ResponseEntity<?> listCoverage(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listCoverage","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/projects/{projectId}/dashboard")
    public ResponseEntity<?> dashboard(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("dashboard","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
}
