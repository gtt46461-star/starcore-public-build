"""固定 all 路线入选时点，计算自然与慢动作的事后可达上界。仅作诊断。
known 仅计已知。all_miss / all_hit 令每个未知期的两路同时失手 / 命中。
depth=24 静态过滤当前动作，不改变既有模型状态。计数从不因日期或未选期重置。
min_changes_at_min_longest 仅保证达到理论最短最长连失，未要求同时最大化命中。
min_outside_for_six 是在允许任意菜单内切换时，仍需在双失期补入正确动作的最少次数。
"""
import csv
from pathlib import Path

ROOT=Path(__file__).resolve().parent

def hit(action,y):
    p,*nums=map(int,action.split('-'))
    assert 1<=p<=10 and len(nums)==len(set(nums))==3 and 1<=min(nums)<=max(nums)<=10
    return int(y[p-1] in nums)

def lengths(seq):
    return [len(z) for z in ''.join(map(str,seq)).split('1')]

def minimum(events,limit,external=False):
    """DP 状态为当前连续失手数。先最少外援，再最少菜单内更改。"""
    states={0:(0,0)}
    for base,alt in events:
        choices=[(base,0,0)]
        if base==0 and alt==1:
            choices.append((1,0,1))
        if external and not (base or alt):
            choices.append((1,1,0))
        nxt={}
        for s,(e,c) in states.items():
            for win,a,b in choices:
                j=0 if win else s+1
                if j>limit:
                    continue
                cost=(e+a,c+b)
                if j not in nxt or cost<nxt[j]:
                    nxt[j]=cost
        states=nxt
    return min(states.values(),default=None)

def summary(mode,rows,depth,case,unknown):
    events=[]
    missing=0
    for r in rows:
        a=r['selected']
        if not a or int(r['depth'])<depth:
            continue
        assert a in (r['natural'],r['slow'])
        other=r['slow'] if a==r['natural'] else r['natural']
        if not r['truth']:
            missing+=1
            if unknown is not None:
                events.append((unknown,unknown))
            continue
        y=list(map(int,r['truth'].split('-')))
        assert sorted(y)==list(range(1,11))
        events.append((hit(a,y),hit(other,y)))
    baseline=[u for u,v in events]
    oracle=[max(u,v) for u,v in events]
    common=lengths(oracle)
    peak=max(common)
    count=minimum(events,peak)
    assert count and count[0]==0 and minimum(events,peak-1) is None
    # Every disjoint seven-miss block requires one rescue. Repairing the 7th,
    # 14th, ... miss of each common run attains the bound with the oracle.
    rescue=sum(m//7 for m in common)
    outside,swaps=minimum(events,6,True)
    assert outside==rescue and ((minimum(events,6) is None)==bool(rescue))
    return dict(clock=mode,depth=depth,case=case,unknown=missing,n=len(events),
                hits=sum(baseline),longest=max(lengths(baseline)),oracle_hits=sum(oracle),
                min_changes_for_oracle_hits=sum(oracle)-sum(baseline),min_longest=peak,
                min_changes_at_min_longest=count[1],common_runs_over_six=sum(m>6 for m in common),
                min_outside_for_six=rescue,min_inside_at_min_outside_for_six=swaps)

def main():
    out=[]
    for mode in ('due_1000','seen_1000'):
        with (ROOT/('lane_'+mode+'.csv')).open(encoding='utf-8-sig',newline='') as f:
            rows=list(csv.DictReader(f))
        assert all(a['issue']<b['issue'] for a,b in zip(rows,rows[1:]))
        for depth in (12,24):
            for case,unknown in [('known',None),('all_miss',0),('all_hit',1)]:
                out.append(summary(mode,rows,depth,case,unknown))
    with (ROOT/'ceiling.csv').open('w',encoding='utf8',newline='') as f:
        w=csv.DictWriter(f,out[0]);w.writeheader();w.writerows(out)
    print(len(out),'aggregate bounds verified')

if __name__=='__main__':
    main()
