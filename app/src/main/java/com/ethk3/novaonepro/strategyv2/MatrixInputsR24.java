package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;

/**
 * A single replay, expression and segment. A repeated latest visible
 * row has the same complete expression. Forecasts, model ids, inverse
 * coordinates and votes remain separate on the original tickets.
 *
 * After an unpaid issue i, the next fully available interval past i
 * must start after i. This gives a natural cache size for the regular
 * stream. Delayed disclosures can also advance a historical anchor
 * BEFORE i. Preserve those extra immutable, complete windows by index
 * and check exact bits on rematerialization. No gradient, probability,
 * calibration, alarm or selector is ever recomputed for the old issue.
 */
final class MatrixInputsR24 {
    final double[] data;
    final int[] owner,at,refs,free;
    final byte[][] seals;
    final java.nio.ByteBuffer bytes=java.nio.ByteBuffer.allocate(8*N);
    private java.security.MessageDigest digest;
    MatrixExpressionR24 delayed;
    int count,last,reopened;
    private byte[] fingerprint(double[] input){
        if(digest==null){
            try{digest=java.security.MessageDigest.getInstance("SHA-256");}
            catch(java.security.NoSuchAlgorithmException absent){throw new IllegalStateException(absent);}
        }
        ((java.nio.Buffer)bytes).clear();
        for(double v:input)bytes.putLong(Double.doubleToLongBits(v));
        return digest.digest(bytes.array());
    }
    MatrixInputsR24(int width,int span){
        require(width>=0&&width<=MatrixPolicyR24.W&&span>=9);
        int capacity=width==0?0:1+(width-1)/(span+2);
        data=new double[N*(capacity+1)];seals=new byte[width][];
        owner=new int[width];at=new int[capacity];refs=new int[capacity];free=new int[capacity];
        clear();
    }
    void clear(){
        Arrays.fill(owner,-1);Arrays.fill(refs,0);
        count=free.length;last=-1;delayed=null;Arrays.fill(seals,null);
        for(int j=0;j<count;j++)free[j]=count-j-1;
    }
    void seal(int row,int anchor,double[] input){
        require(owner[row]==-1&&anchor>=0&&input.length==N);
        if(last<0||refs[last]==0||at[last]!=anchor){
            if(count==0){
                owner[row]=-anchor-2;seals[row]=fingerprint(input);return;
            }
            last=free[--count];
            require(refs[last]==0);
            at[last]=anchor;
            System.arraycopy(input,0,data,N*last,N);
        }else{
            for(int k=0;k<N;k++)require(Double.doubleToLongBits(input[k])==
                    Double.doubleToLongBits(data[N*last+k]));
        }
        owner[row]=last;refs[last]++;
    }
    int offset(int row,int issue,LagWordR24.Coordinates path,MatrixExpressionR24 expr,int omit){
        int k=owner[row];
        if(k>=0){require(refs[k]>0);return k*N;}
        require(k<=-2);
        int anchor=-k-2;
        require(anchor<issue&&anchor-expr.span>=path.start);
        if(delayed==null)delayed=new MatrixExpressionR24(expr.nodes[expr.root]);
        require(delayed.read(path,anchor,omit));
        double[] value=delayed.values[delayed.root];
        require(Arrays.equals(fingerprint(value),seals[row]));
        int offset=free.length*N;
        System.arraycopy(value,0,data,offset,N);reopened++;
        return offset;
    }
    void release(int row){
        int k=owner[row];
        if(k<0){seals[row]=null;owner[row]=-1;return;}
        require(refs[k]>0);owner[row]=-1;
        if(--refs[k]==0)free[count++]=k;
    }
}
