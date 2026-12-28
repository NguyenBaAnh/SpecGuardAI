package vn.edu.hust.specguard.application;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.specguard.infrastructure.*;
import vn.edu.hust.specguard.domain.*;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.concurrent.TimeUnit;
@Component
@ConditionalOnProperty(name="specguard.worker-enabled",havingValue="true",matchIfMissing=true)
public class AnalysisWorker {
    private final WorkerTransactions tx;
    private final GeminiEngine ai;
    private final Database db;
    public AnalysisWorker(WorkerTransactions tx,GeminiEngine ai,Database db){
        this.ai=ai;this.db=db;
        this.tx=tx;
    }
    @RabbitListener(queues=QueueConfiguration.QUEUE) public void consume(String message){
        UUID job;
        int attempt;
        try{
            String[] parts=message.split(":",-1);
            if(parts.length!=2)return;
            job=UUID.fromString(parts[0]);
            attempt=Integer.parseInt(parts[1]);
            if(attempt<1||attempt>3)return;
        }
        catch(IllegalArgumentException e){
            return;
        }
        UUID lease=tx.claim(job,attempt);
        if(lease==null)return;
        try{
            var j=db.one("select strategy from analysis_jobs where id=?",job);
            JsonNode output=null;
            if(!"RULE_BASED".equals(j.get("strategy"))){
                output=ai.analyze(job,lease);
            }
            tx.complete(job,lease,output);
        }
        catch(GeminiEngine.Failure e){
            tx.fail(job,lease,e.getMessage(),false);
        }
        catch(java.net.http.HttpTimeoutException e){
            tx.fail(job,lease,"Gemini quá thời gian chờ. Kiểm tra cấu hình timeout.",false);
        }
        catch(Exception e){
            org.slf4j.LoggerFactory.getLogger(AnalysisWorker.class).warn("Job {} failed at {} ({})",job,
                e.getStackTrace().length==0?"unknown":e.getStackTrace()[0],e.getClass().getSimpleName());
            tx.fail(job,lease,"Lỗi xử lý phân tích: "+e.getClass().getSimpleName(),false);
        }
    }
    @Scheduled(fixedDelay=2000) public void publish(){
        tx.publishOne();
    }
    @Scheduled(fixedDelay=15000) public void recover(){
        tx.recover();
    }
}
