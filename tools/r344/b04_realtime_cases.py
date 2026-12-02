"""Execute signed B04 Android cases and independently reopen their raw instrumentation evidence."""
from contextlib import contextmanager, nullcontext
from pathlib import Path
from http.server import BaseHTTPRequestHandler, HTTPServer
import ssl
import tempfile
import threading
import base64
import hashlib
import json
import re
import subprocess
import uuid


NATIVE = {
    "activity-stopped": "R344B04RealtimeNativeTest#normalServiceFreezesAndSettlesWhileActivityIsStopped",
    "writer-window": "R344B04RealtimeNativeTest#actualFetchWriterRowsReopenIntoSeparateHoldAndWaitDistributions",
    "source-invalid": "R344B04RealtimeNativeTest#invalidSettlementMustReopenTheSelectedOriginal",
    "business-scope": "R344B04RealtimeNativeTest#heartbeatWithoutBusinessRecordsDoesNotShowProgress",
    "rank-deadline": "R344B04RealtimeNativeTest#expiredOriginalRequestIsRejectedBeforeAdmission",
    "rank-source-hash": "R344B04RealtimeNativeTest#changedSourceHashCannotEnterTheRankingOwner",
    "rank-expired": "R343RealAuthorityInstrumentedTest#r343_034_expired_original_rejects_real",
    "rank-duplicate": "R343UniqueOwnerInstrumentedTest#existingCanonicalRealCannotBeIssuedByASecondGate",
    "rank-certified": "R344B04RealtimeNativeTest#certifiedRankingFreezesThroughOriginalOwner",
    "rank-base": "R344B04RealtimeNativeTest#baseRankingFreezesThroughOriginalOwner",
    "http-round": "R344B04RealtimeNativeTest#readsActualRateLimitAndFallbackThroughSameRound",
    "process-window": "R344B04RealtimeNativeTest#reopensScopedFailureOriginalAndKeepsOtherProcessHistorical",
    "fetch-writer": "R344B04RealtimeNativeTest#fetchWriterReopensOriginalBodyAndRejectsReplacement",
    "current": "R344B04RealtimeNativeTest#currentPreservesOriginalAndSettlesOnce",
    "backlog": "R344B04RealtimeNativeTest#backlogPreservesOriginalAndSettlesOnce",
    "ready": "R344B04RealtimeNativeTest#readyPreservesOriginalAndSettlesOnce",
    "rolling": "strategyv2.R344LiveCacheInstrumentedTest#sourceRevisionAndPITIdentityControlRollingLiveReuse",
}


def native_originals(*cases):
    return tuple("b04-native-" + name + ".log" for name in cases)


# Required filenames are the REV4 originals. Native logs also remain available for independent reopening.
REFS = {
    "R344-018": ("b04-round-clock-positive.json", "b04-round-clock-negative.json", "b04-native.json")
                + native_originals("http-round", "fetch-writer"),
    "R344-019": ("b04-ranked-stage-positive.json", "b04-ranked-stage-negative.json", "b04-native.json")
                + native_originals("rank-certified", "rank-base", "rank-expired", "rank-duplicate", "rank-deadline", "rank-source-hash"),
    "R344-020": ("b04-no-ui-progress-positive.json", "b04-no-ui-progress-negative.json", "b04-native.json")
                + native_originals("business-scope", "activity-stopped"),
    "R344-021": ("b04-process-recovery-originals.json", "b04-native.json") + native_originals("process-window"),
    "R344-022": ("b04-writer-timing-originals.json", "b04-native.json") + native_originals("fetch-writer", "writer-window"),
    "R344-023": ("b04-drain-source-positive.json", "b04-drain-source-negative.json", "b04-native.json")
                + native_originals("current", "backlog", "ready", "source-invalid"),
    "R344-024": ("b04-native.json",) + native_originals("rolling"),
}


def digest(raw):
    return hashlib.sha256(raw).hexdigest()


def require(condition, message):
    if not condition:
        raise ValueError("B04_" + message)


@contextmanager
def loopback_provider(serial):
    """An ephemeral TLS origin on this runner. The test client verifies its certificate and IP."""
    with tempfile.TemporaryDirectory(prefix="r344-local-provider-") as tmp:
        directory = Path(tmp)
        key, cert = directory / "local.key", directory / "local.pem"
        subprocess.run(["openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes", "-days", "1",
                        "-keyout", str(key), "-out", str(cert), "-subj", "/CN=127.0.0.1",
                        "-addext", "subjectAltName=IP:127.0.0.1"], check=True, capture_output=True)
        route = "/r344/" + uuid.uuid4().hex
        statuses = []

        class Provider(BaseHTTPRequestHandler):
            def do_GET(self):
                if self.path != route or len(statuses) >= 2:
                    self.send_error(404)
                    return
                code = 429 if not statuses else 200
                statuses.append(code)
                body = ("controlled-http-" + str(code)).encode()
                self.send_response(code)
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                self.wfile.write(body)

            def log_message(self, *_):
                pass

        with HTTPServer(("127.0.0.1", 0), Provider) as server:
            ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
            ctx.load_cert_chain(cert, key)
            server.socket = ctx.wrap_socket(server.socket, server_side=True)
            thread = threading.Thread(target=server.serve_forever, daemon=True)
            thread.start()
            reverse = ["adb", "-s", serial, "reverse"]
            port = None
            try:
                port = subprocess.check_output(reverse + ["tcp:0", "tcp:" + str(server.server_port)], text=True).strip()
                require(port.isdecimal() and 0 < int(port) <= 65535, "LOCAL_PROVIDER_PORT")
                der = ssl.PEM_cert_to_DER_cert(cert.read_text())
                yield ["-e", "r344FixtureCertificate", base64.b64encode(der).decode(),
                       "-e", "r344FixtureUrl", "https://127.0.0.1:" + port + route]
                require(statuses == [429, 200], "LOCAL_PROVIDER_REQUEST_SEQUENCE")
            finally:
                if port and port.isdecimal():
                    subprocess.run(reverse + ["--remove", "tcp:" + port], check=True, timeout=15)
                server.shutdown()
                thread.join(timeout=5)


@contextmanager
def continuity_provider(serial):
    """A time-driven data source behind an isolated, app-only test proxy."""
    import socketserver
    import time
    from datetime import datetime, timedelta, timezone

    with tempfile.TemporaryDirectory(prefix="r344-background-provider-") as tmp:
        key, cert = (Path(tmp) / name for name in ("local.key", "local.pem"))
        subprocess.run(["openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes", "-days", "1",
                        "-keyout", str(key), "-out", str(cert), "-subj", "/CN=api.duoqu.online",
                        "-addext", "subjectAltName=DNS:api.duoqu.online,DNS:api1.duoqu.online"],
                       check=True, capture_output=True)
        context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        context.load_cert_chain(cert, key)
        token = uuid.uuid4().hex
        window = {}
        reported = set()
        lock = threading.Lock()

        class Handler(socketserver.BaseRequestHandler):
            @staticmethod
            def headers(stream):
                for _ in range(64):
                    header = stream.readline(8192)
                    if header in (b"", b"\r\n", b"\n"):
                        return
                raise ValueError("LOCAL_PROVIDER_REQUEST_BOUNDS")

            def handle(self):
                try:
                    self.request.settimeout(7)
                    with self.request.makefile("rb", buffering=0) as raw:
                        start = raw.readline(8192).split()
                        if len(start) == 4 and start[:2] == [b"R344", token.encode("ascii")]:
                            ordinal, opened = map(int, start[2:])
                            require(1 < ordinal <= 50000000 and
                                    abs(time.time_ns() // 1000000 - opened) < 10000, "PROVIDER_CLOCK")
                            with lock:
                                require(not window, "PROVIDER_WINDOW_ALREADY_SET")
                                window.update(ordinal=ordinal, opened=opened)
                            self.request.sendall(b"OK\n")
                            return
                        if len(start) != 3 or start[0] != b"CONNECT" or start[1] not in (
                                b"api.duoqu.online:443", b"api1.duoqu.online:443"):
                            return
                        self.headers(raw)
                    self.request.sendall(b"HTTP/1.1 200 Connection Established\r\n\r\n")
                    with context.wrap_socket(self.request, server_side=True) as tls:
                        with tls.makefile("rb", buffering=0) as request:
                            first = request.readline(8192)
                            self.headers(request)
                        if not first.startswith(b"GET "):
                            return
                        with lock:
                            if not window:
                                return
                            cursor = min(2, max(0, (time.time_ns()//1000000 - window["opened"])//60000))
                            day, minute = divmod(window["ordinal"] + cursor - 1, 1440)
                            date = datetime(2020, 1, 1, tzinfo=timezone.utc) + timedelta(days=day)
                            issue = date.strftime("%Y%m%d") + f"{minute+1:04}"
                            opened = window["opened"] + 60000*cursor
                            reported.add(issue)
                        body = json.dumps({"lottery_code": "Binance1-PK10", "issue": issue, "openTime": opened,
                                           "openCode": ",".join(str((window["ordinal"]+cursor+i) % 10+1) for i in range(10))}).encode()
                        tls.sendall(b"HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Type: application/json\r\n"
                                    + f"Content-Length: {len(body)}\r\n\r\n".encode() + body)
                except (OSError, ValueError):
                    # Requests can be cancelled when the normal service lease changes.
                    return

        class Server(socketserver.ThreadingTCPServer):
            daemon_threads = True
            allow_reuse_address = True

        with Server(("127.0.0.1", 0), Handler) as server:
            thread = threading.Thread(target=server.serve_forever, daemon=True)
            thread.start()
            reverse = ["adb", "-s", serial, "reverse"]
            port = None
            try:
                port = subprocess.check_output(reverse + ["tcp:0", "tcp:" + str(server.server_address[1])],
                                               text=True).strip()
                require(port.isdecimal() and 0 < int(port) <= 65535, "CONTINUITY_PROVIDER_PORT")
                yield ["-e", "r344ProxyPort", port, "-e", "r344ProviderToken", token,
                       "-e", "r344FixtureCertificate", base64.b64encode(ssl.PEM_cert_to_DER_cert(cert.read_text())).decode()]
                require(window and len(reported) >= 2, "PROVIDER_DID_NOT_SUPPLY_CONSECUTIVE_ISSUES")
            finally:
                if port and port.isdecimal():
                    subprocess.run(reverse + ["--remove", "tcp:" + port], check=True, timeout=15)
                server.shutdown()
                thread.join(timeout=5)


def read_native(raw, case, identity, verify_native_log, case_readback):
    verify_native_log(raw)
    observed = case_readback(raw, case, identity)
    scope = observed["dataScope"]
    result = observed["readback"]
    if case == "rank-expired":
        require(scope["role"] == "SYNTHETIC_SU2_ORIGINAL_AUTHORITY" and scope["target"]
                and scope["databaseIdentity"] and type(scope["cutoff"]) is int and scope["cutoff"] > 0
                and result["injectedBoundary"] == "EXPIRED_CERTIFICATE" and result["action"] != "BET"
                and result["canonicalRealReceipts"] == 0 and result["retainedSyntheticCertificate"],
                "EXPIRED_FROZEN_AUTHORITY")
        return {"scope": scope, "readback": result}
    if case == "process-window":
        require(scope["role"] == "ENGINEERING_PROCESS_OBSERVATION" and scope["databaseIdentity"] is None
                and scope["target"] is None and scope["notApplicableReason"]
                and result["matchingAppEvents"] == 1 and result["foreignScopeEntries"] == 1
                and type(result["pssKiB"]) is int and result["pssKiB"] > 0
                and result["systemExitStatus"] == "BOUNDED_SYSTEM_EXIT_HISTORY"
                and all(re.fullmatch("[0-9a-f]{64}", result[key]) for key in ("indexSha256", "observationSha256")),
                "SCOPED_PROCESS_INDEX")
        return {"scope": scope, "readback": result}
    if case == "http-round":
        require(scope["role"] == "ENGINEERING_SYNTHETIC" and scope["target"] is None
                and scope["databaseIdentity"] and scope["notApplicableReason"]
                and result["httpCodes"] == [429,200] and result["clockMatches"] == 2 and result["attempts"] == 2
                and result["omitted"] == 0 and result["limits"] == 1, "HTTP_DURABLE_CLOCKS")
        return {"scope": scope, "readback": result}
    require(scope["role"] == "ENGINEERING_SYNTHETIC" and scope["target"] and
            type(scope["cutoff"]) is int and scope["cutoff"] > 0 and scope["databaseIdentity"],
            "NATIVE_SCOPE_" + case)
    if case in ("rank-deadline", "rank-source-hash"):
        reason = "F01_TARGET_DEADLINE_EXPIRED" if case == "rank-deadline" else "R36_ORCHESTRATOR_INPUT_INVALID"
        require(result["earliestFailure"] == reason and result["canonicalCount"] == 0, "RANK_REJECTED_" + case)
        if case == "rank-source-hash":
            require(result["originalHash"] != result["changedHash"] and
                    all(re.fullmatch("[0-9a-f]{64}", result[name]) for name in ("originalHash","changedHash")),
                    "RANK_HISTORY_HASH_IDENTITY")
    elif case == "activity-stopped":
        rows = result["persistedIssues"]
        cadence, commit, project = (result[k] for k in ("cadence", "secondCommit", "secondProjection"))
        require(cadence["targetSlots"] == cadence["wakes"] - cadence["early"] + cadence["missed"]
                and result["projectionDelayMs"] >= 2500 and commit["issue"] == project["issue"] == scope["target"]
                and commit["generation"] == project["generation"]
                and commit["writeSubmittedMono"] <= commit["commitReturnMono"] <= commit["readbackMono"]
                <= commit["dispatchMono"] and commit["readbackMono"] < result["projectionDelayFinishedMono"]
                <= project["startedMono"] <= project["finishedMono"], "INDEPENDENT_COMMIT_AND_PROJECTION")
        require(type(result["activityStoppedMono"]) is int and result["activityStoppedMono"] > 0
                and type(result["pid"]) is int and result["pid"] > 0 and result["processEpoch"]
                and len(rows) == 2 and len({row["issue"] for row in rows}) == 2
                and rows[-1]["issue"] == scope["target"]
                and all(result["activityStoppedMono"] <= row["freezeMono"] <= row["openCommitMono"] <= row["settlementMono"]
                        and all(re.fullmatch("[0-9a-f]{64}",row[k]) for k in ("freezeEvidence","sourceEvidence","settledEvidence"))
                        for row in rows), "ACTIVITY_STOPPED_SCOPE")
    elif case == "writer-window":
        require(result["operations"] == 2 and result["holdObservations"] == result["waitObservations"]
                and result["holdObservations"] >= 12
                and isinstance(result["holdP95"], dict) and isinstance(result["waitP95"], dict)
                and re.fullmatch("[0-9a-f]{64}", result["reopenedWindowSha256"]), "ACTUAL_FETCH_WRITER_WINDOWS")
    elif case == "source-invalid":
        require(result["invalidTerminal"] == "INVALID_DRAW_TERMINAL" and result["staleGenerationAttempts"] == 5
                and result["correctedGenerationAttempts"] == 5
                and re.fullmatch("[0-9a-f]{64}", result["originalHash"]), "FENCED_INVALID_INPUT")
    elif case == "business-scope":
        require(result["heartbeatOnly"] == "NO_SCOPED_BUSINESS_RECEIPTS"
                and result["stopped"] == "STOPPED_BY_USER"
                and result["controlledEventCount"] == 1
                and re.fullmatch("[0-9a-f]{64}", result["eventSha256"]), "HEARTBEAT_WITHOUT_BUSINESS")
    elif case == "rank-duplicate":
        require(result["duplicateDecision"] != "BET" and result["duplicateReject"] and result["originalAuthorization"]
                and re.fullmatch("[0-9a-f]{64}", result["ownerCatalogHash"])
                and result["certificateScope"] == "SYNTHETIC_MECHANICS", "DUPLICATE_CANONICAL_OWNER")
    elif case in ("rank-certified", "rank-base"):
        stage = "PREDRAW_SUBSTEP_STABILITY_" + ("CERTIFIED" if case == "rank-certified" else "BASE")
        expected_stages = {stage, "PREDRAW_SUBSTEP_ORDER_1200", "PREDRAW_SUBSTEP_MODEL_INPUT", "PREDRAW_SUBSTEP_CERTIFICATE"}
        require(result["actionCount"] == 1200 and result["activeStage"] == stage and result["rankOne"]
                and 0 < result["commitAt"] <= scope["cutoff"]
                and set(result["elapsedMs"]) == expected_stages
                and all(type(v) is int and v >= 0 for v in result["elapsedMs"].values())
                and all(re.fullmatch("[0-9a-f]{64}", result[k]) for k in ("canonicalHash", "actionSpaceHash")),
                "PREDRAW_RANK_AND_FREEZE")
    elif case == "fetch-writer":
        require(re.fullmatch("[0-9a-f]{64}", result["bodySha256"])
                and re.fullmatch("[0-9a-f]{64}", result["eventSha256"])
                and result["receivedAt"] == scope["cutoff"]
                and result["receipt"] == f'{result["bodySha256"]}|HTTP_PAYLOAD_ACCEPTED|{scope["cutoff"]}',
                "COLD_FETCH_RECEIPT")
    elif case == "rolling":
        require(result["rollingCopiedLeafRows"] == 4997 and type(result["liveComparisonNanos"]) is int
                and result["liveComparisonNanos"] >= 0 and result["datasetHash"] == scope["databaseIdentity"]
                and re.fullmatch("[0-9a-f]{64}", result["datasetHash"]), "ROLLING_OVERLAP")
    else:
        require(result["lane"] == case.upper() and result["missedInputPasses"] == 14
                and result["withdrewAfterSelection"] is (case == "ready")
                and re.fullmatch("[0-9a-f]{64}", result["terminal"])
                and re.fullmatch("[0-9a-f]{64}", result["frozen"]), "DRAIN_" + case)
    return {"scope": scope, "readback": result}


def run_device(serial, build, output):
    from b01_report_cases import instrument_command, verify_native_log
    from b03_scheduler_cases import case_readback, disposable
    disposable(serial)
    require(build["fieldRepair211"]["repairBatch"] == "B04", "CANDIDATE_BATCH")
    identity = {"sourceCommit": build["sourceCommit"], "sourceTree": build["sourceTree"],
                "apkSha256": build["apkSha256"], "run": str(build["ciRun"]), "batch": "B04"}
    cases, failures = {}, {}
    for case, method in NATIVE.items():
        argv = instrument_command(serial, method, "R344-b04-" + uuid.uuid4().hex)
        token = base64.urlsafe_b64encode(json.dumps(dict(identity, case=case)).encode()).decode()
        argv[-1:-1] = ["-e", "field173Context", token]
        log = output / ("b04-native-" + case + ".log")
        try:
            provider = loopback_provider(serial) if case == "http-round" else (
                continuity_provider(serial) if case == "activity-stopped" else nullcontext([]))
            with provider as fixture:
                argv[-1:-1] = fixture
                result = subprocess.run(argv, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=540)
                log.write_bytes(result.stdout)
                result.check_returncode()
            result_fields = read_native(result.stdout, case, identity, verify_native_log, case_readback)
            cases[case] = dict(result_fields, argv=argv, exitCode=result.returncode, sha256=digest(result.stdout))
        except subprocess.TimeoutExpired as error:
            log.write_bytes(error.output or b"")
            failures[case] = {"argv": argv, "timeoutSeconds": error.timeout, "sha256": digest(log.read_bytes())}
        except (OSError, subprocess.CalledProcessError, ValueError, KeyError, RuntimeError) as error:
            failures[case] = {"argv": argv, "error": str(error)}
    (output / "b04-native.json").write_text(json.dumps(dict(identity, cases=cases, failures=failures),
                                                      sort_keys=True, indent=2) + "\n")
    return failures


PROCESS_FAULTS = {
    "kill_freeze": "R36_CANONICAL",
    "kill_settlement": "R36_SETTLEMENT_CORE_R911",
    "draw_conflict": None,
}


def process_fault_readback(case, interrupted, logcat, recovered, verify_native_log):
    marker = ("R30_FAULT_CELL|" + case + "|background|ACTUAL_ANDROID_MECHANICS|NO_HALF_ROWS"
              "|NO_DUPLICATE_SETTLEMENT|NO_FAKE_PUBLISHED_TIME|SYNTHETIC_NOT_NATURAL_OR_PHYSICAL|PASS")
    verify_native_log(recovered)
    require(marker.encode() in recovered, "ORIGINAL_RECOVERY_ASSERTIONS_" + case)
    operation = PROCESS_FAULTS[case]
    if operation:
        signal = (operation + "|202610310241|ACTUAL_OWNER_BEFORE_COMMIT|pid=").encode()
        pids = {int(pid) for pid in re.findall(re.escape(signal) + rb"(\d+)", logcat)}
        require(len(pids) == 1 and b"OK (1 test)" not in interrupted
                and marker.encode() not in interrupted, "ACTUAL_PROCESS_INTERRUPTION_" + case)
        return {"outcome": "REOPENED_AFTER_SIGKILL", "interruptedPid": pids.pop(), "operation": operation}
    require(b"R30_FAULT_RECOVERY|draw_conflict|BLOCKED_AWAITING_VERIFIED_CANONICAL" in recovered,
            "VERIFIED_DRAW_CONFLICT_REJECTION")
    return {"outcome": "BLOCKED_AWAITING_VERIFIED_CANONICAL"}


def run_original_process_faults(serial, build, output):
    from b01_report_cases import instrument_command, verify_native_log
    from b03_scheduler_cases import disposable
    disposable(serial)
    require(build["fieldRepair211"]["repairBatch"] == "B04", "PROCESS_FAULT_BATCH")
    context = {"sourceCommit": build["sourceCommit"], "sourceTree": build["sourceTree"],
               "apkSha256": build["apkSha256"], "run": str(build["ciRun"]), "batch": "B04"}
    cases = {}
    for case, operation in PROCESS_FAULTS.items():
        scope = "R344-b04-fault-" + uuid.uuid4().hex
        files = {}

        def execute(tag, argv, seconds, require_success):
            result = subprocess.run(argv, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=seconds)
            name = "b04-fault-" + case + "-" + tag + ".log"
            (output / name).write_bytes(result.stdout)
            files[tag] = {"original": name, "argv": argv, "exitCode": result.returncode, "sha256": digest(result.stdout)}
            if require_success:
                result.check_returncode()
            return result.stdout

        def instrument(phase):
            command = instrument_command(serial, "R30FaultMatrixTest#faultCell", scope)
            command[-1:-1] = ["-e", "r30Fault", case, "-e", "r30Visibility", "background",
                              "-e", "r30Phase", phase]
            return command

        interrupted = logcat = b""
        if operation:
            # Match only this test's original transaction marker in the disposable log buffer.
            subprocess.run(["adb", "-s", serial, "logcat", "-c"], check=True, timeout=15)
            interrupted = execute("interrupted", instrument("arm"), 300, False)
            logcat = execute("kill-point", ["adb", "-s", serial, "logcat", "-d", "-v", "brief", "-s",
                                                   "R30_FAULT_KILL_POINT:I"], 15, True)
        recovered = execute("readback", instrument("recover" if operation else "run"), 480, True)
        cases[case] = {"files": files, "readback": process_fault_readback(case, interrupted, logcat, recovered, verify_native_log)}
    (output / "b04-process-faults.json").write_text(json.dumps(dict(context, cases=cases), sort_keys=True, indent=2) + "\n")


def verify_original_process_faults(current, get_bytes, apk, run, verify_native_log):
    receipt = json.loads(get_bytes("b04-process-faults.json"))
    require(receipt["sourceCommit"] == current["sourceCommit"] and receipt["sourceTree"] == current["sourceTree"]
            and receipt["apkSha256"] == apk and receipt["run"] == str(run) and receipt["batch"] == "B04"
            and set(receipt["cases"]) == set(PROCESS_FAULTS), "PROCESS_FAULTS_SCOPE")
    for key, operation in PROCESS_FAULTS.items():
        case = receipt["cases"][key]
        expected = {"interrupted", "kill-point", "readback"} if operation else {"readback"}
        require(set(case["files"]) == expected, "PROCESS_FAULT_PATHS_" + key)
        raw = {}
        for tag, row in case["files"].items():
            original = "b04-fault-" + key + "-" + tag + ".log"
            data = get_bytes(original)
            require(row["original"] == original and row["sha256"] == digest(data), "PROCESS_FAULT_LOG_" + key)
            if tag == "kill-point":
                require(row["exitCode"] == 0 and row["argv"][3:] ==
                        ["logcat", "-d", "-v", "brief", "-s", "R30_FAULT_KILL_POINT:I"], "PROCESS_FAULT_MARKER_COMMAND")
            else:
                phase = "arm" if tag == "interrupted" else ("recover" if operation else "run")
                require(row["argv"][-10:-1] == ["-e", "r30Fault", key, "-e", "r30Visibility", "background",
                                                "-e", "r30Phase", phase]
                        and "com.ethk3.novaonepro.R30FaultMatrixTest#faultCell" in row["argv"]
                        and (tag == "interrupted" or row["exitCode"] == 0), "PROCESS_FAULT_TEST_COMMAND")
            raw[tag] = data
        require(case["readback"] == process_fault_readback(key, raw.get("interrupted", b""),
                                                           raw.get("kill-point", b""), raw["readback"], verify_native_log),
                "PROCESS_FAULT_RECOMPUTED_" + key)


def verify_native_cases(current, get_bytes, apk, run, verify_native_log, case_readback):
    receipt = json.loads(get_bytes("b04-native.json"))
    expected = {"sourceCommit": current["sourceCommit"], "sourceTree": current["sourceTree"],
                "apkSha256": apk, "run": str(run), "batch": "B04"}
    require(all(receipt[k] == v for k, v in expected.items()) and not receipt["failures"]
            and set(receipt["cases"]) == set(NATIVE), "NATIVE_COMPLETENESS")
    for case, method in NATIVE.items():
        row = receipt["cases"][case]
        raw = get_bytes("b04-native-" + case + ".log")
        actual = read_native(raw, case, expected, verify_native_log, case_readback)
        require(row["exitCode"] == 0 and row["sha256"] == digest(raw)
                and "com.ethk3.novaonepro." + method in row["argv"]
                and all(row[k] == v for k, v in actual.items()), "NATIVE_ORIGINAL_" + case)


def verify_card_identity(current, get_bytes, apk, run):
    expected = {"sourceCommit": current["sourceCommit"], "sourceTree": current["sourceTree"],
                "apkSha256": apk, "run": str(run), "batch": "B04"}
    for case, files in REFS.items():
        for name in files:
            if name == "b04-native.json" or name.endswith(".log"):
                continue
            receipt = json.loads(get_bytes(name))
            require(receipt.get("caseId") == case and all(receipt.get(key) == value for key, value in expected.items()),
                    "CARD_IDENTITY_" + name)
            originals = receipt["originalHashes"]
            require(isinstance(originals, dict) and bool(originals) and name not in originals and
                    all(re.fullmatch(r"[A-Za-z0-9_.-]+", fn) and digest(get_bytes(fn)) == identity
                        for fn, identity in originals.items()), "CARD_ORIGINALS_CHANGED_" + name)
