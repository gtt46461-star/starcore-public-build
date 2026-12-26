package com.ethk3.novaonepro.research.slowstage;

import java.io.*;
import java.nio.channels.OverlappingFileLockException;
import static com.ethk3.novaonepro.research.slowstage.StageClock.Lane.*;

public final class StageClockTest {
    static int checks=0;
    static final String G="SIM", H="ALT", I="204002291440", N="204003010001",
        A="1-1-2-3",B="2-4-5-6",Y="1-2-3-4-5-6-7-8-9-10",Z="2-1-3-4-5-6-7-8-9-10";
    static void ok(boolean b){if(!b)throw new AssertionError("check "+checks);checks++;}
    static void no(){throw new AssertionError("unexpected acceptance "+checks);}
    static void refused(){checks++;}
    public static void main(String[] args)throws Exception{
        File f=new File(args[0]);
        long t=StageClock.due(I),p=t-60000,u=t+60000;
        ok(StageClock.due(N)==u);
        ok(StageClock.cutoff(I,EARLY)==p+4000&&StageClock.deadline(I,EARLY)==p+5000);
        ok(StageClock.cutoff(I,BACKGROUND)==t-5000);
        ok(StageClock.MODE.equals("SHADOW_ONLY"));
        try{StageClock.due("204102291439");no();}catch(IllegalArgumentException ex){refused();}
        try{StageClock.due("204002291441");no();}catch(IllegalArgumentException ex){refused();}
        StageClock s=new StageClock(f);
        try{new StageClock(f);no();}catch(OverlappingFileLockException ex){refused();}catch(IOException ex){refused();}
        ok(s.plan(G,I,p));ok(!s.plan(G,I,p));ok(s.plan(H,I,p));
        ok(s.status(G,N,EARLY).equals("ABSENT"));
        try{s.finish(G,I,EARLY,p+50,A);no();}catch(IllegalArgumentException ex){refused();}
        try{s.freeze(G,I,EARLY,p+4000,p+4000,p+4000,p,p,12,"e","seed");no();}catch(IllegalArgumentException ex){refused();}
        try{s.freeze(G,I,EARLY,p+4000,p+1,p+50,p+4000,p+4000,12,"e","seed");no();}catch(IllegalArgumentException ex){refused();}
        try{s.freeze(G,I,EARLY,p+4000,p+1,p+50,p+10,p,12,"e","seed");no();}catch(IllegalArgumentException ex){refused();}
        try{s.freeze(G,I,EARLY,p+4000,p+1,p+50,p,p,11,"e","seed");no();}catch(IllegalArgumentException ex){refused();}
        try{s.freeze(G,I,EARLY,p+4000,p+1,p+50,p,p,12,"e","v1");no();}catch(IllegalArgumentException ex){refused();}
        ok(s.freeze(G,I,EARLY,p+4000,p+3000,p+3999,p,p,12,"e","seed"));s.close();
        s=new StageClock(f);ok(s.status(G,I,EARLY).equals("FROZEN"));
        try{s.finish(G,I,EARLY,p+4001,"3-2-2-4");no();}catch(IllegalArgumentException ex){refused();}
        try{s.finish(G,I,EARLY,p+5001,A);no();}catch(IllegalArgumentException ex){refused();}
        ok(s.finish(G,I,EARLY,p+5000,A));ok(!s.finish(G,I,EARLY,p+5000,A));
        try{s.finish(G,I,EARLY,p+5000,B);no();}catch(IllegalArgumentException ex){refused();}
        try{s.freeze(G,I,BACKGROUND,t-5000,p+3000,t-5000,p,p,240,"b","seed");no();}catch(IllegalArgumentException ex){refused();}
        try{s.freeze(G,I,BACKGROUND,t-5100,p+3001,t-5100,p,p,240,"b","seed");no();}catch(IllegalArgumentException ex){refused();}
        ok(s.freeze(G,I,BACKGROUND,t-5100,p+3000,t-5100,p,p,240,"b","seed"));
        ok(s.finish(G,I,BACKGROUND,t-5000,B));ok(s.status(G,I,EARLY).equals(A));
        try{s.receipt(G,I,t-1,t-1,Y);no();}catch(IllegalArgumentException ex){refused();}
        try{s.receipt(G,I,t+3,t+4,Y);no();}catch(IllegalArgumentException ex){refused();}
        try{s.receipt(G,I,t+3,t+1,"1-2-3-4-5-6-7-8-9-9");no();}catch(IllegalArgumentException ex){refused();}
        ok(s.plan(G,N,t));ok(s.receipt(G,I,t+100,t+50,Y));
        try{s.receipt(G,I,t+100,t+50,Z);no();}catch(IllegalArgumentException ex){refused();}
        ok(!s.receipt(G,I,t+100,t+50,Y));ok(s.pending(G,I,t+100)==null);
        try{s.consume(G,I,t+100,"seed","v1");no();}catch(IllegalArgumentException ex){refused();}
        s.close();long len=f.length();
        s=new StageClock(f);
        StageClock.Sample r=s.pending(G,I,t+101);
        ok(r!=null&&r.firstVisible==t+50&&r.received==t+100&&r.action.equals(A)&&r.frameId.equals("e")&&r.result.equals(Y));
        ok(r.lane==EARLY);ok(s.consume(G,I,t+101,"seed","v1"));ok(s.learned(G,I)&&s.pending(G,I,t+102)==null);s.close();
        // Simulate a torn journal write by truncating the durable model publication.
        RandomAccessFile file=new RandomAccessFile(f,"rw");file.setLength(file.length()-2);file.close();
        s=new StageClock(f);ok(f.length()==len);ok(!s.learned(G,I)&&s.version(G).equals("seed"));
        ok(s.consume(G,I,t+101,"seed","v1"));s.close();
        s=new StageClock(f);ok(s.learned(G,I)&&!s.consume(G,I,t+101,"seed","v1"));
        try{s.consume(G,I,t+102,"v1","v2");no();}catch(IllegalArgumentException ex){refused();}
        ok(s.version(G).equals("v1")&&s.version(H).equals("seed"));ok(!s.learned(H,I));
        try{s.freeze(G,N,EARLY,t+200,t+50,t+60,t+99,t+101,12,"e","v1");no();}catch(IllegalArgumentException ex){refused();}
        try{s.miss(G,N,EARLY,t+5000);no();}catch(IllegalArgumentException ex){refused();}
        ok(s.miss(G,N,EARLY,t+5001));
        try{s.finish(G,N,EARLY,t+5000,A);no();}catch(IllegalArgumentException ex){refused();}
        try{s.freeze(G,N,BACKGROUND,t+12000,t+51,t+500,t+100,t+101,120,"bg2","v1");no();}catch(IllegalArgumentException ex){refused();}
        try{s.freeze(G,N,BACKGROUND,t+4000,t+50,t+500,t+100,t+101,120,"bg2","v1");no();}catch(IllegalArgumentException ex){refused();}
        ok(s.freeze(G,N,BACKGROUND,t+12000,t+50,t+500,t+100,t+101,120,"bg2","v1"));
        ok(s.finish(G,N,BACKGROUND,t+13000,"PASS"));
        ok(s.receipt(G,N,u+100,u+2,Z));ok(s.pending(G,N,u+101).action.equals("PASS"));ok(s.pending(G,N,u+101).lane==BACKGROUND);
        try{s.consume(G,N,u+101,"seed","v2");no();}catch(IllegalArgumentException ex){refused();}
        ok(s.consume(G,N,u+101,"v1","v2"));
        ok(s.miss(H,I,EARLY,p+5001));ok(s.miss(H,I,BACKGROUND,t-1));ok(s.receipt(H,I,t+100,t+50,Z));
        try{s.consume(H,I,t+101,"seed","v1");no();}catch(IllegalArgumentException ex){refused();}
        ok(s.status(H,I,EARLY).equals("MISSED")&&s.status(G,I,EARLY).equals(A));
        s.close();s=new StageClock(f);
        ok(s.version(G).equals("v2")&&s.version(H).equals("seed"));s.close();
        file=new RandomAccessFile(f,"rw");file.seek(14);int q=file.read();file.seek(14);file.write(q^1);file.close();
        try{new StageClock(f);no();}catch(IOException ex){refused();}
        System.out.println("StageClock | checks="+checks+" | SHADOW_ONLY | OK");
    }
}
