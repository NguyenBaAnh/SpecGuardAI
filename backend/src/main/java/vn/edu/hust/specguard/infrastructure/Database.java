package vn.edu.hust.specguard.infrastructure;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.specguard.api.ApiException;
@Repository
public class Database {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    public Database(JdbcTemplate jdbc,ObjectMapper mapper){
        this.jdbc=jdbc;
        this.mapper=mapper;
    }
    public JdbcTemplate jdbc(){ return jdbc; }
    public List<Map<String,Object>> rows(String sql,Object...args){
        return jdbc.queryForList(sql,args).stream().map(this::camelRow).toList();
    }
    public Map<String,Object> one(String sql,Object...args){
        var r=rows(sql,args);
        if(r.size()!=1)throw ApiException.missing();
        return r.getFirst();
    }
    public Map<String,Object> optional(String sql,Object...args){
        var r=rows(sql,args);
        return r.isEmpty()?null:r.getFirst();
    }
    public int execute(String sql,Object...args){
        return jdbc.update(sql,args);
    }
    public long count(String sql,Object...args){
        return jdbc.queryForObject(sql,Long.class,args);
    }
    public UUID insertId(String sql,Object...args){
        return jdbc.queryForObject(sql,UUID.class,args);
    }
    public Object json(Object x){
        try{
            return mapper.writeValueAsString(x);
        }
        catch(Exception e){
            throw ApiException.invalid("Invalid JSON");
        }
    }
    public Map<String,Object> page(String query,int page,int size,Object...args){
        long n=count("select count(*) from ("+query+") sg_count",args);
        var a=new ArrayList<>(Arrays.asList(args));
        a.add(size);
        a.add((long)page*size);
        return pageOf(rows(query+" limit ? offset ?",a.toArray()),page,size,n);
    }
    public static Map<String,Object> pageOf(List<?> items,int page,int size,long total){
        return Map.of("items",items,"page",page,"size",size,"totalElements",total,"totalPages",(total+size-1)/size);
    }
    public Map<String,Object> camelRow(Map<String,Object> row){
        var out=new LinkedHashMap<String,Object>();
        row.forEach((k,v)->{
            try{
                if(v instanceof org.postgresql.util.PGobject p && ("jsonb".equals(p.getType())||"json".equals(p.getType())))v=mapper.readTree(p.getValue());
            }
            catch(Exception e){
                throw new IllegalStateException(e);
            }
            if(v instanceof Timestamp t)v=t.toInstant();out.put(camel(k),v);
        }
        );
        return out;
    }
    private static String camel(String s){
        StringBuilder b=new StringBuilder();
        boolean up=false;
        for(char c:s.toCharArray()){
            if(c=='_'){
                up=true;
                continue;
            }
            b.append(up?Character.toUpperCase(c):c);
            up=false;
        }
        return b.toString();
    }
    public static UUID id(Object v){
        return UUID.fromString(String.valueOf(v));
    }
}
