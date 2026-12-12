"""Semantic checks on W10 projection only. These checks do not inspect or authorize real decisions."""
from math import isfinite
import re
def need(condition, reason):
    if not condition:raise ValueError('XR04 '+reason)

def body(obj,names):
    need(type(obj)==dict and all(isinstance(obj.get(k),str) and obj[k].strip() for k in names.split()),names)
def verify(x):
    body(x,'game role runId')
    need(x['role']=='ENGINEERING_ONLY','scope')
    a,t,c,i,p,d,e,z=[x[k] for k in ['draw','training','child','independent','proof','decision','settlement','consumption']]
    for v in (a,t,c,i,p,d,e,z):
        body(v,'runId game receipt')
        need(v['runId']==x['runId'] and v['game']==x['game'],'cross run')
        need(re.fullmatch('[a-f0-9]{64}',v['receipt']),'receipt')
    need(len({v['receipt'] for v in (a,t,c,i,p,d,e,z)})==8,'receipt reuse')
    body(a,'issue drawHash settlement priorFreeze')
    body(t,'issue drawHash settlement input versionBefore versionAfter')
    body(c,'parent child lineage program experiment frozenModel')
    body(i,'experiment frozenModel calendar')
    body(p,'experiment frozenModel cert')
    body(d,'issue cert frozenModel decisionId freeze')
    body(e,'issue decisionId freeze settlement drawHash')
    body(z,'settlement delivery input')
    for v,keys in [(a,'committedAt'),(t,'steps committedAt'),(c,'registeredAt'),(i,'n closedAt'),
                   (p,'validAt expiresAt'),(d,'selectedAt frozenAt deadline position'),(e,'openedAt settledAt actual'),(z,'consumedAt')]:
        for k in keys.split():need(type(v[k])==int and v[k]>0,k)
    need(all(a[k]==t[k] for k in ['issue','drawHash','settlement']),'label')
    need(t['versionBefore']!=t['versionAfter']==c['parent'] and c['child']!=c['parent'],'increment')
    need(c['experiment']==i['experiment']==p['experiment'] and c['frozenModel']==i['frozenModel']==p['frozenModel']==d['frozenModel'],'experiment')
    need(i['onlyPreRegistered'] is True and i['hasDevelopmentRows'] is False,'partition')
    need(p['cert']==d['cert'] and d['userEnabled'] is True and d['gateAllowed'] is True,'proof')
    need(a['committedAt']<=t['committedAt']<=c['registeredAt']<i['closedAt']<=p['validAt']<=d['selectedAt']<=d['frozenAt']<min(d['deadline'],p['expiresAt']),'timing')
    need(d['deadline']<=e['openedAt']<=e['settledAt']<=z['consumedAt'],'settlement times')
    need(len(a['issue'])==len(d['issue']) and a['issue'].isdigit() and d['issue'].isdigit() and a['issue']<d['issue'],'later target')
    need(all(d[k]==e[k] for k in ('issue','freeze','decisionId','position','numbers')),'freeze')
    nums=d['numbers']
    need(1<=d['position']<=10 and isinstance(nums,list) and len(nums)==len(set(nums))==3 and all(type(n)==int and 1<=n<=10 for n in nums),'fixed K3')
    need(e['actual']<=10 and (e['actual'] in nums) is e['hit'],'result')
    for v,k in [(d,'realCommits'),(e,'settledCount'),(z,'appliedCount')]:need(type(v[k])==int and v[k]==1,k)
    need(a['settlement']!=e['settlement']==z['settlement'] and z['input']!=t['input'],'feedback')
    return True
