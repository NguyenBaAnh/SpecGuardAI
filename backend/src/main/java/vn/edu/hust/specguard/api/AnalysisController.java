package vn.edu.hust.specguard.api;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hust.specguard.application.AnalysisService;
@RestController @RequestMapping("/api/v1")
public class AnalysisController {
    private final AnalysisService service;
    private final ControllerSupport support;
    public AnalysisController(AnalysisService service,ControllerSupport support){
        this.service=service;
        this.support=support;
    }
    @PostMapping(value="/pulls/{prId}/analyze",consumes="application/json")
    public ResponseEntity<?> requestAnalysis(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("requestAnalysis","AnalysisRequest",path,body,request,response,null,authentication);
        return support.respond(202,service.handle(c));
    }
    @GetMapping(value="/jobs/{jobId}")
    public ResponseEntity<?> getJob(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("getJob","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/pulls/{prId}/analyses")
    public ResponseEntity<?> listAnalyses(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listAnalyses","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/analyses/{analysisId}")
    public ResponseEntity<?> getAnalysis(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("getAnalysis","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/analyses/{analysisId}/risk")
    public ResponseEntity<?> getRisk(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("getRisk","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/analyses/{analysisId}/findings")
    public ResponseEntity<?> listFindings(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("listFindings","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/analyses/{analysisId}/compliance")
    public ResponseEntity<?> getCompliance(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("getCompliance","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @GetMapping(value="/analyses/{analysisId}/impact-labels")
    public ResponseEntity<?> getImpactLabels(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("getImpactLabels","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
}
