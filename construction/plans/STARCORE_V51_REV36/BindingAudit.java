import javax.tools.*;
import javax.lang.model.element.*;
import java.nio.file.*;
import java.util.*;
import com.sun.source.tree.*;
import com.sun.source.util.*;

public class BindingAudit {
  public static void main(String[] args)throws Exception{
    Path root=Path.of(args[0]).toRealPath(), ext=Path.of(args[1]).toRealPath(), out=Path.of(args[3]);
    var c=ToolProvider.getSystemJavaCompiler();
    var src=new ArrayList<Path>();
    for(var base:List.of(root.resolve("app/src/main/java"),root.resolve("app/build/generated/source/r967"),ext)){
      try(var files=Files.walk(base)){files.filter(p->p.toString().endsWith(".java")&&Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)).sorted().forEach(src::add);}
    }
    var d=new DiagnosticCollector<JavaFileObject>();
    try(var fm=c.getStandardFileManager(d,Locale.ROOT,java.nio.charset.StandardCharsets.UTF_8);
        var w=Files.newBufferedWriter(out.resolve("bindings.tsv"),StandardOpenOption.CREATE_NEW);
        var e=Files.newBufferedWriter(out.resolve("diagnostics.tsv"),StandardOpenOption.CREATE_NEW)){
      var t=(JavacTask)c.getTask(null,fm,d,List.of("-proc:none","-source","17","-target","17","-Xmaxerrs","100000","-classpath",args[2],"-sourcepath",""),null,fm.getJavaFileObjectsFromPaths(src));
      var units=t.parse();t.analyze();var trees=Trees.instance(t);
      e.write("file\tline\tkind\tcode\n");
      for(var z:d.getDiagnostics())e.write((z.getSource()==null?"-":Path.of(z.getSource().toUri()).getFileName())+"\t"+z.getLineNumber()+"\t"+z.getKind()+"\t"+z.getCode()+"\n");
      w.write("source\ttarget\tfirstLine\tnodes\tmethodNodes\n");
      var owners=new HashMap<Element,String>();
      for(var u:units){
        var path=root.relativize(Path.of(u.getSourceFile().toUri())).toString();
        if(!path.startsWith("app/src/main/java/"))continue;
        var hits=new TreeMap<String,long[]>();var pos=trees.getSourcePositions();
        new TreePathScanner<Void,Void>(){
          void hit(Tree node){
            var el=trees.getElement(getCurrentPath());if(el==null)return;
            Element owner=el;
            while(owner!=null&&!(owner instanceof TypeElement z&&z.getNestingKind()==NestingKind.TOP_LEVEL))owner=owner.getEnclosingElement();
            if(owner==null)return;
            var target=owners.computeIfAbsent(owner,k->{
              var p=trees.getPath(k);if(p==null)return "";
              return root.relativize(Path.of(p.getCompilationUnit().getSourceFile().toUri())).toString();
            });
            if(target.equals(path)||!target.startsWith("app/src/main/java/"))return;
            var start=pos.getStartPosition(u,node);if(start<0)return;
            long line=u.getLineMap().getLineNumber(start);
            var counts=hits.computeIfAbsent(target,k->new long[]{line,0,0});
            counts[0]=Math.min(counts[0],line);counts[1]++;
            if(el.getKind()==ElementKind.METHOD||el.getKind()==ElementKind.CONSTRUCTOR)counts[2]++;
          }
          @Override public Void visitImport(ImportTree v,Void p){return null;}
          @Override public Void visitIdentifier(IdentifierTree v,Void p){hit(v);return null;}
          @Override public Void visitMemberSelect(MemberSelectTree v,Void p){hit(v);return super.visitMemberSelect(v,p);}
          @Override public Void visitMemberReference(MemberReferenceTree v,Void p){hit(v);return super.visitMemberReference(v,p);}
        }.scan(u,null);
        for(var h:hits.entrySet()){var v=h.getValue();w.write(path+"\t"+h.getKey()+"\t"+v[0]+"\t"+v[1]+"\t"+v[2]+"\n");}
      }
      System.out.println("input="+src.size()+" errors="+d.getDiagnostics().stream().filter(z->z.getKind()==Diagnostic.Kind.ERROR).count());
    }
  }
}
