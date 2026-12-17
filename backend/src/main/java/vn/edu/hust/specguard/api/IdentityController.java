package vn.edu.hust.specguard.api;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hust.specguard.application.IdentityService;
@RestController @RequestMapping("/api/v1")
public class IdentityController {
    private final IdentityService service;
    private final ControllerSupport support;
    public IdentityController(IdentityService service,ControllerSupport support){
        this.service=service;
        this.support=support;
    }
    @PostMapping(value="/auth/register",consumes="application/json")
    public ResponseEntity<?> register(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("register","Register",path,body,request,response,null,authentication);
        return support.respond(201,service.handle(c));
    }
    @PostMapping(value="/auth/login",consumes="application/json")
    public ResponseEntity<?> login(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("login","Login",path,body,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/auth/refresh")
    public ResponseEntity<?> refresh(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("refresh","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/auth/logout")
    public ResponseEntity<?> logout(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("logout","",path,null,request,response,null,authentication);
        return support.respond(204,service.handle(c));
    }
    @PostMapping(value="/auth/forgot-password",consumes="application/json")
    public ResponseEntity<?> requestReset(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("requestReset","Forgot",path,body,request,response,null,authentication);
        return support.respond(202,service.handle(c));
    }
    @PostMapping(value="/auth/reset-password",consumes="application/json")
    public ResponseEntity<?> resetPassword(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("resetPassword","Reset",path,body,request,response,null,authentication);
        return support.respond(204,service.handle(c));
    }
    @GetMapping(value="/auth/me")
    public ResponseEntity<?> getProfile(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication){
        Call c=support.call("getProfile","",path,null,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PatchMapping(value="/auth/me",consumes="application/json")
    public ResponseEntity<?> updateProfile(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("updateProfile","ProfileUpdate",path,body,request,response,null,authentication);
        return support.respond(200,service.handle(c));
    }
    @PostMapping(value="/auth/change-password",consumes="application/json")
    public ResponseEntity<?> changePassword(@PathVariable Map<String,String> path,HttpServletRequest request,HttpServletResponse response,Authentication authentication,@RequestBody JsonNode body){
        Call c=support.call("changePassword","PasswordChange",path,body,request,response,null,authentication);
        return support.respond(204,service.handle(c));
    }
}
