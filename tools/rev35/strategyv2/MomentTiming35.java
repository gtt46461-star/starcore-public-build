package com.ethk3.novaonepro.strategyv2;
import java.lang.management.ManagementFactory;
import java.util.Random;
public final class MomentTiming35 {
    static final java.lang.management.ThreadMXBean cpu=ManagementFactory.getThreadMXBean();
    static void run(int n, boolean path){
        var r = new Random(1288);
        var model = new BoardJourneyR24.Projection(1000,path);
        var s=new BoardJourneyR24.Stamp(path);
        int[] y={7,8,9,10,1,2,3,4,5,6};
        double[] p=new double[400];
        for(int i=0;i<p.length;i++)p[i]=0.1;
        for(int i=0;i<s.basis.length;i++)s.basis[i]=(r.nextDouble()-.5)*.16;
        long start=cpu.getCurrentThreadCpuTime();
        s.normalized=true;
        long bits=0;
        for(int i=1;i<=n;i++){
            int h=i&3;s.issued=i;
            java.util.Arrays.fill(p,h*100,h*100+100,.1);
            model.apply(s,h,p);
            model.learn(s,h,y,p,i+1);
            bits=bits*31+Double.doubleToLongBits(p[h*100+(i%100)]);
        }
        for(double d:model.normal)bits=bits*31+Double.doubleToLongBits(d);
        for(double d:model.rhs)bits=bits*31+Double.doubleToLongBits(d);
        System.out.printf("n=%d path=%s ns/op=%d foldedBits=%016x%n",n,path,(cpu.getCurrentThreadCpuTime()-start)/n,bits);
    }
    public static void main(String[] args){for(int n:new int[]{30000,200000,200000,200000}){run(n,false);run(n,true);}}
}
