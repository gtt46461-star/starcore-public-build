import com.sun.source.tree.*;
import com.sun.source.util.*;
import javax.tools.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
/** Parse source in small, isolated groups. No annotation processors, class loading or type resolution. */
class JavaScan12 extends TreeScanner<Void,Void> {
    CompilationUnitTree unit;
    SourcePositions pos;
    String path, method = "-";
    PrintWriter sites;
    int ast, methods, calls,branches, lambda,wide,empty,ignored,blocking,async,write,tx;
    boolean dropped;
    static Set<String> writer = Set.of("runWrite","runAtomicWrite","submitBackgroundWrite","runAtomicWriteOrThrowF01","runWriteOrThrowF01","insert","insertWithOnConflict","replace","update","delete","execSQL","insertOrThrow","replaceOrThrow","executeUpdateDelete");
    static Set<String> checkResult=Set.of("runWrite","runAtomicWrite","insert","insertWithOnConflict","replace","post","postDelayed","sendMessage","renameTo","mkdirs","tryLock","compareAndSet");
    static Set<String> waits=Set.of("join","wait","await","sleep","acquire","tryLock","lock","lockInterruptibly","getWritableDatabase","getReadableDatabase");
    static Set<String> posts=Set.of("post","postDelayed","submit","schedule","scheduleAtFixedRate","scheduleWithFixedDelay","start","execute","runOnUiThread","submitBackgroundWrite");
    static Set<String> transact=Set.of("beginTransaction","beginTransactionNonExclusive","endTransaction","setTransactionSuccessful","yieldIfContendedSafely");
    long line(Tree t,boolean end){
        long p = end ? pos.getEndPosition(unit,t)-1 : pos.getStartPosition(unit,t);
        return p<0 ? -1:unit.getLineMap().getLineNumber(p);
    }
    void mark(Tree t,String kind,String name) {
        sites.println(path+"\t"+method+"\t"+line(t,false)+"\t"+line(t,true)+"\t"+kind+"\t"+name);
    }
    @Override public Void scan(Tree node,Void u){
        if(node!=null){ast++;switch(node.getKind()){
            case IF,WHILE_LOOP,FOR_LOOP,ENHANCED_FOR_LOOP,DO_WHILE_LOOP,CASE,CONDITIONAL_EXPRESSION,CONDITIONAL_AND,CONDITIONAL_OR -> branches++;
            case LAMBDA_EXPRESSION, MEMBER_REFERENCE -> lambda++;
            default -> {}
        }}
        return super.scan(node,u);
    }
    @Override public Void visitMethod(MethodTree t,Void u) {
        String old=method; method=t.getName()+"@"+line(t,false);methods++;
        super.visitMethod(t,u);method=old;return null;
    }
    @Override public Void visitCatch(CatchTree t,Void u){
        String name=t.getParameter().getType().toString().replaceAll("\\s+"," ");
        if(t.getBlock().getStatements().isEmpty()){empty++;mark(t,"EMPTY_CATCH",name);}
        if(name.matches("(java\\.lang\\.)?(Exception|Throwable|RuntimeException|Error)")){wide++;mark(t,"BROAD_CATCH",name);}
        return super.visitCatch(t,u);
    }
    @Override public Void visitExpressionStatement(ExpressionStatementTree t,Void u){
        dropped=t.getExpression() instanceof MethodInvocationTree;
        super.visitExpressionStatement(t,u);dropped=false;return null;
    }
    @Override public Void visitMethodInvocation(MethodInvocationTree t,Void u){
        calls++;
        String n=t.getMethodSelect() instanceof MemberSelectTree sel ? sel.getIdentifier().toString() : t.getMethodSelect().toString();
        if(dropped && checkResult.contains(n)){ignored++;mark(t,"BARE_CALL",n);}
        dropped=false;
        if(waits.contains(n)){blocking++;mark(t,"WAIT",n);}
        if(posts.contains(n)){async++;mark(t,"DISPATCH",n);}
        if(writer.contains(n)){write++;mark(t,"MUTATION",n);}
        if(transact.contains(n)){tx++;mark(t,"TRANSACTION",n);}
        return super.visitMethodInvocation(t,u);
    }
    public static void main(String[] a) throws Exception {
        Path base=Path.of(a[0]).toRealPath(),out=Path.of(a[1]);
        List<Path> all = Files.readAllLines(Path.of(a[2])).stream().map(base::resolve).toList();
        JavaCompiler javac=ToolProvider.getSystemJavaCompiler();
        try(PrintWriter files=new PrintWriter(Files.newBufferedWriter(out.resolve("java12.tsv")));
            PrintWriter sites=new PrintWriter(new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(out.resolve("sites12.tsv.gz"))),StandardCharsets.UTF_8))){
            files.println("path\tparse_errors\tast_nodes\tmethods\tinvocations\tbranch_nodes\tlambda_or_reference\tbroad_catch\tempty_catch\tbare_call\twait\tdispatch\tmutation\ttx");
            sites.println("path\towner\tstart\tend\ttag\tname");
            for(int i=0;i<all.size();i+=80){
                DiagnosticCollector<JavaFileObject> errors=new DiagnosticCollector<>();
                try(StandardJavaFileManager fm=javac.getStandardFileManager(errors,Locale.ROOT,StandardCharsets.UTF_8)){
                    JavacTask task=(JavacTask)javac.getTask(null,fm,errors,List.of("-proc:none","-source","17","-Xmaxerrs","100000"),null,fm.getJavaFileObjectsFromPaths(all.subList(i,Math.min(i+80,all.size()))));
                    for(CompilationUnitTree unit:task.parse()){
                        JavaScan12 v=new JavaScan12();v.sites=sites;v.unit=unit;
                        v.path=base.relativize(Path.of(unit.getSourceFile().toUri())).toString();
                        v.pos=Trees.instance(task).getSourcePositions();v.scan(unit,null);
                        long n=errors.getDiagnostics().stream().filter(d->d.getKind()==Diagnostic.Kind.ERROR && Objects.equals(d.getSource(),unit.getSourceFile())).count();
                        files.println(String.join("\t",v.path,""+n,""+v.ast,""+v.methods,""+v.calls,""+v.branches,""+v.lambda,""+v.wide,""+v.empty,""+v.ignored,""+v.blocking,""+v.async,""+v.write,""+v.tx));
                    }
                }
            }
            if(files.checkError()||sites.checkError())throw new IOException("index write failed");
        }
    }
}
