import sys,copy,json
from pathlib import Path as P
ROOT=P(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'patch'))
from wave_identity24 import attach
def run(src):
    pin=json.loads((src/'release/field211_plan_binding.json').read_bytes())
    b=(src/'tools/r344/build_identity.py').read_text()
    if 'repairWaveR344' in b or 'doc = attach_execution(root,json.loads(result))'not in b:raise ValueError('binding drift')
    header=dict(source_dirty=False,source_commit='1'*40,source_tree='2'*40,fieldRepair211=pin)
    bad=0
    for i in range(1,11):
        w='W%02d'%i;parent=None if i==1 else '3'*64
        keys=dict(W=w,APP_COMMIT='1'*40,APP_TREE='2'*40,PLAN_COMMIT='4'*40,PLAN_SUM='5'*64,CONTRACT_SUM='6'*64,PARENT_LOCK_SUM=parent or '')
        p=dict(repairWave=w,planCommit='4'*40,planSha256='5'*64,contractSha256='6'*64,transportStage='B12',parentReceipt=parent)
        if attach(header,p,keys)['repairWaveR344']!=p:raise AssertionError(w)
        for k,v in [('parentReceipt','a'*64),('repairWave','B11'),('planCommit','b'*40),('contractSha256','c'*64),('planSha256','d'*64),('transportStage','B11'),('extra',True),('source_dirty',True),('source_tree','f'*40)]:
            x=p.copy();doc=copy.deepcopy(header)
            if k in header:doc[k]=v
            else:x[k]=v
            try:attach(doc,x,keys)
            except ValueError:bad+=1
            else:raise AssertionError(k)
    return dict(scope='HEADER_ADAPTER_ONLY',oldBatch=pin['repairBatch'],transport=pin['transportStage'],waves=10,rejected=bad,signed=False)
if __name__=='__main__':print(json.dumps(run(P(sys.argv[1])),indent=2,sort_keys=True))
