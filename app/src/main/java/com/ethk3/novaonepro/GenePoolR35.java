package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.*;
import java.util.*;

/**
 * Non-promoting walk-forward challenger. Store ancestry, not a closure on
 * mutable historical scores. A new generation has one retained form and four
 * forms built by crossing the two elected forms with two rotating terms.
 * Historical terms stay bound to their original pre-draw model.
 */
final class GenePoolR35 {
    static final int BLOCK=192,LIMIT=768,MIN=96;
    static final String ABI="R35.selection.192.768.96.v1";
    static final class Observation {
        final String id;
        final long cut,seen;
        final int difference;
        private final double[] terms;
        Observation(String id,long cut,long seen,int d,double[] x){
            check(id!=null&&id.matches("[a-f0-9]{64}")&&cut>0&&seen>cut&&Math.abs(d)<=1&&x.length==48);
            for(double a:x)check(Double.isFinite(a));
            this.id=id;this.cut=cut;this.seen=seen;difference=d;terms=x.clone();
        }
        void write(DataOutput out)throws IOException{
            out.writeUTF(id);out.writeLong(cut);out.writeLong(seen);out.writeByte(difference);
            for(double x:terms)out.writeDouble(x);
        }
        static Observation read(DataInput in)throws IOException{
            String id=in.readUTF();long cut=in.readLong(),seen=in.readLong();int d=in.readByte();
            double[] q=new double[48];for(int j=0;j<48;j++)q[j]=in.readDouble();
            return new Observation(id,cut,seen,d,q);
        }
    }
    private static void check(boolean test){if(!test)throw new IllegalArgumentException("R35_GENE_EVIDENCE");}
    private final byte[] ancestry;
    private final double[] scores;
    final String sample;
    final int support;
    final long asOf;
    GenePoolR35(){this(new byte[0],new double[0],"",0,0);}
    private GenePoolR35(byte[] edges,double[] score,String digest,int n,long fence){
        check(n>=0&&n<=LIMIT&&edges.length<=65535);
        check(edges.length==0?score.length==0&&n==0&&fence==0&&digest.isEmpty():
                score.length==(edges.length==1?4:5)&&fence>0&&digest.matches("[a-f0-9]{64}"));
        for(int j=0;j<edges.length;j++){
            int a=edges[j]>>4,b=edges[j]&15,width=j==0?4:5;
            check(a>=0&&a<width&&b<width&&a!=b);
        }
        for(double s:score)check(Double.isFinite(s));
        ancestry=edges;scores=score;sample=digest;support=n;asOf=fence;
    }
    int generations(){return ancestry.length;}
    int parent(){return ancestry.length==0?0:ancestry[ancestry.length-1]>>4;}
    int alternate(){return ancestry.length==0?-1:ancestry[ancestry.length-1]&15;}
    double score(int j){return scores[j];}
    private static double avg(double[] q,int start,int n){
        double sum=0;for(int j=start;j<start+n;j++)sum+=q[j];return sum/n;
    }
    private double[] evaluate(double[] q){return evaluate(q,ancestry.length);}
    // Replay the preceding fixed policy with the same pre-draw terms. There
    // is no parent at generation zero and no fit on the comparison sample.
    double precedingValue(double[] q){
        check(ancestry.length>0);
        return evaluate(q,ancestry.length-1)[0];
    }
    private double[] evaluate(double[] q,int through){
        check(q.length==48&&through>=0&&through<=ancestry.length);
        double[] v={avg(q,32,8),avg(q,8,8),avg(q,16,16),avg(q,40,8),0};
        for(int g=0;g<through;g++){
            double p=v[ancestry[g]>>4],z=v[ancestry[g]&15];
            double b=q[16*(g%3)+(g*3+1)%16],c=q[16*((g+1)%3)+(g*5+7)%16];
            v[0]=p;v[1]=.5*(p+z);
            v[2]=.6*p+.4*z*Math.tanh(50*b);
            v[3]=.5*(p+b)-.3*c;
            v[4]=.7*z-.3*p*Math.tanh(30*c);
        }
        return v;
    }
    double value(double[] terms){return evaluate(terms)[0];}
    /** observations must be the pre-filtered most recent eligible suffix */
    GenePoolR35 nominate(long earlyCount,long cutoff,List<Observation> rows){
        check(earlyCount==ancestry.length*(long)BLOCK&&cutoff>asOf&&rows.size()<=LIMIT&&rows.size()<=earlyCount);
        int n=ancestry.length==0?4:5;
        double[] numerator=new double[n],squares=new double[n];long previous=0;
        Set<String> unique=new HashSet<>();
        try{
            ByteArrayOutputStream bytes=new ByteArrayOutputStream(rows.size()*470);
            try(DataOutputStream out=new DataOutputStream(bytes)){
                for(Observation row:rows){
                    check(previous<row.cut&&row.seen<cutoff&&unique.add(row.id));previous=row.cut;
                    double[] values=evaluate(row.terms);
                    for(int j=0;j<n;j++){
                        double z=values[j];numerator[j]+=z*row.difference;squares[j]+=z*z;
                    }
                    row.write(out);
                }
            }
            int first=0,second=-1;
            for(int j=0;j<n;j++){
                numerator[j]/=1+Math.sqrt(squares[j]);
                if(rows.size()>=MIN&&numerator[j]>numerator[first])first=j;
            }
            for(int j=0;j<n;j++)if(j!=first&&(second<0||numerator[j]>numerator[second]))second=j;
            byte[] edge=Arrays.copyOf(ancestry,ancestry.length+1);edge[ancestry.length]=(byte)((first<<4)|second);
            return new GenePoolR35(edge,numerator,StatsR27.sha256(bytes.toByteArray()),rows.size(),cutoff);
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    byte[] encode(){
        try{
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(DataOutputStream out=new DataOutputStream(bytes)){
                out.writeUTF(ABI);out.writeShort(ancestry.length);out.write(ancestry);
                out.writeInt(support);out.writeLong(asOf);out.writeUTF(sample);out.writeByte(scores.length);
                for(double x:scores)out.writeDouble(x);
            }
            return bytes.toByteArray();
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    static GenePoolR35 read(byte[] b){
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(b))){
            check(ABI.equals(in.readUTF()));byte[] a=new byte[in.readUnsignedShort()];in.readFully(a);
            int n=in.readInt();long fence=in.readLong();String sample=in.readUTF();
            double[] s=new double[in.readUnsignedByte()];for(int i=0;i<s.length;i++)s[i]=in.readDouble();
            check(in.read()==-1);return new GenePoolR35(a,s,sample,n,fence);
        }catch(IOException e){throw new IllegalArgumentException("R35_GENE_WIRE",e);}
    }
    String digest(){return StatsR27.sha256(encode());}
}
