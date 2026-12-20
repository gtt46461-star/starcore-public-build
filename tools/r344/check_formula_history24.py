"""Independent, exposed development slices only. Never select by the later row."""
import csv, sys, json, pathlib, hashlib, re, collections
from pathlib import Path
from collections import Counter
if not __debug__:raise RuntimeError("Run without -O")
base=Path('.')
dst=Path(sys.argv[1])
dst.mkdir(parents=True,exist_ok=True)
events=[json.loads(x) for x in open('events.jsonl')]
records=[json.loads(x) for x in open('log')]
issued={(a['frame'],a['hash']):a for a in records if a['kind']=='birth'}
gg=[a for a in records if a['kind']=='generation']
assert len(gg)%3==0 and all(a['holdoutAccesses']==0 for a in gg)
frames=list(dict.fromkeys(x['frame'] for x in gg))
frozen={x["frame"]:x for x in records if x["kind"]=="frame"}
if frozen:
 assert len(frozen)==8 and len(frames)==3 and frozen[7]['trainReady']==0
 archive=json.loads(Path("reader.log").read_bytes())
 assert len(archive["frames"])==8 and not archive['independent'] and not archive['formal']
 assert all(x['holdoutAccesses']==0 for x in frozen.values())
 assert all(frozen[f]['trainReady'] and frozen[f]['selectReady'] for f in frames)
 assert all(frozen[i]["end"]<frozen[j]["start"] for i,j in zip(frames,frames[1:]))
assert len(issued)==sum(x["kind"]=="birth" for x in records)
for f in frames:
 seen=[r for r in gg if r['frame']==f]
 assert [r['generation'] for r in seen]==list(range(len(gg)//3))
 for r in seen:
  ids=[h for (i,h),a in issued.items() if i==f and a['generation']==r['generation']]
  assert r['seen']==sum(1 for (i,h),a in issued.items() if i==f and a['generation']<=r['generation'])
  assert r['counter'].get('BORN',0)==len(ids)
first={};lookup={};order={};later={}
def label(n):return 'ABC'[frames.index(n)]
def p(x):return round(100*x['hits']/x['actions'],4) if x and x['actions'] else ''
def longest(t):return max(map(len,t.split('1')))
def check(x):
 t=x['tape'];a=t.replace('x','').replace('-','')
 assert set(t)<=set("10x-") and t.count("x")==x["unscored"] and t.count("1")==x['hits'] and len(a)==x['actions'] and x["longest"]==longest(a)
 assert hashlib.sha256(x['formula'].encode()).hexdigest()==x['hash']
 f=json.loads(x['formula'])
 assert f["selector"]["k"]==3 and f["model"]["ast"]==x["ast"] and f["selector"]["position"]==x["position"]
 assert len(a)==x['actions'] and len(t)==x["actions"]+x['unscored']+t.count('-')
 assert re.fullmatch(r'[0-9a-f]{64}',x['proof'])
 if frozen:assert len(t)==frozen[x["frame"]]["select"]
 assert len(t)==issued[x['origin'],x['hash']]['scheduled'] or x['part']!='DEVELOP'
def diag(ast):
 s=iter(re.findall(r'\(|\)|[^\s()]+',ast))
 def read(tok):
  if tok!='(':return tok
  items=[]
  for tok in s:
   if tok==')':return tuple(items)
   items.append(read(tok))
  assert False
 root=read(next(s));assert not list(s)
 flags=set()
 def visit(a,path=()):
  if type(a)!=tuple:return
  if a[0]=='if':
   if a[1:3] in path:flags.add('同一路径重复比较')
   if a[3]==a[4]:flags.add('两臂相同')
   visit(a[1]);visit(a[2]);visit(a[3],path+(a[1:3],));visit(a[4],path+(a[1:3],));return
  if a[0]=='rank' and type(a[1])==tuple and a[1][0] in ['regime','c']:flags.add("同分按号码排序")
  for t in a[1:]:visit(t)
 visit(root)
 return '、'.join(sorted(flags))
for x in events:
 check(x)
 h=x['hash'];k=(x['origin'],h)
 if x['part']=='DEVELOP':
  a=issued[k]
  assert a['scored']==len(x['tape'])-x['unscored']
  assert all(isinstance(t,int) and t>=0 for t in (a['fit'],a['updates'],a['generation']))
  assert k not in lookup and x['origin']==x['frame'] and all(x[j]==a[j] for j in ('hits','actions'))
  lookup[k]=x
  structural=a['category'].startswith(('ROOT_PROPOSAL_','STRUCTURAL_PROPOSAL_'))
  parameter=a['operator'] in ('M_CONST','M_SELECTOR','M_UPDATER','M_WINDOW','RESEARCH_TEMPERATURE','M_READOUT_R24','M_WINDOW_REOPEN_R24','M_CONDITIONAL_RULE_R24')
  if 'relationPresent' in a:
   assert a['structural']==(a['relationPresent'] and structural and not parameter)
   assert not(parameter and a['category'].startswith('STRUCTURAL_PROPOSAL_'))
  if a['structural'] and structural and not parameter:first.setdefault(h,x)
 else:
  assert x['part']=='LATER_EXPOSED' and label(x['frame'])>label(x['origin'])
  assert all(x[s]==lookup[k][s] for s in ('formula','ast','position','temperature'))
  assert (k,x["frame"]) not in later
  later[k,x["frame"]]=x
assert len(issued)==len(lookup)
def follow(x):
 k=(x['origin'],x['hash'])
 z=[later[k,i] for i in frames if label(i)>label(k[0])]
 assert len(z)==len(frames)-frames.index(k[0])-1
 return z
def fields(x):
 if not x:return ['']*11
 balance=peak=drawdown=0
 for step in x['tape']:
  if step in '10':
   balance+=690 if step=='1' else -300
   peak=max(balance,peak);drawdown=max(drawdown,peak-balance)
 assert balance==990*x['hits']-300*x['actions']
 t=x['tape']
 return [label(x["frame"]),len(t),x["unscored"],t.count('-'),x['actions'],x["hits"],p(x),x["longest"] if x["actions"] else '',balance,drawdown,x['proof']]
def rate(x):return x['hits']/x['actions'] if x["actions"] else -1
def row(x):
 a=issued[x["origin"],x["hash"]];matches=follow(x);b=matches+[None]*2
 return [x['hash'],x['position'],a['generation']+1,a["policyFamily"],a['operator'],a["category"],a["idea"],a["strategy"],' '.join(a["parents"]),diag(x["ast"]) or "未命中两类检查",x["ast"],x["temperature"],a["fit"],a["updates"]]+fields(x)+fields(b[0])+fields(b[1])+[x['formula']]
header=['公式SHA256','位置','第几代','生成入口','操作','来源','思路键待核','策略键待核','父公式','静态检查','评分表达式','冻结温度HEX','拟合行数','更新行数']
for col in ['发现段','下段','再下段']:
 header.extend(col+f for f in ('名称','总期次','不可评分','可评分未出号','出号次数','命中数','胜率百分数','最长连失','历史净值分','最大回撤分','逐期出号校验SHA256'))
header.append('可执行规范JSON')
def write_csv(name,head,body):
 f=dst/(name+'.csv')
 with f.open('x',encoding='utf-8-sig',newline='') as o:
  w=csv.writer(o);w.writerow(head)
  for r in body:
   assert len(head)==len(r) and all(type(v) in (int,float) or not str(v).startswith(('=','@','+','-','\t','\r')) for v in r)
   w.writerow(r)
 print(f.name,hashlib.sha256(f.read_bytes()).hexdigest())
def stats(group):
 xs=[x for x in group if x['actions']>0]
 return [len(group),len(xs),*[sum(x['hits']*100>=k*x['actions'] for x in xs) for k in [35,40,50]]]
cohort=sorted(first.values(),key=lambda x:(-int(x['actions']>=250),-rate(x),-x['actions'],x['hash']))
assert len(first)>0
print('gen',len(gg),'issued',len(lookup),'events',len(events),'first',stats(cohort),'warnings',Counter(diag(x['ast']) for x in cohort))
write_csv('formulas',header,map(row,cohort))
write_csv('all-executions',header,map(row,lookup.values()))
table=[]
for skip in (False,True):
 group=[x for x in cohort if not(skip and diag(x["ast"]))]
 for n in [1,100,250,500,720]:
  for b in [0,35,40,50]:
   xs=[x for x in group if x['actions']>=n and x["hits"]*100>=b*x['actions']]
   ys=[follow(x)[0] for x in xs if follow(x)]
   table.append(['排除两类静态风险' if skip else '首见可执行候选',n,b,*stats(xs),*stats(ys)])
   if b==35:print(table[-1])
write_csv('tiers',['范围','最低出号数','最低发现胜率百分数']+[s+j for s in ['发现段','最早可用后段'] for j in ['可核公式','有出号','至少35%','至少40%','至少50%']],table)
print([(x['hash'][:8],x['actions'],x['hits'],diag(x['ast'])) for x in cohort[:6]])

# Pick the first executable as a fixed representative BEFORE observing its
# results. Changing a window, threshold, parameter or scale cannot create
# another representative or reset a losing family's record here.
def identity(x,k):return issued[x['origin'],x['hash']][k]
lines=[]
for unit in ('idea','strategy','hash'):
 representatives={}
 for x in first.values():
  code=identity(x,unit)
  assert re.fullmatch(r'[0-9a-f]{64}',code)
  representatives.setdefault(code,x)
 print(unit,len(representatives))
 for minimum in (1,72,250,720):
  for band in (35,40,50):
   def ok(x):return x['actions']>=minimum and 100*x['hits']>=band*x['actions']
   xs=[x for x in representatives.values() if ok(x)]
   past=[follow(x) for x in xs if follow(x)]
   paired=[g[0] for g in past]
   lines.append([unit,minimum,band,len(representatives),len(xs),len(past),
      sum(t['actions']>0 for t in paired),sum(t['actions']>=minimum for t in paired),
      sum(ok(t) for t in paired),sum(len(g)>1 for g in past),
      sum(len(g)>1 and all(ok(t) for t in g) for g in past)])
write_csv('forward',['首见分组','每段出号下限','每段胜率下限百分数','代表数','发现段达标','存在后段',
     '后段出过号','后段出号够量','两段都达标','再有后段','三段都达标'],lines)
