package com.ethk3.novaonepro.research.slowstage;

/**
 * Public six-band experiment, not a claim of equality with any private fit.
 * Each cell is indexed by (destination site, token). Each band contains
 * only transitions whose endpoints are both inside that band. The current
 * position is the query, never an additional training transition.
 */
public final class PositionFieldsR35 {
    public static final String REVISION="R35.six-bands.alpha1.turn10.dc.v1";
    public static final int N=47;
    private static final int[] BOUND={0,6,24,96,384,1536,5000};
    private final int[] supports=new int[N];
    private final int[] turnSupport=new int[60];
    private final double[] fields=new double[N*100];
    public int support(int i){return supports[i];}
    public int turns(int b,int k){return turnSupport[10*b+k];}
    public double at(int field,int cell){
        if(cell<0||cell>=100)throw new IllegalArgumentException("R35_FIELD_AXIS");
        return fields[field*100+cell];
    }

    public PositionFieldsR35(byte[] rows){
        if(rows==null||rows.length<120||rows.length%10!=0||rows.length>50000)
            throw new IllegalArgumentException("R35_FIELD_HISTORY");
        int depth=rows.length/10;
        byte[] inv=new byte[rows.length];
        for(int i=0;i<rows.length;i+=10){
            int used=0;
            for(int d=0;d<10;d++){
                int k=rows[i+d];
                if(k<0||k>=10||(used&(1<<k))!=0)throw new IllegalArgumentException("R35_FIELD_DRAW");
                used|=1<<k;inv[i+k]=(byte)d;
            }
        }
        for(int b=0;b<6;b++){
            int begin=Math.max(0,depth-BOUND[b+1]),end=Math.max(0,depth-BOUND[b]);
            if(begin<end)band(b,begin,end,rows,inv);
        }
        trajectory(inv,depth);
        for(int f=0;f<N;f++)if(supports[f]>0)center(f*100);
    }

    private void band(int b,int lo,int hi,byte[] board,byte[] inv){
        int[] occupy=new int[100],move=new int[100],replace=new int[100],turn=new int[300];
        int n=hi-lo,pairs=n-1;
        for(int t=lo;t<hi;t++){
            int i=t*10;
            for(int k=0;k<10;k++){
                int v=inv[i+k];
                occupy[10*v+k]++;
                if(t>lo){
                    int u=inv[i-10+k];
                    move[u*10+v]++;
                    replace[board[i-10+k]*10+board[i+k]]++;
                    if(t>lo+1)turn[100*(1+Integer.signum(u-inv[i-20+k]))+10*u+v]++;
                }
            }
        }
        int offset=700*b,last=inv.length-10;
        supports[7*b]=n;
        for(int j=1;j<7;j++)supports[7*b+j]=j==3?Math.max(0,n-2):pairs;
        double[] p=new double[100];
        for(int i=0;i<100;i++)p[i]=(move[i]+1d)/(pairs+10);
        for(int k=0;k<10;k++){
            int u=inv[last+k],s=Integer.signum(u-inv[last-10+k]),base=100*(s+1)+u*10;
            int total=0;double back=0d;
            for(int v=0;v<10;v++){
                total+=turn[base+v];
                back+=p[10*u+v]*p[10*v+u];
            }
            turnSupport[b*10+k]=total;
            for(int d=0;d<10;d++){
                int i=10*d+k,j=offset+i;
                fields[j]=(occupy[i]+1d)/(n+10);
                if(pairs==0)continue;
                fields[100+j]=p[10*u+d];
                fields[200+j]=(replace[board[last+d]*10+k]+1d)/(pairs+10);
                if(n>2)fields[300+j]=(turn[base+d]+10*p[10*u+d])/(10+total);
                // Physical sites have one neighbor at each end. Never wrap.
                double near=0;int m=0;
                if(u>0){near+=p[10*(u-1)+d];m++;}
                if(u<9){near+=p[10*(u+1)+d];m++;}
                fields[400+j]=near/m;
                double two=0;
                for(int v=0;v<10;v++)two+=p[10*u+v]*p[10*v+d];
                fields[500+j]=two;
                fields[600+j]=p[10*u+d]*p[10*d+u]/back;
            }
        }
    }

    // Query the most recent step and curvature. Repeated-edge prediction
    // counts only earlier occurrences that already have a visible successor.
    private void trajectory(byte[] inv,int depth){
        int last=inv.length-10;
        supports[42]=supports[43]=supports[44]=1;
        supports[45]=1;supports[46]=depth-2;
        for(int k=0;k<10;k++){
            int a=inv[last-20+k],b=inv[last-10+k],u=inv[last+k];
            int velocity=u-b,acceleration=velocity-(b-a);
            int[] successor=new int[10];int n=0;
            for(int t=0;t<last-10;t+=10){
                if(inv[t+k]==b&&inv[t+10+k]==u){successor[inv[t+20+k]]++;n++;}
            }
            for(int d=0;d<10;d++){
                int i=10*d+k,diff=d-u;
                fields[4200+i]=1d/(1+Math.abs(diff-velocity));
                fields[4300+i]=1d/(1+Math.abs(diff+velocity));
                fields[4400+i]=Integer.signum(diff)==Integer.signum(velocity)?1d:0d;
                fields[4500+i]=1d/(1+Math.abs(diff-velocity-acceleration));
                fields[4600+i]=(successor[d]+1d)/(n+10);
            }
        }
    }
    private void center(int start){
        double[] site=new double[10],token=new double[10];
        double global=0;
        for(int i=0;i<100;i++){
            double x=fields[start+i];
            site[i/10]+=x;token[i%10]+=x;global+=x;
        }
        for(int i=0;i<100;i++)
            fields[start+i]=fields[start+i]-site[i/10]*.1-token[i%10]*.1+global*.01;
    }
}
