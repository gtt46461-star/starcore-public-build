#!/usr/bin/env python3
"""Compile 296 source in a temporary JVM harness. Requires a JDK and an audited Git checkout."""
import argparse
import hashlib
import json
import shutil
import subprocess
import tempfile
from pathlib import Path

COMMIT = "3d1743718be7905fd700856f6a336e26afe9f7c9"
PKG = "com.ethk3.novaonepro.r952"
DIR = "app/src/main/java/com/ethk3/novaonepro/r952/"
ASSET = "app/src/main/assets/cp4_atom_registry.jsonl"
FULL_CLASSES = ("AtomWindowCP4", "AtomEvaluatorCP4", "MemoryBudgetCP4", "TypedOperationsCP4", "MatrixMetricsCP11")


def original(repo, path):
    return subprocess.check_output(["git", "-C", str(repo), "show", COMMIT + ":" + path])


def declaration(source, start, next_start):
    """Preserve the actual declaration and body, with no translation of the Java."""
    return source[source.index(start):source.index(next_start, source.index(start))].strip()


def find_atoms(repo):
    wanted = {("FREQUENCY", 20), ("FREQUENCY", 120), ("ENTROPY", 20)}
    selected = {}
    for line in original(repo, ASSET).splitlines():
        entry = json.loads(line)
        spec = entry["spec"]
        key = (spec["family"], spec["params"].get("window"))
        if key not in wanted or spec["position"] != 3 or spec["params"].get("digit", 0) != 0:
            continue
        assert spec["context"] == "PIT_DRAW" and spec["regime"] == "ALL"
        assert entry["minimumHistory"] == key[1] and entry["outputType"] == "SCALAR"
        canonical = json.dumps(spec, sort_keys=True, separators=(",", ":")).encode()
        digest = hashlib.sha256(canonical).hexdigest()
        assert digest == entry["specHash"] and "ATOM2-" + digest[:24] == entry["atomId"]
        assert key not in selected
        selected[key] = entry["atomId"]
    assert selected.keys() == wanted
    return [selected[key] for key in sorted(selected)]


MAIN = r"""
static void check(boolean ok, String why) { if (!ok) throw new AssertionError(why); }
static void close(double got, double expected) {
    if (!Double.isFinite(got) || Math.abs(got-expected)>1e-12) throw new AssertionError(got+" versus "+expected);
}
static void pass(int n,int h,int t) {
    Split s=new Split(n,h);
    check(s.trainN==t && s.trainEnd-s.trainFirst==t && s.trainFirst>=Math.max(20,h),"train");
    check(s.embargo==s.trainEnd && s.validationFirst==s.embargo+1 && s.validationEnd-s.validationFirst==120,"validation");
}
static void fail(int n,int h) {
    try { new Split(n,h); throw new AssertionError("accepted "+n+"/"+h); }
    catch(IllegalArgumentException e) {check("WAIT_HISTORY".equals(e.getMessage()),"unexpected "+e);}
}
static TypedOperationsCP4.Value value(AtomEvaluatorCP4.Result r) {
    return new TypedOperationsCP4.Value(new double[]{r.value},new boolean[]{r.present});
}
static TypedOperationsCP4.Value op(String name,TypedOperationsCP4.Value a,TypedOperationsCP4.Value b) {
    TypedOperationsCP4.validate(name,"DOUBLE",1,new String[]{"DOUBLE","DOUBLE"},new int[]{1,1},new double[0]);
    return TypedOperationsCP4.apply(name,1,new TypedOperationsCP4.Value[]{a,b},new double[0]);
}
static AtomEvaluatorCP4.Spec spec(String name,int win) {
    return new AtomEvaluatorCP4.Spec(name,win,0,0,0,0,0,0,0,.5,"ALL");
}
public static void main(String[] args) {
    pass(541,120,300);fail(540,120);pass(5000,4579,300);fail(5000,4580);fail(5000,5000);
    check(historyReadLimitR72(4580,true)==5000 && historyReadLimitR72(4579,true)==5000,"bounded input");
    int[] draws=new int[541];
    for(int i=0;i<draws.length;i++)draws[i]=((i/27)%2==1&&i%3==0)?0:(7*i+3)%10;
    MemoryBudgetCP4 budget=new MemoryBudgetCP4(8L<<20);
    AtomEvaluatorCP4.Spec fast=spec("FREQUENCY",20), slow=spec("FREQUENCY",120), entropy=spec("ENTROPY",20);
    boolean changed=false;
    int trials=0;
    try(AtomWindowCP4 win=new AtomWindowCP4(budget)){
      for(int t=0;t<draws.length;t++) {
        TypedOperationsCP4.Value x1=op("SUBTRACT",value(AtomEvaluatorCP4.evaluate(fast,win,null,t)),value(AtomEvaluatorCP4.evaluate(slow,win,null,t)));
        TypedOperationsCP4.Value x2=value(AtomEvaluatorCP4.evaluate(entropy,win,null,t));
        TypedOperationsCP4.Value x3=op("MULTIPLY",x1,x2);
        if(t<120)check(!x1.present[0]&&!x3.present[0],"warmup mask");
        else {
            int[] shortCounts=new int[10];int longCount=0;
            for(int i=t-120;i<t;i++){if(draws[i]==0)longCount++;if(i>=t-20)shortCounts[draws[i]]++;}
            double f=shortCounts[0]/20.0-longCount/120.0, h=0;
            for(int n:shortCounts)if(n>0){double p=n/20.0;h-=p*Math.log(p);}
            check(x1.present[0]&&x2.present[0]&&x3.present[0],"present");
            close(x1.x[0],f);close(x2.x[0],h);close(x3.x[0],f*h);changed|=Math.abs(x3.x[0])>.01;trials++;
        }
        win.append(t,draws[t]); // actual value is appended strictly after the test of target t
      }
      try{AtomEvaluatorCP4.evaluate(fast,win,null,540);throw new AssertionError("future leak");}
      catch(IllegalArgumentException good){check("PIT_INVALID".equals(good.getMessage()),"PIT check");}
    }
    check(changed&&trials==421&&budget.used()==0,"support or lease leak");
    System.out.println("PASS 5 split cases, 2 read-limit cases, 421 available feature rows (300 TRAIN + 1 embargo + 120 VALIDATION), 120 warmup rows, PIT refusal");
}
"""


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, required=True)
    repo = parser.parse_args().source.resolve()
    atom_ids = find_atoms(repo)
    source = original(repo, DIR + "DevelopmentInputCP9.java").decode()
    split = declaration(source, "public static final class Split {", "/** InputStream remains caller-owned")
    need = next(line.strip() for line in source.splitlines() if "private static void need(boolean b,String message)" in line)
    prod = original(repo, DIR + "DevelopmentProductionCP12.java").decode()
    limit = declaration(prod, "static int historyReadLimitR72(", "static List<Models.Draw> selectHistoryCP12")
    source = original(repo, DIR + "CandidateAstR952.java").decode()
    assert 'd==2*features.size()' in source and 'prior.get(id).shape.elements()==1' in source
    compiler = original(repo, DIR + "CandidateCompilerR952.java").decode()
    assert 'spec.position==ast.position' in compiler
    trainer = original(repo, DIR + "DevelopmentTrainerCP9.java").decode()
    assert 'x[f+i]=1;' in trainer and 'double[] x=new double[2*f]' in trainer
    java = shutil.which("java")
    if not java:
        raise SystemExit("A JDK with java and javac or jdk.compiler is required")
    javac = [shutil.which("javac")] if shutil.which("javac") else [java, "-m", "jdk.compiler/com.sun.tools.javac.Main"]
    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp)
        files = []
        for name in FULL_CLASSES:
            f = path / (name + ".java")
            f.write_bytes(original(repo, DIR + f.name))
            files.append(str(f))
        mainfile = path / "CreationBoundary.java"
        mainfile.write_text("package " + PKG + ";\npublic class CreationBoundary {\n" + split + "\n" + need + "\n" + limit + "\n" + MAIN + "\n}")
        subprocess.run(javac + ["-encoding", "UTF-8", "-d", str(path), *files, str(mainfile)], check=True)
        subprocess.run([java, "-cp", str(path), PKG + ".CreationBoundary"], check=True)
    print("verified catalog atom IDs:", ", ".join(atom_ids))
    print("Compiled original classes:", ", ".join(FULL_CLASSES))
    print("Compiled original source fragments: DevelopmentInputCP9.Split and need; DevelopmentProductionCP12.historyReadLimitR72")
    print("Inspected only: AST3 input dimensions, target-position restriction and numerical mask order.")
    print("Scope: deterministic host kernel. Android registration, whole AST3 compile, model training, future quality and APK are outside this test.")


if __name__ == "__main__":
    main()
