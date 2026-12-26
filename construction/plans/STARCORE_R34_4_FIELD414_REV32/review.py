#!/usr/bin/env python3
"""只读比较一份后续紧凑报告。输出调查信号，不授证。--strict 有待处理信号即退出 2。"""
import argparse, csv, json, re, zipfile
from collections import Counter
from next_signals import signals
from chart29 import roles,warnings
from pathlib import Path
ROOT=Path(__file__).resolve().parent
def ensure(ok,error):
    if not ok: raise ValueError(error)
def unique(data,key):
    d={x[key]:x for x in data}
    ensure(len(d)==len(data),'重复 '+key)
    return d
def csvmap(name):
    with (ROOT/(name+'.csv')).open(encoding='utf-8-sig',newline='') as f:
        lines=list(csv.DictReader(f))
    return unique(lines,next(iter(lines[0])))
def inspect(path):
    alerts=[]
    with zipfile.ZipFile(path) as z:
        names=z.namelist()
        ensure(len(names)==len(set(names)),'ZIP 重名')
        def raw(name):
            ensure(z.getinfo(name).file_size<=256*1024*1024,'成员超出工具预算，需流式读取')
            return z.read(name)
        def read(name):return json.loads(raw(name+'.json'))
        m=read('source-manifest');d=read('DIAGNOSTIC_SCOPE');r=read('R30_REPORT')
        detail=raw('REPORT_DETAILS.txt').decode()
        co=read('runtime-opportunity-cohort')
        objects=read('UPGRADE_DIAGNOSIS')['capabilityRepairR32']['rows']
        checks=unique([json.loads(x) for x in detail.splitlines() if x.startswith('{"kind":"check_result"')],'id')
    vi=m['verifiedInstallationR341'];v=str(vi['installedVersionCode'])
    ensure(vi['state']=='VERIFIED_INSTALLATION' and vi['sourceCommit']==m['sourceCommit']==d['sourceCommit']==co['scope']['sourceCommit']
           and m['snapshotSha256']==d['snapshotSha256']==co['scope']['sqlWatermark']
           and vi['apkSha256']==m['apkSha256'] and vi['releaseManifestSha256']==m['releaseSha256']
           and vi['certificateSha256']==m['signingCertificateSha256'],'同报告身份不一致')
    bv=detail.splitlines()[1].split('：')[-1].strip()
    ensure(bv.endswith(v),'版本行不匹配')
    if int(v)<=577311414: alerts.append('非414后继版')
    old=csvmap('checks'); om=csvmap('metrics');metrics=unique(r['metricResults'],'id')
    ensure(set(old)==set(checks) and set(om)==set(metrics),'检查或指标键变化，先核新旧定义')
    if any(x['definition']!=om[i]['定义'] for i,x in metrics.items()):alerts.append('指标定义有变化')
    failed={k:x['health'] for k,x in checks.items() if x['execution_state']!='EXECUTED' or x['health'] in ('FAIL','UNKNOWN','WARN')}
    if failed:alerts.append('失败、警告或不可读')
    t=unique(d['recentEvidence'],'table')
    missing=[k for k,item in t.items() if item.get('status')=='MISSING_SCHEMA']
    if missing:alerts.append('缺表')
    extra=signals(d,r,bv)
    alerts.extend(extra.pop('alerts'))
    a=t.get('v57_shadow_observation_r35',{})
    if 'v57_shadow_observation_r35' in extra['unknown']:
        alerts.append('影子表不完整，本版分母未知')
        a={'rows':[]}
    sh=[x for x in a['rows'] if x['runtime_version']==bv and x['lane']=='SHADOW']
    done=[x for x in sh if x['settled']=='1']
    ensure(len(unique(sh,'target_issue'))==len(sh) and all(x['hit_label'] in ('0','1') for x in done),'影子标签异常')
    hits=sum(int(x['hit_label']) for x in done)
    if not done:alerts.append('本版无已结影子')
    if co['drawnWithoutPredrawCanonical'] or not co['drawnEligibleTargets']:alerts.append('保留区间有赛前缺口或未观测')
    w=m['mainWriterFaultsR342']
    if w.get('researchDeferred') is not False or w.get('totalPendingOriginals')!=0:alerts.append('研究仍受限或写队列未清、未测')
    rr=unique([x for x in objects if x['group']=='researchCharts'],'id')
    ensure(set(rr)=={'R%02d'%x for x in range(1,19)},'研究图索引')
    receipts=sum((x.get('actualSourceConsumptionReceipts') or 0)>0 for x in rr.values())
    charts=roles(r['objectIndex']['researchCharts']['objects'],rr)
    alerts.extend(warnings(charts))
    if extra['globalPostRetained'] is None:alerts.append('反馈表缺证')
    if any(x['health']=='NOT_PROVEN' for x in checks.values()):alerts.append('检查项仍有未证实状态')
    if r['naturalQuality']!='PROVEN':alerts.append('自然表现需独立复核')
    if r['overallAcceptance']!='PASS':alerts.append('总验收未通过或需复核')
    return {'scope':'TRIAGE_ONLY_NEVER_ACCEPTANCE','version':v,'commit':m['sourceCommit'],'alerts':alerts,
        'checkChanges':{k:[old[k]['414健康'],v['health']] for k,v in checks.items() if v['health']!=old[k]['414健康']},
        'redOrUnread':failed,'measurement':dict(Counter(x['status'] for x in metrics.values())),
        'natural':r['naturalQuality'],'releaseShadow':None if 'v57_shadow_observation_r35' in extra['unknown'] else {'all':len(sh),'settled':len(done),'hits':hits,'rate':hits/len(done) if done else None},
        'recentCohort':{k:co[k] for k in ('drawnEligibleTargets','drawnWithPredrawCanonical','drawnWithoutPredrawCanonical')},
        'writer':{k:w.get(k) for k in ('totalPendingOriginals','drainAttempts','drainFailures','researchDeferred')},
        'missing':missing,'chartRoles29':charts,'chartsWithReceipts':receipts,'postRows':extra['globalPostRetained'],'crossChecks':extra,
        'metricsNeedingReview':{k:x['status'] for k,x in metrics.items() if x['status'] not in ('PASS','VERIFIED')}}
if __name__=='__main__':
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument('report',type=Path);ap.add_argument('--strict',action='store_true')
    args=ap.parse_args()
    try: result=inspect(args.report)
    except (OSError,KeyError,ValueError,IndexError,TypeError,zipfile.BadZipFile) as e:
        raise SystemExit('无法比较，保留未验证状态 '+str(e))
    print(json.dumps(result,ensure_ascii=False,indent=2))
    if args.strict and (result['alerts'] or result['metricsNeedingReview']):raise SystemExit(2)
