package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.*;

/**
 * Compare a suffix with the disjoint part of its enclosing window.
 * For example the 10/100 contrast uses rows [t-10,t) and [t-100,t-10).
 * It includes neither a shared edge nor a bridge crossing that boundary.
 * Each side is a vector of origin-slot responses in the same coordinate
 * system. Relabelling all ten symbols leaves every measurement invariant.
 *
 * A state can split on persistence of direction, or on relative squared
 * response. A tie, zero vector or unread field gives no directional vote.
 * A missing field cannot be interpreted as evidence for the other side.
 */
final class MatrixContextR24 {
    static final int GROUPS=MARKS.length-1,CHANNELS=D*2,FIELDS=GROUPS*CHANNELS;
    final Scale[] earlier=new Scale[GROUPS];
    MatrixContextR24(Scale[] all,int position){
        for(int j=0;j<GROUPS;j++)if(all[j]!=null&&all[j+1]!=null)
            earlier[j]=new Scale(MARKS[j+1]-MARKS[j],position);
    }
    static String name(int signal){
        require(signal>=0&&signal<FIELDS);
        int i=signal/CHANNELS,kind=signal%D;
        String title;
        switch(kind%4){
            case 0:title="转移";break;
            case 1:title="斜率";break;
            case 2:title="两步残差";break;
            default:title="顺序差";
        }
        return MARKS[i]+" 期与此前 "+(MARKS[i+1]-MARKS[i])+" 期的"
                +(kind>=4?"组合":"原位")+title+(signal%CHANNELS<D?"方向":"强度");
    }
    static int contrast(double[] x,double[] z,byte[] out,int offset){
        int valid=0;
        for(int f=0;f<D;f++){
            double a=0,b=0,dot=0;
            for(int i=f;i<K*D;i+=D){
                double v=x[i],u=z[i];
                a+=v*v;b+=u*u;dot+=v*u;
            }
            int at=offset+f;
            out[at]=out[at+D]=0;
            if(a>1.e-24&&b>1.e-24&&dot*dot>1.e-24*a*b){
                out[at]=(byte)(dot>0.?1:-1);valid++;
            }
            if(Math.abs(a-b)>1.e-12*(1.+a+b)){
                out[at+D]=(byte)(a>b?1:-1);valid++;
            }
        }
        return valid;
    }
    int encode(Scale[] suffix,LagWordR24.Coordinates path,int anchor,int length,
               double[] expression,boolean history,byte[] out){
        Arrays.fill(out,(byte)0);
        int usable=0;
        for(int j=0;j<GROUPS&&length>=MARKS[j+1];j++){
            Scale old=earlier[j];
            if(old==null)continue;
            Prediction tail=history?suffix[j].history:suffix[j].issue;
            require(tail.ready);
            // This old part gets its own physical time origin. A second
            // difference of normalized features from nested windows would
            // not be the slope or path residual of the intervening rows.
            old.measure(old.issue,path,anchor-MARKS[j],expression);
            usable+=contrast(tail.x,old.issue.x,out,j*CHANNELS);
        }
        return usable;
    }
    // Structural feedback is limited to TRAIN. The next question
    // carries a feature, never a fitted parameter or a previous hit.
    static int dominant(int[] counts){
        int best=-1;
        for(int i=0;i<counts.length;i++)if(counts[i]>0&&(best<0||counts[i]>counts[best]))best=i;
        return best;
    }
    static Map<String,Object> lesson(MatrixRecallR24.Log book){
        var m=new LinkedHashMap<String,Object>();
        m.put("scope","TRAIN_GEOMETRY");m.put("formal",false);m.put("independent",false);
        m.put("field",dominant(book.fields));m.put("counts",book.fields.clone());
        m.put("historical",book.historical);m.put("paid",book.paid);
        return m;
    }
    static int read(Object data,int end){
        Map<?,?> m=MotionLineageR24.row(data);
        require(m.size()==7&&"TRAIN_GEOMETRY".equals(m.get("scope"))
                &&Boolean.FALSE.equals(m.get("formal"))&&Boolean.FALSE.equals(m.get("independent")));
        int history=MotionLineageR24.number(m.get("historical")),paid=MotionLineageR24.number(m.get("paid"));
        require(history>=0&&paid>=0&&history<=end&&paid<=end-history);
        Object raw=m.get("counts");int[] a;
        if(raw instanceof int[])a=(int[])raw;
        else{
            require(raw instanceof List&&((List<?>)raw).size()==FIELDS);
            a=new int[FIELDS];
            for(int j=0;j<FIELDS;j++)a[j]=MotionLineageR24.number(((List<?>)raw).get(j));
        }
        require(a.length==FIELDS);
        long total=0;
        for(int j=0;j<FIELDS;j++){
            int v=a[j];require(v>=0&&(v==0||MARKS[1+j/CHANNELS]<end));
            total+=v;
        }
        int signal=dominant(a);
        require(total*4*K<=history+paid&&signal==MotionLineageR24.number(m.get("field")));
        return signal;
    }
    private static final int STRIDE=2*(K+1);
    /**
     * Prequential log Bayes factors, separately for each measured context.
     * KT predictive probabilities of the observed source slot are computed
     * BEFORE incrementing either side. Each pooled control sees exactly
     * the same eligible labels. A fork consumes both supports forever.
     */
    static final class Probes {
        // A row can reach only one leaf. Counts stay unsigned bytes
        // until needed. Promotion preserves the exact KT products.
        private byte[] small=new byte[STRIDE*FIELDS];
        private short[] large;
        private int count(int index){return large==null?(small[index]&255):large[index];}
        private void add(int index){
            if(large==null){
                if((small[index]&255)<255){small[index]++;return;}
                large=new short[small.length];
                for(int j=0;j<small.length;j++)large[j]=(short)(small[j]&255);
                small=null;
            }
            large[index]++;
        }
        final double[] credit=new double[FIELDS];
        int update(byte[] flags,int y,int splits){
            require(y>=0&&y<K);
            double best=0.;
            int chosen=-1;
            for(int f=0;f<FIELDS;f++){
                if(flags[f]==0)continue;
                int a=f*STRIDE+(flags[f]>0?K+1:0),b=f*STRIDE+(flags[f]>0?0:K+1);
                int n=count(a+K),m=count(b+K),l=count(a+y),r=count(b+y);
                require(n+m<10000);
                double ratio=(l+.5)*(n+m+K*.5)/((l+r+.5)*(n+K*.5));
                credit[f]+=StrictMath.log(ratio);
                add(a+y);add(a+K);
                if(n+1<2*K||m<2*K)continue;
                // Pay for candidate field, repeated time, and tree size.
                // Development search only. No certification evidence.
                double price=StrictMath.log((double)FIELDS*(n+m+1.)*(n+m+2.)*(splits+1.)*(splits+2.));
                double net=credit[f]-price;
                if(net>best){best=net;chosen=f;}
            }
            return chosen;
        }
    }
}
