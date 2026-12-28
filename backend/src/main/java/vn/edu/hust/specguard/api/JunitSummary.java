package vn.edu.hust.specguard.api;

import java.util.*;
import java.util.regex.Pattern;

/** Read the final Jupiter console summary, including runs saved before method reporting. */
final class JunitSummary {
    private static final Pattern COUNTER=Pattern.compile(
        "(?m)^\\[\\h*(\\d{1,8})\\h+(?:test|tests)\\h+(skipped|started|aborted|successful|failed)\\h*\\]\\h*$");
    private static final Pattern TREE_NODE=Pattern.compile(
        "(?m)^([\\h│]*)[├└]─\\h+(.+?)\\h+([✔✘↷■])(?:\\h+.*)?$");

    record Method(String name,String status) {}
    record Counts(int pass,int fail,int skipped,int aborted,int errors,List<Method> methods) {
        public int total(){return pass+fail;}
    }
    private static final Counts UNAVAILABLE=new Counts(0,0,0,0,1,List.of());

    static Counts read(String status,String log){
        if(log==null || !Set.of("PASS","FAIL","ERROR").contains(status))return UNAVAILABLE;
        int end=log.lastIndexOf("Test run finished after ");
        if(end<0)return UNAVAILABLE;
        var counters=COUNTER.matcher(log.substring(end));
        Map<String,Integer> values=new HashMap<>();
        while(counters.find())values.put(counters.group(2),Integer.parseInt(counters.group(1)));
        if(values.size()!=5)return UNAVAILABLE;
        int pass=values.get("successful"),fail=values.get("failed"),aborted=values.get("aborted");
        if(pass+fail+aborted!=values.get("started"))return UNAVAILABLE;
        List<Method> methods=new ArrayList<>();
        var lines=TREE_NODE.matcher(log.substring(0,end));
        Method pending=null;
        int depth=-1;
        while(lines.find()){
            // A node followed by a deeper node is a container. @DisplayName need not contain "()".
            int nextDepth=lines.group(1).length();
            if(pending!=null && nextDepth<=depth)methods.add(pending);
            depth=nextDepth;
            pending=switch(lines.group(3)){
                case "✔" -> new Method(lines.group(2),"PASS");
                case "✘" -> new Method(lines.group(2),"FAIL");
                default -> null;
            };
        }
        if(pending!=null)methods.add(pending);
        // Display names and parameterized tests can have arbitrary tree shapes.
        // The console counters remain authoritative even without a usable tree.
        if(methods.size()!=pass+fail || methods.stream().filter(m->m.status().equals("FAIL")).count()!=fail)
            methods.clear();
        int errors=status.equals("FAIL")&&fail==0 || status.equals("ERROR")&&pass+fail+aborted+values.get("skipped")==0?1:0;
        return new Counts(pass,fail,values.get("skipped"),aborted,errors,methods);
    }

    static Map<String,Object> report(Map<String,Object> header,List<Map<String,Object>> rows){
        var result=new LinkedHashMap<>(header);
        result.put("candidateTotal",header.get("total"));
        int pass=0,fail=0,errors=0,skipped=0,aborted=0;
        for(var row:rows){
            var counts=read((String)row.get("status"),(String)row.get("details"));
            row.put("summary",counts);
            pass+=counts.pass();fail+=counts.fail();errors+=counts.errors();
            skipped+=counts.skipped();aborted+=counts.aborted();
        }
        result.put("total",pass+fail);
        result.put("pass",pass);
        result.put("fail",fail);
        result.put("errors",errors);
        result.put("skipped",skipped);
        result.put("aborted",aborted);
        result.put("successPercent",pass+fail==0?null:Math.round(1000.0*pass/(pass+fail))/10.0);
        return result;
    }
}
