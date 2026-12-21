package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;

/**
 * Sparse alternating tensor contraction on the first TRAIN block.
 * Each observed response is a complete 10 by 10 movement matrix. For a
 * provisional set of three sensors, learn a balanced third-difference
 * matrix R. With two of them fixed, project each response onto R in the
 * current slot chart. Choose the new operand by its balanced conditional
 * contrast on this projection. Rebuild R and the coordinate chart after
 * an edit. Exact later checks run on the edited program, including a
 * changed chart in the rotation law. No frequency of winning wagers,
 * selector threshold, SELECT or third-block observation enters this fit.
 */
final class TripleInductionR24 {
    static final int LIMIT=320,SEEDS=9,PASSES=2;
    final TriplePanelR24 panel;
    final boolean turn;
    final int iteration,rows;
    final long parent,partner;
    final int[] atoms=new int[LIMIT];
    final byte[][] z=new byte[LIMIT][];
    final Map<Integer,Integer> which=new LinkedHashMap<>();
    final int[] dependency=new int[8],seen=new int[8];
    final double[] projected,totals=new double[8];
    final int[] cells;
    final int[][] responses;
    final double[] response=new double[K*K];
    final int[][] joint=new int[8][K*K];
    final int[][] flow=new int[K][K];
    final List<Object> steps=new ArrayList<>();
    int materialized,balanced,contractions,changed,supported,observed,distinct;
    TripleInductionR24(TriplePanelR24 data,boolean rotation,int iteration,long left,long right){
        this.iteration=iteration;panel=data;turn=rotation;parent=left;partner=right;
        require(iteration>=0&&(left==0||valid(left))&&(right==0||valid(right)));
        rows=data.cuts[1]-data.from;
        projected=new double[rows];cells=new int[rows];responses=new int[rows][K];
        for(int t=data.from;t<data.cuts[1];t++)if(data.valid(t)){
            observed++;
            for(int p=0;p<K;p++)flow[p][data.response(t,p)]++;
        }
        // The full triangle basis has 120 elements. A further dictionary
        // rotates across longer physical lags and operand families. This
        // is a memory/work bound on a sweep, not a persistent roster.
        for(int j=0;j<120;j++)add(atom(0,j,0,1));
        int lagMax=1;
        while(lagMax+1<LAG.length&&4*LAG[lagMax+1]<rows)lagMax++;
        for(int j=0;j<120;j++){
            int series=Math.floorMod(j+iteration,3);
            add(atom(1+series,j,0,1));
        }
        for(int j=0;j<60;j++){
            int k=1+Math.floorMod(iteration*7+j,lagMax);
            int lag=Math.floorMod(iteration+j,3)==0?(k-1)/2:0;
            int source=Math.floorMod(11*iteration+37*j,120);
            int op=Math.floorMod(iteration+j/3,4);
            add((j&1)==0?atom(op,source,lag,k):atom(op,source,k,lag));
        }
        for(long w:new long[]{parent,partner})if(w!=0)for(int j=0;j<N;j++)add(part(w,j));
        for(int i=0;i<which.size();i++){
            if((i&15)==0)CooperativeContinuationR26.poll();
            z[i]=new byte[rows];
            int pos=0,neg=0;
            for(int j=0;j<rows;j++){
                int x=panel.sign(j+panel.from,atoms[i]);
                z[i][j]=(byte)x;
                if(x!=0){materialized++;if(x>0)pos++;else neg++;}
            }
            if(Math.min(pos,neg)>=8)balanced++;
        }
    }
    void add(int atom){
        if(which.containsKey(atom))return;
        int i=which.size();require(i<LIMIT);
        atoms[i]=atom;which.put(atom,i);
    }
    /** Rebuild a response direction in the current, ordered chart. */
    boolean project(long w){
        require(valid(w));
        var rule=new TripleRuleR24(w);
        var f=new TripleRuleR24.Frame();
        Arrays.fill(cells,-1);Arrays.fill(dependency,0);Arrays.fill(response,0.);
        for(int[] row:joint)Arrays.fill(row,0);
        for(int j=0;j<rows;j++){
            int t=panel.from+j;
            if(!panel.ready(t,rule))continue;
            f.read(rule,panel.path,t-1,turn);
            cells[j]=f.cell;dependency[f.cell]++;
            for(int p=0;p<K;p++)responses[j][p]=p*K+f.digit[panel.d.draws[t][p]-1];
        }
        for(int n:dependency)if(n<2)return false;
        for(int j=0;j<rows;j++)if(cells[j]>=0){
            double a=TripleFitR24.WALSH[cells[j]][7]/(8.*dependency[cells[j]]);
            for(int k:responses[j]){response[k]+=a;joint[cells[j]][k]++;}
        }
        double norm=0.;for(double a:response)norm+=a*a;
        if(norm<=1.e-14)return false;
        for(int j=0;j<rows;j++)if(cells[j]>=0){
            // Leave the current matrix out of its OWN contraction.
            // Replacing its cell mean by (sum - M)/(n - 1) changes
            // <R,M> by sign(c) * (<mean_c,M> - K)/(8*(n - 1)).
            int c=cells[j],m=dependency[c],same=0;
            double v=0.;
            for(int k:responses[j]){v+=response[k];same+=joint[c][k];}
            projected[j]=v+TripleFitR24.WALSH[c][7]*(same/(double)m-K)/(8.*(m-1));
        }
        supported++;return true;
    }
    /**
     * A single output contraction can be nearly zero while one position
     * still has a large interaction. Keep all 100 response coordinates on
     * the first update. Scores subtract the exact within-cell variance of
     * each sample mean. This removes each observation's diagonal self-term.
     * No data from block two or three select the search direction.
     */
    final int[][] fiber=new int[8][K*K];
    double energy;
    int fullAxis(long w,int axis){
        int l=part(w,(axis+1)%3),r=part(w,(axis+2)%3),best=part(w,axis);
        energy=Double.NEGATIVE_INFINITY;
        if(!project(w))return best;
        for(int i=0;i<which.size();i++){
            if((i&15)==0)CooperativeContinuationR26.poll();
            int label=atoms[i];
            if(label==l||label==r||!valid(compose(l,r,label)))continue;
            contractions++;
            Arrays.fill(seen,0);
            for(int[] row:fiber)Arrays.fill(row,0);
            byte[] q=z[i];
            for(int j=0;j<rows;j++)if(cells[j]>=0&&q[j]!=0){
                int c=(cells[j]&~(1<<axis))|(q[j]<0?1<<axis:0);
                int[] hist=fiber[c];seen[c]++;
                for(int key:responses[j])hist[key]++;
            }
            double factor=0.;
            for(int n:seen){if(n<2){factor=0.;break;}factor+=1./n;}
            if(factor==0.)continue;
            double value=Double.NEGATIVE_INFINITY;
            for(int p=0;p<K;p++){
                double square=0.,bias=0.;
                for(int c=0;c<8;c++)bias+=1./(seen[c]-1);
                for(int k=p*K;k<p*K+K;k++){
                    double sum=0.;
                    for(int c=0;c<8;c++){
                        double prob=(double)fiber[c][k]/seen[c];
                        sum+=TripleFitR24.WALSH[c][7]*prob;
                        bias-=prob*prob/(seen[c]-1);
                    }
                    square+=sum*sum;
                }
                value=Math.max(value,(square-bias)/factor);
            }
            if(value>energy||value==energy&&label<best){energy=value;best=label;}
        }
        if(best!=part(w,axis))changed++;
        return best;
    }
    int replace(long w,int axis){
        require(axis>=0&&axis<N);
        int l=part(w,(axis+1)%3),r=part(w,(axis+2)%3);
        int best=part(w,axis);
        double maximum=-1.;
        if(!project(w))return best;
        // No pair or triple library is enumerated. A candidate is a
        // single column of the current dictionary. Partial projections
        // are computed only on common rows and penalised for missingness.
        for(int i=0;i<which.size();i++){
            if((i&15)==0)CooperativeContinuationR26.poll();
            int label=atoms[i];
            if(label==l||label==r||!valid(compose(l,r,label)))continue;
            contractions++;
            Arrays.fill(totals,0.);Arrays.fill(seen,0);
            byte[] q=z[i];
            for(int j=0;j<rows;j++)if(cells[j]>=0&&q[j]!=0){
                int c=(cells[j]&~(1<<axis))|(q[j]<0?1<<axis:0);
                totals[c]+=projected[j];seen[c]++;
            }
            double sum=0.,noise=0.;
            for(int c=0;c<8;c++){
                if(seen[c]<2){noise=0.;break;}
                sum+=TripleFitR24.WALSH[c][7]*totals[c]/seen[c];noise+=1./seen[c];
            }
            if(noise==0.)continue;
            double gain=sum*sum/noise;
            if(gain>maximum||gain==maximum&&label<best){maximum=gain;best=label;}
        }
        if(best!=part(w,axis))changed++;
        return best;
    }
    /** Grow three disjoint source groups from the empirical movement
     * graph. A deterministic partition is retained as a neutral start
     * when all directed flows are tied or the graph has no memory. */
    long grouped(int mode){
        int[] selected=new int[N];int used=0;
        for(int j=0;j<N;j++){
            int pick=0,best=Integer.MIN_VALUE;
            for(int s=0;s<120;s++){
                if((SUPPORT[s]&used)!=0)continue;
                int[] v=VERTICES[s];
                int f=0,b=0;
                for(int k=0;k<3;k++){
                    int a=v[k],c=v[(k+1)%3];f+=flow[a][c];b+=flow[c][a];
                }
                int score=mode==0?0:mode==1?f+b:mode==2?Math.abs(f-b):-f-b;
                if(score>best){best=score;pick=s;}
            }
            selected[j]=atom(0,pick,0,1);used|=SUPPORT[pick];
        }
        return compose(selected[0],selected[1],selected[2]);
    }
    interface Visitor {void accept(String role,long r);}
    void pursue(Visitor visit){
        var seenRules=new HashSet<Long>();
        for(int i=0;i<SEEDS;i++){
            String role;
            long start;
            if(i<4){
                role=i==0?"BASIS":"GRAPH";
                start=grouped(i);
            }else if(i==4&&parent!=0){role="EDIT";start=parent;}
            else if(i==5&&partner!=0&&parent!=0){
                role="FUSION";
                start=compose(part(parent,iteration%3),part(partner,(iteration+1)%3),part(parent,(iteration+2)%3));
            }else{
                role="SCOUT";
                int a=Math.floorMod(iteration*19+31*i,120);
                int b=Math.floorMod(iteration*37+23*i,120);
                int c=Math.floorMod(iteration*53+11*i,which.size()-240);
                start=compose(atoms[a],atoms[120+b],atoms[240+c]);
            }
            if(!valid(start))continue;
            if(seenRules.add(start))visit.accept(role,start);
            long w=start;
            var trace=new ArrayList<Object>();trace.add(Long.toString(start));
            // The three first edits have the same input, so replacing an
            // already useful sensor cannot destroy both other directions.
            double maximum=Double.NEGATIVE_INFINITY;
            for(int j=0;j<N;j++){
                int replacement=fullAxis(start,j);
                long proposal=compose(replacement,part(start,(j+1)%N),part(start,(j+2)%N));
                require(valid(proposal));
                if(proposal!=start){
                    trace.add(Long.toString(proposal));
                    if(seenRules.add(proposal))visit.accept(role+"_CONTRACTION",proposal);
                }
                if(energy>maximum){maximum=energy;w=proposal;}
            }
            // Track physical operands rather than mutable array indices
            // when canonical sorting changes their order after an edit.
            for(int n=1;n<PASSES;n++){
                long before=w;
                for(int k=0;k<N;k++){
                    int x=part(before,(n+i+k)%N),j=0;
                    while(j<N&&part(w,j)!=x)j++;
                    if(j==N)continue;
                    int y=replace(w,j);
                    if(x==y)continue;
                    w=compose(y,part(w,(j+1)%N),part(w,(j+2)%N));
                    require(valid(w));trace.add(Long.toString(w));
                    if(seenRules.add(w))visit.accept(role+"_CONTRACTION",w);
                }
                if(before==w)break;
            }
            steps.add(Arrays.asList(role,trace));
        }
        distinct=seenRules.size();require(distinct<=SEEDS*(1+N*PASSES));
    }
    Map<String,Object> record(){
        var x=new LinkedHashMap<String,Object>();
        x.put("dictionary",Arrays.copyOf(atoms,which.size()));
        x.put("activities",Arrays.asList(rows,observed,materialized,balanced,supported,contractions,changed,distinct));
        x.put("flow",Arrays.asList(flow));x.put("trace",steps);x.put("digest",digest(steps));return x;
    }
}
