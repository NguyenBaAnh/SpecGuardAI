import java.nio.file.*;
import java.util.*;
import javax.tools.*;
import com.sun.source.util.JavacTask;
public class ParseJava {
 public static void main(String[] args) throws Exception {
  var compiler=ToolProvider.getSystemJavaCompiler();var diagnostics=new DiagnosticCollector<JavaFileObject>();
  try(var files=compiler.getStandardFileManager(diagnostics,null,null);var walk=Files.walk(Path.of(args[0]))){var paths=walk.filter(p->p.toString().endsWith(".java")).toList();var units=files.getJavaFileObjectsFromPaths(paths);var task=(JavacTask)compiler.getTask(null,files,diagnostics,List.of("-proc:none","--release","21"),null,units);int n=0;for(var unit:task.parse())n++;for(var d:diagnostics.getDiagnostics())System.out.println(d);if(diagnostics.getDiagnostics().stream().anyMatch(d->d.getKind()==Diagnostic.Kind.ERROR))System.exit(1);System.out.println("Parsed "+n+" Java files (syntax only; dependencies not resolved)");}
 }
}
