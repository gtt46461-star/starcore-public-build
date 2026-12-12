import com.sun.source.tree.*;
import com.sun.source.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.tools.*;
import java.util.regex.Pattern;

/** Parse executable Java trees without running processors, class initializers or Android code. */
public class Refs19 {
 public static void main(String[] args) throws Exception {
  var targets=new HashSet<>(Files.readAllLines(Path.of(args[0])));
  var paths=Files.readAllLines(Path.of(args[1]));
  var names=Pattern.compile("[A-Za-z_$][A-Za-z_0-9$]*");
  var compiler=ToolProvider.getSystemJavaCompiler();
  for(int i=0;i<paths.size();i+=90) {
   var diagnostics=new DiagnosticCollector<JavaFileObject>();
   try(var fm=compiler.getStandardFileManager(diagnostics,null,StandardCharsets.UTF_8)){
    var it=fm.getJavaFileObjectsFromStrings(paths.subList(i,Math.min(i+90,paths.size())));
    var task=(JavacTask)compiler.getTask(null,fm,diagnostics,Arrays.asList("-proc:none","-encoding","UTF-8"),null,it);
    var loc=Trees.instance(task).getSourcePositions();
    for(var unit:task.parse()){
     String file=unit.getSourceFile().getName();
     var seen=new HashSet<String>();
     new TreeScanner<Void,Void>() {
      String method="<type>";
      void emit(String name, String type,Tree t) {
       if(!targets.contains(name)||file.endsWith("/"+name+".java"))return;
       String key=name+"\t"+file+"\t"+type;
       if(seen.add(key))System.out.println(key+"\t"+unit.getLineMap().getLineNumber(loc.getStartPosition(unit,t))+"\t"+method);
      }
      public Void visitImport(ImportTree t,Void u){return null;}
      public Void visitMethod(MethodTree t,Void u){
       var prev=method;
       method=t.getName().toString();
       super.visitMethod(t,u);
       method=prev;return null;
      }
      public Void visitIdentifier(IdentifierTree t,Void u){emit(t.getName().toString(),"symbol",t);return null;}
      public Void visitMemberSelect(MemberSelectTree t,Void u){emit(t.getIdentifier().toString(),"symbol",t);return super.visitMemberSelect(t,u);}
      public Void visitLiteral(LiteralTree t,Void u){
       if(t.getValue() instanceof String s){
        var m=names.matcher(s);
        while(m.find())emit(m.group().split("\\$",2)[0],"literal",t);
       }
       return null;
      }
     }.scan(unit,null);
    }
    for(var d:diagnostics.getDiagnostics())if(d.getKind()==Diagnostic.Kind.ERROR)throw new IllegalStateException(d.toString());
   }
  }
 }
}
