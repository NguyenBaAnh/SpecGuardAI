import vn.edu.hust.specguard.domain.*;
import vn.edu.hust.specguard.security.Crypto;
import java.math.BigDecimal;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
public class JdkSmoke {
 static int passed=0;
 static void test(String title,boolean ok){if(!ok)throw new AssertionError(title);passed++;System.out.println("PASS "+title);}
 static void fails(String title,Runnable r){try{r.run();}catch(RuntimeException e){test(title,true);return;}throw new AssertionError(title);}
 static BigDecimal n(String s){return new BigDecimal(s);}
 static InputStream xml(String s){return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));}
 public static void main(String[] args){
  var risk=new RuleBasedRiskStrategy();var w=new LinkedHashMap<String,BigDecimal>();w.put("size",n("0.15"));w.put("criticality",n("0.20"));w.put("testGap",n("0.20"));w.put("complexity",n("0.10"));w.put("spec",n("0.20"));w.put("llm",n("0.15"));
  var a=risk.calculate(w,Map.of("size",n("40"),"testGap",n("80")),n("30"),n("60"),n("80"));
  test("masked weighted risk",a.score().compareTo(n("62.8571"))==0);test("masked feature list",a.featureMask().equals(List.of("size","testGap")));test("risk high",a.level().equals("HIGH"));
  test("boundary medium",risk.calculate(w,Map.of("size",n("30")),n("30"),n("60"),n("80")).level().equals("MEDIUM"));
  test("boundary critical",risk.calculate(w,Map.of("size",n("80")),n("30"),n("60"),n("80")).level().equals("CRITICAL"));
  test("zero score",risk.calculate(w,Map.of("size",n("0")),n("30"),n("60"),n("80")).score().signum()==0);
  fails("reject invalid score",()->risk.calculate(w,Map.of("size",n("101")),n("30"),n("60"),n("80")));
  fails("reject missing features",()->risk.calculate(w,Map.of(),n("30"),n("60"),n("80")));
  fails("reject invalid policy",()->risk.calculate(Map.of("size",n("0.5")),Map.of("size",n("1")),n("30"),n("60"),n("80")));
  String diff="@@ -7,3 +7,3 @@\n public int f(){\n- return 1;\n+ return 2;\n }";
  var stats=DiffInspector.inspect(diff);test("valid hunk",stats.complete());test("line count",stats.additions()==1&&stats.deletions()==1);test("HEAD evidence",DiffInspector.hasLine(diff,"HEAD",8));test("BASE evidence",DiffInspector.hasLine(diff,"BASE",8));test("out-of-range line",!DiffInspector.hasLine(diff,"HEAD",10));test("truncated hunk",!DiffInspector.inspect("@@ -7,3 +7,3 @@\n- return 1;\n+ return 2;").complete());test("null patch",!DiffInspector.inspect(null).complete());test("new file hunk",DiffInspector.inspect("@@ -0,0 +1,2 @@\n+class A {\n+}").complete());
  byte[] key=new byte[32];new java.security.SecureRandom().nextBytes(key);String secret=Crypto.encrypt(key,"GITHUB","sample-test-value");test("AES GCM roundtrip",Crypto.decrypt(key,"GITHUB",secret).equals("sample-test-value"));test("nonce uniqueness",!secret.equals(Crypto.encrypt(key,"GITHUB","sample-test-value")));fails("AAD purpose mismatch",()->Crypto.decrypt(key,"GEMINI",secret));fails("wrong key",()->Crypto.decrypt(new byte[32],"GITHUB",secret));test("token uniqueness",!Crypto.randomToken().equals(Crypto.randomToken()));test("sha256",Crypto.sha256("abc").equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"));
  var counts=JacocoReader.parse(xml("<?xml version='1.0'?><!DOCTYPE report PUBLIC '-//JACOCO//DTD Report 1.1//EN' 'report.dtd'><report name='fixture'><counter type='LINE' missed='3' covered='7'/><counter type='BRANCH' missed='1' covered='3'/></report>"));test("JaCoCo report-level counters",counts.lineCovered()==7&&counts.lineMissed()==3&&counts.branchCovered()==3);
  fails("reject negative counter",()->JacocoReader.parse(xml("<report><counter type='LINE' missed='-1' covered='7'/></report>")));fails("reject duplicate line counter",()->JacocoReader.parse(xml("<report><counter type='LINE' missed='1' covered='7'/><counter type='LINE' missed='1' covered='7'/></report>")));fails("reject internal entity declaration",()->JacocoReader.parse(xml("<!DOCTYPE report [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><report name='&x;'><counter type='LINE' missed='1' covered='7'/></report>")));fails("reject missing line counter",()->JacocoReader.parse(xml("<report/>")));System.out.println("TOTAL "+passed+" PASSED");
 }
}
