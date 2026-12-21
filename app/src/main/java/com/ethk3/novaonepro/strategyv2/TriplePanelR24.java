package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;

/**
 * Formation only. Each historical one-step transition belongs to one
 * physical TRAIN block. Outcomes are eligible only by its close. Deposits
 * usable at that close are distinguished from designs actually available
 * before issue. The latter mask is used for the final transfer veto.
 * There are no chronological hits or stakes in this table.
 */
final class TriplePanelR24 {
    final ReplayDatasetR27 d;
    final int from,end;
    final int[] cuts,start,available=new int[3],atIssue=new int[3];
    final byte[] released;
    final LagWordR24.Coordinates path;
    TriplePanelR24(ReplayDatasetR27 data,int lo,int stop){
        require(lo>=0&&stop>lo+6&&stop<data.size()&&stop<=10000&&ReplayEvaluatorR27.allowedRowsR24(stop)==stop);
        d=data;from=lo;end=stop;
        cuts=new int[]{lo,lo+(stop-lo)/3,lo+(stop-lo)*2/3,stop};
        start=new int[stop];released=new byte[stop];
        path=new LagWordR24(LagWordR24.edge(0,1)).new Coordinates(d,stop);
        long before=-1;
        for(int i=0;i<stop;i++){
            if((i&127)==0)CooperativeContinuationR26.poll();
            long at=d.causal.before(i);
            if(i>0)start[i]=!d.consecutive(i,1)||!d.legacyIdentityR31&&(at<=before||before<=0)?i:start[i-1];
            before=at;
            for(int b=0;b<3;b++){
                int to=cuts[b+1];
                if(i<to&&LagPairsR24.canUse(d,to,i,d.causal.before(to)))released[i]|=1<<b;
            }
            if(released[i]!=0)path.release(i);
        }
        for(int t=from;t<end;t++)if(valid(t)){
            int b=partOf(t);available[b]++;
            if(issued(t,t-1))atIssue[b]++;
        }
    }
    int partOf(int t){return t<cuts[1]?0:t<cuts[2]?1:2;}
    boolean valid(int t){
        if(t-1<start[t]||!d.causal.label(t))return false;
        int flag=1<<partOf(t);
        return (released[t]&released[t-1]&flag)!=0;
    }
    boolean issued(int t,int i){return LagPairsR24.canUse(d,t,i,d.causal.before(t));}
    boolean ready(int t,TripleRuleR24 rule){
        if(t-1-start[t]<rule.span||!valid(t))return false;
        int bit=1<<partOf(t);
        for(int i=0;i<rule.count;i++)if((released[t-1-rule.offsets[i]]&bit)==0)return false;
        return true;
    }
    boolean timely(int t,TripleRuleR24 rule){
        for(int i=0;i<rule.count;i++)if(!issued(t,t-1-rule.offsets[i]))return false;
        return true;
    }
    // An operand is unavailable rather than false if either endpoint
    // cannot be read at this close. The dictionary sees only block one.
    int sign(int t,int atom){
        require(t>=from&&t<cuts[1]);
        int a=t-1,u=a-LAG[first(atom)],v=a-LAG[second(atom)];
        if(Math.min(u,v)<start[t]||!valid(t)||(released[u]&released[v]&1)==0)return 0;
        int[] src=VERTICES[slot(atom)],row=d.draws[u];int base=K*v-1;
        return 1-2*bit(type(atom),slot(atom),path.inverse[base+row[src[0]]],
                path.inverse[base+row[src[1]]],path.inverse[base+row[src[2]]]);
    }
    int response(int t,int p){return path.inverse[K*(t-1)+d.draws[t][p]-1];}
    TripleContrastR24 inspect(long id,boolean turn){
        var r=new TripleRuleR24(id);var f=new TripleRuleR24.Frame();
        var c=new TripleContrastR24();
        for(int t=from;t<end;t++){
            if((t&127)==0)CooperativeContinuationR26.poll();
            if(!ready(t,r))continue;
            f.read(r,path,t-1,turn);
            c.observe(partOf(t),f,d.draws[t],timely(t,r));
        }
        return c;
    }
    Map<String,Object> record(){
        var x=new LinkedHashMap<String,Object>();
        x.put("cuts",cuts.clone());x.put("transitions",available.clone());x.put("before",atIssue.clone());
        return x;
    }
}
