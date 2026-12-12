"""Synthetic contract tests. No artifacts from these tests may be used for APK acceptance."""
import copy,sys,json
from pathlib import Path as P
U=P(__file__).resolve().parents[1]
sys.path.insert(0,str(U/'tools'))
import journey24 as j
def rows(source='1'*40):
    out=[]
    for i,lane in enumerate(j.ROUTES):
        b=100+i;pos=1+i;y=pos;hit=int(y in (1,3,6));time=1000000+60000*i
        x=dict(source=source,route=lane,base='20261212%04d'%b,target='20261212%04d'%(b+1),usedFor='20261212%04d'%(b+2),
          externalCalls=0,mode='ISOLATED_APP',authority=4,atCommit=4,enabled=True,position=pos,numbers=[1,3,6],actual=y,hit=hit,
          ledgerPosition=pos,ledgerNumbers=[1,3,6],draw=list(range(1,11)),tradeId=b,openAt=time,baseOpen=time-60000,
          requestAt=time-59800,canonicalAt=time-59000,commitObservedAt=time-58990,knownAt=time+100,settledAt=time+900,
          postedAt=time+1200,updatedAt=time+1500,usedAt=time+2000,nextOpenAt=time+60000,
          action='BET',gate='DecisionGateEngine.decideV51B12',writer='DbStore.insertAuthorizedTradeWithinCanonicalR915',
          canonicalRows=1,tradeRows=1,terminalRows=1,learningUpdates=1)
        for k in 'history space snapshot actionHash auth model certificate learningBase nextModel'.split():x[k]=j.h('simulation',lane,k)
        c=j.h('R36_CANONICAL',x['target'],x['base'],x['history'],x['space'],x['snapshot'],x['actionHash'],x['auth'])
        d=j.h('R815_DRAW_V2',x['target'],*x['draw'])
        o=j.h(j.h('R36_OOS_PROVENANCE',c,x['snapshot'],x['space'],x['history'],d,x['knownAt']),y,hit)
        r=j.h('R36_REAL',b,d,y,hit);s=j.h('R36_SETTLEMENT',d,o,r,'COMPLETED')
        x.update(canonical=c,drawHash=d,oos=o,real=r,terminal=s,feedbackTerminal=s,commitCertificate=x['certificate'],
                 predictionModel=x['model'],consumedModel=x['nextModel'],ledgerAuth=x['auth'])
        out.append(x)
    return out
def run():
    a=rows();j.verify(a,'1'*40);n=0
    bad=dict(action='SHADOW',mode='DEVICE',externalCalls=1,authority=5,enabled=False,canonicalRows=2,tradeRows=True,
             terminalRows=0,learningUpdates=2,commitObservedAt=9999999,settledAt=1,updatedAt=1,usedFor='202612120001',
             draw=[2]*10,ledgerPosition=9,ledgerNumbers=[1,4,6],numbers=[1,1,2],position=0,hit=False,source='3'*40,gate='legacy')
    bad.update(dict.fromkeys('history actionHash auth certificate drawHash canonical oos real terminal feedbackTerminal consumedModel ledgerAuth predictionModel'.split(),j.h('wrong')))
    for i in range(4):
        for k,v in bad.items():
            x=copy.deepcopy(a);x[i][k]=v
            try:j.verify(x,'1'*40)
            except ValueError:n+=1
            else:raise AssertionError(k)
    return dict(scope='ISOLATED_FORMAT_ONLY',routes=4,rejected=n)
if __name__=='__main__':print(json.dumps(run(),indent=2))
