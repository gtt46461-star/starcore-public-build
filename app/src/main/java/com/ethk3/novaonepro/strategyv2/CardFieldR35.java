package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.CardRowsR35.*;

/** A shared prequential run fits each distinct law once. Sharing is confined
 * to this source calendar. These are research inputs, never certificates.
 * A row in a probability matrix always denotes one physical position. */
final class CardFieldR35 {
    private static final int MAGIC=0x43333501,WINDOW=96,MATCH_FIT=64;
    enum Law {
        H01("double-centered log marginal"),
        H02("rolling one-step permutation transport"),
        H03("observed risk sets, right censoring"),
        H04("variable order Markov"),
        H05("inverse categorical Bayes"),
        H08("equivariant set network"),
        H09("disagreement and entropy gate"),
        H10("one-sided error CUSUM"),
        H11("delayed residual ridge"),
        H12("position Laplacian residual"),
        H13("two-speed exponential loss"),
        H14("causal teacher cross entropy"),
        H15("shrunk paired error covariance"),
        H17("selected triple isotonic calibration"),
        H18("sparse paired rescue selector"),
        H21("entropic marginal projection"),
        H22("dilated causal convolution"),
        H23("radius bounded neighbor residual"),
        H24("two-state forward filtering"),
        H25("absolute-lag sparse attention"),
        H26("held-out strength assignment"),
        H27("excess over marginal, partial matching"),
        H28("hierarchical lag interaction"),
        H29("paired gain tree"),
        H30("regime memory with rejection"),
        H31("shared paired action correction");
        final String law,kernel;
        Law(String law){
            this.law=law;
            kernel=StatsR27.sha256("CARD_FIELD_1|"+law);
        }
    }
    static final Law[] LAWS=Law.values();
    static final class Frame {
        final CardRowsR35 x;
        private final double[][] output=new double[LAWS.length][];
        final double[] lagged=new double[SIZE];
        final int[] fixed=new int[10],partial=new int[10];
        Frame(CardRowsR35 x){this.x=x;}
        double[] get(Law law){return output[law.ordinal()];}
        double[] row(Law law){
            require(get(law)==null);
            return output[law.ordinal()]=new double[SIZE];
        }
        void store(Law law,double[] result){
            require(get(law)==null&&result.length==SIZE);output[law.ordinal()]=result;
        }
    }
    private final List<double[]> weights=new ArrayList<>();
    double[] allocate(int n){
        double[] w=new double[n];weights.add(w);return w;
    }
    private final double[] counts=allocate(SIZE),flow=allocate(SIZE),ring=allocate(WINDOW*10),
            risk=allocate(240),event=allocate(240),shortOrder=allocate(1000),longOrder=allocate(10000),
            left=allocate(1000),right=allocate(1000),mapping=allocate(SIZE),strength=allocate(10),
            excess=allocate(SIZE),interaction=allocate(4*SIZE),support=allocate(40);
    private final CardLayersR35 layers=new CardLayersR35(this);
    private final CardCommitteeR35 committee=new CardCommitteeR35(this);
    private int steps;
    private long through=-1;
    private String numeric;
    /** Omit protocol, count, clock and storage framing from the weight digest. */
    String numerical(){
        if(numeric==null){
            byte[] all=checkpoint();
            numeric=StatsR27.sha256(Arrays.copyOfRange(all,16,all.length));
        }
        return numeric;
    }
    int steps(){return steps;}
    long through(){return through;}
    byte[] checkpoint(){
        try{
            ByteArrayOutputStream b=new ByteArrayOutputStream();
            try(DataOutputStream o=new DataOutputStream(b)){
                o.writeInt(MAGIC);o.writeInt(steps);o.writeLong(through);
                for(double[] w:weights)for(double v:w){require(Double.isFinite(v));o.writeDouble(v);}
            }
            return b.toByteArray();
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    static CardFieldR35 open(byte[] bytes,String digest){
        require(bytes!=null&&StatsR27.sha256(bytes).equals(digest));
        var model=new CardFieldR35();
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes))){
            require(in.readInt()==MAGIC);
            model.steps=in.readInt();model.through=in.readLong();
            require(model.steps>=0&&(model.steps==0?model.through==-1:model.through>=model.steps));
            for(double[] w:model.weights)for(int i=0;i<w.length;i++){
                w[i]=in.readDouble();require(Double.isFinite(w[i]));
            }
            require(in.read()==-1);
        }catch(IOException e){throw new IllegalArgumentException("R35_CARD_TRUNCATED",e);}
        return model;
    }
    /** Read only, including assignment scratch and all prequential teachers. */
    Frame predict(CardRowsR35 x){
        Frame f=new Frame(x);
        marginals(f);
        transitions(f);
        assignments(f);
        layers.predict(f,flow,steps);
        committee.predict(f,steps);
        for(Law law:LAWS)require(f.get(law)!=null);
        return f;
    }
    Frame train(CardRowsR35 x,int[] y){
        permutation(y);
        require(x.target>through&&steps<Integer.MAX_VALUE);
        Frame f=predict(x);
        numeric=null;
        // Consume exactly these frozen teacher outputs, before any base fit.
        committee.observe(f,y,steps);
        layers.observe(f,y,flow,steps);
        for(int p=0;p<10;p++){
            int digit=y[p]-1,actual=p*10+digit,src=x.source[digit];
            int tail=p*10+x.past[p],state=tail*10+x.at(p,2);
            int slot=(steps%WINDOW)*10+p;
            if(steps>=WINDOW)flow[10*p+(int)ring[slot]]--;
            ring[slot]=src;
            flow[10*p+src]++;
            counts[actual]++;
            shortOrder[10*tail+digit]++;longOrder[10*state+digit]++;
            left[10*actual+x.at((p+1)%10,1)]++;
            right[10*actual+x.at((p+9)%10,2)]++;
            if(steps<MATCH_FIT)mapping[10*p+x.from(digit,2)]++;
            else if(x.at(f.fixed[p],2)==digit)strength[p]++;
            // Only previously observed intervals enter the hazard denominator.
            // The unclosed interval contributes risk, never a fabricated event.
            for(int d=0;d<10;d++){
                int age=x.age[10*p+d]-1;
                if(age>=0){
                    int cell=24*p+age;
                    risk[cell]++;
                    if(d==digit)event[cell]++;
                }
                int index=10*p+d;
                int edge=10*p+x.source[d];
                excess[edge]+=(digit==d?1:0)-f.get(Law.H01)[index];
            }
            int group=group(x,p);
            support[4*p+group]++;
            for(int d=0;d<10;d++){
                int i=10*p+d;
                double error=(d==digit?1:0)-f.get(Law.H28)[i];
                for(int j=0;j<4;j++){
                    int k=SIZE*j+i;
                    double penalty=j==3?.08:.012;
                    interaction[k]+=.043*(basis(group,j)*error-penalty*interaction[k]);
                }
            }
        }
        steps++;through=x.target;
        return f;
    }
    private void marginals(Frame f){
        double[] centered=f.row(Law.H01),col=new double[10],row=new double[10];
        double total=0;
        for(int i=0;i<SIZE;i++){
            double log=StrictMath.log((counts[i]+2)*10/(steps+20.0));
            centered[i]=log;row[i/10]+=log/10;col[i%10]+=log/10;total+=log/100;
        }
        for(int i=0;i<SIZE;i++)centered[i]+=total-row[i/10]-col[i%10];
        normalize(centered,true);
        double[] transport=f.row(Law.H02),hazard=f.row(Law.H03);
        for(int p=0;p<10;p++)for(int d=0;d<10;d++){
            int i=p*10+d,age=f.x.age[i]-1;
            transport[i]=(flow[10*p+f.x.source[d]]+1)/(Math.min(WINDOW,steps)+10.0);
            hazard[i]=age<0?.1:(event[24*p+age]+1)/(risk[24*p+age]+10);
        }
        normalize(hazard,false);
        double[] projected=f.row(Law.H21);
        for(int i=0;i<SIZE;i++)projected[i]=centered[i]*transport[i];
        for(int round=0;round<512;round++){
            if(round>0&&(round&63)==0)CooperativeContinuationR26.poll();
            normalize(projected,false);
            double residual=0;
            for(int d=0;d<10;d++){
                double sum=0;
                for(int j=d;j<SIZE;j+=10)sum+=projected[j];
                residual=Math.max(residual,Math.abs(1-sum));
                if(sum>0)for(int j=d;j<SIZE;j+=10)projected[j]/=sum;
            }
            if(residual<=1e-10)return;
        }
        throw new IllegalStateException("R35_CARD_MARGINAL_NONCONVERGENCE");
    }
    private static int group(CardRowsR35 x,int p){
        return (x.at((p+1)%10,1)<5?1:0)+(x.at((p+9)%10,2)<5?2:0);
    }
    private static int basis(int group,int j){
        if(j==0)return 1;
        if(j==3)return group==0||group==3?1:-1;
        return (group&j)==0?-1:1;
    }
    private void transitions(Frame f){
        double[] markov=f.row(Law.H04),bayes=f.row(Law.H05),joint=f.row(Law.H28);
        var x=f.x;
        for(int p=0;p<10;p++){
            int tail=10*p+x.past[p],state=tail*10+x.at(p,2);
            double n=0,m=0;
            for(int d=0;d<10;d++){n+=shortOrder[10*tail+d];m+=longOrder[10*state+d];}
            int g=group(x,p);
            boolean overlap=true;
            for(int k=0;k<4;k++)if(support[4*p+k]<8)overlap=false;
            for(int d=0;d<10;d++){
                int i=10*p+d;
                double first=(shortOrder[10*tail+d]+1)/(n+10);
                markov[i]=(longOrder[10*state+d]+8*first)/(m+8);
                double denom=counts[i]+10;
                bayes[i]=(counts[i]+1)*(left[10*i+x.at((p+1)%10,1)]+1)
                        *(right[10*i+x.at((p+9)%10,2)]+1)/(denom*denom);
                for(int j=0;j<(overlap?4:3);j++)joint[i]+=basis(g,j)*interaction[j*SIZE+i];
            }
        }
        normalize(bayes,false);normalize(joint,true);
    }
    private void assignments(Frame f){
        long[] full=new long[SIZE],partial=new long[SIZE];
        for(int i=0;i<SIZE;i++){
            full[i]=(long)mapping[i];
            // An edge of weight zero represents a dummy. A maximum matching
            // on positive edges extends to a full assignment with zero edges.
            partial[i]=Math.max(0,Math.round(10000*(excess[i]-StrictMath.sqrt(.18*steps))));
        }
        var solver=new AssignmentMapR24();
        solver.maximize(full,f.fixed);solver.maximize(partial,f.partial);
        double[] fixed=f.row(Law.H26),sparse=f.row(Law.H27);
        int matched=0,used=0;
        double reliability=0;
        for(int p=0;p<10;p++){
            double n=Math.max(0,steps-MATCH_FIT);
            double a=clip((strength[p]-.1*n)/(.9*n+12),0,.95);
            for(int d=0;d<10;d++)fixed[10*p+d]=(1-a)/10+(f.x.at(f.fixed[p],2)==d?a:0);
            int src=f.partial[p];
            long edge=partial[p*10+src];
            if(edge<=0){f.partial[p]=-1;continue;}
            matched++;used|=1<<src;
            double margin=edge;
            for(int j=0;j<10;j++)if(j!=src)margin=Math.min(margin,edge-partial[10*p+j]);
            reliability+=clip((edge+Math.max(0,margin))/(20000*(steps+8)),0,.95);
        }
        double a=matched>0?reliability/matched:0;
        for(int p=0;p<10;p++)for(int d=0;d<10;d++){
            int src=f.x.source[d];
            double completion=f.partial[p]>=0?(src==f.partial[p]?1:0):((used&(1<<src))==0?1.0/(10-matched):0);
            sparse[10*p+d]=(1-a)/10+a*completion;
        }
    }
}
