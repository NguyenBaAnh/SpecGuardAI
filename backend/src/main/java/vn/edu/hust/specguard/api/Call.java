package vn.edu.hust.specguard.api;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.*;
import org.springframework.web.multipart.MultipartFile;
public record Call(String operation,Map<String,String> path,JsonNode body,HttpServletRequest request,HttpServletResponse response,MultipartFile file,UUID user) {
    public UUID id(String key){
        return UUID.fromString(path.get(key));
    }
    public long pathLong(String key){
        return Long.parseLong(path.get(key));
    }
    public String text(String key){
        return body.path(key).asText();
    }
    public String text(String key,String fallback){
        return body.hasNonNull(key)?body.get(key).asText():fallback;
    }
    public String nullable(String key){
        return body.hasNonNull(key)?body.get(key).asText():null;
    }
    public UUID bodyId(String key){
        return UUID.fromString(text(key));
    }
    public List<UUID> ids(String key){
        var l=new ArrayList<UUID>();
        body.path(key).forEach(n->l.add(UUID.fromString(n.asText())));
        return l;
    }
    public String query(String key){
        return request.getParameter(key);
    }
    public int page(){
        return integer("page",0,0,Integer.MAX_VALUE);
    }
    public int size(){
        return integer("size",20,1,100);
    }
    private int integer(String k,int d,int lo,int hi){
        String v=query(k);
        if(v==null)return d;
        try{
            int n=Integer.parseInt(v);
            if(n>=lo&&n<=hi)return n;
        }
        catch(NumberFormatException ignored){
        }
        throw ApiException.invalid("Invalid "+k);
    }
    public String cookie(String key){
        if(request.getCookies()!=null)for(Cookie c:request.getCookies())if(c.getName().equals(key))return c.getValue();
        return null;
    }
    public void match(Map<String,Object> row){
        String h=request.getHeader("If-Match");
        if(h==null)throw new ApiException(428,"PRECONDITION_REQUIRED","If-Match is required");
        if(!h.equals("\""+row.get("version")+"\""))throw new ApiException(412,"VERSION_MISMATCH","Reload current resource before retry");
    }
    public void etag(Object version){
        response.setHeader("ETag","\""+version+"\"");
    }
    public void location(String path){
        response.setHeader("Location","/api/v1"+path);
    }
}
