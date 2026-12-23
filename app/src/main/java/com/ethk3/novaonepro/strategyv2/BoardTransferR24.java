package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * Learn an input edge from disjoint conditional movement tables.
 *
 * X_i is the earlier address of the last symbol at site i. Y_j is
 * the current address of the next symbol at site j. Both coordinates
 * are discrete physical roles, invariant to relabelling the ten symbols.
 * For each (i,j) centre the 10 by 10 contingency table by its own
 * margins. Compare disjoint chronological blocks by Frobenius
 * inner product. A half-block label rotation preserves both margins.
 * All labels, even those of the contrast, stop before model fitting.
 * The extra path is a challenger, never the default merely for being new.
 */
public final class BoardTransferR24 {
    static final String KEY="transferDiscoveryR24",ABI="DISJOINT_ADDRESS_MOMENTS_1";
    private static final int[] SPAN={10,100,1000,4096};
    static final int SCALE=1_000_000;
    private BoardTransferR24(){}
    static final class Block {
        int size;
        final int[] x=new int[100],y=new int[100],xy=new int[10000];
        void clear(){size=0;Arrays.fill(x,0);Arrays.fill(y,0);Arrays.fill(xy,0);}
        void pair(int[] a,int[] b){
            size++;
            for(int i=0;i<10;i++){
                x[10*i+a[i]]++;y[10*i+b[i]]++;
                int start=i*1000+10*a[i];
                for(int j=0;j<10;j++)xy[start+100*j+b[j]]++;
            }
        }
        double covariance(int i,int j,int a,int b){
            // The same issue contributes one joint observation, not
            // 100 independent trials. Remove its self-pairing bias.
            int joint=xy[(10*i+j)*100+10*a+b];
            return (size*(double)joint-x[10*i+a]*(double)y[10*j+b])/(size*(double)(size-1));
        }
    }
    static final class Frames {
        final int[] x=new int[10],y=new int[10],inverse=new int[10];
        void add(Block q,int[] past,int[] now,int[] origin,int[] label){
            for(int i=0;i<10;i++)inverse[past[i]-1]=i;
            for(int i=0;i<10;i++)x[i]=inverse[now[i]-1];
            for(int i=0;i<10;i++)inverse[origin[i]-1]=i;
            for(int i=0;i<10;i++)y[i]=inverse[label[i]-1];
            q.pair(x,y);
        }
    }
    public static final class Scale {
        public final int span,first,last;
        private final int[] edge=new int[100],control=new int[100];
        private int mean,contrast;
        Scale(int w,int a,int b){span=w;first=a;last=b;}
        public boolean supported(){return 4*first>=span&&4*last>=span&&first>=4&&last>=4;}
        public int edge(int cell){return edge[cell];}
        public int contrast(int cell){return control[cell];}
        public int signal(){return mean;}
        public int rotated(){return contrast;}
        void finish(){
            long x=0,y=0;
            for(int i=0;i<100;i++){x+=edge[i];y+=control[i];}
            mean=(int)Math.round(x/100.);contrast=(int)Math.round(y/100.);
        }
        List<Object> encode(){return Arrays.asList(span,first,last,packed(edge),packed(control));}
    }
    static List<Integer> packed(int[] n){
        var a=new ArrayList<Integer>(n.length);
        for(int x:n)a.add(x);
        return a;
    }
    static void evaluate(Block a,Block b,Block negative,Scale out){
        check(a.size==out.first&&b.size==out.last&&b.size==negative.size&&out.supported());
        for(int i=0;i<10;i++){
            CooperativeContinuationR26.poll();
            for(int j=0;j<10;j++){
                double direct=0.,control=0.;
                for(int r=0;r<10;r++)for(int c=0;c<10;c++){
                    double u=a.covariance(i,j,r,c);
                    direct+=u*b.covariance(i,j,r,c);
                    control+=u*negative.covariance(i,j,r,c);
                }
                out.edge[10*i+j]=(int)Math.round(direct*SCALE);
                out.control[10*i+j]=(int)Math.round(control*SCALE);
            }
        }
        out.finish();
    }
    static final class Study {
        final BoardGrowthR24 g;
        final int start,end;
        final int[] accepted=new int[SPAN[SPAN.length-1]/2];
        final Block before=new Block(),after=new Block(),rotation=new Block();
        final Frames frames=new Frames();
        Study(BoardGrowthR24 g,int start,int end){
            if(start<g.c.split.trainFrom||end>g.c.split.trainTo||start>=end||end!=ReplayEvaluatorR27.allowedRowsR24(end))
                throw new IllegalArgumentException("TRANSFER_DISCOVERY_SCOPE");
            this.g=g;this.start=start;this.end=end;
        }
        void fill(Block b,int lag,int lo,int hi,boolean compare){
            b.clear();
            int n=0;
            for(int t=lo;t<hi;t++){
                if((t&31)==0)CooperativeContinuationR26.poll();
                if(g.allowed(t,hi)&&visible(g.c.data,t,lag+1)==lag+1)accepted[n++]=t;
            }
            // The control re-pairs whole responses, never ten isolated
            // numbers. Only complete rows accepted by this block participate.
            if(compare)rotation.clear();
            var x=g.c.data.draws;
            for(int k=0;k<n;k++){
                if((k&31)==0)CooperativeContinuationR26.poll();
                int t=accepted[k],r=accepted[(k+n/2)%n];
                frames.add(b,x[t-1-lag],x[t-1],x[t-1],g.c.labels[t]);
                if(compare)frames.add(rotation,x[t-1-lag],x[t-1],x[r-1],g.c.labels[r]);
            }
        }
        Scale measure(int word,int w){
            int lag=Math.abs(word),middle=end-w/2;
            int a=middle-lag-1;
            // The earliest response of the second block needs an input
            // at a, exactly one row after the preceding block ends.
            if(a-w/2-lag-1<start)return null;
            fill(before,lag,a-w/2,a,false);
            fill(after,lag,middle,end,true);
            Scale out=new Scale(w,before.size,after.size);
            if(out.supported())evaluate(before,after,rotation,out);
            return out;
        }
    }
    public static final class Plan {
        public final int lag,start,end;
        private final List<Scale> scales=new ArrayList<>();
        int tested,eligible;
        String state,program="";
        Plan(int lag,int start,int end){this.lag=lag;this.start=start;this.end=end;}
        public List<Scale> scales(){return Collections.unmodifiableList(scales);}
        public int tested(){return tested;}
        public int eligible(){return eligible;}
        public String state(){return state;}
        // At least two horizons, including all sufficiently populated
        // horizons. One adverse horizon is enough to reject preference.
        int margin(){
            int value=Integer.MAX_VALUE,n=0;
            for(var z:scales)if(z.supported()){
                n++;
                value=Math.min(value,z.signal()-Math.max(0,z.rotated()));
            }
            return n<2?0:value;
        }
        List<Object> freeze(){
            var rows=new ArrayList<Object>();
            for(var z:scales)rows.add(z.encode());
            return Arrays.asList(ABI,"H_TRAIN",lag,start,end,tested,eligible,state,program,rows);
        }
    }
    static Plan fit(Study study,int lag){
        var p=new Plan(lag,study.start,study.end);
        for(int w:SPAN){
            var s=study.measure(lag,w);
            if(s==null)break;
            p.scales.add(s);
        }
        return p;
    }
    static Plan discover(BoardGrowthR24 g,List<Integer> order,int first,int second,int start,int end){
        // Never increase the history requirement of an existing comparison.
        // The direction of X is back to the earlier address. The second
        // coordinate comes from the existing, separately learned path.
        int a=Math.abs(first),b=Math.abs(second),max=Math.max(a,b);
        check(a>0&&b>0&&max<=MAX_LAG&&a!=b);
        var study=new Study(g,start,end);
        var baseline=fit(study,a);Plan preferred=null;
        int tested=0,positive=0;
        for(int word:order){
            int lag=Math.abs(word);
            if(lag==0||lag==a||lag==b||lag>max)continue;
            Plan p=fit(study,lag);tested++;
            int margin=p.margin();
            if(margin<=0)continue;
            positive++;
            if(preferred==null||margin>preferred.margin())preferred=p;
        }
        Plan z=preferred==null?baseline:preferred;
        z.tested=tested;z.eligible=positive;
        z.state=preferred==null?"REFERENCE":"PROPOSED";
        return z;
    }
    static Plan nominate(BoardGrowthR24 g,List<Integer> order,int first,int second,int start,int end,Map<String,Object> trial){
        int n=end-start;
        long cost=(n*400L+120000L*SPAN.length)*(long)Math.max(Math.abs(first),Math.abs(second));
        if(!g.budget.quoteR24(cost,cost,false)||!g.budget.reserveComparisonR24("I04",cost))return null;
        trial.put("relationUnits",cost);
        Plan z=discover(g,order,first,second,start,end);
        if(z.scales.isEmpty())return null;
        return z;
    }
    static int signed(Object x){
        long v=ResearchSignalR24.number(x);check(v>=-SCALE&&v<=SCALE);return (int)v;
    }
    static Plan read(Object raw){
        var t=list(raw,10);check(ABI.equals(t.get(0))&&"H_TRAIN".equals(t.get(1)));
        int lag=BoardTurnR24.val(t,2,MAX_LAG);
        int start=BoardTurnR24.val(t,3,Integer.MAX_VALUE),end=BoardTurnR24.val(t,4,Integer.MAX_VALUE);
        check(lag>0&&start<end);
        Plan z=new Plan(lag,start,end);
        z.tested=BoardTurnR24.val(t,5,MAX_LAG-2);z.eligible=BoardTurnR24.val(t,6,z.tested);
        check(t.get(7) instanceof String&&t.get(8) instanceof String);
        z.state=(String)t.get(7);z.program=(String)t.get(8);
        check(t.get(9) instanceof List);
        for(Object item:(List<?>)t.get(9)){
            int i=z.scales.size();
            check(i<SPAN.length);var a=list(item,5);
            int w=BoardTurnR24.val(a,0,4096);
            check(w==SPAN[i]&&w+2*(lag+1)<=end-start);
            var s=new Scale(w,BoardTurnR24.val(a,1,w/2),BoardTurnR24.val(a,2,w/2));
            var p=list(a.get(3),100);var q=list(a.get(4),100);
            for(int k=0;k<100;k++){
                s.edge[k]=signed(p.get(k));s.control[k]=signed(q.get(k));
                check(s.supported()||s.edge[k]==0&&s.control[k]==0);
            }
            s.finish();z.scales.add(s);
        }
        check(!z.scales.isEmpty()&&(z.scales.size()==SPAN.length||
                SPAN[z.scales.size()]+2*(lag+1)>end-start));
        if("REFERENCE".equals(z.state))check(z.eligible==0&&z.program.isEmpty());
        else{
            check(z.margin()>0&&z.eligible>0);
            if("WAIT_BUDGET".equals(z.state)||"DUPLICATE".equals(z.state))check(z.program.isEmpty());
            else{
                check("ACCEPT".equals(z.state)||"HOLD".equals(z.state));
                var p=PolicyAstR27.parse(z.program);
                check(valid(p)&&BoardInnovationR24.OP.equals(p.op)&&BoardJourneyR24.raw(p.ints[0])==lag&&BoardJourneyR24.raw(p.ints[1])!=0);
            }
        }
        return z;
    }
    static void publish(Map<String,Object> note,Object source){
        if(!(source instanceof List))return;
        for(Object raw:(List<?>)source){
            var m=row(raw);
            if(!m.containsKey(KEY)||!"PROPOSED".equals(m.get("state"))||m.get("policy")==null)continue;
            check("I04".equals(m.get("family"))&&BoardInnovationR24.OP.equals(m.get("domain"))
                    &&"H_TRAIN".equals(m.get("scope"))&&Boolean.FALSE.equals(m.get("formal"))
                    &&Boolean.FALSE.equals(m.get("independent"))&&count(m,"positions",1023)==1023);
            Plan p=read(m.get(KEY));
            var cut=list(m.get("cuts"),5);
            check(BoardTurnR24.val(cut,0,Integer.MAX_VALUE)==p.start&&BoardTurnR24.val(cut,1,Integer.MAX_VALUE)==p.end);
            var race=row(m.get(BoardRaceR24.KEY));
            if(!p.program.isEmpty()){
                check(!p.program.equals(race.get("baseline")));
                check("ACCEPT".equals(p.state)==p.program.equals(race.get("selected")));
            }
            note.put(KEY,m.get(KEY));return;
        }
    }
    public static String status(Plan p){
        switch(p.state){
            case "ACCEPT":return "通过训练内的两段比较，进入后续筛选";
            case "HOLD":return "已参加比较，保留原有路径中的优胜者";
            case "WAIT_BUDGET":return "等待额外拟合预算，未替换原路径";
            case "DUPLICATE":return "与已有路径重复，未另计新公式";
            case "REFERENCE":return "没有跨尺度一致的新间隔，显示原路径的对照";
            default:throw new IllegalStateException("TRANSFER_STATE");
        }
    }
}
