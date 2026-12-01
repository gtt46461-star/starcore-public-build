"""Exercise cancellation and Android's actual cross-UID share grant in the disposable API34 campaign."""
import json
import hashlib
from urllib.parse import urlparse
import re
import time

ROOT = "/data/user/0/com.starcore.research.r13/files/r981_reports"
ACTIVE_REPORT = {"CLAIMED", "BACKUP", "SNAPSHOT_DURABLE", "INDEXING", "INDEX_DURABLE",
                 "COMPRESSING", "VERIFYING", "PAUSED"}


def await_json(driver, path, match, seconds):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        try:
            value = json.loads(driver.adb("shell", "cat", path))
            if match(value):
                return value
        except (ValueError, RuntimeError):
            pass
        time.sleep(0.4)
    raise RuntimeError("Timed out waiting for " + path)


def cancel_fresh(driver):
    if not re.fullmatch(r'emulator-[0-9]+',driver.DEVICE) or driver.adb("shell","getprop","ro.kernel.qemu").strip() != "1":
        raise RuntimeError("Cancel campaign requires a disposable Android emulator")
    previous = driver.adb("shell","cat",ROOT+"/current-job.json",check=False)
    try:
        prior=json.loads(previous)["jobId"]
    except (ValueError,KeyError):
        prior=None
    observed = {}
    def full_report(pointer):
        job=pointer.get("jobId","")
        if job==prior or job!=pointer.get("requestId") or not re.fullmatch("[a-f0-9]{64}",job):
            return False
        state=json.loads(driver.adb("shell","cat",ROOT+"/jobs/"+job+"/job.json"))
        observed[job] = {key: state.get(key) for key in ("mode", "stage", "lastReason")}
        return (state.get("mode")=="FULL_REPORT" and state.get("jobId")==job
                and state.get("stage") in ACTIVE_REPORT
                and driver.adb("shell", "pidof", "com.starcore.research.r13:diagnostics", check=False).strip())

    for attempt in range(2):
        driver.report_entry(launch=attempt == 0)
        try:
            current=await_json(driver,ROOT+"/current-job.json",full_report,90)
            break
        except RuntimeError as missing:
            if attempt == 1:
                raise RuntimeError("No new cancellable report after UI submission. Job states: "
                                   + repr(observed)) from missing
    job=current["jobId"]
    pid=driver.adb("shell","pidof","com.starcore.research.r13:diagnostics").strip()
    if not re.fullmatch("[1-9][0-9]*",pid):
        raise RuntimeError("Missing exact diagnostics worker")
    # Keep the identified job in progress while UI automation opens the menu. The main
    # Activity stays live and must issue the real cancellation command.
    driver.adb("shell","kill","-STOP",pid)
    try:
        state=json.loads(driver.adb("shell","cat",ROOT+"/jobs/"+job+"/job.json"))
        if state.get("stage") not in ACTIVE_REPORT:
            raise RuntimeError("Cancellation did not catch a live report: "+state.get("stage",""))
        driver.report_entry("取消未完成的完整报告",launch=False)
        marker=await_json(driver,ROOT+"/control-r69/cancel-"+job+".json",
                          lambda row:row.get("requestId")==job,30)
    finally:
        driver.adb("shell","kill","-CONT",pid,check=False)

    ack=await_json(driver,ROOT+"/requests/"+job+".ack.json",
                   lambda row:row.get("stage")=="CANCELLED" and row.get("requestId")==job,120)
    delivery=ROOT+"/jobs/"+job+"/delivery/index.json"
    if driver.adb("shell","ls",delivery,check=False).strip()==delivery:
        raise RuntimeError("Cancelled job unexpectedly published its index")
    return {"jobId":job,"terminal":ack["stage"],"published":False,
            "cancelMarker":marker,"stageBeforeCancellation":state["stage"]}


def delivery_index(driver, job):
    if not re.fullmatch('[a-f0-9]{64}', job):
        raise ValueError('FIELD211_DELIVERY_JOB_ID')
    base = ROOT + "/jobs/" + job
    state = json.loads(driver.adb("shell", "cat", base + "/job.json"))
    pointer = json.loads(driver.adb("shell", "cat", base + "/published.json"))
    raw = driver.adb("shell", "cat", base + "/delivery/index.json").encode('utf-8')
    index = json.loads(raw)
    if (state['stage'] != 'READY_TO_SHARE' or state['jobId'] != job or index['jobId'] != job
            or pointer['jobId'] != job or index['manifestSha256'] != pointer['manifestSha256']
            or pointer['deliveryIndexSha256'] != hashlib.sha256(raw).hexdigest()
            or not index['evidenceComplete']):
        raise RuntimeError('FIELD211_DELIVERY_INDEX_IDENTITY')
    return index


def verify_published_zip(index, archive):
    if index['format'] == 'SCREPORT_SINGLE_ZIP_R992' and len(index['files']) == 1:
        item = index['files'][0]
        length, digest = item['bytes'], item['sha256']
    elif index['format'] == 'SCREPORT_ZIP_PARTS_R30_1' and index['omittedVolumes'] == 0:
        length, digest = index['zipBytes'], index['zipSha256']
    else:
        raise ValueError('FIELD211_UNKNOWN_ZIP_DELIVERY')
    if (length, digest, index['manifestSha256']) != (archive['bytes'], archive['sha256'],
                                                    archive['archiveManifestSha256']):
        raise ValueError('FIELD211_ARCHIVE_DIFFERS_FROM_INDEX')


def verified_ready_cleanup(driver, job):
    base = ROOT + '/jobs/' + job
    cleanup = await_json(driver, base + '/cleanup-r31.json',
                         lambda row: row.get('jobId') == job and row.get('state') == 'CLEANUP_COMPLETE', 180)
    if cleanup.get('resourcesClosed') is not True or cleanup.get('reclaimedRegularFileBytes', 0) <= 0:
        raise RuntimeError('FIELD211_READY_WORKSPACE_NOT_RECLAIMED')
    if driver.adb('shell', 'ls', base + '/snapshot.db', check=False).strip() == base + '/snapshot.db':
        raise RuntimeError('FIELD211_READY_PRIVATE_SNAPSHOT_RETAINED')
    delivery_index(driver, job)
    return cleanup


def provider_readback(driver, record):
    folder = ROOT + '/saf'
    deadline = time.monotonic() + 60
    while time.monotonic() < deadline:
        for leaf in driver.adb('shell', 'ls', '-t', folder, check=False).splitlines():
            if not re.fullmatch(r'[0-9a-f]{64}\.json', leaf):
                continue
            raw = driver.adb('shell', 'cat', folder+'/'+leaf, check=False)
            if not raw.strip():
                continue
            state = json.loads(raw)
            if state.get('jobId') != record['jobId'] or state.get('state') != 'VERIFIED_READBACK':
                continue
            if (state['actualSha256'] != record['sha256'] or state['actualBytes'] != record['bytes']
                    or not state['destination'].startswith('content://') or state.get('localReceiptDurable') is not True):
                raise ValueError('FIELD211_PROVIDER_ORIGINAL')
            return {'providerReadbackSha256': state['actualSha256'], 'providerUri': state['destination']}
        time.sleep(1)
    raise RuntimeError('FIELD211_PROVIDER_READBACK_MISSING')


def receive(driver, ready):
    job = json.loads(driver.adb("shell","cat",ROOT+"/current-job.json"))['jobId']
    index = delivery_index(driver, job)
    if index['format'] != 'SCREPORT_SINGLE_ZIP_R992' or len(index['files']) != 1:
        raise RuntimeError('FIELD211_SHARE_FIXTURE_MUST_USE_SINGLE_ZIP')
    item = index['files'][0]
    if item['name'] != 'STARCORE_FULL_REPORT.zip' or item['path'] != 'delivery/STARCORE_FULL_REPORT.zip':
        raise RuntimeError('FIELD211_SHARE_MEMBER_PATH')
    matches = driver.adb(
        "shell", "cmd", "package", "query-activities", "--brief", "--components", "--user", "0",
        "-a", "android.intent.action.SEND", "-t", "application/zip",
        "-c", "android.intent.category.DEFAULT",
    )
    if "org.starcore.testreader/.ReadReport" not in matches and "org.starcore.testreader/org.starcore.testreader.ReadReport" not in matches:
        raise RuntimeError("Android could not resolve the installed share test receiver: " + matches.strip())
    if not driver.tap(ready, "分享完整ZIP"):
        raise RuntimeError("Single-ZIP share action missing")
    deadline = time.monotonic() + 65
    resolved_nodes = set()
    repeated_dialog_taps = 0
    while time.monotonic() < deadline:
        xml, picker = driver.ui()
        (driver.OUT/"cross-uid-share-chooser.xml").write_text(xml)
        if driver.tap(picker, "ZIP Readback"):
            break
        # The platform chooser may be clipped to its preview at first. Expand
        # the chooser itself, then let Android dispatch to the unrelated UID.
        nodes = list(picker.iter("node"))
        resolved_nodes.update((n.get("package", ""), n.get("resource-id", "")) for n in nodes)
        if any(n.get("text", "").startswith("报告已生成，交付入口不可用") for n in nodes):
            raise RuntimeError("App reported failure while opening the ZIP share action")
        if repeated_dialog_taps < 2 and driver.button(picker, "完整检测报告交付"):
            if driver.tap(picker, "分享完整ZIP"):
                repeated_dialog_taps += 1
                continue
        chooser = next((n for n in nodes if n.get("resource-id", "").endswith(
            (":id/chooser_view", ":id/chooser_list", ":id/resolver_list", ":id/contentPanel"))), None)
        if chooser is not None:
            rect = list(map(int, re.findall("[0-9]+", chooser.get("bounds", ""))))
            if len(rect) == 4 and rect[3] - rect[1] > 80:
                x = (rect[0] + rect[2]) // 2
                driver.adb("shell", "input", "swipe", str(x), str(rect[3] - 24),
                           str(x), str(rect[1] + 12), "300")
        time.sleep(0.4)
    else:
        activity = driver.adb("shell", "dumpsys", "activity", "activities", check=False)
        resumed = re.findall(r"mResumedActivity:.*?([\w.]+/[\w.$]+)", activity)
        raise RuntimeError("Test receiver absent from the Android chooser. Accessibility components: "
                           + repr(sorted(resolved_nodes)[:30]) + " Resolver: " + matches.strip()
                           + " Resumed activity: " + repr(resumed[:4]))
    shared = await_json(driver, "/data/user/0/org.starcore.testreader/files/readback.json",
                       lambda row: row.get("bytes",0) > 0 and re.fullmatch("[a-f0-9]{64}",row.get("sha256","")),90)
    uri = urlparse(shared['uri'])
    if (uri.scheme != 'content' or uri.netloc != 'com.starcore.research.r13.diagnostic.reports'
            or uri.path != '/r981/'+job+'/'+item['name']
            or shared['action'] != 'android.intent.action.SEND'
            or shared['sha256'] != item['sha256'] or shared['bytes'] != item['bytes']):
        raise RuntimeError('FIELD211_SHARED_URI_CHANGED')
    # Validate archive semantics on an exact digest match of the stream consumed by the separate UID.
    copy = driver.OUT / 'cross-uid-share.zip'
    driver.adb("pull", ROOT+'/jobs/'+job+'/'+item['path'], str(copy), timeout=90)
    archive = driver.verify_report(copy, 'VERIFIED_ANDROID_SHARED_ZIP')
    if (archive['jobId'],archive['sha256'],archive['bytes']) != (job,shared['sha256'],shared['bytes']):
        raise RuntimeError('FIELD211_SHARED_ZIP_IDENTITY')
    verify_published_zip(index, archive)
    return dict(shared, archive=archive, index=index)
