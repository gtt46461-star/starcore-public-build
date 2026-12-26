package com.ethk3.novaonepro.r952;

import java.io.*;
import java.security.*;
import java.util.*;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;

/** Parameters for the selected epoch. Receipts for total work use the original
 * steps field, while a continuation starts from precisely this step number. */
final class OptimizerR24 {
    private static final int MAGIC=0x534F5031;
    private static final int MAX=4096;
    final long steps,random;
    private final double[] m,v;
    OptimizerR24(long steps,long random,double[] first,double[] second){
        if(steps<0||steps==Long.MAX_VALUE||first.length!=second.length||first.length>MAX)
            throw new IllegalArgumentException("R24_OPTIMIZER_SIZE");
        this.steps=steps;this.random=random;m=first.clone();v=second.clone();
        for(int i=0;i<m.length;i++)if(!Double.isFinite(m[i])||!Double.isFinite(v[i])||v[i]<0)
            throw new IllegalArgumentException("R24_OPTIMIZER_NONFINITE");
    }
    static boolean supported(ModelKind k){
        return k==ModelKind.SOFTMAX_LINEAR||k==ModelKind.OVR_LOGISTIC||k==ModelKind.MLP_D32_16_10;
    }
    double[] first(){return m.clone();}
    double[] second(){return v.clone();}
    static final class Step {
        final double[] probability,weights;
        final OptimizerR24 optimizer;
        final double loss;
        Step(double[] before,double[] next,OptimizerR24 optimizer,int actual){
            this.probability=before.clone();this.weights=next.clone();this.optimizer=optimizer;
            loss=-Math.log(Math.max(1e-15,before[actual-1]));
        }
    }
    static byte[] sha(byte[] data){
        try{return MessageDigest.getInstance("SHA-256").digest(data);}
        catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    static String hash(byte[] data){
        StringBuilder b=new StringBuilder(64);
        for(byte x:sha(data))b.append(Character.forDigit((x&255)>>>4,16)).append(Character.forDigit(x&15,16));
        return b.toString();
    }
    /** Bind to the complete immutable model payload (includes manifest, normalizer,
     * training label horizon, feature graph, seed, origin and selected weights). */
    byte[] encode(String modelHash){
        if(modelHash==null||!modelHash.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("R24_OPTIMIZER_MODEL");
        try{
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            DataOutputStream w=new DataOutputStream(out);
            w.writeInt(MAGIC);w.writeUTF(modelHash);w.writeLong(steps);w.writeLong(random);w.writeInt(m.length);
            for(int i=0;i<m.length;i++){w.writeDouble(m[i]);w.writeDouble(v[i]);}
            w.write(sha(out.toByteArray()));return out.toByteArray();
        }catch(IOException impossible){throw new AssertionError(impossible);}
    }
    // Bounded check for the selected optimizer in the commit transaction.
    // The numerical consumer still restores every element using the model width.
    static boolean matchesR35(byte[] data,String model,long steps){
        if(data==null||data.length<122||data.length>122+MAX*16)return false;
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(data))){
            if(in.readInt()!=MAGIC||!in.readUTF().equals(model)||in.readLong()!=steps)return false;
            in.readLong();
            int shape=in.readInt(),body=data.length-32;
            if(shape<=0||shape>MAX||data.length!=122+16*shape)return false;
            return MessageDigest.isEqual(sha(java.util.Arrays.copyOf(data,body)),java.util.Arrays.copyOfRange(data,body,data.length));
        }catch(IOException invalid){return false;}
    }
    static OptimizerR24 restore(byte[] data,String modelHash,int shape){
        if(shape<0||shape>MAX||data==null||data.length!=122+shape*16)throw new IllegalArgumentException("R24_OPTIMIZER_BYTES");
        try{
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(data));
            if(in.readInt()!=MAGIC||!in.readUTF().equals(modelHash))throw new IllegalArgumentException("R24_OPTIMIZER_BINDING");
            long steps=in.readLong(),random=in.readLong();if(in.readInt()!=shape)throw new IllegalArgumentException("R24_OPTIMIZER_WIDTH");
            double[] first=new double[shape],second=new double[shape];
            for(int i=0;i<shape;i++){first[i]=in.readDouble();second[i]=in.readDouble();}
            OptimizerR24 result=new OptimizerR24(steps,random,first,second);
            if(!MessageDigest.isEqual(data,result.encode(modelHash)))throw new IllegalArgumentException("R24_OPTIMIZER_HASH");
            return result;
        }catch(IOException invalid){throw new IllegalArgumentException("R24_OPTIMIZER_DECODE",invalid);}
    }
}
