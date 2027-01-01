"""Reproduce the unmodified 422 helper behavior. Requires a trusted clean 422 source mirror and Java 17+."""
from pathlib import Path
from tempfile import TemporaryDirectory
import sys,hashlib,subprocess
def main():
    b=(Path(sys.argv[1])/'app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java').read_bytes()
    if hashlib.sha256(b).hexdigest()!='75ba121393b5c2b1fb43438a3cff26f7a27bbb2febb96f29dd5bd690abc77dae':
        raise ValueError('use only with pinned 422 AutoFetchService')
    lines=b.decode().splitlines(keepends=True)
    original=''.join(''.join(lines[a-1:b]) for a,b in [(370,370),(16178,16195),(16836,16848),(16850,16861),(18424,18442),(18587,18589),(18591,18605)])
    body='''import java.lang.reflect.Field;
import java.lang.reflect.Method;
public class Probe {
'''+original+'''
    public static class Target {
        int n;
        public Object run() { n++; throw new IllegalStateException("AFTER_EFFECT"); }
        public Object good() { n++; return "COMMITTED"; }
    }
    public static void main(String[] args){
        var p=new Probe();
        var t=new Target();var b=new StringBuilder();
        Object a=p.invokeOptional(t,"run",new Class[0],new Object[0]);
        if(t.n!=2||a!=REFLECTION_NO_METHOD)throw new AssertionError("effects");
        p.appendDiagStep(b,"模块评分",p.diagnosisObjectSummary(a,""));
        p.appendDiagStep(b,"修复计划",p.diagnosisObjectSummary(null,""));
        if(!b.toString().equals("模块评分=OK｜修复计划=OK"))throw new AssertionError("empty");
        if(p.invokeOptional(t,"missing",new Class[0],new Object[0])!=REFLECTION_NO_METHOD || t.n!=2)throw new AssertionError("missing");
        Object ok=p.invokeOptional(t,"good",new Class[0],new Object[0]);
        if(!"COMMITTED".equals(ok)||t.n!=3)throw new AssertionError("control");
        System.out.println("PINNED_422_HOST_HELPERS afterThrowCount=2 emptySummary="+b+" normalCount=1");
    }
}
'''
    with TemporaryDirectory()as d:
        f=Path(d)/'Probe.java'
        f.write_text(body,encoding='utf8')
        subprocess.run(['java','-Dfile.encoding=UTF-8',str(f)],cwd=d,check=True)
if __name__=='__main__':main()
