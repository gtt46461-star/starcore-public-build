import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import javax.tools.*;
import com.sun.source.tree.*;
import com.sun.source.util.*;

/** Supplementary syntactic uses by simple name. Does not resolve symbols. */
public class SourceUses {
  public static void main(String[] args) throws Exception {
    if(args.length!=2) throw new IllegalArgumentException("java SourceUses.java root output.tsv");
    Path root=Path.of(args[0]).toRealPath(),output=Path.of(args[1]).toAbsolutePath().normalize();
    if(output.getParent().toRealPath().startsWith(root)) throw new IllegalArgumentException("external output required");
    var names=new TreeMap<String,List<Path>>(); var paths=new ArrayList<Path>();
    try(var files=Files.walk(root.resolve("app/src"))){
      files.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&p.toString().endsWith(".java")).sorted().forEach(p->{
        paths.add(p);
        if(p.startsWith(root.resolve("app/src/main/java"))){
          String key=p.getFileName().toString().replaceFirst("\\.java$","");
          names.computeIfAbsent(key,k->new ArrayList<>()).add(p);
        }
      });
    }
    if(names.size()==0) throw new IllegalArgumentException("missing Java sources");
    var compiler=ToolProvider.getSystemJavaCompiler();
    int edges=0;
    try(var out=Files.newBufferedWriter(output,StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW)){
      out.write("source\tkind\tfirstLine\ttarget\tmentions\tnameMatches\n");
      for(int start=0;start<paths.size();start+=64){
        var diags=new DiagnosticCollector<JavaFileObject>();
        var batch=paths.subList(start,Math.min(start+64,paths.size()));
        try(var fm=compiler.getStandardFileManager(diags,Locale.ROOT,StandardCharsets.UTF_8)){
          var task=(JavacTask)compiler.getTask(null,fm,diags,List.of("-proc:none","-source","17"),null,fm.getJavaFileObjectsFromPaths(batch));
          int parsed=0;
          for(var unit:task.parse()){
            parsed++;
            var from=Path.of(unit.getSourceFile().toUri());var hits=new TreeMap<String,long[]>();
            var pos=Trees.instance(task).getSourcePositions();var map=unit.getLineMap();
            new TreeScanner<Void,Void>(){
              void add(String name,Tree node){
                List<Path> to=names.get(name);
                if(to==null)return;
                long line=map.getLineNumber(pos.getStartPosition(unit,node));
                long[] row=hits.computeIfAbsent(name,n->new long[]{line,0});
                row[0]=Math.min(line,row[0]);row[1]++;
              }
              @Override public Void visitImport(ImportTree v,Void p){return null;}
              @Override public Void visitIdentifier(IdentifierTree v,Void p){add(v.getName().toString(),v);return null;}
              @Override public Void visitMemberSelect(MemberSelectTree v,Void p){add(v.getIdentifier().toString(),v);return super.visitMemberSelect(v,p);}
            }.scan(unit,null);
            var kind=root.relativize(from).getName(2);
            for(var e:hits.entrySet()){
              for(Path target:names.get(e.getKey())){
                if(from.equals(target))continue;
                out.write(root.relativize(from)+"\t"+kind+"\t"+e.getValue()[0]+"\t"+root.relativize(target)+"\t"+e.getValue()[1]+"\t"+names.get(e.getKey()).size()+"\n");edges++;
              }
            }
          }
          if(parsed!=batch.size()||diags.getDiagnostics().stream().anyMatch(x->x.getKind()==Diagnostic.Kind.ERROR))
            throw new IllegalStateException("invalid syntax or missing file");
        }
      }
    }
    System.out.printf("SYNTACTIC_ONLY files=%d productionNames=%d filePairs=%d%n",paths.size(),names.size(),edges);
  }
}
