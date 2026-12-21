package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProductsR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.D;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.number;

/**
 * A TRAIN-only syntax proposal, not a performance claim. Conditional on
 * the fitted model, compare the issued ten-way probability to the exact
 * renormalized probability with one interaction omitted. This measures
 * its contribution at prediction time, not the effect of retraining.
 *
 * The search closes before the last TRAIN block. Only one question may
 * reach that block. A failed question has no runner-up. Only the pair
 * of operand identities may seed a subsequent cold fit.
 */
final class MatrixAttributionR24 {
    static final int WORK=131072,COUNT=GROUPS*L,OPEN=-2;
    final int split,end;
    final int[] n=new int[GROUPS];
    final double[][] credit=new double[GROUPS][L];
    int chosen=OPEN,rows;
    double later;
    MatrixAttributionR24(int start,int stop){
        require(start>=0&&stop>=start&&stop<=10000);
        split=start;end=stop;
    }
    static String name(int id){
        require(id>=0&&id<COUNT);
        int band=id/L;
        return "最近 "+MARKS[band]+" 期的"+field(id%L/D)+" × 此前 "
                +(MARKS[band+1]-MARKS[band])+" 期的"+field(id%D);
    }
    static String field(int f){
        String kind;
        switch(f%4){
            case 0:kind="转移";break;
            case 1:kind="斜率";break;
            case 2:kind="两步残差";break;
            default:kind="顺序差";
        }
        return (f>=4?"组合":"原位")+kind;
    }
    // p is already normalized WITH the y-independent, sealed coefficient.
    // log(p_y / p_without_y) = log(sum p_i exp(w*(z_y-z_i))).
    static double without(Row f,double w,int j,int y){
        if(w==0.)return 0.;
        double sum=0.,z=f.z[y*L+j];
        for(int i=0;i<K;i++)sum+=f.p[i]*StrictMath.expm1(w*(z-f.z[i*L+j]));
        double result=StrictMath.log1p(sum);
        require(Double.isFinite(result));
        return result;
    }
    private int choose(){
        double best=1.e-10;int term=-1;
        for(int b=0;b<GROUPS;b++)if(n[b]>=48)for(int j=0;j<L;j++){
            double v=credit[b][j];
            if(v>best){best=v;term=b*L+j;}
        }
        return term;
    }
    private void freeze(){if(chosen==OPEN)chosen=choose();}
    void pay(int t,int b,Row f,double[] weights,int y){
        require(t>=MARKS[b+1]&&t<end);
        if(t<split){
            require(chosen==OPEN);
            n[b]++;
            for(int j=0;j<L;j++)credit[b][j]+=without(f,weights[j],j,y);
        }else{
            freeze();
            if(chosen<0||chosen/L!=b)return;
            int j=chosen%L;
            rows++;later+=without(f,weights[j],j,y);
        }
    }
    private int accepted(){return rows>=24&&later>1.e-10?chosen:-1;}
    Map<String,Object> record(){
        freeze();var m=new LinkedHashMap<String,Object>();
        m.put("scope","TRAIN_OMISSION");m.put("formal",false);m.put("independent",false);
        m.put("split",split);m.put("end",end);
        var table=new ArrayList<Object>();
        for(int b=0;b<GROUPS;b++){
            var r=new ArrayList<Object>();r.add(n[b]);
            if(n[b]>0)for(double v:credit[b])r.add(v);
            table.add(r);
        }
        m.put("search",table);m.put("chosen",chosen);
        m.put("rows",rows);m.put("gain",later);m.put("field",accepted());
        return m;
    }
    private static double score(Object z,int samples){
        require(z instanceof Number);double v=((Number)z).doubleValue();
        // A centred pair is between -4 and 4. The coefficient norm
        // is bounded by sqrt(8), so 24 nats per draw is conservative.
        require(Double.isFinite(v)&&Math.abs(v)<=24.*samples);
        return v;
    }
    static int read(Object data,int split,int end){
        var m=MotionLineageR24.row(data);
        require(m.size()==10&&"TRAIN_OMISSION".equals(m.get("scope"))
                &&Boolean.FALSE.equals(m.get("formal"))&&Boolean.FALSE.equals(m.get("independent"))
                &&number(m.get("split"))==split&&number(m.get("end"))==end);
        var a=new MatrixAttributionR24(split,end);
        var table=(List<?>)m.get("search");
        require(table.size()==GROUPS);
        for(int i=0;i<GROUPS;i++){
            var r=(List<?>)table.get(i);int n=a.n[i]=number(r.get(0));
            require(n>=0&&n<=Math.max(0,split-MARKS[i+1])&&r.size()==(n>0?L+1:1)
                    &&(i==0||n<=a.n[i-1]));
            if(n>0)for(int j=0;j<L;j++)a.credit[i][j]=score(r.get(j+1),n);
        }
        a.freeze();require(a.chosen==number(m.get("chosen")));
        a.rows=number(m.get("rows"));
        require(a.rows>=0&&a.rows<=end-split&&(a.chosen>=0||a.rows==0));
        a.later=score(m.get("gain"),a.rows);
        require(a.accepted()==number(m.get("field")));
        return a.accepted();
    }
}
