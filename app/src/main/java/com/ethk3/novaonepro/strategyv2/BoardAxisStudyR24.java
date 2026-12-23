package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.CELL;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.SPANS;
import static com.ethk3.novaonepro.strategyv2.OrderedMovementR24.*;

/**
 * Discover two address programs from the part of a geometric response
 * which cannot be reproduced by linearly mixing any of its four inputs.
 * The original single-edge ordering is only a control. Discovery never
 * sees K3 results. No fitted weights, hits or ranking are inherited.
 */
final class BoardAxisStudyR24 {
    private BoardAxisStudyR24(){}
    static final String KEY="geometryPathsR24",ABI="TEN_AXIS_INNOVATION_2";
    static final String BUDGET="DEFER_COST",SHORT="NEED_BLOCKS",NONE="NO_DIRECTION",SAME="ORDINARY",
        REJECT="UNCONFIRMED",DUP="USED",WAIT="DEFER_REPLAY",LOSS="FIELD_VETO",
        HOLD="ACTION_VETO",APPLIED="CHANGED",OFFER="READY";
    static final int SCALES=4,MAX_STEPS=8;
    static final double EPS=1e-12;

    // Two directions per lag on each axis, then two conditional
    // directions given each of the leading axes. A composition can
    // add one pair and at most one new single-axis control.
    static int limit(int depth){return 8*(depth-1)+8*MAX_STEPS+12;}
    static long work(int rows,int depth){return (long)limit(depth)*(98304L+256L*rows);}
    static long bytes(int rows){return (512L<<10)+40L*rows;}
    static double dot(double[] a,double[] b){
        double total=0.;
        for(int i=0;i<CELL;i++)total+=a[i]*b[i];
        return total;
    }
    static final class Projection {
        final double[][] axes=new double[2*SCALES][CELL];
        int n,base;
        void push(double[] src,int offset,double subtract){
            double[] v=axes[n];
            for(int i=0;i<CELL;i++)v[i]=src[offset+i]-subtract;
            double size=dot(v,v);
            if(!(size>1e-22))return;
            // Twice-reorthogonalized Gram-Schmidt. Discard a near-copy
            // instead of amplifying normalization noise into a new feature.
            for(int pass=0;pass<2;pass++)for(int i=0;i<n;i++){
                double w=dot(v,axes[i]);
                for(int j=0;j<CELL;j++)v[j]-=w*axes[i][j];
            }
            double norm=dot(v,v);
            if(norm<=size*1e-16)return;
            double w=1./StrictMath.sqrt(norm);
            for(int i=0;i<CELL;i++)v[i]*=w;
            n++;
        }
        void fit(double[] raw,double[] derived){
            n=0;
            for(int h=0;h<SCALES;h++)push(raw,h*CELL,.1);
            base=n;
            for(int h=0;h<SCALES;h++)push(derived,h*CELL,0.);
        }
        Fit resolve(int row,int col,double[] target,int issues){
            Fit f=new Fit(row,col,n-base);
            for(int i=base;i<n;i++){
                double coeff=dot(axes[i],target);
                for(int j=0;j<CELL;j++)f.vector[j]+=coeff*axes[i][j];
            }
            // E <P,v>^2 = 1/9 for a double-centred unit vector v and
            // one uniform ten-way permutation P. This is a noise scale,
            // never a certificate or a claim that issues are independent.
            double energy=dot(f.vector,f.vector);
            double allowance=f.dim/(double)((K-1)*issues);
            f.strength=Math.max(0.,energy-allowance);
            double shrink=f.strength>EPS?f.strength/energy:0.;
            for(int j=0;j<CELL;j++)f.vector[j]*=shrink;
            return f;
        }
    }
    static final class Fit {
        final int x,y,dim;
        final double[] vector=new double[CELL];
        double strength;
        Fit(int row,int col,int d){x=row;y=col;dim=d;}
        // Improvement in squared error relative to the flat transfer.
        double evaluate(double[] opened){
            return 2.*dot(vector,opened)-dot(vector,vector);
        }
    }
    /** One empirical transfer per full issue. Dates never join across a cut.
     * Both word actions are calculated before the target is read, even in
     * the fitting prefix. Clocks come from the original scheduled rows. */
    static final class Workspace {
        final BoardGrowthR24 g;
        final String law;
        final Blocks blocks;
        final BoardGeometryR24 geometry=new BoardGeometryR24();
        final BoardFieldR24.Ticket ticket=new BoardFieldR24.Ticket();
        final Projection projection=new Projection();
        final double[] derived=new double[SCALES*CELL],average=new double[CELL];
        final int[] inverse=new int[K],left=new int[K],right=new int[K],scratch=new int[K];
        final double[] weights,sums=new double[SCALES];
        final Map<Long,Fit> visited=new LinkedHashMap<>();
        final int maxDesigns;
        Workspace(BoardGrowthR24 g,String law,Blocks blocks,int depth){
            this.g=g;this.law=law;this.blocks=blocks;maxDesigns=limit(depth);
            for(int i=0;i<K;i++)ticket.row[i]=ticket.column[i]=i;
            var one=blocks.one;
            weights=new double[SCALES*one.n];
            for(int z=0;z<one.n;z++){
                if((z&63)==0)CooperativeContinuationR26.poll();
                for(int h=0;h<SCALES;h++){
                    double w=StrictMath.pow(.5,(one.end-1-one.at[z])/(double)SPANS[h]);
                    sums[h]+=w;weights[z*SCALES+h]=w;
                }
            }
        }
        double[] matrix(Dates dates,int x,int y,int from,int to,boolean learn){
            if(from<0||from>=to||to>dates.n||learn&&dates!=blocks.one)
                throw new IllegalArgumentException("R24_GEOMETRY_RANGE");
            double[] a=learn?ticket.predictions:average;
            Arrays.fill(a,learn?2.:0.);
            for(int z=from;z<to;z++){
                if((z&63)==0)CooperativeContinuationR26.poll();
                int t=dates.at[z];
                var d=g.c.data;
                map(d,t,x,left,scratch);map(d,t,y,right,scratch);
                for(int i=0;i<K;i++)inverse[d.draws[t-1][i]-1]=right[i];
                int[] label=g.c.labels[t];
                for(int i=0;i<K;i++){
                    int e=K*left[i]+inverse[label[i]-1];
                    if(learn)for(int h=0;h<SCALES;h++)a[h*CELL+e]+=weights[SCALES*z+h];
                    else a[e]++;
                }
            }
            if(learn){
                for(int h=0;h<SCALES;h++)for(int i=0;i<CELL;i++)a[h*CELL+i]/=20.+sums[h];
            }else for(int i=0;i<CELL;i++)a[i]=a[i]/(to-from)-.1;
            return a;
        }
        Fit fit(int x,int y){
            long key=((long)x<<32)|y;
            Fit old=visited.get(key);if(old!=null)return old;
            if(!word(x)||!word(y)||visited.size()>=maxDesigns)
                throw new IllegalStateException("R24_GEOMETRY_BUDGET");
            var raw=matrix(blocks.one,x,y,0,blocks.one.n,true);
            geometry.inputs(law,ticket,derived);
            projection.fit(raw,derived);
            var m=matrix(blocks.two,x,y,0,blocks.two.n,false);
            var f=projection.resolve(x,y,m,blocks.two.n);
            visited.put(key,f);return f;
        }
        double veto(Fit f,int part){
            var v=blocks.three;
            int from=part==0?0:v.n/2,to=part==0?v.n/2:v.n;
            return f.evaluate(matrix(v,f.x,f.y,from,to,false));
        }
    }
    // Append the complete other program, preserving order. For the
    // inverse reverse the symbols as well as inverting each direction.
    static int compose(int a,int b,boolean inverse){
        if(!word(a)||!word(b)||symbols(a)+symbols(b)>5)return -1;
        int n=symbols(b);
        for(int i=0;i<n;i++){
            int code=(b>>>(6*(inverse?n-1-i:i)))&63;
            int lag=(code&31)*(((code&32)!=0)^inverse?-1:1);
            a=extend(a,lag);if(a<0)return -1;
        }
        return a;
    }
    static final class Winner {
        Fit value;boolean tied;
        double advantage;
        void add(Fit candidate){
            if(candidate.strength>EPS)add(candidate,candidate.strength);
        }
        void add(Fit candidate,double gain){
            if(candidate==value)return;
            if(value==null||gain>advantage+EPS){
                value=candidate;advantage=gain;tied=false;
            }else if(Math.abs(gain-advantage)<=EPS)tied=true;
        }
        Fit unique(){return tied?null:value;}
    }
    // Rate a second address by its conditional contribution. The
    // best two marginal addresses need not be a useful pair. Neither
    // ablation is allowed to shrink merely because a word grew longer.
    static double added(Workspace w,Fit pair){
        double left=w.fit(pair.x,0).strength,right=w.fit(0,pair.y).strength;
        return pair.strength-Math.max(left,right);
    }
    static Fit conditional(Workspace w,Fit row,Fit col,int depth){
        Winner joint=new Winner();
        for(int i=1;i<=2*(depth-1);i++){
            int v=extend(0,signed(i));
            if(row!=null&&(row.x&31)!=(v&31)){
                var p=w.fit(row.x,v);
                joint.add(p,added(w,p));
            }
            if(col!=null&&(col.y&31)!=(v&31)){
                var p=w.fit(v,col.y);
                joint.add(p,added(w,p));
            }
        }
        return joint.unique();
    }
    static Fit grow(Workspace w,int depth){
        Winner row=new Winner(),col=new Winner();
        for(int i=1;i<=2*(depth-1);i++){
            int a=extend(0,signed(i));
            row.add(w.fit(a,0));col.add(w.fit(0,a));
        }
        var best=conditional(w,row.unique(),col.unique(),depth);
        if(best==null)return null;
        // A grammar step changes only one axis. Never let a discarded
        // path or the veto block supply the next instruction.
        for(int j=0;j<MAX_STEPS;j++){
            Winner next=new Winner();
            for(int k=0;k<4;k++){
                boolean first=(k&2)==0;
                int a=first?best.x:best.y,b=first?best.y:best.x;
                int p=compose(a,b,(k&1)!=0);
                if(p>=0&&p!=b){
                    var candidate=first?w.fit(p,b):w.fit(b,p);
                    next.add(candidate,added(w,candidate));
                }
            }
            var choice=next.unique();
            if(choice==null||next.advantage<=added(w,best)+EPS||choice.strength<=best.strength+EPS)break;
            best=choice;
        }
        return best.strength>EPS?best:null;
    }

    static final class Plan {
        String state;
        int depth,explored,row,column,dim;
        int[] dates={0,0,0};
        double selected,base,first,second,benchmark;
        String attempt="";
        Plan(String status){state=status;}
        boolean ready(){return OFFER.equals(state);}
        Plan end(String reason){state=reason;return this;}
    }
    static Plan learn(BoardGrowthR24 g,String law,int start,int stop,int depth,int a,int b){
        if(!BoardGeometryR24.supports(law)||depth<3||depth>MAX_LAG+1||
                start<g.c.split.trainFrom||stop>g.c.split.trainTo||stop<=start||
                stop!=ReplayEvaluatorR27.allowedRowsR24(stop)||!word(a)||!word(b)||
                depth(a)>depth||depth(b)>depth)
            throw new IllegalArgumentException("R24_AXIS_HISTORY");
        // One schedule for all paths. No change of dates after seeing
        // scores. Even an available lag may lack disjoint history here.
        var result=new Plan(SHORT);result.depth=depth;
        var dates=partition(g,start,stop,depth);
        result.dates=new int[]{dates.one.n,dates.two.n,dates.three.n};
        if(!dates.enough())return result;
        Workspace w=new Workspace(g,law,dates,depth);
        Fit p=grow(w,depth);result.explored=w.visited.size();
        if(p==null)return result.end(NONE);
        result.row=p.x;result.column=p.y;result.dim=p.dim;
        result.selected=p.strength;
        // The controls are fixed before the first veto observation.
        // Null, both ablations, the reverse and the three incumbent arms.
        Fit[] controls={w.fit(0,0),w.fit(p.x,0),w.fit(0,p.y),w.fit(p.y,p.x),
                w.fit(a,b),w.fit(a,0),w.fit(0,b)};
        result.explored=w.visited.size();
        for(Fit q:controls)result.base=Math.max(result.base,q.strength);
        if(p.strength<=result.base+EPS)return result.end(SAME);
        result.first=w.veto(p,0);result.second=w.veto(p,1);
        for(Fit q:controls)result.benchmark=Math.max(result.benchmark,.5*(w.veto(q,0)+w.veto(q,1)));
        return result.end(holds(result)?OFFER:REJECT);
    }
    static boolean holds(Plan r){
        return r.first>EPS&&r.second>EPS&&.5*(r.first+r.second)>r.benchmark+EPS;
    }

    static Plan discover(BoardGrowthR24 g,String law,int start,int stop,int depth,int a,int b,
                         Map<String,Object> trial){
        if(depth<3||a==b||!BoardGeometryR24.supports(law))return null;
        String family=BoardGeometryR24.source(law);
        long units=work(stop-start,depth);
        if(!g.budget.quoteR24(units,units,false))return new Plan(BUDGET);
        var claim=g.c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                bytes(stop-start),()->Thread.currentThread().isInterrupted());
        if(!claim.acquired())throw new MemoryBudgetR31.CapacityWait(claim.reason);
        try(var lease=claim.lease){
            if(!g.budget.reserveComparisonR24(family,units))return new Plan(BUDGET);
            trial.put("axisStudyUnits",units);
            return learn(g,law,start,stop,depth,extend(0,a),extend(0,b));
        }
    }
}
