package vn.edu.hust.specguard.infrastructure;
import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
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
    static ApiException accessError(int status,HttpHeaders headers){
        if ("0".equals(headers.firstValue("x-ratelimit-remaining").orElse(""))) {
            String retry="Hãy thử lại sau khi hạn mức được đặt lại.";
            try {
                var reset=Instant.ofEpochSecond(Long.parseLong(headers.firstValue("x-ratelimit-reset").orElse("")));
                var local=reset.atZone(ZoneId.of("Asia/Ho_Chi_Minh"));
                retry="Thử lại sau "+local.format(DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy"))+" (giờ Việt Nam).";
            } catch (NumberFormatException | java.time.DateTimeException ignored) {
                // Some proxies omit the reset time.
            }
            return new ApiException(429,"GITHUB_RATE_LIMIT","Đã hết lượt đọc GitHub. "+retry);
        }
        if (status==429 || headers.firstValue("retry-after").isPresent())
            return new ApiException(429,"GITHUB_RATE_LIMIT","GitHub đang giới hạn yêu cầu. Hãy thử lại sau.");
        return ApiException.unavailable("GitHub từ chối truy cập. Kiểm tra quyền đọc kho mã và kết nối GitHub.");
    }
    private Reply get(String path,String token){
        try{
            var req=HttpRequest.newBuilder(URI.create("https://api.github.com"+path)).timeout(Duration.ofSeconds(30)).header("Accept","application/vnd.github+json").header("X-GitHub-Api-Version","2022-11-28").header("User-Agent","SpecGuardAI");
            if(token!=null&&!token.isBlank())req.header("Authorization","Bearer "+token);
            var r=http.send(req.GET().build(),HttpResponse.BodyHandlers.ofString());
            if(r.statusCode()==404)throw ApiException.missing();
            if(r.statusCode()==401)throw ApiException.invalid("GitHub rejected credentials");
            if(r.statusCode()==403||r.statusCode()==429)throw accessError(r.statusCode(),r.headers());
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
    public Map<String,byte[]> javaSources(String owner,String name,String sha,String token,List<String> changed) {
        if (!sha.matches("[0-9a-f]{40}")) throw ApiException.invalid("Commit PR không hợp lệ.");
        String git=base(owner,name)+"/git";
        var listing=get(git+"/trees/"+sha+"?recursive=1",token).json;
        if (listing.path("truncated").asBoolean()) throw ApiException.invalid("Cây mã GitHub quá lớn. Hãy dùng tệp thay thế.");
        var entries=selectJava(listing.path("tree"),changed);
        Map<String,byte[]> files=new LinkedHashMap<>();
        int remaining=120000;
        for(var e:entries.entrySet()){
            var item=e.getValue();
            int size=item.path("size").asInt(-1);
            String hash=item.path("sha").asText();
            if(size<0 || size>remaining || !hash.matches("[0-9a-f]{40}"))
                throw ApiException.invalid("Mã Java vượt giới hạn 120.000 byte hoặc thiếu thông tin tệp.");
            var blob=get(git+"/blobs/"+hash,token).json;
            if(!hash.equals(blob.path("sha").asText()) || !"base64".equals(blob.path("encoding").asText()))
                throw ApiException.unavailable("GitHub trả về mã nguồn không hợp lệ.");
            byte[] bytes=Base64.getMimeDecoder().decode(blob.path("content").asText());
            if(bytes.length!=size) throw ApiException.unavailable("GitHub trả về tệp không đầy đủ.");
            files.put(e.getKey(),bytes);
            remaining-=size;
        }
        return files;
    }

    static Map<String,JsonNode> selectJava(JsonNode tree,List<String> changed) {
        Set<String> required=new LinkedHashSet<>(),roots=new HashSet<>();
        for(String path:changed) {
            if(!path.endsWith(".java") || ("/"+path).contains("/src/test/")) continue;
            required.add(path);
            int i=("/"+path).lastIndexOf("/src/main/java/");
            if(i>=0) roots.add(path.substring(0,i+"src/main/java/".length()));
        }
        Map<String,JsonNode> module=new LinkedHashMap<>(),modified=new LinkedHashMap<>();
        for(var item:tree){
            String path=item.path("path").asText();
            if(!"blob".equals(item.path("type").asText()) || !path.endsWith(".java")
                || !item.path("mode").asText().startsWith("100") || ("/"+path).contains("/src/test/")) continue;
            if(required.contains(path)) modified.put(path,item);
            if(required.contains(path) || roots.stream().anyMatch(path::startsWith)) module.put(path,item);
        }
        if(required.isEmpty() || modified.size()!=required.size())
            throw ApiException.invalid("Không tìm thấy đủ mã Java thay đổi trong PR. Hãy chọn tệp thay thế.");
        if(modified.size()>50) throw ApiException.invalid("PR vượt 50 tệp Java. Hãy chọn tệp thay thế.");
        // Include unchanged helpers in small modules without fetching an entire monorepo.
        return module.size()<=12 && module.values().stream().mapToLong(n->n.path("size").asLong()).sum()<=120000
            ?module:modified;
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
