"""Signed 293 reproduction, in-place replacement, process restart and API 34 service readback."""
import argparse
import base64
import contextlib
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

from b04_realtime_cases import loopback_provider

PACKAGE = "com.starcore.research.r13"
DB = "binance_k3_nova_one_pro_v57.db"
RUNNER = PACKAGE + ".test/com.ethk3.novaonepro.R30FaultAndroidRunner"
BASE_SHA = "dbfec0b845694ee946c86ca9e345340f6a9fc271e711672d56787104beef8407"


def require(ok, reason):
    if not ok:
        raise RuntimeError(reason)


def run(args, timeout=180):
    return subprocess.run(list(map(str,args)),check=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,
                          timeout=timeout).stdout


def main():
    p=argparse.ArgumentParser(description=__doc__)
    for key in ("baseline","candidate","tests","fixture","build","out"):
        p.add_argument("--"+key, type=Path,required=True)
    a=p.parse_args()
    a.out.mkdir(exist_ok=True,parents=True)
    result={"scope":"API34_AOSP_ARCHIVED_SCHEMA_AND_SYNTHETIC_BUSINESS_ROWS","steps":[]}
    serial=run(["adb","get-serialno"]).decode().strip()
    def adb(*args,timeout=180):
        return run(["adb","-s",serial,*args],timeout)
    def shell(*args):
        return adb("shell",*args).decode().strip()
    def receipt(step,**facts):
        result["steps"].append(dict(step=step,**facts))
        (a.out/"device.json").write_text(json.dumps(result,indent=2)+"\n")
        print(step,flush=True)
    require(serial.startswith("emulator-") and shell("getprop","ro.kernel.qemu")=="1"
            and shell("getprop","ro.build.version.sdk")=="34","DISPOSABLE_ANDROID_34_REQUIRED")
    adb("root");adb("wait-for-device")
    build=json.loads(a.build.read_text()); actual=hashlib.sha256(a.candidate.read_bytes()).hexdigest()
    require(hashlib.sha256(a.baseline.read_bytes()).hexdigest()==BASE_SHA and actual==build["apkSha256"],"APK_IDENTITY")
    def identity():
        rows=shell("pm","path",PACKAGE).splitlines()
        package=next(row.split("package:",1)[1] for row in rows if row.endswith("/base.apk"))
        digest=shell("sha256sum",package).split()[0]
        uid=int(re.search(r"^package:"+re.escape(PACKAGE)+r" uid:(\d+)$",shell("pm","list","packages","-U",PACKAGE),re.M)[1])
        return uid,digest
    def case(method,extra=(),real=True):
        argv=["shell","am","instrument","-w","-r","-e","r30Sandbox","field293-repair",
              "-e","r31qRealService",str(real).lower(),"-e","class","com.ethk3.novaonepro."+method,*extra,RUNNER]
        output=adb(*argv,timeout=280).decode(errors="replace")
        (a.out/(method.split("#")[-1]+".log")).write_text(output)
        require(re.search(r"OK \(1 test\)",output) and "FAILURES!!!" not in output and
                "INSTRUMENTATION_CODE: -1" in output,"FAILED_ANDROID_CASE:"+method+"\n"+output[-4000:])
        return output
    require("Success" in adb("install","-r",a.baseline).decode(),"BASELINE_INSTALL")
    before,old=identity();require(old==BASE_SHA,"INSTALLED_BASELINE_BYTES")
    require("Success" in adb("install","-r","-t",a.tests).decode(),"TEST_INSTALL")
    shell("am","force-stop",PACKAGE)
    parent="/data/user/0/"+PACKAGE+"/databases"
    shell("mkdir","-p",parent);shell("chown",f"{before}:{before}",parent)
    adb("push",a.fixture,parent+"/"+DB);shell("chown",f"{before}:{before}",parent+"/"+DB)
    shell("restorecon","-RF",parent)
    receipt("installed293",uid=before,sha256=old,fixtureSha256=hashlib.sha256(a.fixture.read_bytes()).hexdigest())
    name="VivoStartupRepairTest#"
    for method in ("seedOnOriginal293","coldStartFailsOnOriginal293"):
        case(name+method);receipt(method)
    require("Success" in adb("install","-r",a.candidate).decode(),"COVER_INSTALL")
    after,digest=identity();require(after==before and digest==actual,"COVER_IDENTITY")
    receipt("overlay",uid=after,sha256=digest,sourceCommit=build["sourceCommit"])
    for method in ("overlayOpensAndCountersStaySealed","rejectsUnknownDriftAndRollsBackInterruptedInstall"):
        case(name+method);receipt(method)
    for key,method in (("http-round","readsActualRateLimitAndFallbackThroughSameRound"),
                       ("fetch-writer","fetchWriterReopensOriginalBodyAndRejectsReplacement")):
        context=dict(case=key,sourceCommit=build["sourceCommit"],sourceTree=build["sourceTree"],apkSha256=actual,
                     run=str(build["ciRun"]),batch="FIELD_293")
        encoded=base64.urlsafe_b64encode(json.dumps(context).encode()).decode()
        with (loopback_provider(serial) if key=="http-round" else contextlib.nullcontext([])) as options:
            output=case("R344B04RealtimeNativeTest#"+method,["-e","field173Context",encoded,*options],False)
        record=json.loads(re.search(r"field173Readback=(\{[^\n]+\})",output)[1])
        require(record["apkSha256"]==actual and record["readback"],"TRANSPORT_READBACK")
        receipt(key,readback=record["readback"])
    case(name+"armNormalServiceAndVerifyBackoff");receipt("coldReopenAndBackoff")
    shell("pm","grant",PACKAGE,"android.permission.POST_NOTIFICATIONS")
    shell("am","start","-n",PACKAGE+"/com.ethk3.novaonepro.MainActivity")
    shell("am","start-foreground-service","-n",PACKAGE+"/com.ethk3.novaonepro.AutoFetchService",
          "-a",PACKAGE+".ACTION_SERVICE_START")
    prefs="/data/user/0/"+PACKAGE+"/shared_prefs/v20_service_runtime_light.xml"
    deadline=time.monotonic()+185
    latest={}
    while time.monotonic()<deadline:
        try:
            nodes=ET.fromstring(adb("exec-out","cat",prefs))
            fields={node.attrib["name"]:node.get("value",node.text or "") for node in nodes}
            latest={k:fields.get(k) for k in ("init_status","init_stage","init_last_error","process_id",
                                               "service_ready_at","heartbeat_at","heartbeat_source","runtime_guard_reason")}
            if latest["init_status"]=="READY" and int(latest["service_ready_at"] or 0)>0:
                require(0<int(latest["process_id"]) and not latest["init_last_error"],"READY_WITHOUT_READBACK")
                receipt("foregroundServiceReady",**latest)
                return
        except (ValueError,ET.ParseError,subprocess.SubprocessError):
            pass
        time.sleep(2)
    receipt("foregroundServiceTimeout",**latest)
    raise RuntimeError("SERVICE_DID_NOT_REACH_READY:"+str(latest))


if __name__=="__main__":
    main()
