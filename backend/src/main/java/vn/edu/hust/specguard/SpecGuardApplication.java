package vn.edu.hust.specguard;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
@SpringBootApplication @EnableScheduling
public class SpecGuardApplication {
    public static void main(String[] args) {
        SpringApplication.run(SpecGuardApplication.class,args);
    }
}
