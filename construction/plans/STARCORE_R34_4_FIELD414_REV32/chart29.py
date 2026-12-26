"""Role-specific triage for the 18 chart contract. No new production obligations inferred from a count."""
import copy,json

DIRECT={'R11','R14','R18'}
ALL={'R%02d'%i for i in range(1,19)}
def need(v,s):
    if not v:raise ValueError(s)
def nat(v):return type(v)==int and v>=0
def roles(items,second):
    first={x['id']:x for x in items}
    need(len(first)==len(items)==18 and set(second)==set(first)==ALL,'chart membership')
    groups={k:[] for k in ('readOnly','producer','verifiedDrawable','historicalDrawable','unknownShown',
            'unverifiedOrEmpty','producerNoReceipt','nonBirthOnly','roleReview','sourceMismatch','nonBirthUnknown')}
    for k,x in sorted(first.items()):
        z=x['chartObservationR24'];r=z.get('retained')
        a=second[k]
        need(z['id']==k and all(type(z[f])==bool for f in ('canDraw','verifiedSource','historical')),'chart key or flags '+k)
        if not all(x[f]==a[f] and type(x[f])==type(a[f]) for f in
                   ('consumer','consumed','currentSourceProducedFrames','actualSourceConsumptionReceipts')):
            groups['sourceMismatch'].append(k)
        birth=x['actualSourceConsumptionReceipts'];other=x.get('actualSourceNonBornActionReceipts')
        need(nat(birth) and nat(x['currentSourceProducedFrames']) and (other is None or nat(other)),'count '+k)
        direct=z.get('researchEligibility')=='NOT_APPLICABLE_READ_ONLY'
        if direct!=(k in DIRECT) or direct and (z.get('directOriginal') is not True or r is not None or birth>0 or (other or 0)>0) or not direct and not isinstance(r,dict):
            groups['roleReview'].append(k)
        if direct:groups['readOnly'].append(k)
        else:
            groups['producer'].append(k)
            if other is None:groups['nonBirthUnknown'].append(k)
            if birth==0:
                groups['producerNoReceipt'].append(k)
                if other:groups['nonBirthOnly'].append(k)
        if z['shown'] is None:groups['unknownShown'].append(k)
        if z['historical'] and z['canDraw']:groups['historicalDrawable'].append(k)
        if z['canDraw'] and z['verifiedSource'] and not z['historical'] and z['status'] not in ('EMPTY','HISTORICAL_WINDOW','WAITING_ANALYSIS'):
            groups['verifiedDrawable'].append(k)
        else:groups['unverifiedOrEmpty'].append(k)
    return groups
def warnings(g):
    a=[]
    if g['roleReview'] or g['sourceMismatch']:a.append('研究图角色或双表来源冲突')
    if g['producerNoReceipt'] or g['nonBirthUnknown']:a.append('研究图的出生与非出生消费须分开核对')
    if g['unverifiedOrEmpty']:a.append('研究图存在历史、空白或未核来源，逐项解释')
    if g['unknownShown']:a.append('报告不能证明对应图表已在设备显示')
    return a
def selftest():
    rows=[];alt={}
    for k in sorted(ALL):
        direct=k in DIRECT
        z=dict(id=k,historical=False,canDraw=True,verifiedSource=True,status='FIXTURE',shown=True)
        if direct:z.update(researchEligibility='NOT_APPLICABLE_READ_ONLY',directOriginal=True)
        else:z['retained']={}
        obj=dict(id=k,consumer='fixture',consumed=not direct,currentSourceProducedFrames=1,
                 actualSourceConsumptionReceipts=int(not direct),actualSourceNonBornActionReceipts=0,
                 chartObservationR24=z)
        rows.append(obj);alt[k]=copy.deepcopy(obj)
    need(not warnings(roles(rows,alt)),'fixture')
    rows[0]['chartObservationR24'].update(historical=True,shown=None)
    rows[1].update(actualSourceConsumptionReceipts=0,actualSourceNonBornActionReceipts=1)
    rows[10]['actualSourceConsumptionReceipts']=1
    g=roles(rows,alt)
    need(g['historicalDrawable']==g['unknownShown']==['R01'] and g['roleReview']==['R11']
         and g['nonBirthOnly']==['R02'] and g['sourceMismatch']==['R02','R11'] and len(warnings(g))==4,'observability')
    return {'scope':'FIXTURE_ONLY','checks':['role','nonBirth','mismatch','historical','unknownShown']}
if __name__=='__main__':print(json.dumps(selftest(),indent=2))
