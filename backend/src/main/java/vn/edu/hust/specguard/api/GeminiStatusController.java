package vn.edu.hust.specguard.api;

import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.edu.hust.specguard.application.Access;
import vn.edu.hust.specguard.application.GeminiEngine;
import vn.edu.hust.specguard.infrastructure.Database;

@RestController
public class GeminiStatusController {
    private final Access access;
    private final Database db;
    private final GeminiEngine ai;
    public GeminiStatusController(Access access, Database db, GeminiEngine ai){
        this.access=access;this.db=db;this.ai=ai;
    }

    @GetMapping("/api/v1/projects/{projectId}/gemini-status")
    public Object status(Authentication auth,@PathVariable UUID projectId){
        access.project(projectId,UUID.fromString(auth.getName()),false);
        var config=db.one("""
            select c.id,c.model,c.enabled,c.quota,c.provider,c.secret_ref,
                coalesce(u.requests,0) as requests, coalesce(u.unavailable,0) as unavailable
            from ai_configurations c left join ai_daily_usage u
            on u.config_id=c.id and u.usage_day=(now() at time zone 'UTC')::date
            order by c.version desc limit 1
            """);
        int remaining=GeminiEngine.remaining((int)config.get("quota"),(int)config.get("requests"),(int)config.get("unavailable"));
        var result=new LinkedHashMap<String,Object>();
        result.put("model",config.get("model"));
        result.put("quota",config.get("quota"));
        result.put("remaining",remaining);
        result.put("unavailable",config.get("unavailable"));
        if(Boolean.TRUE.equals(config.get("enabled")) && "GEMINI".equals(config.get("provider"))){
            try { result.put("alternatives",ai.alternatives(config)); }
            catch (InterruptedException e){Thread.currentThread().interrupt();}
            catch (Exception e){result.put("warning","Không tải được danh sách mô hình từ Gemini.");}
        }
        return result;
    }
}
