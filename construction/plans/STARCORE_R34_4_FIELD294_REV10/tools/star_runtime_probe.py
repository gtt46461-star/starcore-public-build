#!/usr/bin/env python3
"""Run the 296 Android parser and freshness components with controlled wall/elapsed clocks on a host JDK."""
import argparse
from pathlib import Path
import shutil
import subprocess
import tempfile

HEAD = "3d1743718be7905fd700856f6a336e26afe9f7c9"
PKG = "com.ethk3.novaonepro"
PRE = "package " + PKG + ";\n"
MAIN = "app/src/main/java/com/ethk3/novaonepro/"
DIALECT = "verification/r932/android-json/org/json/"
DEPS = """
final class System {
    static long wall = 1796991000000L;
    static long currentTimeMillis() { return wall; }
    static void arraycopy(Object src,int si,Object dst,int di,int n) {java.lang.System.arraycopy(src,si,dst,di,n);}
}
final class AppConfig {
    static final boolean SECURITY_SHOW_KEY_IN_ERROR = false;
    static final int NUMBER_COUNT = 10;
    static final String LOTTERY_CODE = "Binance1-PK10", API_LINE_BACKUP = "BACKUP",
        API_LINE_PRIMARY = "PRIMARY", KEY_MASK_TEXT = "***", RESULT_DATA_ERROR = "ERR";
    static final long R811_CLOCK_SKEW_THRESHOLD_MS = 300000L;
    static boolean isValidPosition(int v) { return v >= 1 && v <= 10; }
    static boolean isValidNumber(int v) { return v >= 1 && v <= 10; }
    static boolean isStrictPositionK3Hit(int a,int b,int c,int d,int[] e) { throw new AssertionError(); }
    static boolean isStrictPositionK3HitByMask(int p,int k,int[] n) { throw new AssertionError(); }
}
final class UiFormatter { static String number(int n) { return Integer.toString(n); } }
final class SafeLog {
    static String sanitize(String s) {return s;}
    static String sanitizeUrl(String s) {return s;}
    static void w(String tag,String s) {}
    static void e(String tag,String s,Throwable t) {}
}
final class DatabaseCoordinator { static final String GAME_CODE = "Binance1-PK10"; }
"""
DRIVER = r"""
import java.util.*;
import org.json.*;
final class RuntimeProbe {
    static JSONObject row(String n, long wall) throws Exception {
        return new JSONObject().put("lotteryCode","Binance1-PK10").put("betNo","202612110300")
            .put("openTime",wall).put("openNumber",n);
    }
    static JSONObject env(Object rows) throws Exception {
        return new JSONObject().put("lotteryCode","Binance1-PK10").put("info","success").put("data",rows);
    }
    static String parse(Object rows, boolean history) throws Exception {
        String body = env(rows).toString();
        Models.ApiResult r = history ? ApiParser.parseHistory(body,"PRIMARY") : ApiParser.parseLatest(body,"PRIMARY");
        return r.ok ? r.draws.size()+"/"+r.latestDraw.numbers[0] : r.errorCode;
    }
    static void require(boolean b) { if(!b) throw new AssertionError(); }
    public static void main(String[] args) throws Exception {
        long t = System.currentTimeMillis();
        String a = "1,2,3,4,5,6,7,8,9,10", b = "2,1,3,4,5,6,7,8,9,10";
        JSONObject ra = row(a,t), rb = row(b,t);
        for(boolean history : new boolean[]{false,true}) {
            String label = history ? "history" : "latest";
            String ab = parse(new JSONArray().put(ra).put(rb),history);
            String ba = parse(new JSONArray().put(rb).put(ra),history);
            String aa = parse(new JSONArray().put(ra).put(ra),history);
            String malformed = parse(new JSONArray().put(row("oops,"+a,t)),history);
            String arrayText = parse(new JSONArray().put(ra).toString(),history);
            String objectText = parse(ra.toString(),history);
            String object = parse(ra,history);
            require(ab.equals("1/1") && ba.equals("1/2") && aa.equals("1/1") && object.equals("1/1"));
            require(malformed.equals("1/1") && !arrayText.equals(object) && !objectText.equals(object));
            java.lang.System.out.printf("%s AB=%s BA=%s AA=%s extraBadToken=%s object=%s stringArray=%s stringObject=%s%n",
                label,ab,ba,aa,malformed,object,arrayText,objectText);
        }
        Models.Draw d = ApiParser.parseLatest(env(ra).toString(),"PRIMARY").latestDraw;
        require(ProviderFreshnessGateR3611.evaluateLatestPollR75(d,d.issue,System.currentTimeMillis()).accepted);
        DataGuardExcerpt guard=new DataGuardExcerpt();
        require(!guard.isNewDraw(d,d.copy()) && guard.isNewDraw(d,null));
        java.lang.System.out.println("isNewDraw(existingSameIssue)=false isNewDraw(noOldHead)=true");
        long threshold=AppConfig.R811_CLOCK_SKEW_THRESHOLD_MS;
        for(long off : new long[]{threshold,threshold+1,-threshold-1}) {
            long mono0=android.os.SystemClock.mono, w0=t+(mono0-100000L);
            System.wall=w0+off;
            for(long delta : new long[]{0L,60000L,86400000L}) {
                System.wall+=delta; android.os.SystemClock.mono+=delta; d.openTime=System.currentTimeMillis();
                ProviderFreshnessGateR3611.Decision q=ProviderFreshnessGateR3611.evaluateLatestPollR75(d,d.issue,System.wall);
                require(q.accepted==(Math.abs(off)<=threshold));
                java.lang.System.out.printf("wallOffset=%d elapsedStep=%d decision=%s%n",off,delta,q.code);
            }
        }
    }
}
"""
def main():
    p=argparse.ArgumentParser()
    p.add_argument("--source",type=Path,required=True)
    repo=p.parse_args().source.resolve()
    def read(path):
        return subprocess.check_output(["git","-C",str(repo),"show",f"{HEAD}:{path}"],text=True)
    with tempfile.TemporaryDirectory() as temp:
        root=Path(temp); pkg=root / "com/ethk3/novaonepro"; pkg.mkdir(parents=True)
        for name in ["ApiParser","BinanceGameContract","ProviderTimeCodecR816","TimeSourceR811","ProviderFreshnessGateR3611","TargetIssueResolver","V50Enums"]:
            (pkg/(name+".java")).write_text(read(MAIN+name+".java"))
        models=read(MAIN+"Models.java")
        (pkg/"Models.java").write_text(PRE+"import java.util.*;\nclass Models {\n"+models[models.index("    public static final class Draw {"):models.index("    public static final class DataCheck {")]+"}\n")
        guard=read(MAIN+"DataGuard.java")
        begin=guard.index("    public boolean isNewDraw(")
        end=guard.index("    public boolean isIssueAfter(",begin)
        (pkg/"DataGuardExcerpt.java").write_text(PRE+"final class DataGuardExcerpt {\n"+guard[begin:end]+"}\n")
        service=read(MAIN+"AutoFetchService.java")
        scope=service[service.index("        boolean isNew = dataGuard.isNewDraw(authoritativeLatest, oldLatest);"):]
        assert scope.index("if (isNew)") < scope.index("BaselineShadowR34.freeze(") < scope.index("} else {") < scope.index("postAnalysisForLatest(")
        sites=subprocess.check_output(["git","-C",str(repo),"grep","-l","-F","BaselineShadowR34.freeze(",HEAD,"--","app/src/main/java"],text=True).splitlines()
        assert len(sites)==1 and sites[0].endswith("/AutoFetchService.java"), sites
        assert service.count("BaselineShadowR34.freeze(")==1
        conf = read(MAIN+"AppConfig.java")
        for token in ("R811_CLOCK_SKEW_THRESHOLD_MS = 300000L","NUMBER_COUNT = 10"):
            if token not in conf: raise AssertionError(token)
        android=root/"android/os"; android.mkdir(parents=True)
        (android/"SystemClock.java").write_text("package android.os; public final class SystemClock { public static long mono=100000L; public static long elapsedRealtime(){return mono;} }")
        (pkg/"Deps.java").write_text(PRE+DEPS)
        (pkg/"RuntimeProbe.java").write_text(PRE+DRIVER)
        names=subprocess.check_output(["git","-C",str(repo),"ls-tree","-r","--name-only",HEAD,DIALECT],text=True).splitlines()
        for path in names:
            if path.endswith(".java"):
                (root/Path(path).name).write_text(read(path))
        compiled=root/"classes"; compiled.mkdir()
        javac=[shutil.which("javac")] if shutil.which("javac") else ["java","-m","jdk.compiler/com.sun.tools.javac.Main"]
        subprocess.run([*javac,"-encoding","UTF-8","-d",str(compiled),*map(str,root.rglob("*.java"))],check=True)
        subprocess.run(["java","-cp",str(compiled),PKG+".RuntimeProbe"],check=True)
if __name__=="__main__": main()
