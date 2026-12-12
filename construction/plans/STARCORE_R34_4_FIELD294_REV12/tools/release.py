#!/usr/bin/env python3
"""Audit R34.4 timing evidence. Read-only inputs. Python 3.11+, JDK 21."""
import argparse
import ast
import collections
import hashlib
import io
import json
import re
import subprocess
import tempfile
import zipfile
from pathlib import Path

APP = "app/src/main/java/com/ethk3/novaonepro/AutoFetchService.java"
PIN = {
    APP: "3d9b97fd2fedae1c25b7053230479a9ee02ada0236d051f7e5af26ef1a412056",
    "tools/r33/verify_plan_binding.py": "330e9765427660cc6d61659ba8b346ec364b6923738099bad53a57ed6b984bb7",
    "tools/r344/b01_report_cases.py": "bda30479c1742d72cca3ffa045fed1ef0383b133c498e3dffa1cce561c811edc",
    "tools/r344/b03_scheduler_cases.py": "cc37b5378106cdae93dd692e7fca6b6a1d88c2006ee2e1f104ae3d5139af9f5b",
    "tools/r344/b04_realtime_cases.py": "9f9b1488e646034398b9850bf123ede910e1f57f6169d1382ffd7e9323c0c235",
    "tools/r344/vivo294_report_device.py": "4a6a2edff6291ce7b5413d6b1d49e85f84c441c30fe08ddacd9ea3d239d733b6",
    "app/src/androidTest/java/com/ethk3/novaonepro/R344B04RealtimeNativeTest.java":
        "a4dd20e4b60b666cb21087767e574c5e1bbdf312c7d212486c5f89b41e91308e",
}
def need(test, message):
    if not test:
        raise ValueError(message)


def read294(path):
    raw = path.read_bytes()
    if hashlib.sha256(raw).hexdigest() == "48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264":
        with zipfile.ZipFile(io.BytesIO(raw)) as outer:
            [name] = [n for n in outer.namelist() if n.endswith("/STARCORE_FULL_REPORT.zip")]
            raw = outer.read(name)
    need(hashlib.sha256(raw).hexdigest() == "79f7c3f7ee83bfcecc6f042b9a5db02928db4e9692ea405fe2538c933bf67190",
         "294 report identity")
    with zipfile.ZipFile(io.BytesIO(raw)) as inner:
        data = inner.read("runtime-observation-fetchCadenceR31.txt")
    digest = hashlib.sha256(data).hexdigest()
    need(digest == "5dfcc47996252d63b34472e84d23865fd1949ecfc2585688f57fe94bfc18e22a", "294 cadence")
    record = json.loads(data)
    rows = record["recentRoundClocks"]
    period = record['targetPeriodMs']
    need(record['activeSessions'] == 1 and record['earlyExplicitWakes'] == 0 and period == 1000, "session")
    need(len(rows) == record["wakes"] == 23 and [r["wakeSequence"] for r in rows] == list(range(1,24)), "sequence")
    need({r['sourceCommit'] for r in rows} == {'8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78'}, "release")
    need(len({(r["generation"], r["boot"], r["process"]) for r in rows}) == 1, "clock identity")
    zero = rows[0]["scheduledMono"]
    due = zero
    need(rows[0]['wakeMono'] == zero, "first")
    bins = collections.Counter()
    groups = collections.defaultdict(collections.Counter)
    slots = []
    for i, row in enumerate(rows):
        need(due == row['scheduledMono'] <= row['wakeMono'] <= row['finishedMono'], "due, wake or finish")
        n = (row["wakeMono"] - due) // period
        if i > 0:
            prev = rows[i-1]
            need(prev["finishedMono"] <= row["wakeMono"], "overlap")
            if prev["outcome"] == "HTTP_TOTAL_DEADLINE":
                marks = [(prev['wakeMono'], "wake_to_body"),
                         (prev["httpAttempts"][0]["bodyCompleteMono"], "multi_first_body_to_end")]
                group = "previous_timeout"
            else:
                marks = [(prev[field], label) for field,label in [
                    ("wakeMono","wake_to_body"), ("httpBodyCompleteMono","body_to_decoded"),
                    ("decodedMono","decoded_to_write"), ("writeSubmittedMono","write_to_readback_or_end"),
                    ("readbackMono","readback_to_dispatch"), ("dispatchMono","dispatch_to_return"),
                    ("dispatchReturnedMono","return_to_end")] if field in prev]
                group = "previous_ingested" if prev['outcome'] == "DRAW_INGEST_RETURNED" else "previous_failed"
            marks.append((prev['finishedMono'],'after_finish'))
            need([m[0] for m in marks] == sorted(m[0] for m in marks), "clocks")
            for k in range(n):
                at = due + k * period
                label = next(lbl for start,lbl in reversed(marks) if start <= at)
                bins[label] += 1
                groups[group][label] += 1
                slots.append([prev["wakeSequence"],at-zero,label])
        due += (n + 1) * period
    need(due == record["nextTargetElapsedMs"] and len(slots) == record["missed_tick"] == 126, "slot counts")
    need(record["targetSlots"] == len(rows) + len(slots) == 149, "total")
    need(bins == {"wake_to_body":4,"body_to_decoded":75,"write_to_readback_or_end":26,
                  "dispatch_to_return":4,"multi_first_body_to_end":17}, "slot partition")
    return {"cadence_sha256":digest, "legacy_labels":record["missedByReason"],"starts":bins,
            "by_prior_round_outcome":groups,"previous_wake_seq__relative_ms__phase":slots}


def cadence(code):
    nested = ''.join(code.splitlines(keepends=True)[650:771])
    need(hashlib.sha256(nested.encode()).hexdigest() == '098d73bceb76fa66fe19adfb4489d6afb35a5dc8e32e67d5ea5555f833b68f75',
         "PollCadenceR31")
    # Uncalled dependencies only. beginSession, wake, finishRoundR342, nextDelay and snapshot are unmodified.
    wrapper = """class Probe {
      static class BuildConfig {static final String SOURCE_COMMIT_R26="";}
      static class TimeSourceR811 {static long monoNowMs(){throw new AssertionError();}}
      static class ProcessBootIdentityR906 {static String id(){throw new AssertionError();}}
      static class com {static class ethk3 {static class novaonepro {static class strategyv2 {
        static class IssueTimelineWriterR30 {static String bootId(){throw new AssertionError();}}
      }}}}
    """ + nested + """
      public static void main(String[] args) {
        var p = new PollCadenceR31();
        p.beginSession(100); p.wake(100);
        p.finishRoundR342("","READY",100,0,0,0,0);
        p.nextDelay(200,1000,p.overrunReasonR342(),1);
        p.wake(7100);
        p.finishRoundR342("","READY",50,0,0,4100,0);
        p.nextDelay(11250,1000,p.overrunReasonR342(),1);
        p.wake(11251);
        System.out.println(new java.util.TreeMap<>((java.util.Map<String,Long>)p.snapshot().get("missedByReason")));
      }
    }"""
    with tempfile.TemporaryDirectory() as temp:
        javafile = Path(temp)/"Probe.java"
        javafile.write_text(wrapper)
        result = subprocess.run(["java",str(javafile)],capture_output=True,text=True,timeout=40)
        need(result.returncode == 0,result.stderr)
        answer = result.stdout.strip()
    need(answer == "{PREVIOUS_slotDelay=3, SCHEDULER_DELAY=6}",answer)
    return answer


def functions(code, names, **env):
    nodes = [n for n in ast.parse(code).body if isinstance(n,ast.FunctionDef) and n.name in names]
    need(len(nodes)==len(names), "function names")
    env.update(json=json,re=re)
    exec(compile(ast.Module(body=nodes,type_ignores=[]),'<pinned_296>', 'exec'),env)
    return env


def receipts(code):
    require = functions(code["tools/r33/verify_plan_binding.py"],{"require"})['require']
    verify = functions(code['tools/r344/b01_report_cases.py'],{"verify_native_log"},require=require)['verify_native_log']
    case = functions(code['tools/r344/b03_scheduler_cases.py'],{"require","status","case_readback"})['case_readback']
    reader = functions(code['tools/r344/b04_realtime_cases.py'],{"require","read_native"})['read_native']
    identity = {"sourceCommit":"1"*40,"sourceTree":"2"*40,"apkSha256":"3"*64,"run":"1","batch":"FIELD_294"}
    tag = "activity-stopped"
    bare = b"OK (1 test)\nINSTRUMENTATION_CODE: -1\n"
    def accepted(f):
        try:
            f()
        except ValueError:
            return False
        return True
    results = {"status_only_by_verify":accepted(lambda:verify(bare)),
               "status_only_by_reader":accepted(lambda:reader(bare,tag,identity,verify,case))}
    for name, times in {"overlap":[10500,10600,10700,10800,10900],
                        "no_overlap":[7500,7600,7700,7800,7900],
                        "dispatch_after_hold":[10500,10600,10700,13000,13100],
                        "readback_after_hold":[10500,10600,12700,13000,13100]}.items():
        issues = ["202612060425","202612060426"]
        scope = dict(target=issues[1],databaseIdentity="4"*64,cutoff=1,role="ENGINEERING_SYNTHETIC")
        key = dict(issue=issues[1],generation=1)
        clock = dict(zip(["writeSubmittedMono","commitReturnMono","readbackMono","dispatchMono","dispatchReturnedMono"],times))
        rows = [dict(issue=issue,freezeMono=f,openCommitMono=c,settlementMono=e,freezeEvidence="5"*64,
                     sourceEvidence="6"*64,settledEvidence="7"*64)
                for issue,f,c,e in [(issues[0],2000,3000,4000),(issues[1],5000,times[1],max(13500,times[4]+1))]]
        readback = dict(pid=1,processEpoch="test",notificationPermissionReady=True,activityNeverReopened=True,
                        activityStoppedMono=1000,persistedIssues=rows,projectionDelayMs=2500,projectionDelayFinishedMono=12500,
                        secondCommit=dict(key,writeOutcome="NEW_COMMIT",**clock),
                        secondProjection=dict(key,startedMono=13200,finishedMono=13300,outcome="PROJECTED"),
                        cadence=dict(targetSlots=8,wakes=8,early=0,missed=0),
                        durableRoundCounts=dict(observed=8,newCommits=3,durableReplays=5,recoveredUnknownCommits=0,
                                                withoutDurableReadback=0,failed=0),
                        providerGap=dict(missingIssue="202612060427",receivedIssue="202612060428",lateFreezes=0,
                                         missingDraws=0,canonicalDrawHash="8"*64))
        ctx = dict(identity,case=tag)
        def status(k,payload):
            return ('INSTRUMENTATION_STATUS: '+k+'='+json.dumps(payload)+'\n').encode()
        raw = status("field173Event",dict(ctx,event="CASE_ENTER"))
        for n,issue in enumerate(issues):
            raw += status("r344ActivityVisibility",dict(issue=issue,task="COMPLETED",stoppedMono=1000,
                          sampleMono=4100 if n==0 else 13700,windowFocused=False,activityReopened=False))
        raw += status("field173Readback",dict(ctx,dataScope=scope,readback=readback))
        raw += status("field173Event",dict(ctx,event="CASE_ASSERTIONS_COMPLETE",status="PASS",assertionCount=30)) + bare
        results[name] = accepted(lambda:reader(raw,tag,identity,verify,case))
    need(results==dict(status_only_by_verify=True,status_only_by_reader=False,overlap=True,
                       no_overlap=True,dispatch_after_hold=True,readback_after_hold=False),"readers")
    return results

if __name__ == '__main__':
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--source',type=Path,required=True)
    p.add_argument('--report',type=Path,help='Original phone 294 ZIP or its unmodified inner ZIP')
    opt=p.parse_args()
    files={}
    for name,digest in PIN.items():
        data=(opt.source/name).read_bytes()
        need(hashlib.sha256(data).hexdigest()==digest,name)
        files[name]=data.decode()
    result={"QA12-1_java":cadence(files[APP]),"QA12-2_3_synthetic":receipts(files)}
    if opt.report:
        result["QA12-1_294"]=read294(opt.report)
    print(json.dumps(result,ensure_ascii=False,sort_keys=True,indent=2))
