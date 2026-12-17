package vn.edu.hust.specguard.api;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class ContractSecurityTest {
    private final ObjectMapper mapper=new ObjectMapper();
    private final ContractValidator validator=new ContractValidator(mapper);
    void check(String schema,Map<String,Object> body){validator.checkBody(schema,mapper.valueToTree(body));}
    @Test void acceptsTwelveCharacterPassword(){
        assertDoesNotThrow(()->check("Register",Map.of("email","fixture@example.test","fullName","Tester","password","abcdefghijkl")));
    }
    @Test void rejectsShortPasswordAndMalformedEmail(){
        assertThrows(ApiException.class,()->check("Register",Map.of("email","fixture@example.test","fullName","Tester","password","abcdefghijk")));
        assertThrows(ApiException.class,()->check("Register",Map.of("email","invalid","fullName","Tester","password","abcdefghijkl")));
    }
    @Test void rejectsMassAssignmentOfAdminRole(){
        var ex=assertThrows(ApiException.class,()->check("Register",Map.of("email","fixture@example.test","fullName","Tester",
            "password","abcdefghijkl","systemRole","ADMIN")));
        assertEquals(422,ex.status);
    }
    @Test void rejectsUnrecognizedAnalysisStrategy(){
        assertThrows(ApiException.class,()->check("AnalysisRequest",Map.of("strategy","AUTO_MERGE")));
    }
    @Test void rejectsInvalidProviderAndTimeout(){
        var config=new java.util.HashMap<String,Object>(Map.of("provider","OTHER","model","demo","timeoutSeconds",90,
            "quota",5,"enabled",true,"promptVersion","fixture","apiKey","fixture-only"));
        assertThrows(ApiException.class,()->check("AiConfigInput",config));
        config.put("provider","GEMINI");config.put("timeoutSeconds",301);
        assertThrows(ApiException.class,()->check("AiConfigInput",config));
    }
}
