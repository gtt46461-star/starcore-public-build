package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardProcessR24.*;

/**
 * Learn noncommuting words on two successive relative permutations. The
 * alphabet consists of the two maps and their inverses. A child cannot
 * inherit the parent's forecasts, hits or training dates. The resident
 * width bounds work per draw, never the number of successive proposals.
 */
final class BoardWordsR24 {
    static final int ROOTS=5,WAKE=24,WIDTH=20,EDGE=MEMO+4,SIZE=4+WIDTH*2;
    static final long IDENTITY=0x9876543210L;
    static long pack(int[] a){
        long z=0;
        for(int i=0;i<K;i++)z|=(long)a[i]<<(i*4);
        return z;
    }
    static int at(long map,int i){return (int)(map>>>(4*i))&15;}
    static long reverse(long map){
        long r=0;
        for(int i=0;i<K;i++)r|=(long)i<<(4*at(map,i));
        return r;
    }
    static long apply(long start,long operation){
        long p=0;
        for(int i=0;i<K;i++)p|=(long)at(operation,at(start,i))<<(4*i);
        return p;
    }
    static int matches(long path,int[] answer){
        int h=0;
        for(int i=0;i<K;i++)if(at(path,i)==answer[i])h++;
        return h;
    }
    // A child is the old word followed by a symbol. Adjacent inverse
    // letters are forbidden. Applying in the reverse order changes meaning.
    static int extend(int code,int op){
        if(op<0||op>=4||code<=0||code>=(1<<24)||code>1&&((code&3)^1)==op)return 0;
        return (code<<2)|op;
    }
    static long evaluate(int code,double[] frame){
        long p=IDENTITY;
        for(int k=30-Integer.numberOfLeadingZeros(code);k>0;k-=2)
            p=apply(p,(long)frame[MEMO+((code>>>(k-1))&3)]);
        return p;
    }
    static final class Word {
        final int code,id;
        final double[] n=new double[LEVELS],right=new double[LEVELS];
        final int[] early=new int[4],late=new int[4];
        int examples;
        Word(int word,int sequence){code=word;id=sequence;}
        double reliability(int h){
            // One normalized result per target, with a uniform assignment
            // as the initial prediction. Negative associations are allowed.
            return (right[h]+1.)/(n[h]+K);
        }
        int propose(Ticket q,long offered,int[] labels){
            int base=matches(offered,labels);
            int[] gains=examples<WAKE/2?early:late;
            for(int op=0;op<4;op++){
                if(extend(code,op)==0)continue;
                long path=apply(offered,(long)q.hidden[MEMO+op]);
                gains[op]+=matches(path,labels)-base;
            }
            if(++examples<WAKE)return 0;
            examples=0;
            int chosen=-1,value=0;
            for(int op=0;op<4;op++){
                int both=Math.min(early[op],late[op]);
                if(both>value){chosen=op;value=both;}
                early[op]=late[op]=0;
            }
            return chosen<0?0:extend(code,chosen);
        }
    }
    final Word[] active=new Word[WIDTH];
    final int[] index=new int[K];
    final double[] live=new double[WIDTH],difference=new double[WIDTH],rest=new double[WIDTH];
    int size,issued,replaced,cursor,unmatched;
    BoardWordsR24(){
        add(1);
        for(int op=0;op<4;op++)add(extend(1,op));
    }
    void add(int code){
        if(code<=0)return;
        for(int i=0;i<size;i++)if(active[i].code==code)return;
        int next=size;
        if(next==WIDTH){
            // Replace only a measured child. The four primitives and the
            // identity remain as reference paths in every subsequent era.
            double floor=Double.POSITIVE_INFINITY;
            for(int i=ROOTS;i<size;i++){
                Word w=active[i];if(w.n[3]<WAKE)continue;
                double confidence=0.;
                for(int h=0;h<LEVELS;h++){
                    double d=w.reliability(h)-.1;
                    confidence=Math.max(confidence,w.n[h]*d*d);
                }
                if(confidence<floor){floor=confidence;next=i;}
            }
            if(next==WIDTH)return;
            replaced++;
        }else size++;
        active[next]=new Word(code,++issued);
    }
    void prepare(Ticket q,int[] earlier){
        double[] frame=q.hidden;
        long here=pack(q.context),past=pack(earlier);
        frame[MEMO]=here;frame[MEMO+1]=reverse(here);
        frame[MEMO+2]=past;frame[MEMO+3]=reverse(past);
        Arrays.fill(frame,EDGE,EDGE+2*WIDTH,0.);
        for(int i=0;i<size;i++){
            Word term=active[i];
            frame[EDGE+2*i]=term.id;
            frame[EDGE+2*i+1]=evaluate(term.code,frame);
        }
    }
    void age(int h,double multiplier){
        for(int i=0;i<size;i++){
            active[i].n[h]*=multiplier;active[i].right[h]*=multiplier;
        }
    }
    void predict(Ticket q,int h,double[] prior){
        // Bayesian assignment channel. For each map, one output per row
        // has probability p and the other nine split 1-p. Convex pooling
        // preserves both marginals; an over-represented map does not take
        // multiple votes on this draw.
        int start=h*CELL;
        double largest=0.,background=0.;
        for(int i=0;i<size;i++){
            Word w=active[i];
            double p=w.reliability(h),r=(1.-p)/(K-1);
            double quality=p*StrictMath.log(K*p)+(1.-p)*StrictMath.log(K*r);
            // Stay in log space. Clipping strong but unequal evidence
            // to one ceiling makes old and new paths indistinguishable.
            double log=Math.max(0.,quality*w.n[h]);
            long map=(long)q.hidden[EDGE+2*i+1];
            for(int j=0;j<i;j++)if(map==(long)q.hidden[EDGE+2*j+1]&&live[j]>0.){
                if(live[j]>=log)log=0.;
                else live[j]=0.;
                break;
            }
            largest=Math.max(largest,log);live[i]=log;difference[i]=p-r;rest[i]=r;
        }
        double base=StrictMath.exp(-largest),sum=base;
        for(int i=0;i<size;i++){
            double strength=live[i]>0.?StrictMath.exp(live[i]-largest)*(-StrictMath.expm1(-live[i])):0.;
            sum+=strength;background+=rest[i]*strength;live[i]=strength*difference[i];
        }
        for(int k=0;k<CELL;k++)q.hidden[start+k]=(base*prior[k]+background)/sum;
        for(int j=0;j<K;j++)index[q.column[j]]=j;
        for(int i=0;i<size;i++){
            if(live[i]==0.)continue;
            long map=(long)q.hidden[EDGE+2*i+1];
            double value=live[i]/sum;
            for(int r=0;r<K;r++)
                q.hidden[start+r*K+index[at(map,q.row[r])]]+=value;
        }
    }
    void update(Ticket q,int[] y,int h,double weight){
        for(int i=0;i<size;i++){
            Word w=active[i];
            if(w.id!=(int)q.hidden[EDGE+2*i]){
                if(h==0)unmatched++;
                continue;
            }
            w.n[h]+=weight;
            w.right[h]+=weight*matches((long)q.hidden[EDGE+2*i+1],y)/K;
        }
    }
    void evolve(Ticket q,int[] y,int delay){
        if(delay>0)return; // delayed receipts calibrate but do not nominate
        // All terms are scored; only one extension may enter per result.
        int n=size,start=cursor++%n,first=0;
        for(int k=0;k<n;k++){
            int i=(start+k)%n;
            Word w=active[i];
            if((int)q.hidden[EDGE+2*i]!=w.id)continue;
            int word=w.propose(q,(long)q.hidden[EDGE+2*i+1],y);
            if(word!=0&&first==0){
                boolean unique=true;
                for(int j=0;j<n;j++)if(active[j].code==word)unique=false;
                if(unique)first=word;
            }
        }
        if(first!=0)add(first);
    }
}
