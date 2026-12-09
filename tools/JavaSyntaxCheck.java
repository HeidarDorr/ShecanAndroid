import com.sun.source.util.JavacTask;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/** Parse only; deliberately DOES NOT claim Android API resolution or APK compilation. */
public final class JavaSyntaxCheck {
    public static void main(String[] args) throws Exception {
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        if(compiler==null) throw new IllegalStateException("A JDK is required");
        List<java.io.File> files=new ArrayList<>();
        try(var walk=Files.walk(Path.of("app/src/main/java"))) {
            walk.filter(p->p.toString().endsWith(".java")).forEach(p->files.add(p.toFile()));
        }
        DiagnosticCollector<JavaFileObject> diagnostics=new DiagnosticCollector<>();
        try(StandardJavaFileManager fm=compiler.getStandardFileManager(diagnostics,null,java.nio.charset.StandardCharsets.UTF_8)) {
            JavacTask task=(JavacTask)compiler.getTask(null,fm,diagnostics,
                List.of("--release","17","-proc:none"),null,fm.getJavaFileObjectsFromFiles(files));
            for(var ignored:task.parse()) { }
        }
        boolean fail=false;
        for(var d:diagnostics.getDiagnostics()) {
            if(d.getKind()==Diagnostic.Kind.ERROR) { System.err.println(d); fail=true; }
        }
        if(fail) throw new AssertionError("Java syntax errors");
        System.out.println("PASS: syntax parsed for "+files.size()+" production Java files (no Android symbol resolution).");
    }
}
