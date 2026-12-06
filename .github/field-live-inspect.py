import base64,json,os,re,subprocess,sys,time,xml.etree.ElementTree as ET
from pathlib import Path
app=Path("app-source").resolve()
sys.path[:0]=[str(app/"tools/r342"),str(app/"tools/r344"),str(app/"tools/r33")]
import ci_candidate_tests
from b01_report_cases import instrument_command,verify_native_log
from b04_realtime_cases import continuity_provider
tmp=Path(os.environ["RUNNER_TEMP"]);out=tmp/"engineering"
pkg="com.starcore.research.r13"
def call(*argv):return subprocess.check_output(argv,timeout=120,stderr=subprocess.STDOUT).decode().strip()
serial=call("adb","get-serialno")
call("adb","root");call("adb","wait-for-device")
apk,=(tmp/"fieldbinary").glob("*.apk")
call("adb","install",str(apk));call("adb","install","-t",str(tmp/"tests.apk"))
call("adb","shell","pm","grant",pkg,"android.permission.POST_NOTIFICATIONS")
build=json.loads((tmp/"fieldreceipt"/"CI_BUILD_RECEIPT.json").read_text())
ident={k:build[k] for k in ["sourceCommit","sourceTree","apkSha256"]}
ident.update(case="activity-stopped",run=os.environ["GITHUB_RUN_ID"],batch="B04")
cmd=instrument_command(serial,"R344B04RealtimeNativeTest#normalServiceFreezesAndSettlesWhileActivityIsStopped","field-inspect")
path="/data/user/0/"+pkg+"/shared_prefs/r30-sandbox-field-inspect-v20_service_runtime_light.xml"
states=[]
with continuity_provider(serial,out/"continuity.json") as opts:
    token=base64.urlsafe_b64encode(json.dumps(ident).encode()).decode()
    cmd[-1:-1]=["-e","field173Context",token,*opts]
    with (out/"controlled.log").open("wb") as log, subprocess.Popen(cmd,stdout=log,stderr=log) as proc:
        while proc.poll() is None:
            try:
                root=ET.fromstring(call("adb","exec-out","cat",path))
                row={x.get("name"):x.get("value",x.text or "")[:900] for x in root if re.search("analysis|fetch_stage|settle_stage|business|init_status",x.get("name") or "")}
                if not states or row!=states[-1]["record"]:
                    states.append(dict(at=int(time.time()*1000),record=row))
                    (out/"field-states.json").write_text(json.dumps(states))
            except (subprocess.CalledProcessError,ET.ParseError):pass
            time.sleep(2)
verify_native_log((out/"controlled.log").read_bytes())
