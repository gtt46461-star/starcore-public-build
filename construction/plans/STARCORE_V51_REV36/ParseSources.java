import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import javax.tools.*;
import com.sun.source.tree.*;
import com.sun.source.util.*;

/** JDK 21 syntax inventory. No user code or annotation processors execute. */
public class ParseSources {
    public static void main(String[] args) throws Exception {
        if(args.length!=2 && args.length!=3)throw new IllegalArgumentException("java ParseSources.java APP_ROOT OUT.tsv [SYMBOLS.tsv]");
        Path root=Path.of(args[0]).toRealPath();
        var compiler=ToolProvider.getSystemJavaCompiler();
        var paths=new ArrayList<Path>();
        try(var files=Files.walk(root.resolve("app"))){
            files.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&p.toString().endsWith(".java")).sorted().forEach(paths::add);
        }
        int errors=0,methods=0;
        try(var spans=args.length==3?Files.newBufferedWriter(Path.of(args[2]),StandardCharsets.UTF_8):Writer.nullWriter();
            var out=Files.newBufferedWriter(Path.of(args[1]),StandardCharsets.UTF_8)){
            spans.write("path\towner\tmethod\tstartLine\tendLine\tstartUtf16\tendUtf16\tbody\targuments\n");
            out.write("path\ttypes\tmethods\twithBody\tbranches\terrors\tfirstErrorLine\n");
            for(int start=0;start<paths.size();start+=64){
                DiagnosticCollector<JavaFileObject> diags=new DiagnosticCollector<>();
                try(var fm=compiler.getStandardFileManager(diags,Locale.ROOT,StandardCharsets.UTF_8)){
                    var batch=paths.subList(start,Math.min(paths.size(),start+64));
                    var task=(JavacTask)compiler.getTask(null,fm,diags,List.of("-proc:none","-source","17"),null,fm.getJavaFileObjectsFromPaths(batch));
                    Map<Path,int[]> rows=new LinkedHashMap<>();
                    for(var u:task.parse()){
                        Path file=Path.of(u.getSourceFile().toUri());
                        int[] n=new int[6];
                        var pos=Trees.instance(task).getSourcePositions();
                        var map=u.getLineMap();
                        var owner=new ArrayDeque<String>();
                        new TreeScanner<Void,Void>(){
                            @Override public Void visitClass(ClassTree x,Void y){n[0]++;
                                String id=x.getSimpleName().toString();
                                owner.addLast(id.isEmpty()?"<anonymous@"+pos.getStartPosition(u,x)+">":id);
                                try{return super.visitClass(x,y);}finally{owner.removeLast();}}
                            @Override public Void visitMethod(MethodTree x,Void y){long start=pos.getStartPosition(u,x), end=pos.getEndPosition(u,x);
                                if(start<0||end<=start)throw new IllegalStateException("No source range "+file);
                                try{spans.write(root.relativize(file)+"\t"+String.join("$",owner)+"\t"+x.getName()+"\t"+map.getLineNumber(start)+"\t"+map.getLineNumber(end-1)+"\t"+start+"\t"+end+"\t"+(x.getBody()!=null)+"\t"+x.getParameters().size()+"\n");}catch(IOException e){throw new UncheckedIOException(e);}
                                n[1]++;if(x.getBody()!=null)n[2]++;return super.visitMethod(x,y);}
                            @Override public Void scan(Tree x,Void y){
                                if(x!=null)switch(x.getKind()){
                                case IF,CASE,CONDITIONAL_EXPRESSION,FOR_LOOP,ENHANCED_FOR_LOOP,WHILE_LOOP,DO_WHILE_LOOP,CATCH -> n[3]++;
                                default -> {}
                                }
                                return super.scan(x,y);
                            }
                        }.scan(u,null);
                        rows.put(file,n);methods+=n[1];
                    }
                    for(var d:diags.getDiagnostics())if(d.getKind()==Diagnostic.Kind.ERROR){
                        errors++;if(d.getSource()==null)throw new IllegalStateException(d.getCode());
                        int[] n=rows.get(Path.of(d.getSource().toUri()));
                        if(n[4]++==0)n[5]=(int)d.getLineNumber();
                    }
                    if(rows.size()!=batch.size())throw new IllegalStateException("unparsed file");
                    for(var row:rows.entrySet()){
                        out.write(root.relativize(row.getKey()).toString());
                        for(int x:row.getValue())out.write("\t"+x);
                        out.write("\n");
                    }
                }
            }
        }
        System.out.println("Java files="+paths.size()+" methods="+methods+" syntax_errors="+errors);
        if(paths.isEmpty()||errors!=0)System.exit(1);
    }
}
