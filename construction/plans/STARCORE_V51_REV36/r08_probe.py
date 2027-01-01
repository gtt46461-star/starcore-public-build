"""Isolate two exact 422 Java method slices. Requires JDK 17+ and a read-only checkout."""
from pathlib import Path
import argparse
import hashlib
import subprocess
import tempfile

pin = "156e0ce6ed4a89c03b70b110720f8192f6db5b19"
template = r"""
package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
class Probe {
__BIND__
  static int mismatches;
  static void verify(String view,String role,boolean allowed,boolean bound) {
    var commit=BuildConfig.SOURCE_COMMIT_R26;
    String hash="a".repeat(64);
    var original=Map.of("view",view,"source_commit",commit,"run_id",hash,"frame_id",hash,
        "payload_hash",hash,"dataset_hash",hash,"inputHash",hash,"originalSha256",hash,"role",role);
    var page=Map.of("id",view,"schema",ChartReadbackR24.SCHEMA,"observedBy",commit,
        "verifiedSource",true,"produced",true,"historical",false,"readBindingR35",original,
        "validatedRun",hash,"selectedFrame",hash,"displaySha256",hash);
    var src=new ResearchActionPolicyR33.Source(view,hash,hash,"ABI",commit,role,hash,hash,1,2,3);
    boolean action=true;
    try {src.requireAction(hash,1,"ABI",commit,4,5);} catch(IllegalArgumentException e) {action=false;}
    boolean read=binding(view,page)!=null;
    if (action!=allowed || bound!=read) throw new AssertionError(view+role);
    if (action!=read) mismatches++;
    System.out.println(view+" "+role+" action="+action+" binding="+read);
  }
  public static void main(String[] args) {
    boolean changed=args[0].equals("simulation");
    verify("R08","TRAIN",true,changed);
    verify("R08","SELECT",false,!changed);
    verify("R01","SELECT",true,true);
    verify("R01","TRAIN",false,false);
    verify("R11","SELECT",false,false);
    verify("R14","TRAIN",false,false);
    verify("R18","SELECT",false,false);
    System.out.println(args[0]+" isolated role mismatches="+mismatches);
  }
}
final class CooperativeContinuationR26 { static void poll() {} }
final class BuildConfig { static final String SOURCE_COMMIT_R26="__COMMIT__"; }
final class ChartReadbackR24 { static final String SCHEMA="CHART_READBACK_R24_1"; }
__ACTION__
}
"""
def run(app):
    base=app/"app/src/main/java/com/ethk3/novaonepro/strategyv2"
    expected={'FrameConsumptionR35': 'b71b008ab2dd9d0f75b2094220bdf698980f2f9e247ea3439a31b0c3285721b3', 'ResearchActionPolicyR33': 'bc06ef5df4367fbf14c1ff95aa2b9d4a7ec7f7689cd759d708b479aa720f28e1', 'JsonR27': 'b0731bf9f4b223b0091c9f3a20f63ab9cedd070e7358de1e044bacea402d09b4', 'StatsR27': '059820c3e50e80fcf0b53fd6296ff272feaef84847405db0e3f99a9e205cb174'}
    for key,sha in expected.items():
        if hashlib.sha256((base/(key+".java")).read_bytes()).hexdigest()!=sha:
            raise SystemExit("Wrong source: "+key)
    with tempfile.TemporaryDirectory() as tmp:
        dest=Path(tmp)
        support=""
        for name in ("JsonR27","StatsR27"):
            body=(base/(name+".java")).read_text(encoding="utf-8")
            support+="\n"+body[body.index("public final class "+name):]
        raw=(base/"ResearchActionPolicyR33.java").read_text(encoding="utf-8")
        action=raw[raw.index("public final class ResearchActionPolicyR33"):raw.index(" public static final class Window {")]
        raw=(base/"FrameConsumptionR35.java").read_text(encoding="utf-8")
        binding=raw[raw.index("    private static Map<?,?> fields"):raw.index("    FrameConsumptionR35(")]
        key='!"SELECT".equals(raw.get("role"))'
        if binding.count(key)!=1:
            raise SystemExit("Pinned 422 baseline required")
        fixed=binding.replace(key,'!("R08".equals(view)?"TRAIN":"SELECT").equals(raw.get("role"))')
        for mode,part in (("baseline",binding),("simulation",fixed)):
            source=template.replace("__ACTION__",action).replace("__BIND__",part).replace("__COMMIT__",pin)+support
            (dest/"Probe.java").write_text(source,encoding="utf-8")
            subprocess.run(["java","Probe.java",mode],cwd=dest,check=True)
if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("checkout",type=Path)
    run(p.parse_args().checkout)
