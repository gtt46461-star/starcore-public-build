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
    "rank-after-reveal": "R344B04RealtimeNativeTest#actualDrawBeforeFreezeLeavesNoCanonicalReceipt",
    "rank-deadline": "R344B04RealtimeNativeTest#expiredOriginalRequestIsRejectedBeforeAdmission",
    "rank-source-hash": "R344B04RealtimeNativeTest#changedSourceHashCannotEnterTheRankingOwner",
    "rank-expired": "R343RealAuthorityInstrumentedTest#r343_034_expired_original_rejects_real",
    "rank-duplicate": "R343UniqueOwnerInstrumentedTest#existingCanonicalRealCannotBeIssuedByASecondGate",
    "rank-certified": "R344B04RealtimeNativeTest#certifiedRankingFreezesThroughOriginalOwner",
    "rank-base": "R344B04RealtimeNativeTest#baseRankingFreezesThroughOriginalOwner",
    "http-round": "R344B04RealtimeNativeTest#readsActualRateLimitAndFallbackThroughSameRound",
    "process-window": "R344B04RealtimeNativeTest#reopensScopedFailureOriginalAndKeepsOtherProcessHistorical",
    "fetch-writer": "R344B04RealtimeNativeTest#fetchWriterReopensOriginalBodyAndRejectsReplacement",
    "fetch-fences": "R344B04RealtimeNativeTest#fetchAdmissionRollsBackAndReplaysOnlyTheFailedSideEffect",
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
                + native_originals("http-round", "fetch-writer", "fetch-fences", "rank-after-reveal"),
    "R344-019": ("b04-ranked-stage-positive.json", "b04-ranked-stage-negative.json", "b04-native.json")
                + native_originals("rank-certified", "rank-base", "rank-expired", "rank-duplicate", "rank-deadline", "rank-source-hash", "rank-after-reveal"),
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
def radios_off(serial):
    """Use only the disposable Android owner and restore its original radio state."""
    from time import monotonic, sleep
    from b03_scheduler_cases import disposable
    disposable(serial)
    adb = ["adb", "-s", serial]
    initial = {}
    try:
        for parameter, setter in (("wifi_on", "wifi"), ("mobile_data", "data")):
            value = subprocess.check_output(adb + ["shell", "settings", "get", "global", parameter],
                                            timeout=15).strip()
            require(value in (b"0", b"1"), "DISPOSABLE_RADIO_SETTING_SCOPE")
            initial[setter] = value
            if value == b"1":
                subprocess.run(adb + ["shell", "svc", setter, "disable"], check=True, timeout=15)
        due = monotonic() + 30
        while subprocess.check_output(adb + ["shell", "ip", "route", "show"], timeout=15).strip():
            require(monotonic() < due, "DISPOSABLE_NETWORK_STILL_ROUTABLE")
            sleep(1)
        yield []
    finally:
        for setting, value in initial.items():
            if value == b"1":
                subprocess.run(adb + ["shell", "svc", setting, "enable"], check=True, timeout=15)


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


def provider_window_r35(ordinal, opened, now):
    # The StageClock calendar starts with 00:01:03 UTC, not midnight.
    return (1 < ordinal <= 50000000 and opened == 1577836803000 + ordinal * 60000
            and 0 < opened-now <= 120000)


def provider_slot_r35(first_open, now):
    # The newest issued draw may precede the base while the service starts.
    # Refuse a host clock regression instead of serving an unreleased row.
    slot = min(4, (now-first_open)//60000)
    require(slot >= -2, "PROVIDER_BEFORE_SEED")
    return 2 if slot == 3 else slot


def synchronized_slot_r35(first_open, host_ms, device_ms, previous):
    """The isolated provider can release only a draw already due on both clocks."""
    result = provider_slot_r35(first_open, min(host_ms, device_ms))
    require(result >= previous, "PROVIDER_CLOCK_REGRESSION")
    return result


def _device_second_r35(serial):
    # Every opening is UTC hh:mm:03. Whole seconds round down safely.
    try:
        value = subprocess.check_output(["adb", "-s", serial, "shell", "date", "+%s"],
                                        timeout=3, text=True).strip()
    except subprocess.SubprocessError as error:
        raise ValueError("B04_PROVIDER_DEVICE_CLOCK_UNAVAILABLE") from error
    require(re.fullmatch("[0-9]{10}", value), "PROVIDER_DEVICE_CLOCK_UNAVAILABLE")
    return int(value)*1000


def history_seed_r35(base, opened, now):
    """Supply issued rows through P-2 once, using the scheduled UTC calendar."""
    from datetime import datetime, timedelta, timezone
    require(provider_window_r35(base, opened, now) and provider_slot_r35(opened, now) == -2
            and base > 241, "SEED_OUTSIDE_ISSUED_WINDOW")
    rows = []
    for ordinal in range(base - 241, base - 1):
        day, minute = divmod(ordinal - 1, 1440)
        date = datetime(2020, 1, 1, tzinfo=timezone.utc) + timedelta(days=day)
        due = 1577836803000 + ordinal * 60000
        require(due <= now, "SEED_IN_FUTURE")
        rows.append({"betNo": date.strftime("%Y%m%d") + f"{minute + 1:04}", "openTime": due,
                     "openNumber": ",".join(str((ordinal+i) % 10+1) for i in range(10))})
    return rows


def running_slot_r35(opened, host_ms, device_ms, previous):
    # The four-reveal B04 test intentionally skips an issue. The separate
    # extended run follows the whole calendar, including day boundaries.
    slot = (min(host_ms, device_ms) - opened) // 60000
    require(slot >= -2 and slot >= previous, "PROVIDER_CLOCK_REGRESSION")
    return slot


def running_rows_r35(first, current, request):
    """Only the public limit/date determines how much issued history to return."""
    import re
    from datetime import date, timedelta
    require(1 <= first <= current <= 50000000, "PROVIDER_RANGE")
    limit = re.findall(rb'[?&]limit=([0-9]{1,3})(?=[& ])', request)
    day = re.findall(rb'[?&]date=([0-9]{4}-[0-9]{2}-[0-9]{2})(?=[& ])', request)
    require(len(limit) + len(day) == 1, "PROVIDER_QUERY")
    start, end = first, current
    epoch = date(2020, 1, 1)
    if limit:
        n = int(limit[0])
        require(1 <= n <= 100, "PROVIDER_REQUEST_SIZE")
        start = max(start, current - n + 1)
    else:
        requested = (date.fromisoformat(day[0].decode('ascii')) - epoch).days * 1440
        start, end = max(start, requested + 1), min(end, requested + 1440)
    result = []
    for tick in range(start, end + 1):
        offset, minute = divmod(tick - 1, 1440)
        stamp = (epoch + timedelta(days=offset)).strftime('%Y%m%d') + f'{minute+1:04}'
        result.append(dict(betNo=stamp, openTime=1577836803000 + tick*60000,
                           openNumber=','.join(str((tick+i) % 10 + 1) for i in range(10))))
    return result


@contextmanager
def continuity_provider(serial, original, *, scheduled=False, bound_history=False, sustained=False):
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
        require(not bound_history or scheduled, "HISTORY_REQUIRES_SCHEDULE")
        require(not sustained or bound_history, "SUSTAINED_REQUIRES_BOUND_HISTORY")
        window = {}
        observations = {"connects": 0, "tlsRequests": 0, "responseIssues": {}, "tlsErrors": 0}
        lock = threading.Lock()
        if sustained:
            observations['served'] = []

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
                        if len(start) == 4 and start[:2] == [(b"R35" if scheduled else b"R344"), token.encode("ascii")]:
                            ordinal, opened = map(int, start[2:])
                            now = time.time_ns() // 1000000
                            if scheduled:
                                require(provider_window_r35(ordinal, opened, now), "PROVIDER_CALENDAR")
                            else:
                                require(1 < ordinal <= 50000000 and abs(now - opened) < 10000, "PROVIDER_CLOCK")
                            with lock:
                                require(not window, "PROVIDER_WINDOW_ALREADY_SET")
                                window.update(ordinal=ordinal, opened=opened)
                            self.request.sendall(b"OK\n")
                            return
                        if len(start) != 3 or start[0] != b"CONNECT" or start[1] not in (
                                b"api.duoqu.online:443", b"api1.duoqu.online:443"):
                            return
                        with lock:
                            observations["connects"] += 1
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
                            observations["tlsRequests"] += 1
                            ordinal, first_open = window["ordinal"], window["opened"]
                            now = time.time_ns()//1000000
                            if scheduled:
                                cursor = (running_slot_r35(first_open, now, now, -2)
                                          if sustained else provider_slot_r35(first_open, now))
                                if bound_history:
                                    previous = window.get("issued")
                                    # Only query the device when the head may advance. The
                                    # original application timestamps and deadlines are untouched.
                                    if previous is None or cursor != previous:
                                        mobile = _device_second_r35(serial)
                                        align = running_slot_r35 if sustained else synchronized_slot_r35
                                        cursor = align(first_open, now, mobile, -2 if previous is None else previous)
                                        if sustained:
                                            window['confirmed'] = mobile
                                        if cursor == previous:
                                            observations["clockHolds"] = observations.get("clockHolds", 0) + 1
                                        window["issued"] = cursor
                            else:
                                slot = min(4, max(0, (now - first_open)//60000))
                                cursor = 2 if slot == 3 else slot
                            day, minute = divmod(ordinal + cursor - 1, 1440)
                            date = datetime(2020, 1, 1, tzinfo=timezone.utc) + timedelta(days=day)
                            issue = date.strftime("%Y%m%d") + f"{minute+1:04}"
                            opened = first_open + 60000*cursor
                            if bound_history and observations["tlsRequests"] == 1:
                                data = history_seed_r35(ordinal, first_open, now)
                                observations["seedRows"] = len(data)
                            elif sustained:
                                data = running_rows_r35(ordinal-241, ordinal+cursor, first)
                            else:
                                data = [{"betNo": issue, "openTime": opened,
                                         "openNumber": ",".join(str((ordinal+cursor+i) % 10+1) for i in range(10))}]
                            if sustained:
                                confirmed = window['confirmed']
                                require(not data or data[-1]['openTime'] <= min(now, confirmed), "EARLY_RESPONSE")
                        body = json.dumps({"info": "success", "gameCode": "Binance1-PK10", "data": data}).encode()
                        tls.sendall(b"HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Type: application/json\r\n"
                                    + f"Content-Length: {len(body)}\r\n\r\n".encode() + body)
                        with lock:
                            if sustained:
                                # Remember actual response identity, never the URL or application key.
                                issue = data[-1]['betNo'] if data else ''
                                observations['served'].append([now, time.time_ns()//1000000, confirmed,
                                                                issue, len(data), hashlib.sha256(body).hexdigest()])
                            if issue:
                                issues = observations["responseIssues"]
                                issues[issue] = issues.get(issue, 0) + 1
                except (OSError, ValueError):
                    # Requests can be cancelled when the normal service lease changes.
                    with lock:
                        observations["tlsErrors"] += 1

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
                require(window and len(observations["responseIssues"]) >= 2, "PROVIDER_DID_NOT_SUPPLY_CONSECUTIVE_ISSUES")
            finally:
                if port and port.isdecimal():
                    subprocess.run(reverse + ["--remove", "tcp:" + port], check=True, timeout=15)
                server.shutdown()
                thread.join(timeout=5)
                with lock:
                    original.write_text(json.dumps(dict(observations, configured=bool(window)), sort_keys=True) + "\n")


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
    if case == "rank-after-reveal":
        require(any(reason in result["earliestFailure"] for reason in ("TARGET_ALREADY_DRAWN","TARGET_OPENED"))
                and result["canonicalCount"]==0 and re.fullmatch("[0-9a-f]{64}",result["drawHash"]),
                "RANK_AT_ACTUAL_REVEAL_BOUNDARY")
    elif case in ("rank-deadline", "rank-source-hash"):
        reason = "F01_TARGET_DEADLINE_EXPIRED" if case == "rank-deadline" else "R815_DISPATCH_REQUEST_INVALID"
        require(result["earliestFailure"] == reason and result["canonicalCount"] == 0, "RANK_REJECTED_" + case)
        if case == "rank-source-hash":
            require(result["originalHash"] != result["changedHash"] and
                    all(re.fullmatch("[0-9a-f]{64}", result[name]) for name in ("originalHash","changedHash")),
                    "RANK_HISTORY_HASH_IDENTITY")
    elif case == "activity-stopped":
        rows = result["persistedIssues"]
        visibility_prefix = b"INSTRUMENTATION_STATUS: r344ActivityVisibility="
        visibility = [json.loads(line[len(visibility_prefix):]) for line in raw.splitlines()
                      if line.startswith(visibility_prefix)]
        require([row["issue"] for row in visibility] == [row["issue"] for row in rows]
                and all(row["task"] == "COMPLETED" and row["stoppedMono"] == result["activityStoppedMono"]
                        and row["sampleMono"] >= row["stoppedMono"]
                        and row["windowFocused"] is False and row["activityReopened"] is False
                        for row in visibility), "ORIGINAL_ACTIVITY_VISIBILITY")
        gap = result["providerGap"]
        counts = result["durableRoundCounts"]
        cadence, commit, project = (result[k] for k in ("cadence", "secondCommit", "secondProjection"))
        require(cadence["targetSlots"] == cadence["wakes"] - cadence["early"] + cadence["missed"]
                and result["projectionDelayMs"] >= 2500 and commit["issue"] == project["issue"] == scope["target"]
                and commit["generation"] == project["generation"]
                and commit["writeSubmittedMono"] <= commit["commitReturnMono"] <= commit["readbackMono"]
                <= commit["dispatchMono"] and commit["readbackMono"] < result["projectionDelayFinishedMono"]
                <= project["startedMono"] <= project["finishedMono"], "INDEPENDENT_COMMIT_AND_PROJECTION")
        require(result["notificationPermissionReady"] is True and result["activityNeverReopened"] is True
                and type(result["activityStoppedMono"]) is int and result["activityStoppedMono"] > 0
                and type(result["pid"]) is int and result["pid"] > 0 and result["processEpoch"]
                and len(rows) == 2 and len({row["issue"] for row in rows}) == 2
                and counts["observed"] == sum(counts[k] for k in ("newCommits","durableReplays",
                                                                 "recoveredUnknownCommits","withoutDurableReadback"))
                and counts["newCommits"] >= 2 and counts["durableReplays"] > 0 and counts["failed"] <= counts["observed"]
                and rows[-1]["issue"] == scope["target"] and scope["target"] < gap["missingIssue"] < gap["receivedIssue"]
                and re.fullmatch("[0-9a-f]{64}", gap["canonicalDrawHash"])
                and gap["lateFreezes"] == 0 and gap["missingDraws"] == 0
                and all(result["activityStoppedMono"] <= row["freezeMono"] <= row["openCommitMono"] <= row["settlementMono"]
                        and all(re.fullmatch("[0-9a-f]{64}",row[k]) for k in ("freezeEvidence","sourceEvidence","settledEvidence"))
                        for row in rows), "ACTIVITY_STOPPED_SCOPE")
    elif case == "writer-window":
        require(result["operations"] == 2 and result["holdObservations"] == result["waitObservations"]
                and result["holdObservations"] >= 12
                and isinstance(result["holdP95"], dict) and isinstance(result["waitP95"], dict)
                and re.fullmatch("[0-9a-f]{64}", result["reopenedWindowSha256"]), "ACTUAL_FETCH_WRITER_WINDOWS")
        require(result["runtimeBaseDdlDedicatedSameFile"] is True
                and result["runtimeBaseDdlMissingTurnRejected"] is True, "RUNTIME_BASE_DDL_OWNERSHIP")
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
    elif case == "fetch-fences":
        require(re.fullmatch("[0-9a-f]{64}", result["originalDrawHash"])
                and result["insertRefusedBeforeReadback"] is True and result["durableAfterFailure"]=="NEW_COMMIT"
                and result["replayed"]=="DURABLE_REPLAY" and result["olderGeneration"]=="GENERATION_INVALID_BEFORE_WRITE"
                and result["stoppedReadbacks"]==0 and result["sideEffectCalls"]==1, "ACTUAL_FETCH_FAILURE_FENCES")
    elif case == "rolling":
        require(result["rollingCopiedLeafRows"] == 9995 and type(result["liveComparisonNanos"]) is int
                and result["liveComparisonNanos"] >= 0 and result["datasetHash"] == scope["databaseIdentity"]
                and result["measuredOutputValues"] == 100020 and result["rollingLeafReadNanos"] > 0
                and result["fullLeafReadNanos"] > 0 and result["sampledHeapPoints"] == 4
                and 0 < result["maxSampledHeapBytes"] <= result["processHeapLimitBytes"]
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
    from ci_candidate_tests import PACKAGE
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
            if case == "http-round":
                provider = loopback_provider(serial)
            elif case == "activity-stopped":
                subprocess.run(["adb", "-s", serial, "shell", "pm", "grant", PACKAGE,
                                "android.permission.POST_NOTIFICATIONS"], check=True, timeout=20)
                provider = continuity_provider(serial, output / "b04-continuity-provider.json")
            elif case == "fetch-fences":
                provider = radios_off(serial)
            else:
                provider = nullcontext([])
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

DRAW_CONFLICT_MARKER = "R30_FAULT_RECOVERY|draw_conflict|BLOCKED_AWAITING_VERIFIED_CANONICAL|NO_AUTOMATIC_UNBLOCK"
DRAW_CONFLICT_LOGCAT = ["logcat", "-d", "-v", "brief", "--regex=BLOCKED_AWAITING_VERIFIED_CANONICAL",
                        "-s", "System.out:I"]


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
    require(DRAW_CONFLICT_MARKER.encode() in logcat, "VERIFIED_DRAW_CONFLICT_REJECTION")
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

        subprocess.run(["adb", "-s", serial, "logcat", "-c"], check=True, timeout=15)
        interrupted = logcat = b""
        if operation:
            # Match only this test's original transaction marker in the disposable log buffer.
            interrupted = execute("interrupted", instrument("arm"), 300, False)
            logcat = execute("kill-point", ["adb", "-s", serial, "logcat", "-d", "-v", "brief", "-s",
                                                   "R30_FAULT_KILL_POINT:I"], 15, True)
        recovered = execute("readback", instrument("recover" if operation else "run"), 480, True)
        if not operation:
            logcat = execute("draw-conflict", ["adb", "-s", serial, *DRAW_CONFLICT_LOGCAT], 15, True)
        cases[case] = {"files": files, "readback": process_fault_readback(case, interrupted, logcat, recovered, verify_native_log)}
    (output / "b04-process-faults.json").write_text(json.dumps(dict(context, cases=cases), sort_keys=True, indent=2) + "\n")


def verify_original_process_faults(current, get_bytes, apk, run, verify_native_log):
    receipt = json.loads(get_bytes("b04-process-faults.json"))
    require(receipt["sourceCommit"] == current["sourceCommit"] and receipt["sourceTree"] == current["sourceTree"]
            and receipt["apkSha256"] == apk and receipt["run"] == str(run) and receipt["batch"] == "B04"
            and set(receipt["cases"]) == set(PROCESS_FAULTS), "PROCESS_FAULTS_SCOPE")
    for key, operation in PROCESS_FAULTS.items():
        case = receipt["cases"][key]
        expected = {"interrupted", "kill-point", "readback"} if operation else {"readback", "draw-conflict"}
        require(set(case["files"]) == expected, "PROCESS_FAULT_PATHS_" + key)
        raw = {}
        for tag, row in case["files"].items():
            original = "b04-fault-" + key + "-" + tag + ".log"
            data = get_bytes(original)
            require(row["original"] == original and row["sha256"] == digest(data), "PROCESS_FAULT_LOG_" + key)
            if tag == "kill-point":
                require(row["exitCode"] == 0 and row["argv"][3:] ==
                        ["logcat", "-d", "-v", "brief", "-s", "R30_FAULT_KILL_POINT:I"], "PROCESS_FAULT_MARKER_COMMAND")
            elif tag == "draw-conflict":
                require(row["exitCode"] == 0 and row["argv"][3:] == DRAW_CONFLICT_LOGCAT,
                        "DRAW_CONFLICT_LOGCAT_COMMAND")
            else:
                phase = "arm" if tag == "interrupted" else ("recover" if operation else "run")
                require(row["argv"][-10:-1] == ["-e", "r30Fault", key, "-e", "r30Visibility", "background",
                                                "-e", "r30Phase", phase]
                        and "com.ethk3.novaonepro.R30FaultMatrixTest#faultCell" in row["argv"]
                        and (tag == "interrupted" or row["exitCode"] == 0), "PROCESS_FAULT_TEST_COMMAND")
            raw[tag] = data
        require(case["readback"] == process_fault_readback(key, raw.get("interrupted", b""),
                                                           raw["kill-point" if operation else "draw-conflict"],
                                                           raw["readback"], verify_native_log),
                "PROCESS_FAULT_RECOMPUTED_" + key)


def service_death_readback(warm_trace, cold_trace, home, verify_native_log):
    require(b"OK (1 test)" not in warm_trace and b"com.starcore.research.r13" not in home,
            "SERVICE_DEATH_LEFT_ACTIVITY_VISIBLE")
    verify_native_log(cold_trace)
    prefix = b"r344ServiceDeathReadback="
    rows = [json.loads(line.partition(prefix)[2]) for line in cold_trace.splitlines() if prefix in line]
    require(len(rows) == 1 and rows[0]["event"] == "COLD_OWNER_COMMITTED_ORIGINAL", "SERVICE_OWNER_RECOVERY_READBACK")
    return rows[0]


def run_service_process_recovery(serial, build, output):
    from b01_report_cases import instrument_command, verify_native_log
    from b03_scheduler_cases import disposable
    disposable(serial)
    require(build["fieldRepair211"]["repairBatch"] == "B04", "SERVICE_RECOVERY_BATCH")
    adb = ["adb", "-s", serial]
    originals = {}

    def execute(name, args, timeout, *, success=True):
        result = subprocess.run(adb + args, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=timeout)
        filename = "b04-service-recovery-" + name + ".log"
        (output / filename).write_bytes(result.stdout)
        originals[name] = {"file":filename,"sha256":digest(result.stdout),"exitCode":result.returncode,
                           "argv":adb+args}
        if success:
            result.check_returncode()
        return result.stdout

    def foreground(raw):
        return b"\n".join(line for line in raw.splitlines() if b"topResumedActivity" in line or b"mResumedActivity" in line)

    with radios_off(serial):
        scope = "R344-b04-service-death-" + uuid.uuid4().hex
        probe = uuid.uuid4().hex
        def instrument(method, extra=()):
            argv = instrument_command(serial, "R344B04RealtimeNativeTest#" + method, scope, real=True)
            argv[-1:-1] = ["-e","field173CoverProbe",probe,*extra]
            return argv[len(adb):]

        subprocess.run(adb+["logcat","-c"],check=True,timeout=15)
        warm_trace = execute("interrupted", instrument("realServiceDiesAfterTheDrawAndBeforeBackgroundSettlement"),
                             360, success=False)
        logs = execute("signal", ["logcat","-d","-v","brief","-s","R344_SERVICE_DEATH:I"],15)
        prefix = b'{"event":"WARM_COMMITTED_BEFORE_SIGKILL"'
        matches = [json.loads(line[line.index(prefix):]) for line in logs.splitlines() if prefix in line]
        require(len(matches) == 1, "WARM_SERVICE_KILL_MARKER")
        warm = matches[0]
        require(type(warm["pid"]) is int and warm["pid"]>0 and warm["sourceCommit"]==build["sourceCommit"],
                "WARM_SERVICE_KILL_SCOPE")
        before = execute("home-before", ["shell","dumpsys","activity","activities"],15)
        cold_trace = execute("resumed", instrument("recoveredServiceClosesTheOriginalWithNoActivityRestart",(
            "-e","r344InterruptedPid",str(warm["pid"]),"-e","r344InterruptedEpoch",warm["processEpoch"],
            "-e","r344OriginalFreeze",warm["freezeHash"],"-e","r344OriginalDatabase",warm["databaseIdentity"])),180)
        after = execute("home-after", ["shell","dumpsys","activity","activities"],15)
        home = foreground(before) + b"\n" + foreground(after)
        require(foreground(before) and foreground(after), "HOME_STATE_UNAVAILABLE")
        cold = service_death_readback(warm_trace,cold_trace,home,verify_native_log)
        require(cold["pid"] != warm["pid"] and cold["processEpoch"] != warm["processEpoch"]
                and cold["elapsedMs"] > warm["elapsedMs"]
                and all(cold[k]==warm[k] for k in ("sourceCommit","issue","databaseIdentity","freezeHash"))
                and re.fullmatch("[0-9a-f]{64}",cold["settlementHash"]), "SERVICE_PID_EPOCH_AND_FREEZE")
        record = {"sourceCommit":build["sourceCommit"],"sourceTree":build["sourceTree"],
                  "apkSha256":build["apkSha256"],"run":str(build["ciRun"]),"batch":"B04",
                  "scope":"DISPOSABLE_ANDROID_ACTUAL_SERVICE_OWNER_RECOVERY","warm":warm,"cold":cold,
                  "originals":originals}
        (output/"b04-service-process-recovery.json").write_text(json.dumps(record,sort_keys=True,indent=2)+"\n")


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


def verify_service_recovery(current, get_bytes, apk, run, verify_native_log):
    report = json.loads(get_bytes("b04-service-process-recovery.json"))
    context = {"sourceCommit":current["sourceCommit"], "sourceTree":current["sourceTree"],
               "apkSha256":apk,"run":str(run),"batch":"B04"}
    require(all(report.get(key)==value for key,value in context.items())
            and report["scope"]=="DISPOSABLE_ANDROID_ACTUAL_SERVICE_OWNER_RECOVERY", "SERVICE_RECOVERY_BINDING")
    raws = {}
    for tag, fields in report["originals"].items():
        name = "b04-service-recovery-" + tag + ".log"
        raw = get_bytes(name)
        require(fields["file"]==name and digest(raw)==fields["sha256"]
                and (tag=="interrupted" or fields["exitCode"]==0), "SERVICE_RECOVERY_ORIGINAL_" + tag)
        raws[tag] = raw
    require(set(raws)=={"interrupted","signal","home-before","resumed","home-after"}, "SERVICE_RECOVERY_ORIGINALS")
    scopes = [
        b"\n".join(line for line in raws[tag].splitlines() if b"topResumedActivity" in line or b"mResumedActivity" in line)
        for tag in ("home-before", "home-after")
    ]
    require(all(scopes), "SERVICE_RECOVERY_HOME_READBACK")
    warm = report["warm"]
    prefix = b'{"event":"WARM_COMMITTED_BEFORE_SIGKILL"'
    signal = [json.loads(line[line.index(prefix):]) for line in raws["signal"].splitlines() if prefix in line]
    require(signal == [warm] and warm["sourceCommit"]==context["sourceCommit"], "SERVICE_RECOVERY_WARM_PROJECT")
    cold = service_death_readback(raws["interrupted"], raws["resumed"], b"\n".join(scopes), verify_native_log)
    require(cold == report["cold"] and cold["pid"]!=warm["pid"] and cold["processEpoch"]!=warm["processEpoch"]
            and cold["elapsedMs"]>warm["elapsedMs"]
            and all(cold[k]==warm[k] for k in ("sourceCommit","issue","databaseIdentity","freezeHash"))
            and all(re.fullmatch("[0-9a-f]{64}", value) for value in (warm["freezeHash"],cold["settlementHash"])),
            "SERVICE_RECOVERY_COLD_PROJECT")
    return {"warm":warm,"cold":cold}


def writer_window_distribution(result):
    expected_bounds = [0,1,2,5,10,20,50,100,200,500,1000,2000,5000,10000,30000,None]
    counters = {"holdCounts":[0]*16, "waitCounts":[0]*16}
    scope = result["writerScope"]
    window = result["writerWindows"]
    ops = {"R925_FETCH_COMPLETE", "R925_FETCH_PAYLOAD"}
    require(len(window)==2 and {row["operation"] for row in window}==ops
            and scope["observationState"]=="OBSERVED_AS_OF_SNAPSHOT_INTERVAL", "WRITER_WINDOW_NATIVE_ORIGINALS")
    count = 0
    for row in window:
        h = json.loads(row["histogram_json"])
        require(row["critical"]==1 and row["count"]>=6 and h["processSession"]==row["process_session"]
                and h["upperInclusiveMs"]==expected_bounds
                and all(h["scopeR344"][k]==scope[k] for k in ("releaseId","sourceCommit","processEpoch","bootId","databaseIdentity"))
                and 0 < h["firstObservationMono"] <= h["lastObservationMono"] <= scope["snapshotPinEarliestMonoMs"],
                "WRITER_MEASURED_SCOPE")
        count += row["count"]
        for key,bins in counters.items():
            values = h[key]
            require(len(values)==16 and all(type(v)==int and v>=0 for v in values) and sum(values)==row["count"],
                    "WRITER_HISTOGRAM_COUNTS")
            for i,v in enumerate(values):
                bins[i] += v
    output = {}
    for key,bins in counters.items():
        threshold = count-count//20
        total = 0
        for i,n in enumerate(bins):
            total += n
            if total>=threshold:
                output[key] = {"lowerExclusive":-1 if i==0 else expected_bounds[i-1], "upperInclusive":expected_bounds[i]}
                break
    require(count==result["holdObservations"]==result["waitObservations"]
            and output=={"holdCounts":result["holdP95"], "waitCounts":result["waitP95"]}, "WRITER_RECOMPUTED_P95")
    return {"operations":sorted(ops),"measured":count,"holdP95":output["holdCounts"],"waitP95":output["waitCounts"]}


def project_formal_originals(current, get, apk, run, verify_native_log):
    """Deterministically build review members from measured and independently parsed originals."""
    raw = lambda name: json.loads(get(name))
    from xml.etree import ElementTree
    controls = ElementTree.fromstring(get("b04-realtime-junit.xml"))
    required = {
        "actualOpportunityTimingKeepsBothThresholdEdgesAndMissingSource",
        "cancelledOriginalLeaseClosesItsRankSpanBeforeModelWork",
    }
    require(all(int(controls.get(k,-1)) == 0 for k in ("failures","errors","skipped"))
            and required <= {row.get("name") for row in controls.findall("testcase")}, "REALTIME_JUNIT_ORIGINALS")
    native = raw("b04-native.json")
    truth = {key:row["readback"] for key,row in native["cases"].items()}
    faults = raw("b04-process-faults.json")["cases"]
    service = verify_service_recovery(current,get,apk,run,verify_native_log)
    members = {}

    def add(case, suffix, original_set, value):
        members["b04-" + suffix + ".json"] = {
            "caseId": case, "sourceCommit":current["sourceCommit"],"sourceTree":current["sourceTree"],
            "apkSha256":apk,"run":str(run),"batch":"B04",
            "originalHashes":{name:digest(get(name)) for name in sorted(set(original_set))},
            "observed":value,
        }

    provider = raw("b04-continuity-provider.json")
    service_issues = {row["issue"] for row in truth["activity-stopped"]["persistedIssues"]}
    gap = truth["activity-stopped"]["providerGap"]
    require(provider["configured"] and (service_issues | {gap["receivedIssue"]}) <= set(provider["responseIssues"])
            and gap["missingIssue"] not in provider["responseIssues"]
            and any(provider["responseIssues"][issue] >= 2 for issue in service_issues)
            and sum(provider["responseIssues"].values()) <= provider["tlsRequests"] <= provider["connects"],
            "CONTROLLED_PROVIDER_RESPONSES")
    add("R344-018","round-clock-positive",native_originals("activity-stopped")
        + ("b04-realtime-junit.xml", "b04-continuity-provider.json"),
        {k:truth["activity-stopped"][k] for k in ("cadence","durableRoundCounts","projectionDelayMs",
                                                "secondCommit","secondProjection","providerGap")})
    add("R344-018","round-clock-negative",native_originals("http-round","fetch-writer","fetch-fences","rank-after-reveal")
        + ("b04-realtime-junit.xml",), {"transport":truth["http-round"],"immutableFetch":truth["fetch-writer"],
        "ingressFences":truth["fetch-fences"],"postReveal":truth["rank-after-reveal"]})
    add("R344-019","ranked-stage-positive",native_originals("rank-certified","rank-base"),
        {k:truth[k] for k in ("rank-certified","rank-base")})
    rank_negatives = ("rank-expired","rank-duplicate","rank-deadline","rank-source-hash","rank-after-reveal")
    add("R344-019","ranked-stage-negative",native_originals(*rank_negatives)+
        ("b04-realtime-junit.xml","b04-process-faults.json"),
        {k:truth[k] for k in rank_negatives} | {"interruptedFreeze":faults["kill_freeze"]["readback"]})
    add("R344-020","no-ui-progress-positive",native_originals("activity-stopped") + ("b04-service-process-recovery.json",),
        {"activityStopped":truth["activity-stopped"],"serviceRecovery":service})
    add("R344-020","no-ui-progress-negative",native_originals("business-scope","fetch-fences"),
        {"emptyBusinessWindow":truth["business-scope"],"oldCallbackAfterStop":truth["fetch-fences"]})
    add("R344-021","process-recovery-originals",native_originals("process-window") +
        ("signed-report-resume-before.json","signed-report-resume-readback.json","signed-report-resume-raw.zip.cms"),
        {"index":truth["process-window"],"diagnosticsResumeSha256":digest(get("signed-report-resume-readback.json"))})
    add("R344-022","writer-timing-originals",native_originals("writer-window","fetch-writer"),
        writer_window_distribution(truth["writer-window"]))
    add("R344-023","drain-source-positive",native_originals("current","backlog","ready"),
        {k:truth[k] for k in ("current","backlog","ready")})
    add("R344-023","drain-source-negative",native_originals("source-invalid")+("b04-process-faults.json",),
        {"invalid":truth["source-invalid"],"drawConflict":faults["draw_conflict"]["readback"],
         "interruptedSettlement":faults["kill_settlement"]["readback"]})
    return members


def verify_card_identity(current, get_bytes, apk, run, verify_native_log):
    projected = project_formal_originals(current,get_bytes,apk,run,verify_native_log)
    require(all(json.loads(get_bytes(name)) == expected for name,expected in projected.items()),
            "CARD_READBACK_RECOMPUTED")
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
