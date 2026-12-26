import com.ethk3.novaonepro.research.slowstage.WindowMatrixR35;
import java.util.*;

/** Exact, unmodified R34 reference against production. Disconnected test input only. */
public final class WindowParity35 {
    private static final int[] W={12,20,24,50,64,100,120,200,300,500,1000,2000,3400,5000};
    private static void equal(boolean ok,String which,int w,int row){
        if(!ok)throw new AssertionError(which+" W="+w+" t="+row);
    }
    public static void main(String[] args){
        int[] board={0,1,2,3,4,5,6,7,8,9};
        WindowMatrix34[] ref=new WindowMatrix34[W.length];
        WindowMatrixR35[] own=new WindowMatrixR35[W.length];
        for(int j=0;j<W.length;j++){ref[j]=new WindowMatrix34(W[j]);own[j]=new WindowMatrixR35(W[j]);}
        int snapshots=0,blocked=0;
        Random r=new Random(3524117);
        for(int i=1;i<=5800;i++){
            int ord=i+(i>512?1:0);long cut=1000L*i;
            for(int j=0;j<W.length;j++){
                int w=W[j];
                boolean available=ref[j].available(ord,cut);
                equal(available==own[j].available(ord,cut),"available",w,i);
                if(!available){blocked++;continue;}
                if(i%97==0){
                    try{own[j].append(ord-1,1,board);throw new AssertionError();}catch(IllegalArgumentException expected){}
                    try{own[j].append(ord,1,new int[10]);throw new AssertionError();}catch(IllegalArgumentException expected){}
                }
                var frame=own[j].cut(ord,cut);
                int[] tickets=ref[j].proposals(ord,cut);
                equal(Arrays.equals(ref[j].snapshot(ord,cut),frame.snapshot()),"cells",w,i);
                for(int k=0;k<4;k++)equal(frame.ticket(k)==tickets[k],"arm "+k,w,i);
                for(int q=0;q<10;q++){
                    int count=0;
                    for(int d=0;d<10;d++)count+=frame.count(10*q+d);
                    equal(count==w,"marginal",w,i);
                }
                snapshots++;
            }
            if(i>=300)for(int k=9;k>0;k--){int at=r.nextInt(k+1),v=board[k];board[k]=board[at];board[at]=v;}
            long seen=cut+(i%157==0?1000:30);
            for(int j=0;j<W.length;j++){ref[j].append(ord,seen,board);own[j].append(ord,seen,board);}
        }
        int suffixes=0;
        WindowMatrixR35 entire=own[W.length-1];
        for(int j=W.length-1;j>=0;j--){
            entire.shrink(W[j]);
            var view=entire.cut(5802,5802000L);
            equal(Arrays.equals(ref[j].snapshot(5802,5802000L),view.snapshot()),"suffix",W[j],5802);
            int[] votes=ref[j].proposals(5802,5802000L);
            for(int k=0;k<4;k++)equal(votes[k]==view.ticket(k),"shorten "+k,W[j],5802);
            suffixes++;
        }
        System.out.println("SYNTHETIC_R34_EXACT cuts="+snapshots+" cells="+snapshots*800+" votes="+snapshots*4
                +" unavailable="+blocked+" suffixes="+suffixes+" differences=0");
    }
}
