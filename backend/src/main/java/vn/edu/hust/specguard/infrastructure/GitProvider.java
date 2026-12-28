package vn.edu.hust.specguard.infrastructure;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
public interface GitProvider {
    record PullBundle(JsonNode detail,List<JsonNode> files,List<JsonNode> reviews,List<JsonNode> commits,boolean complete){
    }
    record SyncBundle(List<PullBundle> pulls,boolean partial,List<String> warnings){
    }
    JsonNode repository(String owner,String name,String token);
    JsonNode issue(String owner,String name,long number,String token);
    JsonNode commit(String owner,String name,String sha,String token);
    java.util.Map<String,byte[]> javaSources(String owner,String name,String sha,String token,List<String> changed);
    SyncBundle fetch(String owner,String name,String token);
}
