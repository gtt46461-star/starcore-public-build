#!/usr/bin/env python3
"""Reopen the original report. Output schema and aggregate results only."""
import argparse, json, re, runpy
from collections import Counter
from pathlib import Path as P
def check(x,k):
 if not x: raise ValueError(k)
def read(p):return json.loads(p.read_text(encoding='utf-8-sig'))
def pick(x,n):return {k:x[k] for k in n.split()}
def index(rows,k,n):
 d={x[k]:x for x in rows}
 check(len(d)==len(rows)==n,k);return d
def run(a):
 pre='STARCORE_R34_4_FIELD294_REV'
 def old(n):return a.plan.resolve().with_name(pre+str(n))
 base=old(10)/'audit'
 class Z:
  def namelist(self):return [p.name for p in a.field.iterdir()]
  def read(self,p):return (a.field/p).read_bytes()
 q=runpy.run_path(str(old(10)/'tools/reopen_diagnostic_routes.py'))['read_archive'](Z())
 check(q==read(base/'diagnostic_routes.json'),'routes')
 cov=read(base/'report_coverage.json')
 cards=index(read(base/'repair_cards.json'),'id',31)
 cases=index([dict(i,wave=b['wave']) for b in read(old(16)/'audit/contracts16.json') for i in b['cases']],'key',1504)
 v=read(a.field/'R31_SEMANTIC_RECEIPT.json')
 r=read(a.field/'R30_REPORT.json')
 s=read(a.field/'DIAGNOSTIC_SCOPE.json')
 u=read(a.field/'UPGRADE_DIAGNOSIS.json')['capabilityRepairR32']['capabilityNeedDiagnosticsR335']
 check(not s['rawDatabaseIncluded'] and not u['mayAuthorizeReal'],'scope')
 supplied=v['checkAssessmentR342']['affectedMetricIdsByCheck']
 roots=index(q['checks'],'check',96)
 reg='app/src/main/java/com/ethk3/novaonepro/ReportCheckRegistryCP12.java'
 def lines(repo):
  src=(repo/reg).read_text()
  return {m.group(1):src.count('\n',0,m.start())+1 for m in re.finditer(r'case "(RSEC-\d+)":',src)}
 loc,loc17=lines(a.source),lines(a.candidate)
 def ticket(k,owner):
  x=cases[k]
  check(x['owner']==owner and x['wave']==cards[owner]['wave'],k)
  return dict(key=k,wave=x['wave'],owner=owner,repeat=('FINAL/'+k) if 'FINAL/'+k in cases else None)
 ch=[];me=[];find=[];needs=[];readErrors={};hits=Counter()
 for x in cov['checks']:
  i=x['id'];y=roots[i];z=v['checks'][i]
  check(all(z[k]==y[k] for k in z) and z['execution_state']==x['execution'] and x['complete']==z['completes_contract'] and z['domain_outcome']==x['outcome'],i)
  check(sorted(x['fieldMetrics'])==sorted(supplied.get(i,[])),i)
  own=ticket('CHECK/'+i,x['domainOwner'])
  item=dict(id=i,title=x['name'],**own,**z,affected=x['fieldMetrics'],contract=x['contractMetrics'],declared=y['path']+'#'+y['method'],line296=loc.get(i),line17=loc17.get(i),reason=x['reason'])
  if x['execution']=='READ_ERROR':
   item['read']=ticket('READ/'+i,x['readFailureOwner'])
   readErrors[i]=x['fieldMetrics'];hits.update(x['fieldMetrics'])
  ch.append(item)
 check(len(ch)==96 and len(readErrors)==11 and len(hits)==7 and sum(hits.values())==17,'read coverage')
 check(all(x['line296'] and x['line17'] for x in ch),[x['id'] for x in ch if not x['line296'] or not x['line17']])
 mr=index(r['metricResults'],'id',44)
 for x in cov['metrics']:
  i=x['id'];y=mr[i]
  p='id name value sampleCount numerator denominator unit missingReason'
  check(pick(x,p)==pick(y,p) and x['measurement']==y['status'] and x['evaluation']==y['r31Evaluation']['status'],i)
  me.append(dict(**pick(y,p+' definition measurementSource target nextTrigger'),**ticket('METRIC/'+i,x['primary']),measurement=x['measurement'],evaluation=x['evaluation'],links=sorted(k for k,m in supplied.items()if i in m),unread=sorted(k for k,m in readErrors.items()if i in m)))
 di=index(r['diagnosis']['findings'],'id',16)
 for x in cov['diagnosisRules']:
  y=di[x['id']]
  check(x['status']==y['status'] and x['reportConclusion']==y['conclusion'],x['id'])
  find.append(dict(**pick(y,'id status metric conclusion condition collectionAction refutedBy'),owner=x['primary'],legacy=pick(y['action'],'file method instruction verification')))
 nr=index(u['needResults'],'needKey',8)
 for x in cov['capabilityNeeds']:
  k=x['needKey'];y=nr[k];ky='NEED/'+k
  check(all(y[f]==x[f] for f in x if f!='primary'),k)
  needs.append(dict(**pick(y,'title classification consumerPurpose producerPurpose requiredInputs nextAction positiveVerification negativeVerification effectStatus'),**ticket(ky,cases[ky]['owner']),previous=x['primary']))
 src=[pick(x,'sourceId state reasonCode rowsReturned totalRows sourceQueryStatus') for x in r['sourceHealthR341']['sources']]
 check(len(src)==38 and sorted(x['sourceId'] for x in src if x['state']=='SOURCE_UNAVAILABLE')==sorted('CHECK:'+k for k in readErrors),'source faults')
 tables=index(s['tables'],'table',829);recent=index(s['recentEvidence'],'table',92)
 check(set(recent)<=set(tables),'unknown table')
 out=[]
 for t,row in sorted(tables.items()):
  b=recent.get(t);n=row['rows']
  if b is not None:
   check(b['totalRows']==n and b['exportedRows']==len(b['rows'])<=n and (b['exportedRows']==n)==b['complete'],t)
   scope=('全量元数据' if n else '空表已查') if b['complete'] else '节选'
  else:scope='仅目录非空' if n else '仅目录空表'
  out.append(dict(table=t,total=n,columnCount=len(row['columns']),sample=b['exportedRows'] if b else None,scope=scope))
 overview=dict(health=Counter(x['health']for x in ch),execution=Counter(x['execution_state']for x in ch),affectedChecks=len(supplied),affectedMetrics=len(set(sum(supplied.values(),[]))),readImpact=hits,metrics=Counter(x['evaluation']for x in me),rules=Counter(x['status'] for x in find),sources=Counter(x['state']for x in src),tables=Counter(x['scope'] for x in out),sampleRows=sum(x['exportedRows'] for x in recent.values()),sampleSourceRows=sum(x['totalRows'] for x in recent.values()))
 return dict(overview=overview,registry=reg,checks=ch,metrics=me,nested=[pick(x,'check key state owner') for x in q['nested']],mirror=q['mirror'],rules=find,needs=needs,sources=src,tables=out,repairs={k:pick(c,'title wave modifications acceptance')|dict(anchors=[pick(i,'path selector fileAction')for i in c['anchors']]) for k,c in cards.items()})
if __name__=='__main__':
 p=argparse.ArgumentParser()
 for name in ['source','candidate','field','plan']:p.add_argument('--'+name,required=True,type=P)
 print(json.dumps(run(p.parse_args()),ensure_ascii=False,sort_keys=True,indent=1))
