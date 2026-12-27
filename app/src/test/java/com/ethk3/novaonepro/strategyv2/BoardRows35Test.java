package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.Arrays;
import java.util.Random;

import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardRowsR24.*;
import static org.junit.Assert.*;

/** Compare every K3 and geometry bit to the independent exhaustive 414 loops. */
public final class BoardRows35Test {
    private static final int CASES=512;
    private final char[] matrix=new char[CASES*K];
    private final double[] work=new double[N*K],mean=new double[N];
    private int members(int t,int i){return matrix[t*K+i]&MASK;}
    void capture(int t,double[] p,int[] masks){
        Arrays.fill(mean,0.);
        for(int i=0;i<K;i++){
            int row=i*K,m=masks[i];
            if((m&~MASK)!=0||Integer.bitCount(m)!=3)throw new IllegalArgumentException("R24_FIELD_GEOMETRY");
            double inside=1.,outside=0.,shadow=0.,spill=0.;
            for(int j=0;j<K;j++){
                double a=p[row+j],alt=0.;
                for(int r=0;r<K;r++)if(r!=i)alt=Math.max(alt,p[K*r+j]);
                if((m&(1<<j))!=0){
                    inside=Math.min(inside,a);
                    shadow+=alt-a;
                }else{
                    outside=Math.max(outside,a);
                    spill+=Math.max(0.,a-alt);
                }
            }
            int crowd=0;
            double exclusion=0.;
            for(int r=0;r<K;r++)if(r!=i){
                // For each competing assignment, contrast its two exclusive
                // sets in *both* probability rows. Shared cells cancel.
                int other=masks[r],u=m&~other,v=other&~m;
                crowd+=Integer.bitCount(m&other);
                double left=0.,right=0.;
                for(int j=0;j<K;j++){
                    int a=((u>>>j)&1)-((v>>>j)&1);
                    left+=a*p[row+j];right-=a*p[K*r+j];
                }
                exclusion+=left*right;
            }
            int old=t==0?0:members(t-1,i);
            int b=N*i;
            work[b]=inside-outside;
            work[b+1]=shadow;
            work[b+2]=crowd;
            work[b+3]=exclusion;
            work[b+4]=Integer.bitCount(old&m);
            work[b+5]=spill;
            for(int k=0;k<N;k++)mean[k]+=work[b+k];
        }
        for(int i=0;i<K;i++){
            int bits=masks[i];
            for(int k=0;k<N;k++)if(K*work[N*i+k]>mean[k]+1e-14)bits|=1<<(k+K);
            matrix[t*K+i]=(char)bits;
        }
    }

    @Test public void compareAllAxesWithTiesUniformAndDiverseRows(){
        Random random=new Random(353565);
        BoardRowsR24 board=new BoardRowsR24(CASES);
        for(int t=0;t<CASES;t++){
            double[] p=new double[100];
            int[] masks=new int[K];
            for(int i=0;i<K;i++){
                for(int j=0;j<K;j++)p[10*i+j]=switch(t%7){
                    case 0 -> .1;
                    case 1 -> .1+random.nextInt(10)*1.e-16;
                    case 2 -> random.nextInt(6)*.05;
                    case 3 -> (i==j?1.:-0.);
                    case 4 -> random.nextDouble()*1.e-12;
                    case 5 -> (j==1||j==5||j==8)?.3:0.;
                    default -> random.nextDouble();
                };
                if(t%2==0)masks[i]=BoardFieldR24.top(p,i*K);
                else while(Integer.bitCount(masks[i])!=3)masks[i]|=1<<random.nextInt(K);
            }
            capture(t,p,masks);
            board.capture(t,p,masks);
            for(int i=0;i<K;i++)assertEquals(matrix[t*K+i],board.matrix[t*K+i]);
        }
    }

    @Test public void invalidK3CannotPublishAPartialRow(){
        var board=new BoardRowsR24(2);
        int[] masks=new int[10];
        Arrays.fill(masks,7);
        board.capture(0,new double[100],masks);
        char[] before=board.matrix.clone();
        for(int invalid:new int[]{0,1,3,15,1027,-1}){
            masks[9]=invalid;
            assertThrows(IllegalArgumentException.class,()->board.capture(1,new double[100],masks));
            assertArrayEquals(before,board.matrix);
        }
    }
}
