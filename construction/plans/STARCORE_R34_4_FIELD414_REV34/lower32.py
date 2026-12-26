"""One-sided, time-uniform conditional-mean audit. Independent of existing eligibility; no authorization."""
import argparse,json,math
import forward32 as panel
from decision30 import need,obj,num,sha,digest,load,Invalid

LAM=tuple(2.**k for k in range(-7,1))
K=3
def radius(width_sq,alpha):
    if width_sq==0:return 0.
    return min(math.log(K*len(LAM)/alpha)/l+l*width_sq/8 for l in LAM)
def limits(n,act,wins,changed,gain,loss,one,net10,alpha):
    need(n>0 and 0<alpha<=.05 and 0<=wins<=act<=n and 0<=gain+loss<=changed<=act
         and 0<=one<=n-changed and min(gain,loss)>=0,'bounds')
    lo=lambda a:round(a,10)
    return dict(coverage=lo(act/n),empirical=lo(wins/act) if act else None,
        action_lower=lo(max(0.,(wins-radius(act,alpha))/act)) if act else None,
        net=lo(net10/(10*n)),net_lower=lo(max(-1.,(net10/10-radius(4*changed+one,alpha))/n)),
        changed_lower=lo(max(-1.,(gain-loss-radius(4*changed,alpha))/changed)) if changed else None,
        changed=changed,one_sided=one)
def blocks(reg,freeze,res,bp):
    n=len(freeze['rows'])
    div,rest=divmod(n,4)
    rows=[];cur=longest=0;start=0
    for i in range(4):
        stop=start+div+(i<rest)
        act=wins=net10=se=ref=streak=worst=0
        for j in range(start,stop):
            _,_,inc,trial=freeze['rows'][j]
            y=res['rows'][j][2][-1]
            b,a=inc[5],trial[8]
            left,right=panel.hit(b,y),panel.hit(a,y)
            net10+=10*(right-left)-3*(int(bool(a))-int(bool(b)))
            if not a:continue
            act+=1;wins+=right
            cur=0 if right else cur+1;streak=0 if right else streak+1
            longest=max(longest,cur);worst=max(worst,streak)
            # Compute the selected probability directly from distinct pre-draw action scores.
            ix=sorted({t for _,t in trial[5]}).index(a)
            q=sum(v[ix] for _,v in trial[6]);base=len(reg['seeds'])*panel.M
            se+=(q-base*right)**2;ref+=(base*3//10-base*right)**2
        size=stop-start
        rows.append(dict(n=size,act=act,wins=wins,net10=net10,sse=se,ref=ref,max_losing_acts=worst,
          acceptable=act>0 and act*10000>=bp*size and wins*10>=3*act and net10>=0))
        start=stop
    count=sum(b['act'] for b in rows)
    dif=sum(b['sse']-b['ref'] for b in rows)
    for r in rows:r.pop('sse');r.pop('ref')
    return dict(four=rows,all_blocks=all(b['acceptable'] for b in rows),
         brier_margin=round(-dif/(count*(len(reg['seeds'])*panel.M)**2),12) if count else None,
         no_worse_brier=count>0 and dif<=0,max_losing_acts=longest)

def audit(reg,cal,freeze,res,commit,plan):
    s=panel.check(reg,cal,freeze,res,commit)
    obj(plan,'scope registry booked allocation_id alpha_ppb target_bp coverage_bp')
    need(plan['scope']=='CONDITIONAL_LOWER_32' and plan['registry']==sha(reg),'registry')
    digest(plan['allocation_id'])
    need(num(plan['booked'])<=reg['registered'],'booking')
    alpha=num(plan['alpha_ppb'],50000000)*1.e-9
    need(alpha>0 and num(plan['target_bp']) in (3400,3700,4000)
         and num(plan['coverage_bp']) in (1500,3000),'plan')
    out=dict(stage=reg['stage'],plan=sha(plan),registry=s['registry'],commit=commit,authorized=False,
             status='WAIT_EVIDENCE',diagnostic_pass=False)
    if s['status']!='RECORDS_CONSISTENT':return out
    # This conservative calculation requires an ordered observation stream, not just a sorted list.
    for i in range(1,len(freeze['rows'])):
        last=res['rows'][i-1][2][2]
        if last>=min(r[2] for r in freeze['rows'][i][2:]):
            out['status']='WAIT_SEQUENTIAL_TIMING';return out
    t=s['trial'];p=s['paired']
    v=limits(s['calendar'],t['act'],t['wins'],p['changed'],p['saved'],p['lost'],
        p['only_inc']+p['only_trial'],p['net10'],alpha)
    out['estimates']=v
    # Require a strictly positive slack to avoid numerical threshold ambiguity.
    rules=dict(coverage=t['act']*10000>=s['calendar']*plan['coverage_bp'],
               absolute=v['action_lower'] is not None and v['action_lower']>plan['target_bp']/10000+1e-9,
               all_opportunities=v['net_lower']>1e-9,
               changed_only=v['changed_lower'] is not None and v['changed_lower']>1e-9)
    quality=blocks(reg,freeze,res,plan['coverage_bp'])
    need([sum(b[k] for b in quality['four']) for k in ('n','act','wins','net10')]==
         [s['calendar'],t['act'],t['wins'],p['net10']],'block_accounting')
    out['quality']=quality;rules.update(stable=quality['all_blocks'],brier=quality['no_worse_brier'])
    out['checks']=rules
    if reg['stage']!='FORWARD_SHADOW':out['status']='REPLAY_ONLY'
    else:
        out['diagnostic_pass']=all(rules.values())
        out['status']='AUDIT_ONLY' if out['diagnostic_pass'] else 'UNPROVEN'
    return out
def test():
    f=panel.fixture()
    plan=dict(scope='CONDITIONAL_LOWER_32',registry=sha(f[0]),booked=0,allocation_id=sha('example'),
              alpha_ppb=1000000,target_bp=3400,coverage_bp=3000)
    result=audit(*f,plan)
    need(result['status']=='REPLAY_ONLY' and not result['diagnostic_pass'],'no_fixture')
    u=result['quality']
    need(not u['all_blocks'] and [v['net10'] for v in u['four']]==[0,-10,0,17]
         and u['max_losing_acts']==2,'blocks')
    for k,value in [('registry',sha('other')),('booked',2),('alpha_ppb',0),('alpha_ppb',50000001),
                    ('coverage_bp',1),('target_bp',3000),('allocation_id','not_an_id')]:
        try:audit(*f,{**plan,k:value})
        except Invalid:pass
        else:raise Invalid('bad plan '+k)
    f[2]["rows"][1][2][4][1]=f[2]["rows"][1][3][4][1]=99
    f[3]['rows'][0][2][2]=199
    need(audit(*f,plan)['status']=='WAIT_SEQUENTIAL_TIMING','overlap')
    f=panel.fixture();f[3]['rows'][-1][2]='PENDING'
    need(audit(*f,plan)['status']=='WAIT_EVIDENCE','pending')
    cases={'hold':limits(600,0,0,0,0,0,0,0,.001),
           'same':limits(600,600,222,0,0,0,0,0,.001),
           'illustration':limits(600,600,202,300,90,53,0,370,.001),
           'wide':limits(50000,25000,10000,15000,4500,3000,0,15000,.001)}
    need(cases['hold']['action_lower'] is None and cases['same']['net_lower']==0
         and cases['illustration']['action_lower']<.34 and cases['wide']['action_lower']>.37
         and cases['wide']['changed_lower']>0 and cases['wide']['net_lower']>0,'bounds_selftest')
    return dict(synthetic=True,authorized=False,fixture=result,examples=cases,negative_checks=9)
def main():
    p=argparse.ArgumentParser();mx=p.add_mutually_exclusive_group(required=True)
    mx.add_argument('--selftest',action='store_true');mx.add_argument('--check')
    for name in ('calendar','frozen','settled','commit','budget'):p.add_argument('--'+name)
    a=p.parse_args()
    try:
        args=(a.calendar,a.frozen,a.settled,a.commit,a.budget)
        need((not any(args) if a.selftest else all(args)),'arguments')
        if a.selftest:r=test()
        else:r=audit(load(a.check),load(a.calendar),load(a.frozen),load(a.settled),a.commit,load(a.budget))
    except (OSError,ValueError,LookupError,TypeError,RecursionError,OverflowError) as err:
        print(json.dumps(dict(error=str(err) if isinstance(err,Invalid) else 'invalid_input',authorized=False)));return 1
    print(json.dumps(r,allow_nan=False,indent=2,sort_keys=True))
    return 2 if r.get('status','').startswith('WAIT_') else 0
if __name__=='__main__':raise SystemExit(main())
