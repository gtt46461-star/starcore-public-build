package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.TimingCreditR24.Counts;
import static com.ethk3.novaonepro.strategyv2.CircuitTimingR24.History;

/**
 * Predict the reliability of the selected triple, then price the *timing*
 * of using it. Quantile schedules have memory. Each separate schedule
 * advances whether its score wins or not. Also preview each score against
 * the actual mixed history. Only the same timely event can pay either
 * comparison. Evidence is local to this model and cannot qualify it.
 */
final class WindowTimingR24 {
    static final String ABI="R24_SCHEDULE_CREDIT_1";
    static final int WORK=65536;
    static final class Account {
        final Counts own=new Counts(),common=new Counts();
        int changed,used;
        double proper;
        void record(boolean a,boolean b,boolean c,boolean d,int hit,boolean altered,
                    boolean chosen,double sq){
            own.compare(a,b,hit);common.compare(c,d,hit);
            if(altered)changed++;if(chosen)used++;
            proper+=sq;
        }
        List<Object> values(int horizon){
            return Arrays.asList(horizon,own.values(),common.values(),changed,used,proper);
        }
        void verify(int cap){
            own.verify();common.verify();
            require(own.paid==common.paid&&own.paid<=cap&&changed<=own.paid&&used<=changed
                    &&common.changes()<=changed&&Math.abs(proper)<=changed+1.e-8);
        }
    }
    static final class Log {
        final Account live=new Account();
        final DirectionalTimingR24.Log direction=new DirectionalTimingR24.Log();
        final Account[] bands=new Account[MARKS.length];
        int opened,adaptive;
        Log(){Arrays.setAll(bands,i->new Account());}
        Map<String,Object> record(){
            var m=new LinkedHashMap<String,Object>();
            m.put("version",ABI);m.put("issued",opened);m.put("adjusted",adaptive);
            m.put("actual",live.values(0));var data=new ArrayList<Object>();
            for(int i=0;i<bands.length;i++)data.add(bands[i].values(MARKS[i]));
            m.put("bands",data);m.put("direction",direction.values());return m;
        }
        void check(int issued,int settled,int[] supported){
            live.verify(settled);int used=0;
            require(adaptive<=opened&&opened==issued&&live.own.paid==settled
                    &&live.changed==live.used&&live.used<=adaptive&&adaptive-live.used<=issued-settled);
            for(int j=0;j<bands.length;j++){
                var b=bands[j];b.verify(settled);
                require(b.own.paid==supported[j]);used+=b.used;
            }
            require(used==live.used);
        }
    }
    static final class Head {
        final TimingResponseR24 model=new TimingResponseR24();
        final TimingCreditR24 separate=new TimingCreditR24(),common=new TimingCreditR24();
        final History clock=new History();
        final DirectionalTimingR24.Pair sides=new DirectionalTimingR24.Pair();
        final Account log;
        double probability;
        boolean ready,other,preview;
        Head(Account a){log=a;}
        void clear(){
            clock.reset();sides.clear();model.clear();separate.clear();common.clear();ready=false;
        }
        double score(){
            // Evidence measured on previously closed comparisons only.
            return Math.min(separate.floor(),common.floor());
        }
    }
    final History raw=new History(),actual=new History();
    final DirectionalTimingR24 directional;
    final Log log;
    final Head[] heads=new Head[MARKS.length];
    int pending=-1,mask,choice;
    boolean base,preview,issued;
    double initial,value;
    WindowTimingR24(Log log,boolean split){
        this.log=log;
        directional=split?new DirectionalTimingR24(log.direction):null;
        Arrays.setAll(heads,i->new Head(log.bands[i]));
    }
    void clear(){
        pending=-1;
        raw.reset();actual.reset();if(directional!=null)directional.clear();
        for(Head h:heads)h.clear();
    }
    // Sum in exactly the same order as ReplayEvaluatorR27 after applying
    // shrinkage. Summing by mask bit order can break ties at the quantile.
    static double probability(int mask,double[] distribution,int offset,double fraction){
        double x=0.,y=0.,z=0.;
        for(int bits=mask;bits!=0;bits&=bits-1){
            double v=fraction*distribution[offset+Integer.numberOfTrailingZeros(bits)]+(1.-fraction)/K;
            if(v>x){z=y;y=x;x=v;}
            else if(v>y){z=y;y=v;}
            else z=v;
        }
        return x+y+z;
    }
    // Multi-step forecasts have no one-step window ticket. Preserve their
    // scores on every calendar without reconstructing any missed decision.
    void advance(long ordinal,int key,double[] p,int offset,double rho){
        pending=-1;
        double q=probability(key&SetReliabilityR24.MASK,p,offset,rho);
        raw.add(ordinal,q);actual.add(ordinal,q);
        for(var head:heads)head.clock.add(ordinal,q);
    }
    double propose(int t,long ordinal,MatrixScalesR24 source,double rho){
        require(source.pending==t&&rho>0.&&rho<1.);
        pending=t;mask=source.predictedMask;choice=-1;
        initial=value=probability(mask,source.updated,0,rho);
        base=raw.add(ordinal,initial);
        preview=actual.preview(ordinal,initial);
        double best=0.;
        for(int i=0;i<heads.length;i++){
            var h=heads[i];var s=source.scales[i];
            h.ready=s!=null&&s.issue.ready;
            if(!h.ready){h.clock.add(ordinal,initial);continue;}
            h.model.encode(s.issue,i==0?null:source.fragments.heads[i-1],source.prior,
                    source.updated,mask,rho);
            double offer=h.model.propose(source.newMass,rho);
            h.probability=probability(mask,source.updated,0,offer);
            h.other=h.clock.add(ordinal,h.probability);
            h.preview=actual.preview(ordinal,h.probability);
            double grade=h.score();
            // A change without a different present decision would only
            // move the threshold of future rows. Do not buy that move.
            if(h.preview!=preview&&h.other==h.preview&&grade>best){
                choice=i;best=grade;value=h.probability;
            }
        }
        if(directional!=null&&!directional.issue(base,preview,choice<0?null:heads[choice])){
            choice=-1;value=initial;
        }
        issued=actual.add(ordinal,value);
        require((choice>=0)==(issued!=preview));
        log.opened++;
        if(choice<0)return rho;
        log.adaptive++;
        return heads[choice].model.proposed;
    }
    double gain(int hit,double q){
        return (initial-hit)*(initial-hit)-(q-hit)*(q-hit);
    }
    void settle(int i,int answer){
        if(i!=pending)return;
        pending=-1;
        int hit=(mask>>>answer)&1;
        if(directional!=null)directional.settle(base,issued,hit);
        log.live.record(base,issued,preview,issued,hit,choice>=0,choice>=0,gain(hit,value));
        for(int j=0;j<heads.length;j++){
            var h=heads[j];if(!h.ready)continue;
            double sq=gain(hit,h.probability);
            h.log.record(base,h.other,preview,h.preview,hit,h.probability!=initial,j==choice,sq);
            h.separate.observe(base,h.other,hit,sq);
            h.common.observe(preview,h.preview,hit,sq);
            if(directional!=null&&base==preview&&h.other==h.preview)
                h.sides.pay(base,h.other,hit);
            h.model.train(hit);
        }
    }
}
