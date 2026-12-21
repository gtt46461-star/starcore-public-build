package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.OrderFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/**
 * Directional, within-target acquisition. All data here are disclosed
 * TRAIN prefix rows. The result is a research question, never a new
 * prediction, independent observation, profit or qualifying certificate.
 *
 * On a common row partition the ten slots by membership in each issued
 * top three. With overlap h, the four cell sizes are 4+h,3-h,3-h,h.
 * For h=1 or 2 the centered contrast (+,-,-,+)/size is orthogonal to
 * both marginal membership indicators under the counting measure.
 * This removes the effects of the individual sets exactly. The norm is
 * calculated on that row's actual geometry. Equal and disjoint sets do
 * not identify a two-way interaction and contribute no such evidence.
 */
final class OrderWitnessR24 {
    static final int TAKE=1<<K, HIT=TAKE<<1, MASK=TAKE-1;
    static final int PARTS=3;
    static final double[][] CONTRAST=contrasts();
    static double[][] contrasts(){
        double[][] w=new double[4][4];
        for(int h=1;h<=2;h++){
            int[] cells={4+h,3-h,3-h,h};
            double z=0.;
            for(int v:cells)z+=1./v;
            for(int i=0;i<4;i++)w[h][i]=(i==0||i==3?1.:-1.)*StrictMath.sqrt(K/z)/cells[i];
        }
        return w;
    }
    // A zero row means unavailable, not a miss. Preserve the actual set
    // after tie breaking; never reconstruct a hit from rounded scores.
    static short[] tape(EvalContextR27 c,Trace a,int from,int to){
        need(a.from<=from&&a.to>=to&&to<=c.split.trainTo&&c.labels==c.data.draws);
        short[] data=new short[to-from];
        for(int j=from;j<to;j++){
            if(a.skipped[j]||!RankRepairR24.known(c.data,j,to))continue;
            int m=0;
            for(int k=0;k<3;k++)m|=1<<a.k3[j*3+k];
            need((m&~MASK)==0&&Integer.bitCount(m)==3);
            need(a.hit[j]==((m>>>(c.labels[j][a.position-1]-1))&1));
            data[j-from]=(short)(m|(a.act[j]?TAKE:0)|(a.hit[j]==1?HIT:0));
        }
        return data;
    }
    static final class Fold {
        int observed,chosen,overlap,flips,both,aOnly,bOnly,neither,unique;
        double joint,witness,other;
        int waitOverlap;
        void add(int a,int b){
            if(a==0||b==0)return;
            observed++;
            int h=Integer.bitCount(a&b&MASK);
            int cell=((a&HIT)==0?0:1)+((b&HIT)==0?0:2);
            boolean full=h==1||h==2;
            need(h>=0&&h<=3&&!(h==0&&cell==3)&&!(h==3&&(cell==1||cell==2)));
            if((a&TAKE)==0){
                if(full){waitOverlap++;other+=CONTRAST[h][cell];}
                return;
            }
            chosen++;
            if((b&TAKE)==0)unique++;
            if(h!=3)flips++;
            if(full){
                overlap++;
                joint+=CONTRAST[h][cell];
            }
            if(cell==3)both++;
            else if(cell==1)aOnly++;
            else if(cell==2)bOnly++;
            else neither++;
            witness+=(6.-2*h)/10.;
        }
        double pure(){return joint/StrictMath.sqrt(1.+overlap);}
        double directed(){return (bOnly-aOnly)/StrictMath.sqrt(1.+witness);}
        double selective(){
            if(overlap==0||waitOverlap==0)return 0.;
            return (joint*waitOverlap-other*overlap)/
                    StrictMath.sqrt((double)overlap*waitOverlap*(overlap+waitOverlap));
        }
        boolean supported(){
            return observed>=60&&chosen>=15&&flips>=6&&overlap>=6;
        }
        List<Object> receipt(){
            return Arrays.asList(observed,chosen,unique,flips,overlap,waitOverlap,neither,
                    aOnly,bOnly,both,joint,other,witness,pure(),directed(),selective());
        }
    }
    /** Price the calendar on every scheduled issue. A sparse rank
     * donor must not hide an always-on clock. Ratios within an available
     * interval prevent sparsity from disguising saturation.
     */
    static final class Calendar {
        int rows,valid,taken;
        void accept(int a){
            rows++;if(a==0)return;
            valid++;if((a&TAKE)!=0)taken++;
        }
        boolean selective(){
            return valid>=60&&100L*taken<=60L*valid;
        }
        boolean admissible(){
            return selective()&&100L*taken>=15L*rows;
        }
        List<Integer> receipt(){return Arrays.asList(rows,valid,taken);}
    }
    // An order donor is scored only on the original clock. This is a
    // source diagnostic, not the issued triple after ties and transport.
    // Use ONE donor through all three folds, including missing rows
    // (unchanged clock order). No oracle may switch at a fold boundary.
    static final class Continuity {
        final int[] hits=new int[PARTS],acts=new int[PARTS];
        int longest,streak;
        void add(int block,int outcome){
            acts[block]++;
            if((outcome&HIT)!=0){hits[block]++;streak=0;}
            else longest=Math.max(longest,++streak);
        }
        double floor(){
            double low=1.;
            for(int k=0;k<PARTS;k++){
                if(acts[k]==0)return 0.;
                low=Math.min(low,StatsR27.wilson(hits[k],acts[k],StatsR27.Z95_ONE_SIDED)[0]);
            }
            return low;
        }
        boolean prefer(Continuity other){
            double x=floor(),y=other.floor();
            return x>y||x==y&&longest<other.longest;
        }
        List<Object> receipt(){
            var rows=new ArrayList<Object>();
            for(int k=0;k<PARTS;k++)rows.add(Arrays.asList(acts[k],hits[k]));
            return Arrays.asList(rows,longest,floor());
        }
    }
    final Calendar calendar=new Calendar();
    final Calendar[] times=new Calendar[PARTS];
    final Continuity anchor=new Continuity(),other=new Continuity();
    final boolean usable;
    final double floor;
    final int streak;
    boolean preferred(OrderWitnessR24 old){
        if(old==null)return true;
        if((stability>0.)!=(old.stability>0.))return stability>0.;
        if(floor!=old.floor)return floor>old.floor;
        if(streak!=old.streak)return streak<old.streak;
        return acquisition>old.acquisition;
    }
    final Fold[] blocks=new Fold[PARTS];
    final Fold total=new Fold();
    final boolean supported;
    final double stability,acquisition;
    OrderWitnessR24(short[] clock,short[] donor){
        need(clock.length==donor.length&&clock.length>=PARTS);
        Arrays.setAll(blocks,k->new Fold());Arrays.setAll(times,k->new Calendar());
        for(int j=0;j<clock.length;j++){
            if((j&255)==0)CooperativeContinuationR26.poll();
            int k=PARTS*j/clock.length;
            blocks[k].add(clock[j],donor[j]);
            calendar.accept(clock[j]);times[k].accept(clock[j]);
            if((clock[j]&TAKE)!=0){
                anchor.add(k,clock[j]);other.add(k,donor[j]==0?clock[j]:donor[j]);
            }
            total.add(clock[j],donor[j]);
        }
        boolean ok=true;
        for(Fold f:blocks)ok&=f.supported();
        supported=ok;
        boolean safe=calendar.admissible();
        for(var t:times)safe&=t.selective();
        usable=safe&&ok;
        var fixed=other.prefer(anchor)?other:anchor;
        floor=fixed.floor();streak=fixed.longest;
        // Independent of AST spellings, seeds and SELECT winners. A
        // contrast that reverses sign cannot supply a positive consensus.
        double gain=Double.POSITIVE_INFINITY,motif=gain,focus=gain;
        for(Fold f:blocks){
            gain=Math.min(gain,f.directed());
            motif=Math.min(motif,f.pure()*Math.signum(total.pure()));
            focus=Math.min(focus,f.selective()*Math.signum(total.selective()));
        }
        stability=Math.max(gain,Math.max(motif,focus));
        double marginal=StatsR27.wilson(total.both+total.aOnly,total.chosen,StatsR27.Z95_ONE_SIDED)[0];
        acquisition=ok?stability+marginal:0.;
        need(Double.isFinite(acquisition));
    }
    Map<String,Object> summary(){
        var m=new LinkedHashMap<String,Object>();
        var rows=new ArrayList<Object>();for(var f:blocks)rows.add(f.receipt());
        m.put("prefix",total.receipt());m.put("folds",rows);m.put("supported",supported);
        m.put("calendar",calendar.receipt());
        var clocks=new ArrayList<Object>();for(var t:times)clocks.add(t.receipt());
        m.put("periods",clocks);m.put("usable",usable);
        m.put("anchor",anchor.receipt());m.put("donor",other.receipt());
        m.put("floor",floor);m.put("streak",streak);
        m.put("consensus",stability);m.put("acquisition",acquisition);
        return m;
    }
}
