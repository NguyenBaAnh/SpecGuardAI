package vn.edu.hust.specguard.api;

import com.fasterxml.jackson.databind.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipInputStream;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hust.specguard.application.*;
import vn.edu.hust.specguard.infrastructure.Database;

@RestController
public class DirectReviewController {
    private final Access access;
    private final Database db;
    private final GeminiEngine ai;
    private final ObjectMapper mapper;

    private final DirectHistory history;

    public DirectReviewController(Access access, Database db, GeminiEngine ai, ObjectMapper mapper, DirectHistory history) {
        this.history = history;
        this.access = access;
        this.db = db;
        this.ai = ai;
        this.mapper = mapper;
    }

    @PostMapping(value="/api/v1/projects/{projectId}/direct-review", consumes="multipart/form-data")
    public JsonNode review(@PathVariable UUID projectId, Authentication auth,
            @RequestParam MultipartFile file, @RequestParam(defaultValue="") String spec,
            @RequestParam(defaultValue="") String model,
            @RequestParam(defaultValue="false") boolean retainSource,
            @RequestParam(defaultValue="true") boolean preview) throws Exception {
        access.project(projectId, UUID.fromString(auth.getName()), true, "LEAD","DEVELOPER","REVIEWER");
        if (spec.length()>5000) throw ApiException.invalid("Đặc tả tối đa 5.000 ký tự.");
        var files = sources(file);
        String context = mapper.writeValueAsString(Map.of("files",files,"specification",spec));
        if (context.length()>120000) throw ApiException.invalid("Nội dung quá dài. Hãy chọn ít tệp hơn.");
        if (preview) return mapper.valueToTree(Map.of("paths",files.keySet(),"characters",context.length()));
        var config = db.one("select * from ai_configurations order by version desc limit 1");
        if (!Boolean.TRUE.equals(config.get("enabled")) || !"GEMINI".equals(config.get("provider")))
            throw ApiException.unavailable("Quản trị viên cần bật Gemini.");
        JsonNode result;
        try {
            if (!model.isBlank() && !model.equals(config.get("model"))) {
                if (!ai.alternatives(config).contains(model))
                    throw ApiException.invalid("Mô hình không khả dụng. Hãy tải lại danh sách Gemini.");
                config.put("model",model);
            }
            result = ai.direct(config,context);
            if (result.path("tests").isEmpty()) throw new IllegalStateException();
            for (var test : result.path("tests")) {
                if (!test.has("input") || !test.has("expected") || test.path("code").asText().isBlank())
                    throw new IllegalStateException();
            }

        } catch (ApiException e) {
            throw e;
        } catch (java.net.http.HttpTimeoutException e) {
            throw ApiException.unavailable("Gemini phản hồi quá chậm. Hãy chọn Flash-Lite hoặc thử lại sau.");
        } catch (GeminiEngine.Failure e) {
            throw new ApiException(e.status==429?429:503,"AI_PROVIDER",e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw ApiException.unavailable("Phân tích bị gián đoạn.");
        } catch (Exception e) {
            throw ApiException.unavailable("Gemini chưa trả về kết quả hợp lệ. Kiểm tra cấu hình AI hoặc thử lại với ít mã hơn.");
        }
        UUID id = history.save(projectId,UUID.fromString(auth.getName()),files,retainSource,spec,
            config.get("model").toString(),result);
        return ((com.fasterxml.jackson.databind.node.ObjectNode)result).put("reviewId",id.toString());
    }

    private static final String HISTORY = "/api/v1/projects/{projectId}/direct-reviews";

    @GetMapping(HISTORY)
    public Object list(@PathVariable UUID projectId, Authentication auth, @RequestParam(defaultValue="0") int page) {
        return history.list(projectId,UUID.fromString(auth.getName()),page);
    }

    @GetMapping(HISTORY+"/{reviewId}")
    public Object detail(@PathVariable UUID projectId,@PathVariable UUID reviewId, Authentication auth) {
        return history.detail(projectId,UUID.fromString(auth.getName()),reviewId);
    }

    @PostMapping(HISTORY+"/{reviewId}/tests/{position}")
    public Object update(@PathVariable UUID projectId,@PathVariable UUID reviewId,@PathVariable int position,
                         Authentication auth,@RequestBody JsonNode body) {
        return history.update(projectId,UUID.fromString(auth.getName()),reviewId,position,body);
    }

    static Map<String,String> sources(MultipartFile file) {
        String name = Objects.toString(file.getOriginalFilename(),"");
        if (file.getSize()>5*1024*1024) throw ApiException.invalid("Tệp vượt quá 5 MiB.");
        var files = new LinkedHashMap<String,String>();
        try (var in = file.getInputStream()) {
            if (name.endsWith(".java")) {
                add(files,name,in.readNBytes(120001));
            } else if (name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                try (var zip = new ZipInputStream(in)) {
                    int remaining = 8*1024*1024, count = 0, javaBytes = 120000;
                    for (var entry=zip.getNextEntry(); entry!=null; entry=zip.getNextEntry()) {
                        if (++count>500) throw ApiException.invalid("ZIP vượt quá 500 mục.");
                        String path = entry.getName();
                        boolean java = !entry.isDirectory() && path.endsWith(".java");
                        int limit = java ? Math.min(javaBytes,remaining) : remaining;
                        byte[] data = zip.readNBytes(limit+1);
                        if (data.length>limit) throw ApiException.invalid("ZIP vượt giới hạn giải nén hoặc dung lượng Java.");
                        remaining -= data.length;
                        if (java) {
                            javaBytes -= data.length;
                            add(files,path,data);
                        }
                    }
                }
            } else throw ApiException.invalid("Chỉ nhận .java hoặc .zip.");
        } catch (IOException | IllegalArgumentException e) {
            throw ApiException.invalid("Không đọc được ZIP hoặc mã nguồn UTF-8.");
        }
        if (files.isEmpty()) throw ApiException.invalid("Không có mã Java để phân tích.");
        return files;
    }

    static void add(Map<String,String> files,String path,byte[] data) throws IOException {
        if (path.length()>300 || path.startsWith("/") || path.contains("\\") || path.contains(":")
                || Arrays.asList(path.split("/")).contains("..") || path.chars().anyMatch(Character::isISOControl))
            throw ApiException.invalid("Đường dẫn Java không hợp lệ.");
        if (files.size()>=50 || data.length>120000) throw ApiException.invalid("Tối đa 50 tệp Java và 120.000 byte mã.");
        String code = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).toString();
        if (code.isBlank() || code.indexOf(0)>=0 || files.putIfAbsent(path,code)!=null)
            throw ApiException.invalid("Tệp Java trống, trùng đường dẫn hoặc chứa dữ liệu nhị phân.");
    }
}
