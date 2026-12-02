"""Retry one native B04 service case using the archived signed APK and its matching test APK."""
import hashlib
import json
import os
from pathlib import Path
import re
import sqlite3
import subprocess
import sys
import tempfile
import threading
import uuid
import base64
import xml.etree.ElementTree as ET

repo = Path("app-source")
output = Path("b04-live-diagnosis")
output.mkdir()
sys.path[:0] = [str(repo / "tools" / path) for path in ("r342", "r344", "r33")]
from b03_scheduler_cases import disposable
from b04_realtime_cases import continuity_provider
from b01_report_cases import instrument_command

package = "com.starcore.research.r13"
app, = Path("signed").rglob("*.apk")
tests, = Path("instrumentation").rglob("*.apk")
build_file, = Path("signed").rglob("CI_BUILD_RECEIPT.json")
build = json.loads(build_file.read_bytes())
digest = lambda payload: hashlib.sha256(payload).hexdigest()
assert digest(app.read_bytes()) == build["apkSha256"]
assert build["sourceCommit"] == os.environ["R344_PREFLIGHT_SOURCE"]
run = os.environ["R344_PREFLIGHT_RUN"]
assert str(build["ciRun"]) == run and build["fieldRepair211"]["repairBatch"] == "B04"
serial = subprocess.check_output(["adb", "get-serialno"], text=True).strip()
disposable(serial)
adb = ["adb", "-s", serial]
subprocess.run(adb + ["root"], check=True, timeout=20)
subprocess.run(adb + ["wait-for-device"], check=True, timeout=30)
subprocess.run(adb + ["install", app], check=True, timeout=90)
subprocess.run(adb + ["install", "-r", "-t", tests], check=True, timeout=90)
diagnostic_request = json.loads(Path("dispatch/.github/r342-release-request.json").read_bytes())
requested_permission = diagnostic_request.get("preflightGrantNotifications", False)
assert type(requested_permission) is bool
permission = "android.permission.POST_NOTIFICATIONS"
if requested_permission:
    subprocess.run(adb + ["shell", "pm", "grant", package, permission], check=True, timeout=15)
grants = subprocess.check_output(adb + ["shell", "dumpsys", "package", package], text=True, timeout=20)
notifications_granted = re.search(r"(?m)^\s*android\.permission\.POST_NOTIFICATIONS: granted=true(?:\b|,)", grants) is not None
assert not requested_permission or notifications_granted
subprocess.run(adb + ["logcat", "-c"], check=True, timeout=20)
scope = "R344-b04-live-reopen-" + uuid.uuid4().hex
command = instrument_command(serial, "R344B04RealtimeNativeTest#normalServiceFreezesAndSettlesWhileActivityIsStopped", scope)
identity = {"sourceCommit": build["sourceCommit"], "sourceTree": build["sourceTree"],
            "apkSha256": build["apkSha256"], "run": run, "batch": "B04", "case": "activity-stopped"}
token = base64.urlsafe_b64encode(json.dumps(identity).encode()).decode()
controller_error = None
trace_samples = []
trace_stop = threading.Event()

def capture_runtime_threads():
    """Diagnostic only. A sampled run never supplies timing acceptance evidence."""
    relevant = re.compile(r'"(eth_k3_fetch_channel|eth_k3_analysis_channel|starcore[^"\n]{0,50})"')
    app_frame = re.compile(r"\bat ((?:com\.ethk3\.novaonepro|android\.database|android\.os|java\.util\.concurrent)\.[A-Za-z0-9_.$]+)\(")
    for elapsed in (35, 70, 105):
        if trace_stop.wait(35):
            return
        snapshot = {"elapsedSecondsAfterLaunch": elapsed, "threads": {}}
        try:
            owner = subprocess.check_output(adb + ["shell", "pidof", package], text=True, timeout=6).strip()
            if not re.fullmatch(r"[1-9][0-9]{1,8}", owner):
                snapshot["status"] = "FIXTURE_OWNER_UNAVAILABLE"
            else:
                trace = subprocess.run(adb + ["shell", "debuggerd", "-j", owner], capture_output=True,
                                       text=True, timeout=12)
                snapshot["status"] = "READ" if trace.returncode == 0 else "JAVA_TRACE_UNAVAILABLE"
                thread = None
                for line in trace.stdout.splitlines():
                    if line.startswith('"'):
                        found = relevant.match(line)
                        thread = snapshot["threads"].setdefault(found.group(1), []) if found else None
                    if thread is not None and len(thread) < 18:
                        frame = app_frame.search(line)
                        if frame:
                            thread.append(frame.group(1))
        except (subprocess.SubprocessError, OSError):
            snapshot["status"] = "JAVA_TRACE_UNAVAILABLE"
        try:
            tasks = subprocess.check_output(adb + ["shell", "dumpsys", "activity", "activities"],
                                            text=True, timeout=8)
            resumed = next((line for line in tasks.splitlines()
                            if "topResumedActivity=" in line or "mResumedActivity:" in line), "")
            snapshot["topActivity"] = ("STARCORE" if package in resumed else "HOME" if "launcher" in resumed.lower()
                                       else "OTHER" if resumed else "UNAVAILABLE")
        except (subprocess.SubprocessError, OSError):
            snapshot["topActivity"] = "UNAVAILABLE"
        trace_samples.append(snapshot)

with tempfile.TemporaryDirectory(prefix="r344-live-original-") as temporary:
    scratch = Path(temporary)
    before = subprocess.check_output(adb + ["shell", "pm", "path", package], text=True).strip()
    assert re.fullmatch(r"package:/data/app/(?:[A-Za-z0-9_=.~-]+/)+base\.apk", before)
    install = subprocess.check_output(adb + ["shell", "sha256sum", before.removeprefix("package:")],
                                      text=True).split()[0]
    assert install == identity["apkSha256"]
    tracer = threading.Thread(target=capture_runtime_threads, daemon=True)
    try:
        with continuity_provider(serial, output / "controlled-provider.json") as fixture:
            command[-1:-1] = ["-e", "field173Context", token, *fixture]
            tracer.start()
            result = subprocess.run(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=430)
            (output / "native-activity.log").write_bytes(result.stdout)
    except ValueError as failure:
        controller_error = str(failure)
        assert re.fullmatch(r"B04_[A-Z0-9_]+", controller_error)
    finally:
        trace_stop.set()
        if tracer.ident is not None:
            tracer.join(timeout=14)
    assert (output / "native-activity.log").is_file()
    event_log = subprocess.check_output(adb + ["logcat", "-b", "events", "-d", "-v", "threadtime", "-s",
                                               "wm_on_resume_called:I", "wm_on_stop_called:I", "wm_resume_activity:I",
                                               "wm_pause_activity:I", "wm_new_intent:I", "wm_on_start_called:I"],
                                        timeout=25).decode("utf-8", errors="replace")
    visibility = []
    for line in event_log.splitlines():
        if "MainActivity" not in line and "launcher" not in line.lower():
            continue
        event = re.match(r"^(\d{2}-\d{2} \d{2}:\d{2}:\d{2}\.\d{3})\s+\d+\s+\d+\s+[VEWIDF]\s+(wm_[a-z_]+)\s*:", line)
        if event:
            visibility.append({"clock": event.group(1), "event": event.group(2),
                               "activity": "STARCORE" if "MainActivity" in line else "HOME"})
    # The failure or success is now recorded. Stop only this disposable fixture before copying its SQLite files.
    subprocess.run(adb + ["shell", "am", "force-stop", package], check=True, timeout=15)
    data = f"/data/user/0/{package}/no_backup/r30-instrumentation/{scope}/{package}"
    dbname = "binance_k3_nova_one_pro_v57.db"
    for ending in ("", "-wal", "-shm"):
        remote = f"{data}/databases/{dbname}{ending}"
        available = subprocess.run(adb + ["shell", "test", "-f", remote], timeout=10)
        if available.returncode == 0:
            subprocess.run(adb + ["pull", remote, scratch / (dbname + ending)], check=True, timeout=60,
                           stdout=subprocess.DEVNULL)
    app_state, critical, receipt_counts, runtime = {}, [], [], []
    requests, attempts, timeline = [], [], []
    labels = re.compile(r"(?:HTTP|R[0-9]{2,4}|CP[0-9]+|WAIT|DRAW|FETCH|SQLITE|B02|F01|TARGET|PREDRAW|HISTORY|CANONICAL|SETTLEMENT|OWNER|LOCK)_[A-Z0-9_]{2,120}")
    classes = re.compile(r"(?:android|java|com\.ethk3)[A-Za-z0-9_.$]*(?:Exception|Error|R31)")
    def typed(value):
        raw = str(value or "")
        return list(dict.fromkeys(labels.findall(raw) + classes.findall(raw)))[:15]
    cadence = {}
    # RoutedContext routes SQLite into the sandbox directory and SharedPreferences
    # into the platform directory with an isolated name (R30FaultAndroidRunner).
    pref = f"/data/user/0/{package}/shared_prefs/r30-sandbox-{scope}-v20_service_runtime_light.xml"
    pref_xml = subprocess.run(adb + ["exec-out", "cat", pref], capture_output=True, timeout=15)
    cadence_readback = "ORIGINAL_FILE_UNAVAILABLE"
    if pref_xml.returncode == 0 and pref_xml.stdout.lstrip().startswith(b"<"):
        try:
            cadence_readback = "ORIGINAL_CADENCE_KEY_UNAVAILABLE"
            for node in ET.fromstring(pref_xml.stdout).findall("string"):
                if node.get("name") == "r31_fetch_cadence_json" and node.text:
                    cadence = json.loads(node.text)
                    cadence_readback = "READ"
                    break
        except (ET.ParseError, ValueError):
            cadence_readback = "ORIGINAL_FORMAT_UNREADABLE"
    original_rounds = []
    for row in cadence.get("recentRoundClocks", [])[-20:]:
        clocks = {key: value for key, value in row.items()
                  if key.endswith("Mono") and isinstance(value, int)}
        states = {key: row[key] for key in ("target", "issue", "outcome", "writeOutcome", "failureStage")
                  if re.fullmatch(r"[0-9A-Z_]{0,90}", row.get(key, "")) and key in row}
        http = [{"code": attempt.get("httpCode"), "bodyCompleteMono": attempt.get("bodyCompleteMono")}
                for attempt in row.get("httpAttempts", [])[:16]]
        original_rounds.append({**clocks, **states, "http": http})
    if (scratch / dbname).exists():
        with sqlite3.connect(f"file:{scratch/dbname}?mode=ro", uri=True) as db:
            tables = {row[0] for row in db.execute("SELECT name FROM sqlite_master WHERE type='table'")}
            for key, value in db.execute(
                    "SELECT state_key,state_value FROM app_state WHERE state_key IN "
                    "('draw_save_error','r908_current_exact_retry_status','r905_new_draw_settlement_error',"
                    "'cp12_draw_retention_reason','analysis_last_error','r34_last_draw_source_to_commit',"
                    "'last_error','r30_foldback_error','r26_teacher_blocked','analysis_status','analysis_summary',"
                    "'r365_last_analysis_failure','r365_last_claim_code','r365_last_analysis_transition',"
                    "'r947_analysis_window_refresh_error')"):
                app_state[key] = typed(value)
            for domain, code, exception, detail in db.execute(
                    "SELECT domain,error_code,throwable_class,detail FROM v57_critical_error_r815 ORDER BY id DESC LIMIT 100"):
                critical.append({"domain": re.findall(r"[A-Z0-9_]{2,90}", domain)[:2],
                                 "codes": typed(code + "|" + exception + "|" + detail)})
            if "v57_analysis_request_r36" in tables:
                for issue, base, status, count, requested, deadline, started, finished, stage, error, first in db.execute(
                        "SELECT target_issue,base_issue,status,attempts,request_at,deadline_at,started_at,finished_at,"
                        "last_stage,error_code,first_error_code FROM v57_analysis_request_r36 "
                        "ORDER BY target_issue DESC LIMIT 10"):
                    requests.append({"target": issue, "base": base, "status": status, "attempts": count,
                                     "requested": requested, "deadline": deadline, "started": started,
                                     "finished": finished, "stage": stage, "errorCodes": typed(error),
                                     "firstErrorCodes": typed(first)})
            if "v57_attempt_resource_r927" in tables:
                for issue, status, elapsed, reason, stages in db.execute(
                        "SELECT target_issue,status,elapsed_ms,reason,stage_samples "
                        "FROM v57_attempt_resource_r927 ORDER BY started_at DESC LIMIT 12"):
                    attempts.append({"target": issue, "status": status, "elapsedMs": elapsed,
                                     "reasonCodes": typed(reason), "lastStages": re.findall(r"[A-Z][A-Z0-9_]{2,85}", stages)[-20:]})
            if "v57_runtime_event_r926" in tables:
                for issue, event, stage, count in db.execute(
                        "SELECT target_issue,event_type,stage,count(*) FROM v57_runtime_event_r926 "
                        "WHERE event_type IN ('CANONICAL','HISTORY_BOUND','STARTED','REQUESTED','ACCEPTED','FROZEN','SETTLED') "
                        "GROUP BY target_issue,event_type,stage ORDER BY target_issue DESC,MIN(seq) LIMIT 60"):
                    timeline.append([issue, event, stage, count])
            for table in sorted(tables):
                if table.startswith(("sqlite_", "android_")):
                    continue
                if not re.fullmatch("[A-Za-z0-9_]+", table):
                    continue
                cols = {row[1] for row in db.execute(f"PRAGMA table_info({table})")}
                if {"status","http_code","latest_issue","request_id","payload_hash"} <= cols:
                    receipt_counts = [[status, code, issue, n] for status, code, issue, n in db.execute(
                        f"SELECT status,http_code,latest_issue,count(*) FROM {table} "
                        "GROUP BY status,http_code,latest_issue ORDER BY latest_issue DESC LIMIT 30"
                    ) if re.fullmatch("[A-Z0-9_]{1,90}", status) and isinstance(code, (int, type(None)))
                        and (issue is None or re.fullmatch("[0-9]{0,12}", issue))]
                if {"last_error","service_status","target_issue"} <= cols:
                    runtime.extend({"status": str(status)[:48], "error": typed(error), "target": issue}
                                   for status, error, issue in db.execute(
                        f"SELECT service_status,last_error,target_issue FROM {table} LIMIT 8")
                                   if issue is None or re.fullmatch("[0-9]{0,12}", issue))
    logcat = subprocess.check_output(adb + ["logcat", "-d", "-v", "threadtime", "-s",
                                            "AutoFetchService:V", "STARCORE_R30:V", "STARCORE_DB:V",
                                            "SQLiteLog:V", "SQLiteDatabase:V", "AndroidRuntime:E"],
                                     timeout=25).decode("utf-8", errors="replace")
    operations = []
    for line in logcat.splitlines():
        marker = re.match(r"^(\d{2}-\d{2} \d{2}:\d{2}:\d{2}\.\d{3}\s+\d+\s+\d+)\s+[VEWIDF]\s+([A-Za-z0-9_]+)\s*:", line)
        if not marker or not re.search(r"F01_WRITE_FAILED|CP3_DB_BUSY|fold-back", line):
            continue
        operation = re.search(r"operation=([A-Z0-9_]{1,100})\|category=([A-Z0-9_]+)"
                              r"\|phase=([A-Z0-9_]+)\|commitOutcome=([A-Z0-9_]+)", line)
        operations.append({"clockPidTid": marker.group(1), "tag": marker.group(2), "codes": typed(line),
                           "writeResult": list(operation.groups()) if operation else None})
    findings = {"identity": identity, "installedApkSha256": install, "controllerError": controller_error,
                "caseStatus": "PASSED" if b"OK (1 test)" in result.stdout else "NATIVE_CASE_FAILED",
                "originalSha256": digest(result.stdout), "appState": app_state, "criticalPath": critical[:24],
                "fetchReceiptCounts": receipt_counts, "runtime": runtime,
                "logcatCodes": sorted(set(labels.findall(logcat)))[:100],
                "logcatExceptionTypes": sorted(set(classes.findall(logcat)))[:40],
                "logcatWriterOperations": operations[:30], "originalRoundClocks": original_rounds,
                "phaseSummary": cadence.get("recentRoundPhases"), "cadenceReadback": cadence_readback,
                "analysisRequests": requests, "analysisAttempts": attempts, "businessTimeline": timeline,
                "liveJavaThreads": trace_samples, "timingAcceptanceEligible": False,
                "activityEvents": visibility[-40:],
                "notificationPermissionGranted": notifications_granted,
                "measuredScope": "DISPOSABLE_FIXTURE_ONLY",
                "originalController": json.loads((output / "controlled-provider.json").read_bytes())}
    (output / "readback.json").write_text(json.dumps(findings, ensure_ascii=False, sort_keys=True) + "\n")
    print("R344_B04_LIVE_READBACK=" + json.dumps(findings, ensure_ascii=False, sort_keys=True, separators=(",",":")))
