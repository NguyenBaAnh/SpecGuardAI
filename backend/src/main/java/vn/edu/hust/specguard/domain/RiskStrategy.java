package vn.edu.hust.specguard.domain;
import java.math.*;
import java.util.*;
public interface RiskStrategy {
    record Assessment(BigDecimal score,String level,List<String> featureMask){
    }
    Assessment calculate(Map<String,BigDecimal> weights,Map<String,BigDecimal> features,BigDecimal medium,BigDecimal high,BigDecimal critical);
}
