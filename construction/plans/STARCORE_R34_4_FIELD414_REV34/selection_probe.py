"""Offline regression witnesses for the pinned 414 source. Pass the root of its checkout."""
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tempfile

REV = "e60d20a39ad3fcd6173761779d892e885d47242a"
SRC = "app/src/main/java/com/ethk3/novaonepro/strategyv2"
HASHES = {
    "StatsR27": "059820c3e50e80fcf0b53fd6296ff272feaef84847405db0e3f99a9e205cb174",
    "SplitR27": "73ba5a65d0e627e5226fec788bc5d4618c81c0e7ed5d830957a941d41def0aea",
    "ReplayScoreR27": "b8105147bca3e0747370625b3f8783b9ff70e54df2a7d7d31a6b19e90b69c018",
    "SuccessiveHalvingR27": "8a267d49a52dbac1008199f7dc44a42eed073b0eb55b692155926b37be3b745c",
    "FoundryCampaignR26": "c7cf8360198cc4245225e97c4dfe6af1354ba5217a9e38304adaf74a2187bebe",
    "StableSelectionR24": "b2260cb96e1dc41e1b0448946ab1863c9949a872f462a1db588bf6e964c13360"
}

DRIVER = """
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

class SelectionProbe {
    /*HISTORY*/
    static ReplayEvaluatorR27.Trace mock(int n, int act, int hit, int holdHit, double ph) {
        var r=new ReplayEvaluatorR27.Trace(n);
        for(int i=0;i<n;i++){
            boolean a=i<act, h=a ? i<hit : i-act<holdHit;
            r.hit[i]=(byte)(h?1:0);r.act[i]=a;r.pHit[i]=ph;
            r.pActual[i]=h?ph/3:(1-ph)/7;
            r.u[i]=a?(r.hit[i]-.30):0;
        }
        return r;
    }
    static ReplayScoreR27 score(ReplayEvaluatorR27.Trace r,int n) {
        return ReplayScoreR27.of(SplitR27.SELECT,r,0,n);
    }
    static void emit(String label, double... arr) {
        System.out.print(label);for(double x:arr)System.out.print(" "+x);System.out.println();
    }
    public static void main(String[] args){
        for(int size:new int[]{2160,5000}){
            var split=SplitR27.of(new ReplayDatasetR27(size),null);
            var in=new ArrayList<SuccessiveHalvingR27.Candidate>();
            var t=mock(size,0,0,0,.30);
            for(int i=0;i<size;i++){
                t.act[i]=i%2==0;
                t.hit[i]=(byte)((i%20)<6?1:0);
                t.pActual[i]=.10;
                t.u[i]=t.act[i]?t.hit[i]-.30:0;
            }
            for(int i=0;i<32;i++)in.add(new SuccessiveHalvingR27.Candidate(new PolicySpecR27(i),t,1));
            var res=SuccessiveHalvingR27.run(in,split);
            var rounds=res.selectionR24.rounds;
            emit("window_"+size,StableSelectionR24.lengths[0],StableSelectionR24.lengths[1],StableSelectionR24.lengths[2]);
            emit("kept_"+size,rounds[0].kept,rounds[1].kept,rounds[2].kept);
        }
        for(int holds:new int[]{400,300}){
            var t=mock(1000,250,100,holds,.50);
            var all=score(t,1000);var a=score(t,250);
            emit("hold_hits_"+holds,all.hitRate(),all.ece,a.ece,all.brier,a.brier,
                 ReplayScoreR27.constantBrier(t,0,1000),ReplayScoreR27.constantBrier(t,0,250));
        }
        for(int tail:new int[]{19,20}){
            var t=mock(1440,250,100,0,.30);
            for(int i=720;i<720+tail;i++){t.act[i]=true;t.u[i]=-.30;}
            var a=score(t,1440);emit("tail_"+tail,a.nAct,a.worstBlockHr);
        }
        var x=new HistoryRankR32("x",2,2,2,2);var y=new HistoryRankR32("y",37,100,37,100);
        emit("history_lower_X_Y_order",x.lower,y.lower,x.compareTo(y));
        var a=score(mock(1000,150,60,0,.30),1000);
        var b=score(mock(1000,500,170,0,.30),1000);
        emit("fallback_HR_A_B_U_A_B_order",a.hitRate(),b.hitRate(),a.pairedUMean,b.pairedUMean,
             StableSelectionR24.screen(null,null,a.pairedUMean,"a",null,null,b.pairedUMean,"b"));
    }
}
class CooperativeContinuationR26 {static void poll(){}}
class PolicySpecR27 {int i;PolicySpecR27(int n){i=n;}String policyHash(){return Integer.toString(i);}}
class ReplayDatasetR27 {
    long[] ordinals;
    ReplayDatasetR27(int n){ordinals=new long[n];for(int i=0;i<n;i++)ordinals[i]=i;}
    int size(){return ordinals.length;}
}
class ReplayEvaluatorR27 {
    static class Trace {
        double[] pHit,pActual,u;boolean[] act,skipped;byte[] hit;
        Trace(int n){pHit=new double[n];pActual=new double[n];u=new double[n];
                     act=new boolean[n];skipped=new boolean[n];hit=new byte[n];}
    }
}
class StableSelectionR24 {
    /*ORDER*/
    /*LOG*/
    static final String BELOW="BELOW";
    static class Profile {int level,spread,streak;double guarded;}
    static int[] lengths=new int[3];static int count=0;
    static Profile assess(PolicySpecR27 p,ReplayEvaluatorR27.Trace t,int from,int to,
                          ReplayScoreR27 score,double ref,ReplayDatasetR27 d){
        if(count==0||count==32||count==48)lengths[count==0?0:count==32?1:2]=to-from;
        count=(count+1)%56;return null;
    }
    static Profile continuity(Object... args){return null;}
}
"""

def run(root):
    files = {}
    for name, digest in HASHES.items():
        data = (root / SRC / (name + ".java")).read_bytes()
        if hashlib.sha256(data).hexdigest() != digest:
            raise ValueError("source mismatch " + name)
        files[name] = data.decode().splitlines()
    java = DRIVER.replace("/*HISTORY*/", "\n".join(files["FoundryCampaignR26"][313:332]))
    java = java.replace("/*ORDER*/", "\n".join(files["StableSelectionR24"][142:167]))
    java = java.replace("/*LOG*/", "\n".join(files["StableSelectionR24"][170:185]))
    for name in ("StatsR27","SplitR27","ReplayScoreR27","SuccessiveHalvingR27"):
        src = "\n".join(s for s in files[name] if not s.startswith(("package ","import ")))
        java += "\n" + src.replace("public final class ", "final class ", 1)
    with tempfile.TemporaryDirectory() as d:
        source = Path(d) / "SelectionProbe.java"
        source.write_text(java, encoding="utf-8")
        raw = subprocess.check_output(["java", str(source)], cwd=d, timeout=60, text=True)
    found = {}
    for row in raw.splitlines():
        name, *values = row.split()
        found[name] = [round(float(v),10) for v in values]
    expected = {
        "window_2160":[212,212,212], "window_5000":[500,1059,1059],
        "kept_2160":[16,8,4], "kept_5000":[16,8,4],
        "hold_hits_400":[.4,0,.10,.25,.25,.29,.25],
        "hold_hits_300":[.4,.10,.10,.25,.25,.25,.25],
        "tail_19":[269,.4], "tail_20":[270,0],
        "fallback_HR_A_B_U_A_B_order":[.4,.34,.015,.020,1]
    }
    for key,value in expected.items():
        if found[key] != value:
            raise ValueError((key,found[key],value))
    x,y,order=found["history_lower_X_Y_order"]
    if not (x>y and order<0):
        raise ValueError((x,y,order))
    return {"source":REV, "scope":"synthetic unit witnesses, stub profiles, no APK, no future claims",
            "hold_columns":["act_hr","all_ece","act_ece","all_brier","act_brier","all_ref","act_ref"],
            "tests":found}

if __name__ == "__main__":
    print(json.dumps(run(Path(sys.argv[1])),sort_keys=True,indent=2))
