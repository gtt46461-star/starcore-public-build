"""Exercise cancellation and Android's actual cross-UID share grant in the disposable API34 campaign."""
import json
import hashlib
from urllib.parse import urlparse
import re
import time

ROOT = "/data/user/0/com.starcore.research.r13/files/r981_reports"
ACTIVE_REPORT = {"CLAIMED", "BACKUP", "SNAPSHOT_DURABLE", "INDEXING", "INDEX_DURABLE",
                 "COMPRESSING", "VERIFYING", "PAUSED"}


# This separate test APK targets itself. Its only operation is an accessibility
# click on the visible report button in the disposable STARCORE installation.
NAVIGATOR_PACKAGE = "org.starcore.test.reportnavigation"
NAVIGATOR_JAVA = """package org.starcore.test.reportnavigation;
import android.app.Instrumentation;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;

public final class OpenMenu extends Instrumentation {
    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        start();
    }
    @Override public void onStart() {
        Bundle result = new Bundle();
        boolean clicked = false;
        for (int attempt = 0; !clicked && attempt < 8; attempt++) {
            AccessibilityNodeInfo root = getUiAutomation().getRootInActiveWindow();
            if (root != null && "com.starcore.research.r13".contentEquals(String.valueOf(root.getPackageName()))) {
                for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByText("导出完整报告")) {
                    if (node.refresh() && node.isVisibleToUser() && node.isEnabled() && node.isClickable()
                            && "android.widget.Button".contentEquals(String.valueOf(node.getClassName()))
                            && String.valueOf(node.getText()).startsWith("导出完整报告")) {
                        clicked = node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                        if (clicked) break;
                    }
                }
            }
            if (!clicked) SystemClock.sleep(100);
        }
        result.putString("reportButtonAction", clicked ? "CLICKED" : "NO_VISIBLE_BUTTON");
        finish(clicked ? -1 : 0, result);
    }
}
"""


def install_menu_navigator(driver):
    import os
    from pathlib import Path
    import subprocess
    import tempfile
    import zipfile

    if not re.fullmatch(r'emulator-[0-9]+',driver.DEVICE) or driver.adb('shell','getprop','ro.kernel.qemu').strip() != '1':
        raise RuntimeError('REPORT_NAVIGATOR_REQUIRES_DISPOSABLE_EMULATOR')
    sdk=Path(os.environ['ANDROID_HOME'])
    jar=sdk/'platforms/android-36/android.jar'
    bt=sdk/'build-tools/36.0.0'
    with tempfile.TemporaryDirectory(prefix='r344-menu-',dir=os.environ['RUNNER_TEMP']) as tmp:
        folder=Path(tmp)
        classes=folder/'classes'
        dex=folder/'dex'
        classes.mkdir()
        dex.mkdir()
        source=folder/'OpenMenu.java'
        manifest=folder/'AndroidManifest.xml'
        source.write_text(NAVIGATOR_JAVA)
        manifest.write_text(f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{NAVIGATOR_PACKAGE}"><uses-sdk android:minSdkVersion="26" android:targetSdkVersion="34"/><application android:label="Report menu fixture"/><instrumentation android:name=".OpenMenu" android:targetPackage="{NAVIGATOR_PACKAGE}"/></manifest>')
        apk=folder/'fixture.apk'
        aligned=folder/'aligned.apk'
        signed=folder/'signed.apk'
        fixture_key=folder/'fixture.p12'
        def call(*cmd):
            subprocess.run(list(cmd),check=True)
        call(bt/'aapt2','link','-I',jar,'--manifest',manifest,'-o',apk)
        call('javac','--release','8','-classpath',jar,'-d',classes,source)
        call(bt/'d8','--min-api','26','--lib',jar,'--output',dex,classes/'org/starcore/test/reportnavigation/OpenMenu.class')
        with zipfile.ZipFile(apk,'a') as bundle:
            bundle.write(dex/'classes.dex','classes.dex')
        call(bt/'zipalign','-f','4',apk,aligned)
        call('keytool','-genkeypair','-keystore',fixture_key,'-alias','fixture','-storepass','android','-keypass','android',
             '-keyalg','RSA','-dname','CN=DisposableReportMenu','-validity','2')
        call(bt/'apksigner','sign','--ks',fixture_key,'--ks-pass','pass:android','--out',signed,aligned)
        if driver.adb('shell','pm','path',NAVIGATOR_PACKAGE,check=False).strip():
            driver.adb('uninstall',NAVIGATOR_PACKAGE)
        result=driver.adb('install','-t',str(signed))
        if 'Success' not in result:
            raise RuntimeError('REPORT_NAVIGATOR_FIXTURE_INSTALL')


def click_report_button(driver):
    result=driver.adb('shell','am','instrument','-w','-r',NAVIGATOR_PACKAGE+'/.OpenMenu',timeout=35)
    if 'reportButtonAction=CLICKED' in result:
        return True
    if 'reportButtonAction=NO_VISIBLE_BUTTON' in result:
        return False
    raise RuntimeError('REPORT_NAVIGATOR_INSTRUMENTATION_FAILED:'+result[-400:])


def open_report(driver, action=None, *, launch=True):
    """Open the ordinary report menu and press its visible Android action."""
    import subprocess
    import xml.etree.ElementTree as ET

    action = action or driver.CREATE
    allowed = {driver.CREATE, "取消未完成的完整报告", "取回已生成的 ZIP",
               "另存完整原始备份（体积大）", "取回上次报告或继续生成"}
    if action not in allowed:
        raise ValueError("UNKNOWN_REPORT_MENU_ACTION")
    if launch:
        driver.adb("shell","am","start","-W","--activity-clear-top","-n",driver.ACTIVITY,timeout=100)
    direction=1
    sought_panel=False
    previous=None
    stalled=0
    trace=[]
    for attempt in range(110):
        try:
            xml, tree = driver.ui()
        except (RuntimeError,subprocess.TimeoutExpired,ET.ParseError):
            continue
        nodes=list(tree.iter("node"))
        (driver.OUT/("entry-"+str(len(driver.out["reportReadbacks"])+1)+"-last.xml")).write_text(xml)
        menu=any(n.get("text")=="完整检测报告" for n in nodes)
        if menu and driver.tap(tree,action):
            return
        if any(n.get("package")=="com.android.documentsui" for n in nodes):
            raise RuntimeError("REPORT_ENTRY_PREVIOUS_PICKER")
        if driver.button(tree,driver.SHARE):
            if action in {"取回已生成的 ZIP","取回上次报告或继续生成"}:
                return
            driver.adb("shell","input","keyevent","KEYCODE_BACK")
            continue
        if any("启动保护模式" in n.get("text","") for n in nodes):
            raise RuntimeError("REPORT_ENTRY_LAUNCH_SAFE_MODE")
        button=next((n for n in nodes if n.get("class")=="android.widget.Button" and
                     n.get("text","").startswith(driver.REPORT) and n.get("enabled")=="true"),None)
        if button is not None and not menu:
            if click_report_button(driver):
                time.sleep(.3)
                continue
        if any(n.get("text")=="切换能力页" for n in nodes):
            driver.adb("shell","input","keyevent","KEYCODE_BACK")
            sought_panel=False
            continue
        scrolls=[n for n in nodes if n.get("scrollable")=="true" and (not menu or n.get("class")!="android.widget.ScrollView")]
        if not scrolls:
            time.sleep(.4)
            continue
        l,t,r,b=map(int,re.findall(r"-?\d+",scrolls[0].get("bounds","")))
        if b-t<40:
            continue
        # One overlapping viewport at a time. Three full flings can skip the
        # report button and leave the historical scanner stuck at the bottom.
        x=(l+r)//2
        if not sought_panel and not menu:
            sought_panel=True
            # The report panel is below multiple full screens with no buttons.
            # Seek near it on the root scroll view, then inspect overlapping pages.
            driver.adb("shell",f"for i in $(seq 1 24); do input swipe {x} {t+(b-t)*88//100} {x} {t+(b-t)*8//100} 70; done")
            continue
        fingerprint=tuple((n.get("resource-id"),n.get("class"),n.get("bounds"),n.get("text","")[:64])
                          for n in nodes if n.get("text") or n.get("clickable")=="true")
        stalled=stalled+1 if fingerprint==previous else 0
        previous=fingerprint
        if stalled>=5:
            direction=-direction
            stalled=0
        trace.append(dict(attempt=attempt,menu=menu,visibleNodes=len(fingerprint),direction=direction))
        (driver.OUT/"report-navigation-steps.json").write_text(json.dumps(trace))
        low=t+(b-t)*3//4
        high=t+(b-t)//4
        start,end=(low,high) if direction==1 else (high,low)
        driver.adb("shell","input","swipe",str(x),str(start),str(x),str(end),"490")
    raise RuntimeError("REPORT_ENTRY_NOT_FOUND_AFTER_VISIBLE_SCROLL")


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


def cancel_fresh(driver, entry=None):
    entry = entry or driver.report_entry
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
        entry(launch=attempt == 0)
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
        entry("取消未完成的完整报告",launch=False)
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
