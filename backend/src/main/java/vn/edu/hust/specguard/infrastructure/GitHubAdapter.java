package vn.edu.hust.specguard.infrastructure;
import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.edu.hust.specguard.api.ApiException;
import vn.edu.hust.specguard.domain.DiffInspector;
@Component
public class GitHubAdapter implements GitProvider {
    private final ObjectMapper mapper;
    private final HttpClient http;
    private final int cap,prCap;
    public GitHubAdapter(ObjectMapper mapper,@Value("${specguard.github-page-cap}") int cap,@Value("${specguard.github-pr-cap}") int prCap){
        this.mapper=mapper;
        this.cap=Math.max(1,Math.min(cap,10));
        this.prCap=Math.max(1,Math.min(prCap,50));
        http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
    }
    private String base(String owner,String name){
        if(!owner.matches("[A-Za-z0-9-]{1,100}")||!name.matches("[A-Za-z0-9_.-]{1,100}")||name.equals(".")||name.equals(".."))throw ApiException.invalid("Invalid GitHub repository name");
        return "/repos/"+owner+"/"+name;
    }
    private record Reply(JsonNode json,boolean next){
    }
    private Reply get(String path,String token){
        try{
            var req=HttpRequest.newBuilder(URI.create("https://api.github.com"+path)).timeout(Duration.ofSeconds(30)).header("Accept","application/vnd.github+json").header("X-GitHub-Api-Version","2022-11-28").header("User-Agent","SpecGuardAI");
            if(token!=null&&!token.isBlank())req.header("Authorization","Bearer "+token);
            var r=http.send(req.GET().build(),HttpResponse.BodyHandlers.ofString());
            if(r.statusCode()==404)throw ApiException.missing();
            if(r.statusCode()==401)throw ApiException.invalid("GitHub rejected credentials");
            if(r.statusCode()==403||r.statusCode()==429)throw ApiException.unavailable("GitHub access denied or rate limited");
            if(r.statusCode()!=200)throw ApiException.unavailable("GitHub request failed");
            return new Reply(mapper.readTree(r.body()),r.headers().firstValue("Link").orElse("").contains("rel=\"next\""));
        }
        catch(ApiException e){
            throw e;
        }
        catch(InterruptedException e){
            Thread.currentThread().interrupt();
            throw ApiException.unavailable("GitHub request interrupted");
        }
        catch(Exception e){
            throw ApiException.unavailable("GitHub unavailable");
        }
    }
    private record Pages(List<JsonNode> items,boolean complete){
    }
    private Pages pages(String path,String token){
        var out=new ArrayList<JsonNode>();
        for(int page=1;page<=cap;page++){
            Reply r=get(path+(path.contains("?")?"&":"?")+"per_page=100&page="+page,token);
            if(!r.json.isArray())throw ApiException.unavailable("Unexpected GitHub response");
            r.json.forEach(out::add);
            if(!r.next)return new Pages(out,true);
        }
        return new Pages(out,false);
    }
    public JsonNode repository(String owner,String name,String token){
        return get(base(owner,name),token).json;
    }
    public JsonNode issue(String owner,String name,long n,String token){
        if(n<1)throw ApiException.invalid("Issue number");
        return get(base(owner,name)+"/issues/"+n,token).json;
    }
    public JsonNode commit(String owner,String name,String sha,String token){
        if(!sha.matches("[0-9a-f]{40}"))throw ApiException.invalid("Invalid SHA");
        return get(base(owner,name)+"/commits/"+sha,token).json;
    }
    public SyncBundle fetch(String owner,String name,String token){
        String base=base(owner,name);
        var prs=pages(base+"/pulls?state=all&sort=updated&direction=desc",token);
        boolean partial=!prs.complete||prs.items.size()>prCap;
        var warnings=new ArrayList<String>();
        var out=new ArrayList<PullBundle>();
        if(partial)warnings.add("PR pagination or per-sync PR cap reached; latest PRs only");
        for(var item:prs.items.stream().limit(prCap).toList()){
            long number=item.path("number").asLong();
            String path=base+"/pulls/"+number;
            var detail=get(path,token).json;
            var files=pages(path+"/files",token);
            var reviews=pages(path+"/reviews",token);
            var commits=pages(path+"/commits",token);
            var latest=get(path,token).json;
            if(!detail.path("head").path("sha").equals(latest.path("head").path("sha"))||!detail.path("base").path("sha").equals(latest.path("base").path("sha")))throw ApiException.conflict("PR changed during synchronization; retry");
            boolean complete=files.complete&&files.items.size()==detail.path("changed_files").asInt(-1);
            for(var f:files.items){
                var stat=DiffInspector.inspect(f.hasNonNull("patch")?f.get("patch").asText():null);
                if(!stat.complete()||stat.additions()!=f.path("additions").asInt()||stat.deletions()!=f.path("deletions").asInt())complete=false;
            }
            if(!complete||!reviews.complete||!commits.complete){
                partial=true;
                warnings.add("PR #"+number+": incomplete files/reviews/commits");
            }
            out.add(new PullBundle(detail,files.items,reviews.items,commits.items,complete));
        }
        return new SyncBundle(out,partial,List.copyOf(warnings));
    }
}
