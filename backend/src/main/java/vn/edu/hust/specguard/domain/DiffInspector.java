package vn.edu.hust.specguard.domain;
import java.util.regex.*;
/** Unified patch parser; rejects inconsistent hunk counts as incomplete. */
public final class DiffInspector {
    private static final Pattern HUNK=Pattern.compile("^@@ -(\\d+)(?:,(\\d+))? \\+(\\d+)(?:,(\\d+))? @@.*$");
    public record Stats(int additions,int deletions,boolean complete){
    }
    public static Stats inspect(String patch){
        if(patch==null)return new Stats(0,0,false);
        int a=0,d=0,old=0,now=0,expectedOld=0,expectedNew=0;
        boolean seen=false,valid=true;
        for(String line:patch.split("\\n",-1)){
            Matcher m=HUNK.matcher(line);
            if(m.matches()){
                if(seen&&(old!=expectedOld||now!=expectedNew))valid=false;
                seen=true;
                old=now=0;
                expectedOld=m.group(2)==null?1:Integer.parseInt(m.group(2));
                expectedNew=m.group(4)==null?1:Integer.parseInt(m.group(4));
                continue;
            }
            if(!seen||line.isEmpty()||line.startsWith("\\ No newline"))continue;
            switch(line.charAt(0)){
                case ' '->{
                    old++;
                    now++;
                }
                case '+'->{
                    a++;
                    now++;
                }
                case '-'->{
                    d++;
                    old++;
                }
                default->valid=false;
            }
        }
        return new Stats(a,d,seen&&valid&&old==expectedOld&&now==expectedNew);
    }
    public static boolean hasLine(String patch,String side,int number){
        if(patch==null||number<1)return false;
        int base=0,head=0;
        boolean seen=false;
        for(String line:patch.split("\\n",-1)){
            Matcher m=HUNK.matcher(line);
            if(m.matches()){
                seen=true;
                base=Integer.parseInt(m.group(1));
                head=Integer.parseInt(m.group(3));
                continue;
            }
            if(!seen||line.isEmpty()||line.startsWith("\\"))continue;
            char ch=line.charAt(0);
            if(ch==' '||ch=='-'){
                if(side.equals("BASE")&&base==number)return true;
                base++;
            }
            if(ch==' '||ch=='+'){
                if(side.equals("HEAD")&&head==number)return true;
                head++;
            }
        }
        return false;
    }
}
