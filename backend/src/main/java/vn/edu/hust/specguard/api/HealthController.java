package vn.edu.hust.specguard.api;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.hust.specguard.infrastructure.Database;
@RestController
public class HealthController {
    private final Database db;
    public HealthController(Database db){
        this.db=db;
    }
    @GetMapping("/health") public Map<String,Object> health(){
        db.jdbc().queryForObject("select 1",Integer.class);
        return Map.of("status","UP","database","UP","version","0.15.0","analysisMode","CONFIG_DEPENDENT");
    }
}
