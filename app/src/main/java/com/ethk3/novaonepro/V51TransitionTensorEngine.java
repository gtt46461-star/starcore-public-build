package com.ethk3.novaonepro;

/** Lagged number-position transition tensor with Dirichlet shrinkage. */
public final class V51TransitionTensorEngine {
    public static final int MAX_LAG = 12;

    public double score(V51Models.DrawFrame[] history, int number, int targetPosition) {
        if (history == null || history.length < 24) return 0.0d;
        double weighted = 0, weightSum = 0;
        int limit = Math.min(history.length - 1, 720);
        for (int lag = 1; lag <= MAX_LAG; lag++) {
            int[][] count = new int[10][10];
            int[] total = new int[10];
            for (int t = Math.max(lag, history.length - limit); t < history.length; t++) {
                int from = find(history[t - lag].permutation, number),
                        to = find(history[t].permutation, number);
                count[from][to]++;
                total[from]++;
            }
            int current = find(history[history.length - lag].permutation, number);
            double p = (count[current][targetPosition] + 1.0d) / (total[current] + 10.0d);
            double reliability = total[current] / (total[current] + 40.0d);
            double w = reliability / lag;
            weighted += w * V51Math.safeLog(p / 0.1d);
            weightSum += w;
        }
        return weightSum == 0 ? 0 : weighted / weightSum;
    }

    /** Only the row selected by the last lag source contributes. Accumulate
     * all digits once per lag, preserving every term of the scalar owner. */
    public double[][] scoreSurface(V51Models.DrawFrame[] history){
        double[][] surface=new double[10][10];
        if(history==null||history.length<24)return surface;
        int length=history.length,limit=Math.min(length-1,720);
        int first=Math.max(0,length-limit-MAX_LAG);
        byte[] position=new byte[10*(length-first)];
        for(int t=first;t<length;t++){
            int[] row=history[t].permutation;
            if(!V51Math.validPermutation(row))throw new IllegalArgumentException("R35_TRANSITION_PERMUTATION");
            for(int d=0;d<10;d++)position[(t-first)*10+row[d]-1]=(byte)d;
        }
        int[] total=new int[10],cells=new int[100];double[] weight=new double[10];
        for(int lag=1;lag<=MAX_LAG;lag++){
            java.util.Arrays.fill(total,0);java.util.Arrays.fill(cells,0);
            int query=(length-lag-first)*10;
            for(int t=Math.max(lag,length-limit);t<length;t++){
                int now=(t-first)*10,old=now-10*lag;
                for(int k=0;k<10;k++)if(position[old+k]==position[query+k]){
                    total[k]++;
                    cells[10*position[now+k]+k]++;
                }
            }
            for(int k=0;k<10;k++){
                double w=(total[k]/(total[k]+40d))/lag;
                weight[k]+=w;
                for(int d=0;d<10;d++){
                    double p=(cells[10*d+k]+1d)/(total[k]+10d);
                    surface[d][k]+=w*V51Math.safeLog(p/.1d);
                }
            }
        }
        for(int k=0;k<10;k++)for(int d=0;d<10;d++)surface[d][k]=weight[k]==0?0:surface[d][k]/weight[k];
        return surface;
    }

    private static int find(int[] p, int number) {
        for (int i = 0; i < p.length; i++) if (p[i] == number) return i;
        return 0;
    }
}
