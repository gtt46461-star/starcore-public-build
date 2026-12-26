package com.ethk3.novaonepro;

import java.io.*;
import com.ethk3.novaonepro.research.slowstage.PositionFieldsR35;

/**
 * Receipt-weighted contrast between two forecasts sealed before the draw.
 * The event clock, not the delivery clock, determines exponential decay.
 * A delayed label can be added to a newer accumulator without negative age.
 */
final class RouteDynamicsR35 {
    static final String ABI="R35.contrast.8x2.dc.60-360-1440.v1";
    static final int[] MINUTES={60,360,1440};
    final long through,labels,bothMisses;
    private final double[] gain,mass,rescue;
    private static void require(boolean ok){
        if(!ok)throw new IllegalArgumentException("R35_ROUTE_DYNAMICS");
    }
    RouteDynamicsR35(){this(0,0,0,new double[48],new double[48],new double[100]);}
    private RouteDynamicsR35(long through,long n,long misses,double[] gain,double[] mass,double[] rescue){
        require(through>=0&&n>=0&&misses>=0&&misses<=n&&(through==0)==(n==0));
        for(double x:gain)require(Double.isFinite(x));
        for(double x:mass)require(Double.isFinite(x)&&x>=0);
        for(double x:rescue)require(Double.isFinite(x)&&x>=0);
        this.through=through;labels=n;bothMisses=misses;this.gain=gain;this.mass=mass;this.rescue=rescue;
    }
    void write(DataOutput out)throws IOException{
        out.writeLong(through);out.writeLong(labels);out.writeLong(bothMisses);
        for(double[] a:new double[][]{gain,mass,rescue})for(double x:a)out.writeDouble(x);
    }
    static RouteDynamicsR35 read(DataInput in)throws IOException{
        long through=in.readLong(),labels=in.readLong(),miss=in.readLong();
        double[] a=new double[48],b=new double[48],c=new double[100];
        for(double[] v:new double[][]{a,b,c})for(int i=0;i<v.length;i++)v[i]=in.readDouble();
        return new RouteDynamicsR35(through,labels,miss,a,b,c);
    }
    private static double decay(long old,long now,int scale){
        require(now>=old&&old>=0);
        return Math.pow(.5,(now-old)/(60000d*MINUTES[scale]));
    }
    private static double cross(int op,double a,double b,double c){
        switch(op){
            case 0:return .5*(a+b);
            case 1:return a*Math.tanh(3*b);
            case 2:return .5*(a+b)-.3*c;
            case 3:return b-.5*a*Math.tanh(3*c);
            default:throw new IllegalArgumentException();
        }
    }
    // Eight independent public roots, then the same cyclic pairings
    // (k+3,k+5) for every frame. No coefficients selected on the outcome.
    static double[][] roots(PositionFieldsR35 fields){
        double[][] r=new double[16][100];
        for(int i=0;i<100;i++){
            for(int j=0;j<7;j++){
                double w=0;
                for(int b=0;b<6;b++){
                    int f=7*b+j,n=j==3?fields.turns(b,i%10):fields.support(f);
                    if(n<1)continue;
                    double a=Math.sqrt(n/(n+24d));
                    w+=a;r[j][i]+=a*fields.at(f,i);
                }
                if(w>0)r[j][i]*=10/w;
            }
            r[7][i]=fields.at(42,i)-fields.at(43,i)+.5*(fields.at(44,i)+fields.at(45,i))+fields.at(46,i);
            for(int j=0;j<8;j++)r[8+j][i]=cross(j%4,r[j][i],r[(j+3)%8][i],r[(j+5)%8][i]);
        }
        return r;
    }
    static double[] contrast(double[][] r,int natural,int slow){
        double[] x=new double[16];
        for(int j=0;j<16;j++)
            x[j]=Math.tanh((ResearchSurfaceR35.sum(r[j],slow)-ResearchSurfaceR35.sum(r[j],natural))/3);
        return x;
    }
    double[] contributions(double[] x,long cut){
        require(x.length==16&&cut>through);
        double[] out=new double[48];
        for(int j=0;j<3;j++){
            double w=decay(through,cut,j);
            for(int i=16*j;i<16*j+16;i++)out[i]=x[i%16]*gain[i]*w/(16+mass[i]*w);
        }
        return out;
    }
    RouteDynamicsR35 applyReceipt(long cut,double[] x,boolean natural,boolean slow,int[] y){
        SlowFilter.permutation(y);
        require(cut>0&&x.length==16);
        int d=(slow?1:0)-(natural?1:0);
        long now=Math.max(through,cut);
        double[] v=new double[48],z=new double[48],r=new double[100];
        for(int scale=0;scale<3;scale++){
            double w=decay(through,now,scale),weight=decay(cut,now,scale);
            for(int j=16*scale;j<16*scale+16;j++){
                double c=x[j%16];require(Math.abs(c)<=1);
                v[j]=w*gain[j]+weight*d*c;z[j]=w*mass[j]+weight*c*c;
            }
        }
        double w=decay(through,now,2);
        for(int i=0;i<100;i++)r[i]=rescue[i]*w;
        boolean miss=!natural&&!slow;
        if(miss)for(int s=0;s<10;s++)r[s*10+y[s]]+=decay(cut,now,2);
        return new RouteDynamicsR35(now,labels+1,bothMisses+(miss?1:0),v,z,r);
    }
    int alternative(int natural,int slow,long cut){
        if(bothMisses==0)return -1;
        double w=decay(through,cut,2);double[] p=new double[100];
        for(int s=0;s<100;s+=10){
            double norm=10;
            for(int i=s;i<s+10;i++)norm+=rescue[i]*w;
            for(int i=s;i<s+10;i++)p[i]=(1+rescue[i]*w)/norm;
        }
        for(long key:ResearchSurfaceR35.rank(p)){
            int index=(int)(key&2047);
            if(index/120!=natural/120&&index/120!=slow/120)return index;
        }
        throw new IllegalStateException("R35_NO_OUTSIDE_SITE");
    }
}
