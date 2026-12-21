package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;

/** A matched panel determined by times and availability, never by the
 * target value or a proposed syntax. For a given issue the recent donor
 * and the spread donor must both be available; missing endpoints are
 * left missing. A TRAIN result can enter at its chronological block close
 * only. No SELECT outcome can be used for synthesis. */
final class LagPairsR24 implements LagCalendarR24.Listener {
    final ReplayDatasetR27 data;
    final int from,end;
    final int[] cut,anchor,horizon,prior,near,far,early,support=new int[3];
    final LagWordR24.Coordinates visible;
    int count,late,breaks,delayed,unresolved;
    LagPairsR24(ReplayDatasetR27 d,int begin,int limit){
        require(begin>=0&&limit>begin+3&&limit<d.size()&&limit<=10000
                &&ReplayEvaluatorR27.allowedRowsR24(limit)==limit);
        data=d;from=begin;end=limit;
        cut=new int[]{from,from+(end-from)/3,from+2*(end-from)/3,end};
        anchor=new int[end];horizon=new int[end];prior=new int[end];near=new int[end];far=new int[end];early=new int[end];
        var clock=new LagCalendarR24(d,d.draws,limit,1,edge(0,1),false);
        visible=clock.path;
        for(int t=0;t<end;t++){
            if((t&127)==0)CooperativeContinuationR26.poll();
            clock.advance(t,this);
            if(t<from)continue;
            int cutAt=cut[fold(t)+1];
            if(!RankRepairR24.known(d,t,cutAt)){unresolved++;continue;}
            int a=clock.anchor,g=clock.horizon;
            if(a<0)continue;
            // Phase-lock each pair to physical ages. The far age covers
            // successive doublings, at the same resolution as issuance.
            int max=a-g-visible.start;
            if(max<16)continue;
            int j=16;
            while(j<LagCalendarR24.AGES.length&&LagCalendarR24.AGES[j]<=max)j++;
            int v=a-((t*11+5)&15),w=a-LagCalendarR24.AGES[16+((t*97+3)%(j-16))];
            require(w<v&&v<=a&&w-g>=visible.start&&g>0&&d.ordinals[a]+g==d.ordinals[t]
                    &&d.ordinals[w]-d.ordinals[w-g]==g&&d.ordinals[v]-d.ordinals[v-g]==g);
            if(!visible.disclosed[v]||!visible.disclosed[v-g]||!visible.disclosed[w]||!visible.disclosed[w-g]
                    ||!d.causal.label(v)||!d.causal.label(w))continue;
            anchor[count]=a;horizon[count]=g;prior[count]=t;
            near[count]=v;far[count]=w;early[count]=visible.start;
            count++;support[fold(t)]++;
            if(g>1)delayed++;
        }
    }
    public void boundary(int t){breaks++;}
    public void settle(int i,int t){if(t-i>1)late++;}
    int fold(int t){return t<cut[1]?0:t<cut[2]?1:2;}
    static boolean canUse(ReplayDatasetR27 d,int t,int endpoint,long at){
        return endpoint>=0&&endpoint<t&&!d.causal.placeholder(endpoint)
                &&(d.legacyIdentityR31||d.recordedDrawKnownByR341(endpoint,at));
    }
    /** Build once after disclosure. Never infer past availability from
     * an endpoint's presence at extraction time. A word can first be
     * assembled for an old anchor after a late interior row arrives. */
    final class Cursor {
        final LagWordR24 code;
        final LagWordR24.Coordinates path;
        Cursor(long word){
            code=new LagWordR24(word);path=code.new Coordinates(visible);
        }
        boolean ok(int a,int t,int start,long at){
            if(a-start<code.span)return false;
            // Past and future anchors are in separate segments after a gap.
            // The taken times are monotone inside a segment.
            if(path.built[a])return true;
            for(int k=0;k<code.length;k++)
                if(!canUse(data,t,a-code.u[k],at)||!canUse(data,t,a-code.v[k],at))return false;
            path.start=start;
            return path.prepare(a);
        }
    }
    LagContrastR24 evaluate(long word,boolean oriented){
        var trial=new LagContrastR24(oriented);var c=new Cursor(word);
        for(int i=0;i<count;i++){
            if((i&63)==0)CooperativeContinuationR26.poll();
            int a=anchor[i],t=prior[i],g=horizon[i],start=early[i];
            long at=data.causal.before(t);int v=near[i],w=far[i];
            if(!c.ok(a,t,start,at)||!c.ok(v-g,t,start,at)||!c.ok(w-g,t,start,at))continue;
            int j=fold(t);
            trial.begin(c.path,a,t);
            trial.donor(c.path,a,v-g,v,j,false);
            trial.donor(c.path,a,w-g,w,j,true);
        }
        return trial;
    }
    Map<String,Object> report(){
        var m=new LinkedHashMap<String,Object>();
        m.put("cuts",cut.clone());m.put("pairs",count);m.put("support",support.clone());
        m.put("disclosures",Arrays.asList(late,delayed,breaks,unresolved));
        return m;
    }
}
