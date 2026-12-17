package vn.edu.hust.specguard.infrastructure;
import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.*;
@Configuration
public class QueueConfiguration {
    public static final String QUEUE="specguard.analysis.v1";
    @Bean Queue analysisQueue(){
        return new Queue(QUEUE,true);
    }
}
