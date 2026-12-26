package com.ethk3.novaonepro;

/**
 * Public predeclared shift statistic. Six chronological, disjoint groups of
 * eight. Seven within-group transitions supply eight means and variances.
 * The last coordinate is normalized site-token entropy. The last group is
 * compared only with the five older groups.
 */
final class StructuralAlarmR35 {
    static final String ABI="R35.shift.6x8.17.rms2.v1";
    static final double THRESHOLD=2;
    final boolean available,alarm;
    final double risk;
    private final double[][] groups;
    private StructuralAlarmR35(double[][] x){
        groups=x;available=x!=null;
        if(!available){risk=0;alarm=false;return;}
        double sum=0;
        for(int i=0;i<17;i++){
            double mean=0,ss=0;
            for(int b=0;b<5;b++)mean+=x[b][i]/5;
            for(int b=0;b<5;b++)ss+=square(x[b][i]-mean);
            // Prevent an arbitrary infinitesimal change in a constant
            // profile from producing an unbounded standardized score.
            double floor=i>=8&&i<16?.01:.04;
            sum+=square(x[5][i]-mean)/(ss/4+square(floor));
        }
        risk=Math.sqrt(sum/17);
        alarm=risk>=THRESHOLD;
    }
    static double square(double x){return x*x;}
    double value(int b,int i){return groups[b][i];}
    static StructuralAlarmR35 from(VisibleMatrixSnapshot m){
        if(m.depth<48)return new StructuralAlarmR35(null);
        V51PermutationFeatureEngine engine=new V51PermutationFeatureEngine();
        double[][] groups=new double[6][17];
        for(int b=0;b<6;b++){
            int[] before=null,freq=new int[100];
            double[] out=groups[b];
            for(int n=0;n<8;n++){
                int[] row=new int[10];
                for(int s=0;s<10;s++){
                    int digit=m.token(48-(8*b+n),s);
                    freq[10*s+digit]++;row[s]=1+digit;
                }
                if(before!=null){
                    var d=engine.transition(before,row);
                    double[] x={d.kendallTau,d.meanAbsoluteDisplacement,d.maxDisplacement,d.fixedPointRate,
                        d.nonTrivialCycleRate,d.adjacencyPreservation,d.regionExchangeRate,d.displacementEntropy};
                    for(int k=0;k<x.length;k++){
                        out[k]+=x[k]/7;
                        out[k+8]+=square(x[k])/7;
                    }
                }
                before=row;
            }
            for(int i=0;i<8;i++)out[i+8]=Math.max(0,out[i+8]-square(out[i]));
            for(int f:freq)if(f>0)out[16]-=f/80d*Math.log(f/8d)/Math.log(8d);
        }
        return new StructuralAlarmR35(groups);
    }
}
