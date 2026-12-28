package vn.edu.hust.specguard.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.edu.hust.specguard.api.ApiException;
import vn.edu.hust.specguard.api.Call;
import vn.edu.hust.specguard.infrastructure.Database;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TestDecisionAccessTest {
    @Test void developerCannotDecidePrOrDirectTests() {
        var db=mock(Database.class);
        var access=new Access(db);
        UUID project=UUID.randomUUID(),actor=UUID.randomUUID(),id=UUID.randomUUID();
        when(db.one(anyString(),eq(id))).thenReturn(Map.of("projectId",project));
        when(db.optional(anyString(),eq(project),eq(actor))).thenReturn(Map.of("role","DEVELOPER","archived",false));
        for(String status:new String[]{"ACCEPTED","REJECTED"}){
            var body=new ObjectMapper().createObjectNode().put("status",status).put("verified",true).put("reason","review");
            var call=new Call("decideTest",Map.of("testId",id.toString()),body,null,null,null,actor);
            assertEquals(403,assertThrows(ApiException.class,()->new ReviewService(db,access).handle(call)).status);
            assertEquals(403,assertThrows(ApiException.class,()->new DirectHistory(db,access).update(project,actor,id,0,body)).status);
        }
    }
}
