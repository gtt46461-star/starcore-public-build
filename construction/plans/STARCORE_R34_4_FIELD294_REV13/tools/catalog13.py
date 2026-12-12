"""Expand real plan tables into a single, deterministic list of obligations."""
from pathlib import Path
import json
R=Path(__file__).resolve().parents[1]
def rev(n):return R.with_name(R.name[:-2]+str(n))
def data(key,n=13):return json.loads((rev(n)/'audit'/(key+'.json')).read_bytes())
def ensure(ok,why):
    if not ok:raise ValueError(why)
def catalog():
    cards=data('repair_cards',10)
    order=data('construction_order',10)
    waves=data('waves12',12)
    owner={c['id']:c['wave'] for c in cards}
    ensure(list(owner)==[x['card'] for x in order]==[x for w in waves for x in w['cards']]==[f'A{i:02d}' for i in range(1,32)],'card set/order')
    for row in order:
        ensure(owner[row['card']]==row['wave'] and all(i in owner and i<row['card'] for i in row['requires']),'cyclic prerequisite')
    work={w['wave']:dict(wave=w['wave'],title=w['title'],cards=w['cards'],cases=[]) for w in waves}
    def put(key,card,target,kind,when=None,**kw):
        w=when or owner[card]
        ensure(w in work and card in work[w]['cards'] and target,key)
        work[w]['cases'].append(dict(key=key,owner=card,kind=kind,requirement=target,**kw))
    for c,r in zip(cards,order):
        put(c['id'],c['id'],c['acceptance'],'card',requires=r['requires'],output=r['output'],localReadback=r['localReadback'],historicalIds=c['old'])
        if c['wave']!='W10':
            put('FINAL/'+c['id'],'A30',r['localReadback'],'regression',origin=c['id'])
    for n,N in [(8,15),(9,11),(10,26),(11,10),(12,32),(13,18)]:
        items=data('findings'+str(n),n) if n>=10 else data('revision'+str(n)+'_findings',10)
        ensure(len(items)==N,'findings '+str(n))
        for x in items:
            a=x.get('owner') or x['card']; i=x['id']
            if n<10:
                x={**x,'wave':owner[a],'acceptance':x.get('acceptance') or x['accept'],'section':x.get('document') or x['contract']}
            ensure(owner[a]==x['wave'],i)
            ref=x.get('section') or (x['contract'] if n==10 else 'FINDINGS.md')
            put(i,a,x.get('acceptance') or x.get('tests') or x['title'],'special',revision=n,reference=rev(max(n,10)).name+'/'+ref)
            for b in sorted(set(x.get('readback',x.get('consumers',[])))):
                if b==a:continue
                # Integrate at the later card. A reader scheduled earlier uses its pre-existing input until then.
                late=max(a,b)
                put('JOIN/'+i+'/'+b,late,'重放 '+i+' 的生产与复核入口，逐键比较原件，换源或跨版本错配必须拦截。','join',origin=i,producer=a,reviewer=b)
    needOwners=dict(TRAINING_FAMILY_EXECUTION='A19',TEN_POSITION_TRAINING_SURFACE='A22',
        RESEARCH_ACTION_CONSUMPTION='A24',INDEPENDENT_QUALIFICATION='A27',DECISION_SETTLEMENT='A11',
        TABLE_SOURCE_AUDIT='A25',PERSISTED_FAULT_TRACE='A06',CAPABILITY_NEED_DISCOVERY='A20')
    needs=data('report_directions',10)['needs']
    ensure(set(needOwners)=={x['needKey'] for x in needs},'needs')
    for x in needs:
        k=x['needKey']; a=needOwners[k]
        ensure(owner[a] in x['rev6Wave'].split('/'),k)
        put('NEED/'+k,a,x['positiveVerification']+'。拒绝条件为 '+x['negativeVerification'],'capability')
    d=data('report_coverage',10)
    ensure(len(d['checks'])==96 and len(d['metrics'])==44,'report coverage')
    for x in d['checks']:
        put('CHECK/'+x['id'],x['domainOwner'],x['name'],'diagnostic',entry=x['measurementSource']+'#'+x['method'])
        if x['execution']=='READ_ERROR':
            put('READ/'+x['id'],x['readFailureOwner'],'正常库可读，故障注入如实报告读取错误。'+x['name'],'read_recovery')
    for x in d['metrics']:put('METRIC/'+x['id'],x['primary'],x['name'],'metric')
    objects=data('object_actions',10)
    ensure(len(objects)==165 and len({i['caseKey'] for i in objects})==165,'object keys')
    for x in objects:
        put('OBJECT/'+x['group']+'/'+x['id'],x['primary'],x['nextAction'],'object',caseKey=x['caseKey'],entry=x['verificationEntry'])
    # W10 must read the current APK again. Include items already owned by W10 exactly once.
    for w in list(work.values())[:-1]:
        for x in w['cases']:
            if x['kind'] in ('diagnostic','metric','object'):
                put('FINAL/'+x['key'],'A30',x['requirement'],'report_regression',origin=x['key'],**({'caseKey':x['caseKey']} if 'caseKey' in x else {}))
    keys=[x['key'] for w in work.values() for x in w['cases']]
    ensure(len(set(keys))==len(keys),'duplicate keys')
    return list(work.values())
if __name__=='__main__':print(json.dumps(catalog(),ensure_ascii=False,indent=2))
