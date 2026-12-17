package vn.edu.hust.specguard.domain;
import java.io.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.xml.sax.InputSource;
public final class JacocoReader {
    public record Counts(long lineCovered,long lineMissed,long branchCovered,long branchMissed){
    }
    public static Counts parse(InputStream input){
        try{
            var factory=DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING,true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities",false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities",false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd",false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD,"");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
            factory.setExpandEntityReferences(false);
            factory.setXIncludeAware(false);
            var builder=factory.newDocumentBuilder();
            builder.setEntityResolver((p,s)->new InputSource(new StringReader("")));
            Document doc=builder.parse(input);
            if(doc.getDoctype()!=null&&doc.getDoctype().getInternalSubset()!=null)throw new IllegalArgumentException("DTD internal subset is forbidden");
            Element root=doc.getDocumentElement();
            if(!root.getTagName().equals("report"))throw new IllegalArgumentException("Expected JaCoCo report");
            long lc=0,lm=0,bc=0,bm=0;
            boolean hasLine=false,hasBranch=false;
            for(Node n=root.getFirstChild();n!=null;n=n.getNextSibling()){
                if(!(n instanceof Element e)||!e.getTagName().equals("counter"))continue;
                String type=e.getAttribute("type");
                long covered=Long.parseLong(e.getAttribute("covered")),missed=Long.parseLong(e.getAttribute("missed"));
                if(covered<0||missed<0)throw new IllegalArgumentException("Negative counter");
                Math.addExact(covered,missed);
                if(type.equals("LINE")){
                    if(hasLine)throw new IllegalArgumentException("Duplicate line counter");
                    hasLine=true;
                    lc=covered;
                    lm=missed;
                }
                if(type.equals("BRANCH")){
                    if(hasBranch)throw new IllegalArgumentException("Duplicate branch counter");
                    hasBranch=true;
                    bc=covered;
                    bm=missed;
                }
            }
            if(!hasLine)throw new IllegalArgumentException("Missing report-level LINE counter");
            return new Counts(lc,lm,bc,bm);
        }
        catch(Exception e){
            throw new IllegalArgumentException("Invalid or unsafe JaCoCo XML",e);
        }
    }
}
