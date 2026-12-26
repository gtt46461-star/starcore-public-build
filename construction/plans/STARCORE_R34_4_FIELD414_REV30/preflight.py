#!/usr/bin/env python3
"""Exact necessary-event bound for the registered simulated design, plus continuity in retained data."""
from datetime import date
from hashlib import file_digest
from math import comb,isclose
import sys,json,zipfile
from quality import streak,need,ZIP
def upper_tail(total,k,p):
    return sum(comb(total,i)*p**i*(1-p)**(total-i) for i in range(k,total+1))
def design():
    # A one-sided 95% lower limit >= .70 by inversion.
    k=min(j for j in range(21) if upper_tail(20,j,.70)<=.05)
    m=max(j for j in range(61) if 1-upper_tail(60,j+1,.15)<=.05)
    need(k==18 and isclose(streak(7,.34),1-.66**7) and streak(6,.3)>.99999999,'no seven losses')
    s={str(p):streak(250,p) for p in (.30,.34,.37,.40,.51)}
    return dict(scope='SYNTHETIC_NECESSARY_EVENT_ONLY',signal_min=k,null_max=m,
         survive_first_250=s,ideal_pass_upper=upper_tail(20,k,s['0.51']))
def analyze(path):
    with open(path,'rb') as f:need(file_digest(f,'sha256').hexdigest()==ZIP,'snapshot')
    with zipfile.ZipFile(path) as z:
        d=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
        v=json.loads(z.read('R30_REPORT.json'))['lifecycleEvidenceR31']['evidenceContractR31']
    pre=v.get('value',v)['registration']['preflight']
    result=design()
    need(result['signal_min']==pre['minimumDetectedForPowerLower95']
       and isclose(result['ideal_pass_upper'],pre['probabilityOfMeetingDesignUpperBound'],rel_tol=1e-11)
       and isclose(result['survive_first_250']['0.51'],pre['probabilityCeilingFromStreakAlone']),'preflight mismatch')
    rows=sorted(next(x['rows'] for x in d['recentEvidence'] if x['table']=='draws'),key=lambda x:x['issue'])
    runs=[];series=[];opens=[];seen=[]
    for row in rows:
        k=row['issue']
        need(len(k)==12 and 1<=int(k[8:])<=1440,'issue')
        t=date.fromisoformat(k[:8]).toordinal()*1440+int(k[8:])
        need(not series or t>series[-1],'non-increasing')
        if not series or t>series[-1]+1:runs.append(0)
        series.append(t);runs[-1]+=1
        seen.append(int(row['first_seen_at']));opens.append(int(row['open_time']))
    bounds={}
    for k in (12,20,24,64,240,500,720,1200,3400):
        shape=sum(max(0,n-k+1) for n in runs)
        prior=sum(max(0,n-k) for n in runs)
        visible=sum(t-series[i-k]==k and max(seen[i-k:i])<opens[i]-5000 for i,t in enumerate(series) if i>=k)
        bounds[str(k)]=dict(endpoints=shape,prior=prior,visible=visible)
    return dict(retained=len(series),span=series[-1]-series[0]+1,segments=len(runs),
            longest=max(runs),tail=runs[-1],windows=bounds,design=result)
if __name__=='__main__':print(json.dumps(analyze(sys.argv[1]),indent=2))
