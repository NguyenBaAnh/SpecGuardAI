package vn.edu.hust.specguard.api;
import com.fasterxml.jackson.databind.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
@Component
public class ContractValidator {
    private final JsonNode root;
    public ContractValidator(ObjectMapper mapper){
        try(var in=getClass().getResourceAsStream("/api-contract.json")){
            root=mapper.readTree(in);
        }
        catch(Exception e){
            throw new IllegalStateException("Missing API contract",e);
        }
    }
    public void checkBody(String schema,JsonNode value){
        if(!schema.isEmpty())validate(root.path("components").path("schemas").path(schema),value,"body");
    }
    private void require(boolean ok,String path){
        if(!ok)throw ApiException.invalid("Invalid "+path);
    }
    private boolean matches(JsonNode schema,JsonNode value,String path){
        try{
            validate(schema,value,path);
            return true;
        }
        catch(ApiException e){
            return false;
        }
    }
    private void validate(JsonNode s,JsonNode v,String p){
        if(s.has("$ref")){
            validate(root.at(s.get("$ref").asText().substring(1)),v,p);
            return;
        }
        if(s.has("anyOf")){
            boolean ok=false;
            for(var a:s.path("anyOf"))ok|=matches(a,v,p);
            require(ok,p);
        }
        if(s.has("oneOf")){
            int n=0;
            for(var a:s.path("oneOf"))if(matches(a,v,p))n++;
            require(n==1,p);
        }
        if(s.has("allOf"))for(var a:s.path("allOf"))validate(a,v,p);
        if(s.has("not"))require(!matches(s.path("not"),v,p),p);
        if(s.has("if")&&matches(s.path("if"),v,p)&&s.has("then"))validate(s.path("then"),v,p);
        if(s.has("const"))require(v.equals(s.path("const")),p);
        if(s.has("enum")){
            boolean ok=false;
            for(var a:s.path("enum"))ok|=a.equals(v);
            require(ok,p);
        }
        String type=s.path("type").asText();
        require(switch(type){
            case "object"->v.isObject();case "array"->v.isArray();case "string"->v.isTextual();case "integer"->v.isIntegralNumber()&&v.canConvertToLong();case "number"->v.isNumber();case "boolean"->v.isBoolean();case "null"->v.isNull();default->true;
        }
        ,p);
        if(v.isObject()){
            for(var k:s.path("required"))require(v.has(k.asText()),p+"."+k.asText());
            var fields=v.fields();
            while(fields.hasNext()){
                var f=fields.next();
                var prop=s.path("properties").get(f.getKey());
                if(prop!=null)validate(prop,f.getValue(),p+"."+f.getKey());
                else if(s.path("additionalProperties").isBoolean()&&!s.path("additionalProperties").asBoolean())require(false,p+"."+f.getKey());
                else if(s.path("additionalProperties").isObject())validate(s.path("additionalProperties"),f.getValue(),p+"."+f.getKey());
            }
        }
        if(v.isArray()){
            require(v.size()>=s.path("minItems").asInt(0)&&v.size()<=s.path("maxItems").asInt(10000),p);
            if(s.path("uniqueItems").asBoolean(false)){
                var set=new HashSet<JsonNode>();
                for(var a:v)require(set.add(a),p);
            }
            if(s.has("items"))for(var a:v)validate(s.path("items"),a,p+"[]");
        }
        if(v.isTextual()){
            String t=v.asText();
            int len=t.codePointCount(0,t.length());
            require(len>=s.path("minLength").asInt(0)&&len<=s.path("maxLength").asInt(2000000),p);
            if(s.has("pattern"))require(Pattern.compile(s.path("pattern").asText()).matcher(t).find(),p);
            try{
                switch(s.path("format").asText()){
                    case "uuid"->{
                        require(t.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"),p);
                        UUID.fromString(t);
                    }
                    case "date-time"->OffsetDateTime.parse(t);
                    case "email"->require(t.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"),p);
                    default->{
                    }
                }
            }
            catch(IllegalArgumentException|java.time.DateTimeException e){
                throw ApiException.invalid("Invalid "+p);
            }
        }
        if(v.isNumber()){
            BigDecimal n=v.decimalValue();
            if(s.has("minimum"))require(n.compareTo(s.get("minimum").decimalValue())>=0,p);
            if(s.has("maximum"))require(n.compareTo(s.get("maximum").decimalValue())<=0,p);
        }
    }
}
