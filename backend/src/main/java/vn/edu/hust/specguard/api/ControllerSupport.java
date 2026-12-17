package vn.edu.hust.specguard.api;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import jakarta.servlet.http.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
@Component
public class ControllerSupport {
    private final ContractValidator validator;
    private final Map<String,Bucket> buckets=new ConcurrentHashMap<>();
    private record Bucket(long minute,int count){
    }
    public ControllerSupport(ContractValidator validator){
        this.validator=validator;
    }
    public Call call(String operation,String schema,Map<String,String> path,JsonNode body,HttpServletRequest req,HttpServletResponse res,MultipartFile file,Authentication auth){
        UUID user=auth!=null&&auth.isAuthenticated()&&!"anonymousUser".equals(auth.getName())?UUID.fromString(auth.getName()):null;
        if(req.getContentLengthLong()>6L*1024*1024)throw new ApiException(413,"PAYLOAD_TOO_LARGE","Request exceeds limit");
        long minute=System.currentTimeMillis()/60000;
        boolean sensitive=Set.of("login","register","requestReset","resetPassword","refresh").contains(operation);
        String key=sensitive?req.getRemoteAddr()+":"+operation:(user==null?req.getRemoteAddr():user.toString());
        int limit=sensitive?12:240;
        if(buckets.size()>10000)buckets.entrySet().removeIf(e->e.getValue().minute<minute);
        if(buckets.size()>20000&&!buckets.containsKey(key))throw new ApiException(429,"RATE_LIMITED","Rate limit capacity reached");
        Bucket b=buckets.compute(key,(k,old)->old==null||old.minute!=minute?new Bucket(minute,1):new Bucket(minute,old.count+1));
        if(b.count>limit){
            res.setHeader("Retry-After","60");
            throw new ApiException(429,"RATE_LIMITED","Too many requests");
        }
        for(var entry:path.entrySet()){
            if(entry.getKey().equals("issueNumber")){
                try{
                    if(Long.parseLong(entry.getValue())<=0)throw ApiException.invalid("Invalid issue number");
                }
                catch(NumberFormatException ex){
                    throw ApiException.invalid("Invalid issue number");
                }
            }
            else if(!entry.getValue().matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))throw ApiException.invalid("Invalid resource ID");
        }
        if(body==null)body=JsonNodeFactory.instance.objectNode();
        validator.checkBody(schema,body);
        res.setHeader("Cache-Control","no-store");
        return new Call(operation,path,body,req,res,file,user);
    }
    public ResponseEntity<?> respond(int status,Object data){
        if(data instanceof byte[] bytes)return ResponseEntity.status(status).contentType(MediaType.parseMediaType("application/zip")).body(bytes);
        return data==null?ResponseEntity.status(status).build():ResponseEntity.status(status).body(data);
    }
}
