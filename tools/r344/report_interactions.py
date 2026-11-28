"""Exercise cancellation and Android's actual cross-UID share grant in the disposable API34 campaign."""
import json
import re
import time

ROOT = "/data/user/0/com.starcore.research.r13/files/r981_reports"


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
    previous = driver.adb("shell", "cat", ROOT + "/current-job.json", check=False)
    try:
        prior = json.loads(previous)["jobId"]
    except (ValueError, KeyError):
        prior = None
    driver.report_entry()
    current = await_json(driver, ROOT + "/current-job.json",
                         lambda row: row.get("jobId") != prior and re.fullmatch("[a-f0-9]{64}", row.get("jobId","")), 60)
    job = current["jobId"]
    driver.report_entry("取消未完成的完整报告")
    ack = await_json(driver, ROOT + "/requests/" + job + ".ack.json",
                     lambda row:row.get("stage") == "CANCELLED" and row.get("jobId") == job, 90)
    delivery = ROOT + "/jobs/" + job + "/delivery/index.json"
    if driver.adb("shell", "ls", delivery, check=False).strip() == delivery:
        raise RuntimeError("Cancelled job unexpectedly published its index")
    return {"jobId":job,"terminal":ack["stage"],"published":False}


def receive(driver):
    _, current = driver.ui()
    if not driver.button(current, driver.SHARE):
        driver.report_entry("取回上次报告或继续生成")
    tree = driver.wait_for_report("share-readback")
    if not driver.tap(tree, "分享完整ZIP"):
        raise RuntimeError("Single-ZIP share action missing")
    deadline = time.monotonic() + 40
    while time.monotonic() < deadline:
        _, picker = driver.ui()
        if driver.tap(picker,"STARCORE ZIP readback"):
            break
        time.sleep(0.4)
    else:
        raise RuntimeError("Test receiver absent from the Android chooser")
    return await_json(driver, "/data/user/0/org.starcore.testreader/files/readback.json",
                      lambda row:row.get("bytes",0) > 0 and re.fullmatch("[a-f0-9]{64}",row.get("sha256","")),90)
