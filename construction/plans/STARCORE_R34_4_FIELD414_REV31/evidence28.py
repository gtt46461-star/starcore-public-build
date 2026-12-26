#!/usr/bin/env python3
"""A conservative independent audit example. Read-only, never signs an asset or adjusts live policy."""
from pathlib import Path
import json,math,argparse,re
LAMBDAS=tuple(2.**(-i) for i in range(10))
def need(x,msg):
    if not x:raise ValueError(msg)
def radii(n,serial,span):
    # Half to ACT quality, half to the paired per-slot improvement. One simultaneous bound per stream.
    need(min(n,serial)>0,'n')
    budget=.05/(serial*(serial+1))/2
    return min(math.log(len(LAMBDAS)/budget)/(n*t)+t*(span**2)/8 for t in LAMBDAS)
def unique(pairs):
    obj=dict(pairs)
    need(len(obj)==len(pairs),'duplicate keys')
    return obj
def identity(h):return isinstance(h,str) and re.fullmatch('[0-9a-f]{64}',h)
def count(x):return type(x)==int and x>0
def arm(row,policy):
    need(row['policy']==policy,'replacement')
    if row['decision']=='HOLD':
        need(row['hit'] is None and row['p'] is None,'hold outcome')
        return 0,0,0
    need(row['decision']=='ACT' and type(row['hit'])==int and row['hit'] in (0,1),'decision')
    p=row['p']
    need(type(p) in (int,float) and 0<=p<=1,'probability')
    return 1,row['hit'],p
def assess(register,rows):
    need(register['role']=='SHADOW_CHECK_ONLY','role')
    serial=register['serial'];start=register['start'];end=register['through']
    a=register['candidate'];b=register['control'];stamp=register['registered_at']
    need(identity(a) and identity(b) and a!=b,'policy')
    need(all(count(i) for i in (serial,start,end,stamp)) and end>=start,'range')
    # Registered target is the base requested level, not a target chosen after scoring.
    n=hits=k=0;gain=brier=diff=0.;loss_run=longest=0
    blocks=[];block_n=block_h=0
    for r in rows:
        need(r['ordinal']==start+n and type(r['ordinal'])==int and r['ordinal']<=end,'calendar')
        t=[r[i] for i in ('frozen_at','cutoff','outcome_at')]
        need(all(count(x) for x in t) and stamp<t[0]<t[1]<=t[2],'timing')
        need(r['complete'] is True and r['serial']==serial and type(r['serial'])==int,'missing')
        x,h,p=arm(r['candidate'],a)
        y,j,_=arm(r['control'],b)
        diff+=x*(h-.30)-y*(j-.30)
        n+=1;k+=x;hits+=h;block_h+=h;block_n+=x;stamp=t[2]
        if x:
            brier+=(h-p)**2;gain+=(h-.30)**2-(h-p)**2
            loss_run=0 if h else loss_run+1;longest=max(longest,loss_run)
        if n%720==0 or start+n-1==end:
            blocks.append([block_h,block_n]);block_h=block_n=0
    need(n==end-start+1,'partial')
    lc=max(0,hits/k-radii(k,serial,1)) if k else None
    ld=max(-1,diff/n-radii(n,serial,2))
    return dict(role=register['role'],authorized=False,opportunities=n,act=k,hits=hits,
        rate=hits/k if k else None,coverage=k/n,blocks720=blocks,longest_loss=longest,
        selected_brier=brier/k if k else None,brier_gain_over_30=gain/k if k else None,
        paired_delta=diff/n,act_mean_lower=lc,paired_mean_lower=ld,
        evidence_only='TWO_BOUNDS_MET' if lc and lc>.34 and ld>0 else 'NOT_ESTABLISHED')
def demo():
    hdr=dict(role='SHADOW_CHECK_ONLY',candidate='a'*64,control='b'*64,serial=1,start=1,through=5000,registered_at=1)
    def sample(i):
        return dict(ordinal=i,serial=1,complete=True,frozen_at=4*i,cutoff=4*i+1,outcome_at=4*i+2,
            candidate=dict(policy='a'*64,decision='ACT',hit=int(i%10<5),p=.50),
            control=dict(policy='b'*64,decision='ACT',hit=int(i%10<3),p=.30))
    rows=[sample(i) for i in range(1,5001)]
    first=assess(hdr,rows)
    need(first['evidence_only']=='TWO_BOUNDS_MET' and not first['authorized'],'positive')
    def reject(field,bad):
        r=sample(2);r.update({field:bad})
        try:assess(hdr,[rows[0],r]+rows[2:])
        except ValueError:return
        raise ValueError('false accept '+field)
    for key,bad in [('ordinal',1),('ordinal',3),('frozen_at',9),('complete',False),('serial',2),
           ('candidate',dict(rows[1]['candidate'],policy='b'*64)),('candidate',dict(rows[1]['candidate'],p=-1)),
           ('candidate',dict(rows[1]['candidate'],decision='HOLD'))]:reject(key,bad)
    for r in rows:r['candidate'].update(decision='HOLD',hit=None,p=None)
    hold=assess(hdr,rows);need(hold['rate'] is None and hold['evidence_only']=='NOT_ESTABLISHED','no samples')
    return dict(scope='PLANNING_NOT_PRODUCTION',first_serial=1,one_sided_ACT_margin={str(n):round(radii(n,1,1),8) for n in (209,250,600,1500,3000,5000,10000,20000)},
        paired_margin_5000=round(radii(5000,1,2),8),selftest='8 invalid streams rejected, hold and positive checked')
if __name__=='__main__':
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument('--registry',type=Path);ap.add_argument('--events',type=Path)
    ap.add_argument('--selftest',action='store_true')
    args=ap.parse_args()
    if args.selftest and not args.registry and not args.events:
        print(json.dumps(demo(),indent=2))
    elif args.registry and args.events and not args.selftest:
        try:
            hdr=json.loads(args.registry.read_text('utf8'),object_pairs_hook=unique)
            with args.events.open(encoding='utf8') as f:
                result=assess(hdr,(json.loads(r,object_pairs_hook=unique) for r in f))
        except (ValueError,KeyError,TypeError,OSError,OverflowError) as e:
            raise SystemExit('INCOMPLETE OR INVALID '+str(e))
        print(json.dumps(result,indent=2))
        if result['evidence_only']!='TWO_BOUNDS_MET':raise SystemExit(2)
    else:ap.error('choose --selftest or both --registry and --events')
