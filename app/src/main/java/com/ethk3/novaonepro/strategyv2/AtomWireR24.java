package com.ethk3.novaonepro.strategyv2;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.DoubleBuffer;
import java.nio.IntBuffer;

/** Bounded scratch space per operation. Same wire bytes as the existing
 * DataOutputStream loops. No shared buffers or partial state publication.
 * Array lengths are part of the caller's existing envelope, never supplied
 * to an allocator here by the stream. */
final class AtomWireR24 {
    private final byte[] page=new byte[8192];
    private final ByteBuffer bytes=ByteBuffer.wrap(page).order(ByteOrder.BIG_ENDIAN);
    private final DoubleBuffer numbers=bytes.asDoubleBuffer();
    private final IntBuffer integers=bytes.asIntBuffer();

    void doubles(DataOutputStream out,double[] values)throws IOException{
        for(int base=0;base<values.length;){
            int n=Math.min(numbers.capacity(),values.length-base);
            bytes.clear();
            // Canonicalize NaN exactly as writeDouble, preserving signed zero.
            for(int i=0;i<n;i++)bytes.putLong(Double.doubleToLongBits(values[base+i]));
            out.write(page,0,n*8);
            base+=n;
        }
    }

    void readFinite(DataInputStream in,double[] values)throws IOException{
        for(int base=0;base<values.length;){
            int n=Math.min(numbers.capacity(),values.length-base);
            in.readFully(page,0,n*8);
            numbers.clear();
            numbers.get(values,base,n);
            for(int i=0;i<n;i++)if(!Double.isFinite(values[base+i]))
                throw new IOException("nonfinite state");
            base+=n;
        }
    }

    void order(DataOutputStream out,int[] order)throws IOException{
        for(int base=0;base<order.length;){
            int n=Math.min(integers.capacity(),order.length-base);
            integers.clear();
            integers.put(order,base,n);
            out.write(page,0,n*4);
            base+=n;
        }
    }

    void readPermutation(DataInputStream in,int[] order)throws IOException{
        boolean[] seen=new boolean[order.length];
        for(int base=0;base<order.length;){
            int n=Math.min(integers.capacity(),order.length-base);
            in.readFully(page,0,n*4);
            integers.clear();
            integers.get(order,base,n);
            for(int i=0;i<n;i++){
                int value=order[base+i];
                if(value<0||value>=order.length||seen[value])
                    throw new IOException("shuffle index");
                seen[value]=true;
            }
            base+=n;
        }
    }
}
