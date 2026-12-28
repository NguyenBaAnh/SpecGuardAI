package vn.edu.hust.specguard.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import vn.edu.hust.specguard.api.ApiException;
import static org.junit.jupiter.api.Assertions.*;

class GitHubSourcesTest {
    private final ObjectMapper mapper=new ObjectMapper();

    @Test void includesLocalHelpersOnly() {
        var tree=mapper.createArrayNode();
        String main="demo/src/main/java/demo/Main.java",helper="demo/src/main/java/demo/Helper.java";
        for(String path:List.of(main,helper,"demo/src/test/java/Test.java","other/src/main/java/Other.java"))
            tree.addObject().put("path",path).put("mode","100644").put("type","blob").put("size",10);
        assertEquals(Set.of(main,helper),GitHubAdapter.selectJava(tree,List.of(main,"README.md")).keySet());
        tree.addObject().put("path","demo/src/main/java/Large.java").put("mode","100644").put("type","blob").put("size",130000);
        assertEquals(Set.of(main),GitHubAdapter.selectJava(tree,List.of(main)).keySet());
    }

    @Test void rejectsMissingFilesAndLinks() {
        var tree=mapper.createArrayNode();
        tree.addObject().put("path","Link.java").put("mode","120000").put("type","blob");
        for(String path:List.of("Link.java","Missing.java","src/test/java/Test.java"))
            assertThrows(ApiException.class,()->GitHubAdapter.selectJava(tree,List.of(path)));
    }
}
