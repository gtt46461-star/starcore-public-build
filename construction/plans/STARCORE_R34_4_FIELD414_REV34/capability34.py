"""Read-only crosswalk. Only known object names and aggregate state, never raw rows."""
from pathlib import Path
from collections import Counter
from quality import need,ZIP,SOURCE
from decision30 import unique
import json,zipfile,csv,hashlib,argparse,re,sys,io

root=Path(__file__).resolve().parent
GROUPS={'capabilities':'能力','matrices':'矩阵','researchCharts':'研究图','legacyCharts':'旧视图','logicalTables':'逻辑表'}
GAPS={'PERSISTED_OBJECT_BLOCKER_RECORDED':'记录有持久化对象阻断','OUTPUT_UNKNOWN':'输出未知','INPUT_UNAVAILABLE':'输入不可用',
      'CONSUMPTION_UNKNOWN':'消费未知','NO_RECORDED_OUTPUT':'没有产出记录','EMPTY_READ_PAGE':'读取页为空',
      'READ_PROJECTION_ONLY':'仅有读取投影','PAGE_HAS_RECORDED_BLOCKER':'读取页存在阻断'}
MAT=dict(zip('EVIDENCE_TEACHER STUDENT_ERROR FORWARD_REASONING REVERSE_REASONING COUNTERFACTUAL FEEDBACK CONTRADICTION TEACHER_DIVERSITY TEMPORAL_PRECEDENCE INVARIANCE CAUSAL_SUPPORT COUNTER_EVIDENCE RESIDUAL_MECHANISM NUMBER_POSITION_COMPATIBILITY CROSS_POSITION_FLOW ACTION_UTILITY ALGORITHM_COMPLEMENTARITY EVOLUTION_CREDIT RESOURCE_EFFICIENCY LEARNED_FACTOR_TEACHER_CHECKPOINT'.split(),
 '教师证据 学生误差 正向推理 反向推理 反事实对照 反馈 矛盾检测 教师多样性 时间先后 不变性 因果支持 反证 残差机制 号码位置兼容 跨位置流动 动作效用 算法互补 进化信用 资源效率 学习因子教师检查点'.split()))
TAB='训练水位 可见原子评分 赛前冻结与标签 失败与处方 原子增量 分子交互 结构与行为 探索提案与出生 图帧矩阵 双亲融合 模型面消费 选后校准 注册确认 任务进度 提案消费回执 决策与结算'.split()
def keyed(rows):
    out={(x['group'],x['id']):x for x in rows}
    need(len(out)==len(rows),'duplicate')
    return out
def load(path,original):
    with open(path,'rb') as f:
        if original:need(hashlib.file_digest(f,'sha256').hexdigest()==ZIP,'source')
    with zipfile.ZipFile(path) as z:
        def read(file):
            need(z.namelist().count(file)==1 and z.getinfo(file).file_size<=256*1024**2,'member')
            return json.loads(z.read(file),object_pairs_hook=unique)
        o=read('R30_REPORT.json')['objectIndex'];head=read('UPGRADE_DIAGNOSIS.json')['capabilityRepairR32']
        need(head['sourceCommit']==o['sourceCommit'] and type(head['sourceSnapshot'])==int and
             head['sourceSnapshot']==o['sourceSnapshot'],'mixed reports')
        d=head['rows']
    return o,d
def rows(o,d,original):
    need(re.fullmatch('[a-f0-9]{40}',o['sourceCommit']) and type(o['sourceSnapshot'])==int,'source header')
    if original:need(o['sourceCommit']==SOURCE,'414')
    diag=keyed(d); ref={}
    with (root/'objects.csv').open(encoding='utf-8') as f:
        for u in csv.DictReader(f):ref[u['组'],u['对象']]=u
    ids={}
    for k in GROUPS:
        group=o[k]['objects']
        for x in group:
            key=(k,x['id']);need(key not in ids,'duplicate object')
            ids[key]=x
    need(set(diag)==set(ids)==set(ref) and len(ids)==165,'index drift')
    output=[]
    for key,rec in ref.items():
        group,code=key;u=ids[key];v=diag[key];flag=v['firstKnownGap']
        need(type(v['sourceSnapshot'])==int and v['sourceSnapshot']==o['sourceSnapshot'],'mixed snapshots')
        def flag3(field):
            raw=u.get(field)
            need(raw is v[field],'state conflict')
            need(raw is None or type(raw)==bool,'boolean')
            return {None:'未知',True:'是',False:'否'}[raw]
        m=code.split(':')[-1]
        if group=='matrices' or code.startswith('MATRIX:'):name=MAT[m]
        elif group=='researchCharts':name=u['title']
        elif group=='legacyCharts':name=u['name']
        elif group=='logicalTables':name=TAB[int(code[1:])-1]
        elif code.startswith('F'):name=rec['报告建议'].split('随后执行：')[-1].split('。')[0]
        else:name=u['label']
        need(isinstance(name,str) and 0<len(name)<=100 and not re.search('[\\n\\r\\t]',name),'name')
        event='未列入'
        if group=='capabilities':
            measured=u['measuredR24']['status']
            event={'MEASURED':'有计量','NO_MEASURED_EVENT':'未见计量'}.get(measured,'未知')
            if original:need(measured==rec['M23实测'],'meter')
        if original:need(flag==rec['首个缺口'],'first gap')
        special=''
        if code=='F23' and u.get('executionBlockedReason')=='F23_ORIGINAL_TEACHER_NOT_BOUND':
            special='原教师未绑定'
        role=rec['声明来源'].split('/')[-1]+'.'+rec['声明方法']
        next_step=rec['报告建议'].split('随后执行：')[-1].replace('；','。')
        output.append(dict(group=GROUPS[group],key=code,name=name,gap=GAPS.get(flag,'需复核新状态'),note=special,
            callable=flag3('callable'),input=flag3('inputAvailable'),output=flag3('produced'),used=flag3('consumed'),
            effective=flag3('effective'),event=event,batch=rec['主查批'],source414=role,check414=next_step))
    return output
def totals(r):
    return {k:{f:dict(Counter(x[f] for x in r if x['group']==k)) for f in ('gap','callable','input','output','used','effective','event')} for k in GROUPS.values()}
def report(path):
    o,d=load(path,True);a=rows(o,d,True)
    c=[x for x in a if x['group']=='能力'];m=[x for x in a if x['group']=='矩阵']
    need(len(c)==82 and len(m)==20 and sum(x['event']=='有计量' for x in c)==8,'capability counts')
    need(all(x['effective']=='未知' for x in c) and all(x['used']=='未知' for x in m),'unknown')
    need([x['key'] for x in c if x['callable']=='否']==['F23'] and any(x['note']=='原教师未绑定' for x in c),'teacher')
    need(all(next(x for x in c if x['key']=='MATRIX:'+v['key'])['gap']==v['gap'] for v in m),'two views')
    return dict(scope='414_SNAPSHOT',commit=SOURCE,stats=totals(a),rows=a,authorized=False)
def compare(path):
    ref=json.loads((root/'capability34.json').read_text())['rows'];o,d=load(path,False)
    now=rows(o,d,False);diff=[]
    for x,y in zip(ref,now):
        need((x['group'],x['key'])==(y['group'],y['key']),'identity')
        changed={f:[x[f],y[f]] for f in ('gap','note','callable','input','output','used','effective','event') if x[f]!=y[f]}
        if changed:diff.append(dict(group=x['group'],key=x['key'],changed=changed))
    return dict(scope='INDEX_DIFF_ONLY',commit=o['sourceCommit'],authorized=False,stats=totals(now),delta=diff)
def outcsv(x):
    buf=io.StringIO(newline='');w=csv.writer(buf,lineterminator='\n')
    w.writerow('分组 编号 名称 首个缺口 专项原因 可调用 有输入 有产出 有消费 已有效 事件计量 主批次 414定位 复验动作'.split())
    for row in x['rows']:
        w.writerow([row[k] for k in 'group key name gap note callable input output used effective event batch source414 check414'.split()])
    sys.stdout.write(buf.getvalue())
def main():
    p=argparse.ArgumentParser();p.add_argument('path');m=p.add_mutually_exclusive_group()
    m.add_argument('--csv',action='store_true');m.add_argument('--compare',action='store_true')
    args=p.parse_args()
    try:
        x=compare(args.path) if args.compare else report(args.path)
        if args.csv:outcsv(x)
        else:print(json.dumps(x,sort_keys=True,ensure_ascii=False,allow_nan=False,separators=(',',':')))
    except (ValueError,OSError,TypeError,LookupError,AttributeError,zipfile.BadZipFile,RecursionError):
        print('INVALID_OR_INCOMPATIBLE_REPORT',file=sys.stderr);return 1
    return 0
if __name__=='__main__':raise SystemExit(main())
