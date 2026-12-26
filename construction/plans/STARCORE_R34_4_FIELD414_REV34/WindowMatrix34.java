/**
 * Offline Java reference for ordered snapshots. No Android imports or formal action path.
 * The caller supplies one version of the source sequence, in ordinal order, exclusively.
 * A correction requires a new instance and replay from clean, visible records.
 */
public final class WindowMatrix34 {
    private static final int[] LAG = {1, 2, 5, 10};
    private final int width;
    private final int[][] position;
    private final long[] visible;
    // Flattened by (site,token), (lag,source site,destination site), and
    // (sign of last movement,source site,destination site) respectively.
    private final int[] frequency = new int[100];
    private final int[] flow = new int[400];
    private final int[] condition = new int[300];
    private int start, size;
    private long last;
    public WindowMatrix34(int window) {
        if (window < 11 || window > 5000) throw new IllegalArgumentException("window");
        width = window;
        position = new int[width][10]; visible = new long[width];
    }
    private int[] at(int i) { return position[(start + i) % width]; }
    private void edge(int s, int d, int lag, int delta) {
        int[] a = at(s), b = at(d);
        for (int k = 0; k < 10; k++) flow[lag * 100 + 10 * a[k] + b[k]] += delta;
    }
    private void change(int i, int delta) {
        int[] a = at(i), b = at(i+1), c = at(i+2);
        for (int k = 0; k < 10; k++)
            condition[100 * (1 + Integer.signum(b[k]-a[k])) + 10*b[k] + c[k]] += delta;
    }
    public void append(long ordinal, long seen, int[] board) {
        if (board == null || board.length != 10 || ordinal < 1 || seen < 0 || (size>0 && ordinal<=last))
            throw new IllegalArgumentException("order");
        int used = 0;
        for (int k : board) {
            if (k < 0 || k >= 10 || (used & 1<<k)!=0) throw new IllegalArgumentException("permutation");
            used |= 1<<k;
        }
        if (size>0 && ordinal-last != 1) {
            java.util.Arrays.fill(frequency,0);java.util.Arrays.fill(flow,0);
            java.util.Arrays.fill(condition,0);start = size = 0;
        }
        if (size == width) {
            for (int j = 0; j < LAG.length; j++) edge(0,LAG[j],j,-1);
            change(0,-1);
            for (int k=0;k<10;k++) frequency[10*at(0)[k]+k]--;
            start=(start+1)%width;size--;
        }
        int[] row = at(size);
        for(int d=0;d<10;d++){row[board[d]]=d;frequency[10*d+board[d]]++;}
        visible[(start+size)%width]=seen;
        for(int j=0;j<LAG.length;j++) if(size>=LAG[j])edge(size-LAG[j],size,j,1);
        if(size>=2)change(size-2,1);
        size++;last=ordinal;
    }
    public boolean available(long target,long cutoff) {
        if (size!=width || target<=last || target-last!=1) return false;
        for (long v : visible) if (v>=cutoff) return false;
        return true;
    }
    // Copies prevent consumers from modifying the rolling counts.
    public int[] snapshot(long target,long cutoff) {
        if (!available(target,cutoff)) throw new IllegalStateException("unavailable");
        int[] out=new int[800];
        System.arraycopy(frequency,0,out,0,100);
        System.arraycopy(flow,0,out,100,400);
        System.arraycopy(condition,0,out,500,300);
        return out;
    }
    // Returns four research proposals. Zero-based sites and the ten-bit token mask.
    // Only one pre-registered strategy may be evaluated as the primary forecast.
    public int[] proposals(long target,long cutoff) {
        if (!available(target,cutoff)) throw new IllegalStateException("unavailable");
        int[] prior=at(width-2), now=at(width-1), active=new int[10], total=new int[10];
        for(int k=0;k<10;k++){
            active[k]=(1+Integer.signum(now[k]-prior[k]))*100 + 10*now[k];
            for(int d=0;d<10;d++)total[k]+=condition[active[k]+d];
        }
        double[][] z=new double[4][100];
        for(int d=0;d<10;d++) for(int k=0;k<10;k++){
            int u=10*now[k]+d,i=10*d+k;
            // Integer ranks below preserve exact ties with a shared denominator.
            z[1][i]=(flow[u]+1.0)/(width+9);
            for(int j=0;j<4;j++)z[2][i]+=(flow[100*j+u]+1.0)/(width-LAG[j]+10)/4;
            z[3][i]=(condition[active[k]+d]+10*z[1][i])/(total[k]+10.0);
        }
        // Row normalize conditional destination scores. Do not claim a joint permutation law.
        for(int d=0;d<10;d++){
            double sum=0;
            for(int k=0;k<10;k++) sum+=z[3][10*d+k];
            for(int k=0;k<10;k++) z[3][10*d+k]/=sum;
        }
        int[] result=new int[4];long[] score=new long[10];
        for(int j=0;j<4;j++){
            long value=-1;
            for(int d=0;d<10;d++){
                for(int k=0;k<10;k++)
                    score[k]=j==0 ? frequency[10*d+k] : j==1 ? flow[10*now[k]+d] :
                             Math.round(1.e9*z[j][10*d+k]);
                int mask=0;long sum=0;
                for(int r=0;r<3;r++){
                    int a=-1;
                    for(int k=0;k<10;k++) if((mask & (1<<k))==0 &&
                        (a<0 || score[k]>score[a] || (score[k]==score[a] && now[k]<now[a])))a=k;
                    mask|=1<<a;sum+=score[a];
                }
                if(sum>value){result[j]=(d<<10)|mask;value=sum;}
            }
        }
        return result;
    }
}
