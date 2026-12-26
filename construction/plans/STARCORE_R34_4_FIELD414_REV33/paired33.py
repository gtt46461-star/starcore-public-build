"""Read-only paired study of two forward32 shadow arms. Does not authorize a change."""
import forward32 as p
from lower32 import limits
from decision30 import need,obj,sha,load,Invalid,hit,digest
from copy import deepcopy
from collections import Counter
import argparse,json

def count():
    keys='n base trial saved lost changed common_act changed_act act_saved act_lost added removed net10'
    return Counter(dict.fromkeys(keys.split(),0))
def audit(plan,left,right,commit):
    obj(plan,'scope mode registered left right allocation_id alpha_ppb')
    digest(plan['allocation_id'])
    need(p.num(plan['alpha_ppb'],50000000)>0,'allowance')
    need(plan['scope']=='PAIRED_33' and plan['mode'] in ('ROUTER','FAMILY'),'plan')
    for z,k in ((left,'left'),(right,'right')):
        obj(z,'registration calendar frozen settled')
        need(digest(plan[k])==sha(z['registration']),'arm')
    a,b=left['registration'],right['registration']
    def single(x):
        return p.check(x['registration'],x['calendar'],x['frozen'],x['settled'],commit)
    base=single(left);trial=single(right)
    need(p.num(plan['registered'])<=min(a['registered'],b['registered']),'preregister')
    need(all(a[k]==b[k] for k in 'stage first last schedule incumbent threshold seeds exporters'.split()),'contract')
    need(a['run']!=b['run'] and a['selector']!=b['selector'],'separate')
    need(a['sources'][:2]==b['sources'][:2],'old_pair')
    if plan['mode']=='ROUTER':need(a['sources']==b['sources'],'menu_sources')
    need(not (set(a['sources']+b['sources']) & {a['selector'],b['selector']}),'source_role')
    for k in ('calendar','settled'):
        need(left[k]['rows']==right[k]['rows'],k)
    need(left['settled']['asof']==right['settled']['asof'],'asof')
    full=base['status']==trial['status']=='RECORDS_CONSISTENT'
    out=dict(stage=a['stage'],plan=sha(plan),scope=plan['scope'],mode=plan['mode'],commit=commit,
             status='PAIRED_ONLY' if full else 'WAIT_EVIDENCE',authorized=False,calendar=base['calendar'])
    seen=set()
    by={name:count() for name in ('both_miss','either_hit','all')}
    mix={}
    for v in ('left','right'):
        mix[v]=Counter(dict.fromkeys('no_correct ignored captured retained duplicates mixed concordant2 pairs'.split(),0))
    for x,z,r in zip(left['frozen']['rows'],right['frozen']['rows'],left['settled']['rows']):
        need(x[2]==z[2],'different_incumbent')
        if isinstance(x[2],list):p.seen_key(x[2][3],seen)
        if r[2]!='PENDING':p.seen_key(r[2][3],seen)
        l,t=x[3],z[3]
        for side in (l,t):
            if isinstance(side,list):p.seen_key(side[3],seen)
        if not isinstance(l,list) or not isinstance(t,list):continue
        need(l[5][:2]==t[5][:2],'old_actions')
        if plan['mode']=='ROUTER':need(l[5]==t[5],'menu_values')
        if not full:continue
        y=r[2][-1]
        miss=not any(hit(code,y) for _,code in l[5][:2])
        for name,row in [('left',l),('right',t)]:
            choices=sorted({a for _,a in row[5]})
            h=[hit(v,y) for v in choices]
            q=list(map(sum,zip(*(vec for key,vec in row[6]))))
            tab=mix[name]
            tab.update(duplicates=len(row[5])-len(choices),
                  no_correct=int(miss and not any(h)),ignored=int(miss and any(h) and not hit(row[7],y)),
                  captured=int(miss and hit(row[7],y)),retained=int(not miss and hit(row[7],y)))
            if 0<sum(h)<len(h):
                tab.update(mixed=1)
                for u in [q[i] for i,val in enumerate(h) if val]:
                    for v in [q[i] for i,val in enumerate(h) if not val]:
                        tab.update(concordant2=int(u>v)*2+int(u==v),pairs=1)
        hb,ht=hit(l[7],y),hit(t[7],y)
        c,d=l[8],t[8];lc,ld=hit(c,y),hit(d,y);both=bool(c and d)
        for bucket in (by['all'],by['both_miss' if miss else 'either_hit']):
            bucket.update(n=1,base=hb,trial=ht,changed=int(l[7]!=t[7]),saved=int(ht>hb),lost=int(ht<hb),
                common_act=int(both),changed_act=int(both and c!=d),
                act_saved=int(both and ld>lc),act_lost=int(both and ld<lc),
                added=int(d>0 and not c),removed=int(c>0 and not d),
                net10=10*(ld-lc)-3*(int(d>0)-int(c>0)))
    if not full:return out
    for name,r in by.items():
        need(r['trial']-r['base']==r['saved']-r['lost'] and r['saved']+r['lost']<=r['changed'],'decomposition')
    need(by['all']['n']==out['calendar'] and all(by['all'][k]==by['both_miss'][k]+by['either_hit'][k] for k in by['all']),'sums')
    need(by['all']['net10']==trial['paired']['net10']-base['paired']['net10'],'incumbent_delta')
    for name,res in (('left',base),('right',trial)):
        m=mix[name]
        need(m['captured']+m['ignored']+m['no_correct']==by['both_miss']['n'] and
             m['retained']+m['captured']==by['all']['base' if name=='left' else 'trial'],'capture')
        m['pair_weighted_rank']=round(m['concordant2']/(2*m['pairs']),9) if m['pairs'] else None
        m['act']=res['trial']['act'];m['wins']=res['trial']['wins']
    for i in range(1,out['calendar']):
        if left['settled']['rows'][i-1][2][2]>=min(x['frozen']['rows'][i][j][2] for x in (left,right) for j in (2,3)):
            out['status']='WAIT_SEQUENTIAL_TIMING';return out
    r=by['all'];m=mix['right']
    bound=limits(r['n'],m['act'],m['wins'],r['changed_act'],r['act_saved'],r['act_lost'],
          r['added']+r['removed'],r['net10'],plan['alpha_ppb']*1.e-9)
    out.update(groups=by,diagnostics=mix,direct_bounds=bound)
    return out
def pack():
    *data,commit=p.fixture()
    left=dict(zip(['registration','calendar','frozen','settled'],data))
    right=deepcopy(left);b=right['registration']
    b.update(run=sha('armB'),selector=sha('modelB'))
    for i,(_,_,inc,row) in enumerate(right['frozen']['rows']):
        row[0]=b['selector'];row[3]=sha(['new',i]);row[4][0]=sha(['state_new',i])
        if i in (0,2,3,5):
            for k,q in row[6]:q.reverse()
            codes=sorted({a for _,a in row[5]})
            row[7],row[8]=p.pick(codes,list(map(sum,zip(*(q for k,q in row[6])))),len(b['seeds']),b['threshold'])
    plan=dict(scope='PAIRED_33',mode='ROUTER',registered=0,left=sha(data[0]),right=sha(b),allocation_id=sha('test_only'),alpha_ppb=1000000)
    bind(plan,right)
    return plan,left,right,commit
def bind(plan,right):
    plan['right']=sha(right['registration'])
    for k in ('calendar','frozen','settled'):right[k]['registry']=plan['right']
def test():
    f=pack();out=audit(*f);a=f[2];left=f[1]
    side=a['frozen']['rows'][0][3]
    side[5][3][1],side[5][2][1]=side[5][2][1],side[5][3][1]
    a['registration']['sources'][3]=side[5][3][0]=sha('familyB')
    for row in a['frozen']['rows']:row[3][5][3][0]=sha('familyB')
    f[0]['mode']='FAMILY';bind(f[0],a);family=audit(*f)
    need(out['groups']==family['groups'],'relabel')
    for t in (a,left):t['settled']['rows'][-1][2]='PENDING'
    wait=audit(*f);need(wait['status']=='WAIT_EVIDENCE' and 'groups' not in wait,'pending')
    a1,a2,a3,k=pack()
    for t in (a2,a3):
        t['frozen']['rows'][1][2][4][1]=t['frozen']['rows'][1][3][4][1]=99
        t['settled']['rows'][0][2][2]=199
    overlap=audit(a1,a2,a3,k)
    need(overlap['status']=='WAIT_SEQUENTIAL_TIMING' and 'direct_bounds' not in overlap,'overlap')
    rejected=[]
    for kind in ('preregister','different_incumbent','separate','contract','old_pair','old_actions','menu_values',
                 'menu_sources','settled','asof','duplicate_receipt','arm','source_role','plan','allowance','integer'):
        plan,l,r,c=pack();b=r['registration'];row=r['frozen']['rows'][0]
        if kind=='integer':plan['alpha_ppb']=50000001
        if kind=='allowance':plan['alpha_ppb']=0
        if kind=='plan':plan['scope']='self'
        if kind=='separate':b['run']=l['registration']['run']
        if kind=='preregister':plan['registered']=2
        if kind=='different_incumbent':row[2][5]=0
        if kind=='duplicate_receipt':row[3][3]=l['frozen']['rows'][0][3][3]
        if kind=='contract':b['threshold']+=1
        if kind=='asof':r['settled']['asof']+=1
        if kind=='settled':r['settled']['rows'][0][2][-1][:2]=[1,0]
        if kind=='old_actions':row[3][5][0][1],row[3][5][1][1]=row[3][5][1][1],row[3][5][0][1]
        if kind=='menu_values':row[3][5][3][1],row[3][5][2][1]=row[3][5][2][1],row[3][5][3][1]
        if kind in ['old_pair','menu_sources','source_role']:
            ix=0 if kind=='old_pair' else 3
            b['sources'][ix]=sha('another') if kind!='source_role' else l['registration']['selector']
            for _,_,_,t in r['frozen']['rows']:t[5][ix][0]=b['sources'][ix]
            if kind=='source_role':plan['mode']='FAMILY'
        bind(plan,r)
        if kind=='arm':plan['right']=plan['left']
        try:audit(plan,l,r,c)
        except Invalid as e:
            need(str(e)==kind,kind+' received '+str(e));rejected.append(kind)
        else:raise Invalid('accepted '+kind)
    return dict(synthetic=True,authorized=False,rejected=rejected,paired=out,family=family,wait=wait,overlap=overlap)
def main():
    cli=argparse.ArgumentParser();q=cli.add_mutually_exclusive_group(required=True)
    q.add_argument('--check');q.add_argument('--selftest',action='store_true')
    for k in ('left','right','commit'):cli.add_argument('--'+k)
    a=cli.parse_args()
    try:
        need((not any([a.left,a.right,a.commit]) if a.selftest else all([a.left,a.right,a.commit])),'args')
        r=test() if a.selftest else audit(load(a.check),load(a.left),load(a.right),a.commit)
    except (OSError,LookupError,TypeError,ValueError,OverflowError,RecursionError) as e:
        print(json.dumps(dict(authorized=False,error=str(e) if isinstance(e,Invalid) else 'invalid_input')));return 1
    print(json.dumps(r,indent=2,sort_keys=True,allow_nan=False))
    return 2 if r.get('status','').startswith('WAIT_') else 0
if __name__=='__main__':raise SystemExit(main())
