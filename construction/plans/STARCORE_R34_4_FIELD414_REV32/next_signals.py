#!/usr/bin/env python3
"""后继报告交叉检查。--selftest ZIP 用 414 正反例检验工具，不签收应用。"""
from collections import Counter, defaultdict
from hashlib import sha256
import argparse
import json
import re
import zipfile


def digest(s):
    return sha256(s.encode("utf-8")).hexdigest()


def number(v):
    return int(v) if re.fullmatch(r"[0-9]{1,19}", str(v)) else None


def obj(v):
    return v if isinstance(v, dict) else {}


def signals(d, r, bv):
    """Inputs are already decoded in memory. No mutation. No raw numbers in output."""
    d, r = obj(d), obj(r)
    unknown, alerts, faults = set(), [], Counter()
    out = {"alerts": alerts, "scope": "TRIAGE_ONLY", "release": bv,
           "limits": ["时序核对使用墙钟，不能替代单调时钟和耐久回读",
                      "快照只能查可见重复键及收据，无法证明历史无重复应用",
                      "全库计数与另次只读投影均不能证明本版代际提升"]}
    def index(rows, key, label):
        items = {}
        if not isinstance(rows, list):
            unknown.add(label)
            return items
        for row in rows:
            k = obj(row).get(key)
            if not isinstance(k, str) or not k:
                unknown.add(label + "." + key)
            elif k in items:
                faults["duplicate:" + label] += 1
                items[k] = {}
            else:
                items[k] = row
        return items

    evidence = index(d.get("recentEvidence"), "table", "recentEvidence")
    census = index(d.get("tables"), "table", "tables")
    def table(name):
        meta = evidence.get(name, {})
        data = meta.get("rows")
        if (meta.get("complete") is not True or not isinstance(data, list)
                or meta.get("status") == "MISSING_SCHEMA"
                or number(meta.get("totalRows")) != len(data)
                or number(census.get(name, {}).get("rows")) != len(data)
                or any(not isinstance(i, dict) for i in data)):
            unknown.add(name)
            return []
        return data

    def targets(name, key="target_issue"):
        return index(table(name), key, name)

    w = obj(r.get("snapshotWatermark"))
    if (not d.get("sourceCommit") or w.get("sourceCommit") != d.get("sourceCommit")
            or not d.get("snapshotSha256")
            or obj(w.get("sourceManifest")).get("snapshotSha256") != d.get("snapshotSha256")):
        unknown.add("R30 快照或提交身份")
    if not obj(r.get("sourceHealthR341")).get("health"):
        unknown.add("R30 来源状态")
    elif str(obj(r.get("sourceHealthR341")).get("health")).startswith("UNKNOWN"):
        alerts.append("R30 仍有不可读来源")
    shadow = table("v57_shadow_observation_r35")
    if not bv or any(not x.get("runtime_version") or not x.get("lane") for x in shadow):
        unknown.add("shadow.version/lane")
    sh = index([x for x in shadow if x.get("runtime_version") == bv and x.get("lane") == "SHADOW"],
               "target_issue", "releaseShadow")
    draws = targets("draws", "issue")
    tasks = targets("v57_settlement_task_r36")
    proj = targets("v57_issue_projection_r926")
    roll = targets("research_rolling_event_r343")
    posts = table("r24_post_retry")
    keyed = defaultdict(list)
    for x in posts:
        k = tuple(x.get(f) for f in ("source","target","candidate","terminal"))
        if not all(isinstance(a, str) for a in k) or not all((k[0],k[1],k[3])):
            unknown.add("POST.key")
            continue
        keyed[k].append(x)
    for group in keyed.values():
        if len(group) > 1:
            faults["duplicatePostKey"] += 1
            if sum(x.get("state") == "DONE" for x in group) > 1:
                faults["duplicateDoneKey"] += 1
    receipts = Counter(x.get("receipt_hash") for x in roll.values() if isinstance(x.get("receipt_hash"),str))
    if any(n > 1 for n in receipts.values()):
        faults["reusedRollingReceipt"] += 1
    sources = ("BRIDGE","ROLLING")
    summary = {src:Counter() for src in sources}
    out["globalPostRetained"] = dict(Counter(str(x.get("state")) for x in posts)) if "r24_post_retry" not in unknown else None
    if any(x.get("state") != "DONE" for x in posts):
        alerts.append("跨版本 POST 有未完成、冲突或拒绝项，须按来源复查")
    if any(number(x.get("settled")) not in (0,1) for x in sh.values()):
        unknown.add("shadow.settled")
    done = {k:x for k,x in sh.items() if number(x.get("settled")) == 1}
    if not done:
        alerts.append("未取得同版已结 SHADOW")
    labels = Counter(checked=0,hits=0)
    learning = Counter()
    for k, x in done.items():
        a, t, p = draws.get(k,{}), tasks.get(k,{}), proj.get(k,{})
        if not a:
            unknown.add("已结目标缺热开奖，待归档对账")
        if not t:
            unknown.add("已结目标缺结算任务")
        if not p:
            unknown.add("已结目标缺学习投影")
        elif p.get("game_code") != x.get("game_code") or not x.get("game_code"):
            faults["projectionGame"] += 1
        elif number(p.get("learned_seen")) == 1:
            learning["learnedFlagOnly"] += 1
        elif number(p.get("learned_seen")) == 0:
            learning["notSeen"] += 1
        else:
            unknown.add("projection.learned_seen")
        try:
            base = x["base_issue"]
            if (not isinstance(base,str) or not re.fullmatch(r"[0-9]{12}",k)
                    or not re.fullmatch(r"[0-9]{12}",base) or not base == x["history_max_issue"] < k
                    or number(x["pre_draw_frozen"]) != 1):
                faults["pitOrFreeze"] += 1
            pos = number(x["position"])
            triple = {number(x["n"+str(i)]) for i in range(1,4)}
            nums = [number(a["n"+str(i)]) for i in range(1,11)]
            if (pos not in range(1,11) or len(triple)!=3 or not triple <= set(range(1,11))
                    or number(a["dirty"]) != 0 or set(nums)!=set(range(1,11))):
                faults["invalidActionOrDraw"] += 1
            else:
                actual = nums[pos-1]
                hit = int(actual in triple)
                if number(x["actual_number"]) != actual or number(x["hit_label"]) != hit:
                    faults["labelMismatch"] += 1
                else:
                    labels["checked"] += 1
                    labels["hits"] += hit
                dh = digest("R815_DRAW_V2|"+k+"|"+"|".join(map(str,nums)))
                if not (a["draw_hash_v2"] == t["draw_hash"] == dh):
                    faults["drawDigest"] += 1
            req, commit, deadline = [number(x[f]) for f in ("request_at","commit_at","deadline_at")]
            opened, seen = number(a["open_time"]), number(a["first_seen_at"])
            settled, terminal = number(x["settled_at"]), number(t["completed_at"])
            if not (0 < req <= commit < deadline and commit < opened <= seen <= settled <= terminal):
                faults["wallOrder"] += 1
            if deadline > opened:
                faults["deadlinePastOpen"] += 1
        except (KeyError, TypeError):
            unknown.add("影子或开奖标签、时序字段")
        stamp = t.get("settlement_hash")
        if t.get("status") != "COMPLETED" or not isinstance(stamp,str) or not re.fullmatch("[0-9a-f]{64}",stamp):
            unknown.add("影子结算任务未完成或摘要缺失")
            continue
        for src in sources:
            group = keyed.get((src,k,"",stamp),[])
            if len(group)!=1:
                summary[src]["absentOrAmbiguous"] += 1
                unknown.add(src+" 精确回执缺失或多条，需查归档")
                continue
            q = group[0]
            state = str(q.get("state"))
            summary[src][state] += 1
            if q.get("input_hash") != t.get("draw_hash") or not t.get("draw_hash"):
                faults["postInput"] += 1
            if state == "RETRY" and number(q.get("attempts"))==0:
                summary[src]["retryNoClaim"] += 1
            at, end = number(q.get("updated_at")), number(t.get("completed_at"))
            if at is None or end is None:
                unknown.add(src+" 时钟")
            elif at < end:
                faults["postBeforeTerminal"] += 1
            if src=="ROLLING" and state=="DONE":
                receipt = roll.get(k)
                if not receipt:
                    unknown.add("ROLLING 已确认但缺来源原件")
                else:
                    raw = "|".join(map(str,("R343_SETTLED_LEARNING_SOURCE",k,t.get("draw_hash"),stamp,end)))
                    if (digest(raw)!=receipt.get("receipt_hash") or
                        any(receipt.get(f)!=t.get(f) for f in ("settlement_hash","draw_hash","completed_at"))):
                        faults["rollingReceipt"] += 1
                    else:
                        summary[src]["sourceReceiptChecked"] += 1
    out["releaseOnly"] = dict(shadows=len(sh), settled=len(done), labels=dict(labels),
        projectedLearning=dict(learning), feedback={s:dict(v) for s,v in summary.items()})
    if learning["notSeen"]:
        alerts.append("本版已结影子仍有未见学习回执的目标")
    if any(summary[src]["DONE"]!=len(done) for src in sources):
        alerts.append("本版双分支确认不齐，需区分待办、拒绝和已归档")
    # Counts are global and describe retained rows, never current-version achievements.
    stages = ("research_atom_binding_v2","r24_rule_candidate","r24_rule_compile",
              "r24_fit_evidence","r24_dev_receipt","r24_dev_readback",
              "r30r1_proposal","r30r1_consume","r26_evolution","r31_evolution_publication")
    counts = {k:number(census.get(k,{}).get("rows")) for k in stages}
    out["globalStageRows"] = counts
    unknown.update(k for k,v in counts.items() if v is None)
    if any(v==0 for v in counts.values()):
        alerts.append("全库部分研究、首训、消费或进化阶段留存为零，需核查当前实现及归档")
    for k in ("r24_typed_scan","r24_typed_status","r24_typed_retry","r24_typed_edge",
              "r24_typed_repeat","r24_result_origin_rejection"):
        table(k)
    item = obj(obj(r.get("lifecycleEvidenceR31")).get("researchConsumptionR343"))
    born = obj(obj(item.get("value")).get("born"))
    if (item.get("status")!="READ_OK_NOT_A_HEALTH_VERDICT" or born.get("complete") is not True
            or born.get("proposalScanCompleteR24") is not True or born.get("status")!="READ_OK"):
        unknown.add("研究消费另次只读投影")
    proposals = number(born.get("proposalRowsScannedR24"))
    out["separateReadProposalsScanned"] = proposals
    if proposals is None:
        unknown.add("提案扫描")
    elif not proposals:
        alerts.append("另次研究投影未扫描到提案")
    if faults:
        alerts.append("交叉检查发现标签、键、回执或时序异常，见 faults")
    if unknown:
        alerts.append("缺证、范围变化或重复键待查，见 unknown")
    out.update(faults=dict(faults), unknown=sorted(unknown))
    return out


def selftest(d,r,bv):
    def require(ok, name):
        if not ok:
            raise ValueError("414 selftest: " + name)
    good=signals(d,r,bv)
    a=good["releaseOnly"]
    require(bv.endswith("577311414") and a["labels"]=={"checked":209,"hits":63}
            and not good["faults"] and a["projectedLearning"]["notSeen"]==209
            and a["feedback"]["ROLLING"]["sourceReceiptChecked"]==3
            and a["feedback"]["BRIDGE"]["RETRY"]==209,"baseline")
    # Fault injection is in-memory only, on a report loaded by this CLI.
    tables={i["table"]:i for i in d["recentEvidence"]}
    sh=next(x for x in tables["v57_shadow_observation_r35"]["rows"]
            if x["runtime_version"]==bv and x["settled"]=="1")
    sh["hit_label"]=str(1-int(sh["hit_label"]))
    sh["commit_at"]=sh["deadline_at"]
    posts=tables["r24_post_retry"]
    posts["rows"].append(next(x.copy() for x in posts["rows"] if x["state"]=="DONE"))
    posts["totalRows"]+=1
    next(x for x in d["tables"] if x["table"]=="r24_post_retry")["rows"]+=1
    receipts=tables["research_rolling_event_r343"]["rows"]
    next(x for x in receipts if x["target_issue"]=="202612231415")["receipt_hash"]="0"*64
    tables["v57_issue_projection_r926"]["complete"]=False
    bad=signals(d,r,bv)
    expected={"labelMismatch","wallOrder","duplicatePostKey","duplicateDoneKey","rollingReceipt"}
    require(expected<=bad["faults"].keys(),"injected faults")
    require("v57_issue_projection_r926" in bad["unknown"] and signals({}, {}, bv)["unknown"],"missing")
    return {"selftest":"414_TOOL_ONLY","verifiedLabels":a["labels"]["checked"],
            "detected":sorted(expected),"incompleteAndAbsentDetected":True}


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--selftest", action="store_true")
    parser.add_argument("report")
    args=parser.parse_args()
    with zipfile.ZipFile(args.report) as z:
        def raw(name):
            if z.namelist().count(name)!=1 or z.getinfo(name).file_size>256*1024*1024:
                raise ValueError("缺件、重复或超预算 "+name)
            return z.read(name)
        data=json.loads(raw("DIAGNOSTIC_SCOPE.json"))
        report=json.loads(raw("R30_REPORT.json"))
        version=raw("REPORT_DETAILS.txt").decode().splitlines()[1].split("：")[-1].strip()
    print(json.dumps((selftest if args.selftest else signals)(data,report,version),ensure_ascii=False,indent=2))
