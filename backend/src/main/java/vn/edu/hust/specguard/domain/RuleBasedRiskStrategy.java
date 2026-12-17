package vn.edu.hust.specguard.domain;
import java.math.*;
import java.util.*;
/** Missing features are excluded from the weighted denominator, not treated as zero. */
public final class RuleBasedRiskStrategy implements RiskStrategy {
    @Override public Assessment calculate(Map<String,BigDecimal> weights,Map<String,BigDecimal> features,BigDecimal medium,BigDecimal high,BigDecimal critical){
        if(medium.signum()<=0||medium.compareTo(high)>=0||high.compareTo(critical)>=0||critical.compareTo(BigDecimal.valueOf(100))>0)throw new IllegalArgumentException("Invalid thresholds");
        BigDecimal sum=BigDecimal.ZERO,used=BigDecimal.ZERO,total=BigDecimal.ZERO;
        var mask=new ArrayList<String>();
        for(var e:weights.entrySet()){
            BigDecimal w=e.getValue();
            if(w.signum()<0||w.compareTo(BigDecimal.ONE)>0)throw new IllegalArgumentException("Invalid weight");
            total=total.add(w);
            BigDecimal f=features.get(e.getKey());
            if(f!=null){
                if(f.signum()<0||f.compareTo(BigDecimal.valueOf(100))>0)throw new IllegalArgumentException("Invalid feature");
                sum=sum.add(w.multiply(f));
                used=used.add(w);
                mask.add(e.getKey());
            }
        }
        if(total.compareTo(BigDecimal.ONE)!=0||used.signum()==0)throw new IllegalArgumentException("Invalid policy or no usable feature");
        BigDecimal score=sum.divide(used,4,RoundingMode.HALF_UP);
        String level=score.compareTo(critical)>=0?"CRITICAL":score.compareTo(high)>=0?"HIGH":score.compareTo(medium)>=0?"MEDIUM":"LOW";
        return new Assessment(score,level,List.copyOf(mask));
    }
}
