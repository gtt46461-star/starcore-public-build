package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.RelationAdjointR24.Fit;

/** Analytic matching pursuit on the labeled, legally available TRAIN
 * prefix. The seed set retains a local direction as well as a direction
 * chosen by complete-assignment response. A second operand need not
 * have a predictive marginal of its own. Every extension is charged,
 * including unsuccessful cuts. The serialized AST contains no marks,
 * outcomes, fitted weights or tuned action threshold. */
final class CircuitDiscoveryR24 {
    static final int BYTES=4096*1024,ATOMS=63,ROLES=4;
    final ReplayDatasetR27 d;
    final int begin,middle,end,phase;
    final RelationAdjointR24 adj=new RelationAdjointR24();
    final RelationFrameR24 frame=new RelationFrameR24();
    final int[] answer=new int[K];
    final int[] support=new int[ATOMS+1];
    final double[] signal=new double[ATOMS+1],noise=new double[ATOMS+1];
    final List<Long> bases=new ArrayList<>();
    final List<Object> rows=new ArrayList<>();
    int trials,eligible,fitRows,transferRows,alreadySeen;
    private Set<Long> avoid=Collections.emptySet();
    Fit best;
    final Fit[] heads=new Fit[ROLES];
    CircuitDiscoveryR24(ReplayDatasetR27 data,int from,int stop,int turn){
        d=data;
        need(from>=0&&from<stop&&stop<=d.size()&&stop<=10000&&turn>=0
                &&ReplayEvaluatorR27.allowedRowsR24(stop)==stop);
        begin=from;middle=from+(stop-from)/2;end=stop;phase=turn;
    }
    boolean resolved(Clock c){
        int t=c.time.t;
        if(c.anchor<0||t<begin||!d.causal.label(t))return false;
        // FIRST_SEEN may be later than its own issue. Neither half
        // gets to consume a label disclosed after its own cutoff.
        return d.legacyIdentityR31||d.recordedDrawKnownByR341(t,d.causal.before(t<middle?middle:end));
    }
    void seeds(){
        Clock c=new Clock(d);
        int mode=(phase&1)*REVERSE+((phase>>>1)&1)*STRIDE;
        for(int t=0;t<middle;t++){
            if((t&127)==0)CooperativeContinuationR26.poll();
            c.advance(t);if(!resolved(c))continue;
            MotionWordR24.order(d.draws[c.anchor],frame.toSlot);
            frame.answer(d.draws[t],answer);
            for(int j=1;j<=ATOMS&&lag(j)<=4096&&2*lag(j)<=c.anchor-c.time.first;j++){
                if(!adj.read(c,j|mode,frame.toSlot))continue;
                int score=0;
                for(int k=0;k<K;k++)score+=(adj.plus[k]==answer[k]?1:0)-(adj.minus[k]==answer[k]?1:0);
                support[j]++;signal[j]+=score;noise[j]+=score*score;
            }
        }
        var order=new ArrayList<Integer>();
        int winner=0;double maximum=Double.NEGATIVE_INFINITY;
        for(int j=1;j<=ATOMS;j++){
            if(support[j]<2*K||noise[j]<=0.)continue;
            order.add(j);
            double merit=Math.abs(signal[j])/StrictMath.sqrt(noise[j])-StrictMath.sqrt((middle-begin)/(double)support[j]);
            if(merit>maximum){maximum=merit;winner=j;}
        }
        if(order.isEmpty())return;
        long local=order.get((phase>>>2)%order.size())|mode;
        bases.add(local);
        if((winner|mode)!=local)bases.add((long)(winner|mode));
    }
    boolean root(Clock c,long stem){
        if(count(stem)>1)return frame.load(c,stem,false);
        int a=c.anchor;
        MotionWordR24.order(d.draws[a],frame.toSlot);
        frame.root=frame.work[0];
        return RelationFrameR24.letter(c,a,(int)stem,frame.toSlot,frame.root);
    }
    void expand(long stem){
        int n=count(stem);
        need(n>=1&&n<DEPTH&&(n==1||valid(stem)));
        // Both directions, and both fixed and age-scaled clocks.
        // Unit-age duplicates are not counted as extra observations.
        var table=new Fit[256][ROLES];
        var scaled=new int[256];
        for(int i=1;i<256;i++){
            if((i&SCALE)==0||lag(i)>4096||2*lag(i)>=middle)continue;
            for(int a=0;a<ROLES;a++){
                long w=push(stem,i|(a<<8));
                if(valid(w))table[i][a]=new Fit(w);
            }
        }
        Clock c=new Clock(d);
        for(int t=0;t<end;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            c.advance(t);
            if(!resolved(c)||!root(c,stem))continue;
            frame.answer(d.draws[t],answer);
            adj.observe(frame.root,answer);
            for(int i=1;i<256;i++){
                if(table[i][0]==null||!adj.read(c,i,frame.toSlot))continue;
                if((i&STRIDE)!=0&&c.time.t-c.anchor>1)scaled[i]++;
                adj.contract(frame.root);
                for(int a=0;a<ROLES;a++){
                    Fit f=table[i][a];if(f==null)continue;
                    (t<middle?f.first:f.check).see(adj,a);
                }
            }
        }
        for(int i=1;i<256;i++)for(int op=0;op<ROLES;op++){
            Fit f=table[i][op];if(f==null)continue;
            trials++;
            boolean distinguishable=(i&STRIDE)==0||scaled[i]>0;
            if(!distinguishable||!f.solve(end-begin)){
                rows.add(Arrays.asList(f.program,f.first.rows,f.check.rows,scaled[i],false));continue;
            }
            eligible++;
            rows.add(Arrays.asList(f.program,f.first.rows,f.check.rows,scaled[i],true,f.target,
                    Double.toHexString(f.x),Double.toHexString(f.y),Double.toHexString(f.discovery),
                    Double.toHexString(f.transfer),Double.toHexString(f.merit)));
            if(avoid.contains(f.program)){alreadySeen++;continue;}
            if(best==null||best.merit<f.merit)best=f;
            if(heads[op]==null||heads[op].merit<f.merit)heads[op]=f;
        }
    }
    void search(long stem){search(stem,Collections.emptySet());}
    void search(long stem,Set<Long> excluded){
        avoid=new LinkedHashSet<>(excluded);
        need(trials==0&&best==null&&bases.isEmpty());
        if(stem==0)seeds();
        else{
            need((valid(stem)&&count(stem)<DEPTH)||(stem>0&&stem<256&&((int)stem&SCALE)>0&&lag((int)stem)<=4096));
            bases.add(stem);
        }
        var clock=new Clock(d);
        for(int t=0;t<end;t++){
            clock.advance(t);
            if(resolved(clock)){
                if(t<middle)fitRows++;else transferRows++;
            }
        }
        for(long base:bases)expand(base);
    }
    Map<String,Object> proof(){
        var p=new LinkedHashMap<String,Object>();
        p.put("first",begin);p.put("middle",middle);p.put("end",end);
        p.put("fit",fitRows);p.put("transfer",transferRows);
        p.put("bases",new ArrayList<>(bases));p.put("phase",phase);
        p.put("tested",trials);p.put("identified",eligible);p.put("recent",alreadySeen);
        p.put("bank",StatsR27.sha256(JsonR27.write(Arrays.asList(support,signal,noise))));
        p.put("proof",StatsR27.sha256(JsonR27.write(rows)));
        if(best!=null){
            p.put("expression",form(best.program,false));p.put("shape",form(best.program,true));
            p.put("slot",best.target);p.put("rows",Arrays.asList(best.first.rows,best.check.rows));
            p.put("projection",Arrays.asList(best.x,best.y));
            p.put("evidence",Arrays.asList(best.discovery,best.transfer,best.merit));
        }
        return p;
    }
}
