package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;

/**
 * Structural alternatives to the position-bound generators. The two
 * learned transport words give the axes a common address space. The four
 * inputs are complete permutation estimates frozen before the target. No
 * actual result or selected position enters this class. BoardAdaptiveR24
 * estimates the response and updates it only on the matching receipt.
 */
final class BoardGeometryR24 {
    static final int HEAP=8<<10;
    static final String ODDS="field_rectangle_odds",ORDER="field_order_effect",
            PASSAGE="field_first_passage",REGRET="field_exchange_regret",
            MODE="field_latent_mode",COMMON="field_common_component";
    static String law(String family){
        switch(family){
            case "I14":return BoardTriplesR24.OP;
            case "I15":return ODDS;
            case "I16":return ORDER;
            case "I17":return PASSAGE;
            case "I18":return REGRET;
            case "I19":return MODE;
            case "I20":return COMMON;
            default:throw new IllegalArgumentException("R24_GEOMETRY_SLOT");
        }
    }
    static boolean supports(String op){
        return BoardTriplesR24.OP.equals(op)||ODDS.equals(op)||ORDER.equals(op)||PASSAGE.equals(op)||REGRET.equals(op)||MODE.equals(op)||COMMON.equals(op);
    }
    static String source(String op){
        switch(op){
            case BoardTriplesR24.OP:return "I14";
            case ODDS:return "I15";
            case ORDER:return "I16";
            case PASSAGE:return "I17";
            case REGRET:return "I18";
            case MODE:return "I19";
            case COMMON:return "I20";
            default:throw new IllegalArgumentException("R24_GEOMETRY_LAW");
        }
    }
    static String title(String op){
        switch(op){
            case BoardTriplesR24.OP:return BoardTriplesR24.NAME;
            case ODDS:return "矩形配对赔率变化";
            case ORDER:return "跨期路径的顺序效应";
            case PASSAGE:return "多步首次到达";
            case REGRET:return "整盘最优分配与替代代价";
            case MODE:return "双轴潜在分组";
            case COMMON:return "跨窗口共同分配";
            default:throw new IllegalArgumentException("R24_GEOMETRY_TITLE");
        }
    }
    static String describe(String op){
        switch(op){
            case BoardTriplesR24.OP:return BoardTriplesR24.IDEA;
            case ODDS:return "比较每对位置与每对号码的两种配法，学习相邻时间尺度的配对优势变化。";
            case ORDER:return "比较两段迁移先后次序互换的结果，提取只能由先后次序解释的方向。";
            case PASSAGE:return "在十个角色间求首次到达的折扣权重，剔除一步直达和到达后的反复访问。";
            case REGRET:return "在十位不重复的约束下求整盘最优分配，逐格计算强制选择或禁止选择的总代价变化。";
            case MODE:return "从十行十列的中心化分配矩阵学习共同变化的两组载荷，每期重新估计分组。";
            case COMMON:return "按两种尺度的共同支持量扣除行列覆盖差，学习哪些位置与号码仍有联合支持。";
            default:throw new IllegalArgumentException("R24_GEOMETRY_DESCRIPTION");
        }
    }
    final double[] table=new double[4*CELL],work=new double[CELL],other=new double[CELL],out=new double[CELL];
    final double[] r=new double[K+1],c=new double[K+1],low=new double[K+1];
    final int[] assignment=new int[K+1],way=new int[K+1];
    final boolean[] fixed=new boolean[K+1];

    void inputs(String law,Ticket q,double[] x){
        for(int h=0;h<4;h++)for(int i=0;i<K;i++)for(int j=0;j<K;j++)
            table[h*CELL+K*q.row[i]+q.column[j]]=q.predictions[h*CELL+i*K+j];
        boolean pair=ODDS.equals(law)||ORDER.equals(law)||COMMON.equals(law);
        for(int h=0;h<4;h++){
            int a=h*CELL,b=a+CELL;
            if(pair&&h==3){
                // An unpaired slow reference, distinct from the three
                // interactions. Its coefficient is learned independently.
                System.arraycopy(table,a,out,0,CELL);
            }else switch(law){
                case BoardTriplesR24.OP:BoardTriplesR24.shared(this,h);break;
                case ODDS:rectangles(a,b);break;
                case ORDER:commutator(a,b);break;
                case PASSAGE:passage(a);break;
                case REGRET:assignment(a);break;
                case MODE:mode(a);break;
                case COMMON:common(a,b);break;
                default:throw new IllegalArgumentException("R24_UNKNOWN_GEOMETRY");
            }
            project(q,x,a);
        }
    }
    // Orthogonal projection off all additive row and column effects.
    // A directionless input must produce zero, never a preferred site.
    private void project(Ticket q,double[] x,int offset){
        Arrays.fill(r,0.);Arrays.fill(c,0.);
        double total=0.;
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            double z=out[i*K+j];total+=z;r[i]+=z;c[j]+=z;
        }
        double power=0.;
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            int row=q.row[i],col=q.column[j];
            double z=out[row*K+col]-(r[row]+c[col])/K+total/CELL;
            power+=z*z;x[offset+i*K+j]=z;
        }
        if(!Double.isFinite(power))throw new IllegalStateException("R24_GEOMETRY_NONFINITE");
        double scale=power<1.e-22?0.:StrictMath.sqrt(.1/(.001+power));
        for(int k=0;k<CELL;k++)x[offset+k]*=scale;
    }
    // (ad-bc)/(ad+bc) is tanh(log odds ratio / 2). Only disjoint
    // matchings compete. Each rectangle contributes one signed cycle.
    static double odds(double[] t,int a,int i,int j,int l,int m){
        double f=t[a+i]*t[a+m],g=t[a+j]*t[a+l];
        return (f-g)/(f+g);
    }
    void rectangles(int a,int b){
        Arrays.fill(out,0.);
        for(int i=0;i<K;i++)for(int k=0;k<i;k++)
            for(int j=0;j<K;j++)for(int l=0;l<j;l++){
                int u=i*K+j,v=i*K+l,w=k*K+j,z=k*K+l;
                double change=(odds(table,a,u,v,w,z)-odds(table,b,u,v,w,z))/((K-1)*(K-1));
                out[u]+=change;out[v]-=change;out[w]-=change;out[z]+=change;
            }
    }
    void commutator(int a,int b){
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            double d=0.;
            for(int k=0;k<K;k++)
                d+=table[a+i*K+k]*table[b+k*K+j]-table[b+i*K+k]*table[a+k*K+j];
            out[i*K+j]=d;
        }
    }
    void common(int a,int b){
        Arrays.fill(r,0.);Arrays.fill(c,0.);
        double total=0.;
        for(int k=0;k<CELL;k++){
            double z=out[k]=Math.min(table[a+k],table[b+k]);
            total+=z;r[k/K]+=z;c[k%K]+=z;
        }
        if(total>0.)for(int k=0;k<CELL;k++)out[k]-=r[k/K]*c[k%K]/total;
    }

    // Discounted renewal identity. F=(I-dP)^-1 counts repeated visits,
    // but (F_ij-delta_ij)/F_jj counts only the first positive arrival.
    // Remove the direct edge. The absolute row sum of dP is below one,
    // so every principal pivot of I-dP is positive.
    static final double DISCOUNT=(K-1.)/K;
    void passage(int a){
        for(int i=0;i<CELL;i++){
            double e=i/K==i%K?1.:0.;
            work[i]=e-DISCOUNT*table[a+i];other[i]=e;
        }
        for(int i=0;i<K;i++){
            int s=i*K;
            double pivot=work[s+i];
            if(!(pivot>0.))throw new IllegalStateException("R24_GEOMETRY_PIVOT");
            for(int j=0;j<K;j++){work[s+j]/=pivot;other[s+j]/=pivot;}
            for(int k=0;k<K;k++)if(k!=i){
                int at=k*K;
                double coeff=work[at+i];
                for(int j=0;j<K;j++){
                    work[at+j]-=coeff*work[s+j];other[at+j]-=coeff*other[s+j];
                }
            }
        }
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            int z=K*i+j;
            out[z]=(other[z]-(i==j?1.:0.))/other[K*j+j]-DISCOUNT*table[a+z];
        }
    }

    // Learn a pair of signed latent loadings from the doubly centred
    // assignment. A data-derived seed (column energy minus its mean)
    // avoids index-based tie breaks. Simultaneous sign reversal of both
    // axes leaves the projected component unchanged.
    void mode(int a){
        double total=0.;Arrays.fill(c,0.);
        for(int k=0;k<CELL;k++){
            double z=work[k]=table[a+k]-1./K;
            c[k%K]+=z*z;total+=z*z;
        }
        Arrays.fill(out,0.);
        for(int j=0;j<K;j++)c[j]-=total/K;
        for(int pass=0;pass<4;pass++){
            double norm=0.;
            for(int j=0;j<K;j++)norm+=c[j]*c[j];
            if(norm<1.e-24)return;
            double scale=1./StrictMath.sqrt(norm);
            Arrays.fill(r,0.);
            for(int j=0;j<K;j++){
                c[j]*=scale;
                for(int i=0;i<K;i++)r[i]+=work[i*K+j]*c[j];
            }
            if(pass==3){
                for(int i=0;i<K;i++)for(int j=0;j<K;j++)out[i*K+j]=r[i]*c[j];
            }else{
                Arrays.fill(c,0.);
                for(int i=0;i<K;i++)for(int j=0;j<K;j++)c[j]+=work[i*K+j]*r[i];
            }
        }
    }
    // One minimum-cost matching and all-pairs shortest return paths
    // recover every forced/forbidden optimum. A negative entry measures
    // the log cost of forcing an unused edge. A positive entry measures
    // what would be lost by forbidding a matched edge. Exact ties are zero.
    void assignment(int a){
        Arrays.fill(r,0.);Arrays.fill(c,0.);Arrays.fill(assignment,0);
        for(int k=0;k<CELL;k++)work[k]=-StrictMath.log(table[a+k]);
        for(int i=1;i<=K;i++){
            Arrays.fill(fixed,false);
            Arrays.fill(low,Double.POSITIVE_INFINITY);
            assignment[0]=i;
            int j=0;
            do{
                fixed[j]=true;
                int u=assignment[j],next=0;
                double amount=Double.POSITIVE_INFINITY;
                for(int k=1;k<=K;k++)if(!fixed[k]){
                    double reduced=work[(u-1)*K+k-1]-r[u]-c[k];
                    if(reduced<low[k]){low[k]=reduced;way[k]=j;}
                    if(low[k]<amount){next=k;amount=low[k];}
                }
                if(next==0)throw new IllegalStateException("R24_GEOMETRY_MATCH");
                for(int k=0;k<=K;k++)if(fixed[k]){r[assignment[k]]+=amount;c[k]-=amount;}
                    else low[k]-=amount;
                j=next;
            }while(assignment[j]!=0);
            do{int prev=way[j];assignment[j]=assignment[prev];j=prev;}while(j!=0);
        }
        // In a row graph, edge i->k means row i takes the column
        // currently assigned to row k. Feasible changes are cycles.
        for(int j=1;j<=K;j++)way[assignment[j]-1]=j-1;
        for(int i=0;i<K;i++)for(int k=0;k<K;k++){
            double delta=work[i*K+way[k]]-work[i*K+way[i]];
            other[i*K+k]=delta;
        }
        for(int k=0;k<K;k++)for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            int index=i*K+j;
            other[index]=Math.min(other[index],other[i*K+k]+other[k*K+j]);
        }
        for(int i=0;i<K;i++){
            double best=Double.POSITIVE_INFINITY;
            for(int k=0;k<K;k++)if(k!=i){
                double loss=work[i*K+way[k]]-work[i*K+way[i]]+other[k*K+i];
                if(!(loss>=-1.e-8))throw new IllegalStateException("R24_GEOMETRY_NEGATIVE_CYCLE");
                if(loss<1.e-12)loss=0.;
                out[i*K+way[k]]=-loss;best=Math.min(loss,best);
            }
            out[i*K+way[i]]=best;
        }
    }
}
