package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.CardRowsR35.*;
import static com.ethk3.novaonepro.strategyv2.CardFieldR35.Law.*;
import com.ethk3.novaonepro.strategyv2.CardFieldR35.Frame;

/** Learners with shared position and number axes. Every gradient is made
 * from the pre-update field. No read path advances an optimizer or index. */
final class CardLayersR35 {
    private static final int NEIGHBORS=32,DEPTH=8;
    private final double[] set,lag,graph,teacher,conv,attention,library,error;
    CardLayersR35(CardFieldR35 field){
        set=field.allocate(14);lag=field.allocate(20);graph=field.allocate(20);
        teacher=field.allocate(100);conv=field.allocate(24);attention=field.allocate(DEPTH+3);
        library=field.allocate(NEIGHBORS*20);error=field.allocate(NEIGHBORS*SIZE);
        set[0]=.23;set[3]=-.16;set[8]=.18;set[11]=-.27;
        for(int h=0;h<4;h++)conv[h*6+h]=.25;
    }
    private static double feature(CardRowsR35 x,int p,int d,int i){
        switch(i){
            case 0:return x.source[d]==p?1:0;
            case 1:return x.source[d]==(p+1)%10?1:0;
            case 2:return x.from(d,2)==p?1:0;
            case 3:return x.source[d]==x.from(d,2)?1:0;
            case 4:return x.age[p*10+d]==0?0:1.0/x.age[p*10+d];
            case 5:return (x.source[d]+10-p)%10/9.0;
            default:throw new AssertionError();
        }
    }
    /** Sum pooling over all labels gives the same reference under any
     * simultaneous relabeling. Shared weights enforce equivariance. The
     * mean modulates each label and its gradient includes all ten logits. */
    private void network(Frame f,int[] y){
        var x=f.x;
        boolean fit=y!=null;
        double[] probs=fit?f.get(H08):f.row(H08);
        double[] g=new double[14],hidden=new double[20];
        for(int p=0;p<10;p++){
            for(int h=0;h<2;h++){
                int w=7*h;
                double mean=0;
                for(int d=0;d<10;d++){
                    double z=0;
                    for(int k=0;k<6;k++)z+=set[w+k]*feature(x,p,d,k);
                    hidden[h*10+d]=StrictMath.tanh(z);
                    mean+=hidden[h*10+d]/10;
                }
                double aggregate=0;
                if(fit)for(int d=0;d<10;d++)
                    aggregate+=((y[p]==d+1?1:0)-probs[10*p+d])*hidden[h*10+d]/10;
                for(int d=0;d<10;d++){
                    int i=10*p+d;
                    double a=hidden[h*10+d];
                    if(!fit){probs[i]+=set[w+6]*a*(1+mean);continue;}
                    double r=(y[p]==d+1?1:0)-probs[i];
                    g[w+6]+=r*a*(1+mean);
                    double delta=(r*(1+mean)+aggregate)*set[w+6]*(1-a*a);
                    for(int k=0;k<6;k++)g[w+k]+=delta*feature(x,p,d,k);
                }
            }
        }
        if(!fit)normalize(probs,true);
        else for(int j=0;j<set.length;j++)set[j]=.9998*set[j]+.017*g[j];
    }
    private static double input(CardRowsR35 x,int p,int d,int origin,int dilation,int k){
        int position=k%2==0?p:(p+1)%10;
        return x.at(position,origin+(k/2)*dilation)==d?1:0;
    }
    private void convolution(Frame f,int[] y){
        double[] g=new double[24];
        boolean fit=y!=null;
        double[] out=fit?f.get(H22):f.row(H22);
        for(int h=0;h<4;h++){
            int w=h*6;
            for(int i=0;i<SIZE;i++){
                int p=i/10,d=i%10;
                for(int origin=1;origin<=3;origin++){
                    double z=conv[w+4];
                    for(int k=0;k<4;k++)z+=conv[w+k]*input(f.x,p,d,origin,1<<h,k);
                    double a=StrictMath.tanh(z);
                    if(!fit){out[i]+=conv[w+5]*a/origin;continue;}
                    double r=((y[p]==d+1?1:0)-out[i])/origin;
                    g[w+5]+=r*a;
                    double b=r*conv[w+5]*(1-a*a);
                    g[w+4]+=b;
                    for(int k=0;k<4;k++)g[w+k]+=b*input(f.x,p,d,origin,1<<h,k);
                }
            }
        }
        if(!fit)normalize(out,true);
        else for(int i=0;i<g.length;i++)conv[i]=.9995*conv[i]+.012*g[i];
    }
    private static double key(CardRowsR35 x,int p,int l,int k){
        int d=x.at((p+1)%10,l);
        if(k==0)return x.at(p,1)==d?1:0;
        if(k==1)return x.from(d,l+1)==p?1:0;
        return x.at((p+1)%10,1)==d?1:0;
    }
    /** A shared query scores each absolute lag, retaining order even if
     * the histogram is unchanged. Group sparsity shrinks lag offsets. */
    private void attend(Frame f,int[] y){
        double[] g=new double[attention.length],score=new double[DEPTH];
        boolean fit=y!=null;
        double[] out=fit?f.get(H25):f.row(H25);
        for(int p=0;p<10;p++){
            double denom=0;
            for(int i=0;i<DEPTH;i++){
                double z=attention[i];
                for(int j=0;j<3;j++)z+=attention[j+DEPTH]*key(f.x,p,i+1,j);
                score[i]=StrictMath.exp(z);
                denom+=score[i];
            }
            if(!fit){
                Arrays.fill(out,p*10,p*10+10,.035);
                for(int i=0;i<DEPTH;i++)
                    out[p*10+f.x.at((p+1)%10,i+1)]+=.65*score[i]/denom;
                continue;
            }
            int d=y[p]-1;
            double q=out[p*10+d];
            for(int i=0;i<DEPTH;i++){
                double r=score[i]/denom*((f.x.at((p+1)%10,i+1)==d?.65:0)-(q-.035))/q;
                g[i]+=r;
                for(int k=0;k<3;k++)g[DEPTH+k]+=r*key(f.x,p,i+1,k);
            }
        }
        if(fit)for(int i=0;i<g.length;i++){
            double v=clip(attention[i]+.009*g[i],-5,5);
            attention[i]=i>=DEPTH?v:Math.copySign(Math.max(0,Math.abs(v)-.0005),v);
        }
    }
    private static void residuals(Frame f){
        // The previous label is compared to the frequency student that
        // could be fitted BEFORE that label (lags 2..24), never to itself.
        for(int p=0;p<10;p++){
            int first=10*p;
            Arrays.fill(f.lagged,first,first+10,-1.0/33);
            for(int k=2;k<=HISTORY;k++)f.lagged[first+f.x.at(p,k)]-=1.0/33;
            f.lagged[first+f.x.past[p]]+=1;
        }
    }
    private static double filtered(Frame f,double[] flow,int p,int d){
        double sum=0,degree=0,r=f.lagged[p*10+d];
        for(int q=0;q<10;q++)if(q!=p){
            double edge=flow[p*10+q]+flow[q*10+p];
            if(edge<4)continue;
            sum+=edge*(f.lagged[q*10+d]-r);degree+=edge;
        }
        return degree>0?r+.7*sum/degree:r;
    }
    private void ridge(Frame f,double[] flow,int[] y){
        if(y==null){f.row(H11);f.row(H12);}
        for(int i=0;i<SIZE;i++){
            int p=i/10,d=i%10;
            double lagged=f.lagged[i],neighbor=filtered(f,flow,p,d);
            double base=f.get(H01)[i];
            if(y==null){
                f.get(H11)[i]=Math.max(.001,base+lagged*lag[p]/(lag[10+p]+6));
                f.get(H12)[i]=Math.max(.001,base+neighbor*graph[p]/(graph[10+p]+6));
            }else{
                double r=(y[p]==d+1?1:0)-base;
                lag[p]+=r*lagged;lag[10+p]+=lagged*lagged;
                graph[p]+=r*neighbor;graph[10+p]+=neighbor*neighbor;
            }
        }
        if(y==null){normalize(f.get(H11),false);normalize(f.get(H12),false);}
    }
    private void neighbors(Frame f,int n){
        double[] out=f.row(H23);
        double total=0;
        for(int j=0;j<Math.min(n,NEIGHBORS);j++){
            int distance=0;
            for(int k=0;k<20;k++)if(library[j*20+k]!=f.x.past[k])distance++;
            if(distance>16)continue;
            double w=StrictMath.exp(.5*(16-distance));
            for(int i=0;i<SIZE;i++)out[i]+=error[j*SIZE+i]*w;
            total+=w;
        }
        for(int i=0;i<SIZE;i++)out[i]=Math.max(.002,f.get(H02)[i]+out[i]/(total+12));
        normalize(out,false);
    }
    void predict(Frame f,double[] flow,int n){
        network(f,null);convolution(f,null);attend(f,null);
        residuals(f);ridge(f,flow,null);neighbors(f,n);
        f.store(H14,teacher.clone());normalize(f.get(H14),true);
    }
    void observe(Frame f,int[] y,double[] flow,int n){
        network(f,y);convolution(f,y);attend(f,y);ridge(f,flow,y);
        int slot=n%NEIGHBORS;
        for(int j=0;j<20;j++)library[20*slot+j]=f.x.past[j];
        for(int i=0;i<SIZE;i++){
            double truth=y[i/10]==i%10+1?1:0;
            error[slot*SIZE+i]=truth-f.get(H02)[i];
            teacher[i]+=.072*(.7*truth+.3*f.get(H21)[i]-f.get(H14)[i]);
        }
    }
}
