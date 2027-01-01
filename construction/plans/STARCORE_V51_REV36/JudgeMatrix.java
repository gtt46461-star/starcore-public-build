import com.ethk3.novaonepro.research.slowstage.WindowMatrixR35;
import java.util.*;
public final class JudgeMatrix {
  public static void main(String[] args) {
    Random rng=new Random(42);
    int[] lags={1,2,5,10};
    int runs=0;
    for(int w:new int[]{24,96,384}){
      int[][] r=new int[w+30][10];
      WindowMatrixR35 m=new WindowMatrixR35(w);
      for(int t=0;t<r.length;t++){
        int[] d={0,1,2,3,4,5,6,7,8,9};
        for(int i=9;i>0;i--){int j=rng.nextInt(i+1),x=d[i];d[i]=d[j];d[j]=x;}
        for(int p=0;p<10;p++)r[t][d[p]]=p;
        m.append(t+1,t+1,d);
        if(t+1<w)continue;
        int[] expect=new int[800];
        for(int a=t+1-w;a<=t;a++)for(int k=0;k<10;k++){
          int u=r[a][k];
          expect[u*10+k]++;
          for(int i=0;i<4;i++)if(a+lags[i]<=t)expect[100+100*i+10*u+r[a+lags[i]][k]]++;
          if(a+2<=t){
            int v=r[a+1][k];
            expect[600+Integer.signum(v-u)*100+10*v+r[a+2][k]]++;
          }
        }
        if(m.available(t+2,t+1))throw new AssertionError("cutoff");
        WindowMatrixR35.Cut c=m.cut(t+2,t+2);
        if(!Arrays.equals(expect,c.snapshot()))throw new AssertionError("cells");
        for(int i=0;i<4;i++)if((c.ticket(i)>>10)>9||Integer.bitCount(c.ticket(i)&1023)!=3)throw new AssertionError("code");
        runs++;
      }
      m.append(r.length+2,r.length+2,new int[]{0,1,2,3,4,5,6,7,8,9});
      if(m.available(r.length+3,r.length+3))throw new AssertionError("gap");
    }
    System.out.println("PASS windows="+runs+" cells="+(runs*800)+" ticketChecks="+(4*runs)+" gapChecks=3");
  }
}
