"""Structural validation of individual controlled object tests, never of production outcomes."""
import csv,re,hashlib,json
from functools import lru_cache
from catalog16 import R,ensure
STAGES={
    'TABLE':'source page draw unit drill',
    'PANEL':'source query icon draw drill',
    'RESEARCH_READ':'source frame icon draw drill',
    'RESEARCH_ACT':'source frame icon draw drill action consumption followup',
    'MATRIX':'source axes tensor read ablation',
    'MODEL':'source training weights replay inference',
    'FAMILY':'source compile evaluation consumer',
    'EXPERT':'source proposal evaluation consumer',
    'IDEA':'source program evaluation consumer',
    'CONTROL':'source seed comparison rejection'
}
@lru_cache(maxsize=1)
def registry():
    with (R/'audit/objects16.tsv').open(encoding='utf8') as f:return {r['key']:r for r in csv.DictReader(f,delimiter='\t')}
def sha(x):return hashlib.sha256(json.dumps(x,ensure_ascii=False,sort_keys=True,separators=(',',':'),allow_nan=False).encode()).hexdigest()
def check(row):
    i=row['id']; m=registry()[i]; role=m['proposedCheckType']
    ensure(row['caseKey']==m['currentCaseKey'] and row['owner']==m['owner'],i+' wrong case')
    v=row['value']
    if row['kind']=='negative':
        ensure(v['rejected']==i and v['readback'].get('caseKey')==row['caseKey'] and type(v['readback'].get('unauthorizedWrites')) is int and v['readback']['unauthorizedWrites']==0,i+' negative control')
        return
    f=v['facts']
    ensure(v['scope']=='ENGINEERING_ONLY' and f['type']==role and f['id']==i and f['caseKey']==row['caseKey'] and f['run']==row['run'] and f['objectKey']==row['objectKey'],i+' object')
    ensure(f['mayAuthorizeReal'] is False and type(f['sourceCount']) is int and f['sourceCount']>0,i+' positive fixture')
    chain=STAGES[role].split()
    ensure(type(f['links'])==list and [e['stage'] for e in f['links']]==chain,i+' missing readback')
    link=sha([i,row['caseKey'],row['objectKey'],row['run'],f['sourceCount']])
    ids=set()
    for e in f['links']:
        ensure(e['parent']==link and re.fullmatch('[a-f0-9]{64}',e['businessHash']) and e['businessHash'] not in ids,i+' different input or duplicate')
        ids.add(e['businessHash']);link=sha(e)
def bind(base,obs,read,used):
    check(obs)
    if obs['kind']=='negative':return
    trace=read(base,obs['trace'],obs['identity'])
    for k in ('id','kind','run','entry','objectKey','caseKey'):
        ensure(trace[k]==obs[k],obs['id']+' trace '+k)
    links=obs['value']['facts']['links']
    ensure(len(trace['records'])==len(links),'missing stage receipts')
    for e,r in zip(links,trace['records']):
        ensure(r['stage']==e['stage'] and r['parent']==e['parent'],'stage')
        ensure(type(r['business']) is dict and r['business'] and sha(r['business'])==e['businessHash'],'business hash')
        ref=r['extract'];read(base,ref,None,json_body=False)
        ensure(ref['sha256'] not in used,'duplicate observed extract')
        used.add(ref['sha256'])
