package com.ethk3.novaonepro;

import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.research.slowstage.StageClock.Lane;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.*;
import java.util.*;

/** Numeric owner of the public, non-authorizing, research-only experiment. */
final class FrozenRouteLedger {
    static final String ABI="R35.public.route.loss-v1.probe5.w105."
            +ResearchExpertBankR35.ABI+"."+SlowFilter.ABI+"."+RouteDynamicsR35.ABI+"."+StructuralAlarmR35.ABI;
    static final double MULTIPLIER=1.05;
    static final double EPS=1.e-10;
    enum Arm {
        front(false,false,false,false),slowbg(true,false,false,false),
        expertbg(true,true,false,false),pulsebg(true,true,true,false),
        all(true,true,true,true),inline(true,true,true,true),
        evolve(true,true,true,true),frozen(false,false,false,true);
        final boolean slow,expert,pulse,standard;
        Arm(boolean s,boolean e,boolean p,boolean t){slow=s;expert=e;pulse=p;standard=t;}
    }
    static void check(boolean ok,String reason){
        if(!ok)throw new IllegalArgumentException("R35_ROUTE_"+reason);
    }
    static final class Input {
        final ResearchExpertBankR35.Input bank;
        final StructuralAlarmR35 risk;
        final long due,cut;
        final boolean early;
        final int naive;
        private final double[][] roots;
        Input(VisibleHistoryR35 source,Lane lane){this(new ResearchExpertBankR35.Input(source),lane);}
        Input(ResearchExpertBankR35.Input bank,Lane lane){
            this.bank=bank;
            VisibleMatrixSnapshot m=bank.matrix;
            risk=StructuralAlarmR35.from(m);
            due=StageClock.due(m.issue);cut=m.cutoff;
            check(lane!=null&&cut<=StageClock.cutoff(m.issue,lane)&&m.latestFirst<cut,"CLOCK");
            early=lane==Lane.EARLY&&m.depth>=24;
            roots=RouteDynamicsR35.roots(m.fields);
            // A predeclared deterministic independent ticket, with no
            // training, eligibility, or knowledge of the outcome.
            naive=(int)(Long.parseLong(V51ChecksumEngine.sha256("R35.naive.v1|"+m.issue).substring(0,12),16)%1200L);
        }
    }

    final Arm arm;
    final ResearchExpertBankR35 bank;
    final SlowFilter slow;
    final RouteDynamicsR35 dynamics;
    final long through;
    FrozenRouteLedger(Arm arm){this(arm,0,new ResearchExpertBankR35(),new SlowFilter(),new RouteDynamicsR35());}
    private FrozenRouteLedger(Arm a,long watermark,ResearchExpertBankR35 experts,SlowFilter s,RouteDynamicsR35 d){
        check(a!=null&&watermark>=0&&experts.count<=s.count&&d.labels<=experts.count
            &&s.count<=(long)Integer.MAX_VALUE/100&&(s.count==0)==(watermark==0)
            &&(a!=Arm.frozen||watermark==0)&&(a==Arm.slowbg||experts.count==s.count),"MODEL");
        arm=a;through=watermark;bank=experts;slow=s;dynamics=d;
    }
    byte[] encode(){
        try{
            ByteArrayOutputStream bytes=new ByteArrayOutputStream(4600);
            try(DataOutputStream out=new DataOutputStream(bytes)){
                out.writeUTF(ABI);out.writeUTF(arm.name());out.writeLong(through);
                bank.write(out);slow.write(out);dynamics.write(out);
            }
            return bytes.toByteArray();
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    static FrozenRouteLedger read(byte[] b,Arm expected){
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(b))){
            check(ABI.equals(in.readUTF())&&expected.name().equals(in.readUTF()),"ABI");
            var p=new FrozenRouteLedger(expected,in.readLong(),ResearchExpertBankR35.read(in),
                    SlowFilter.read(in),RouteDynamicsR35.read(in));
            check(in.read()==-1,"TRAILING");
            return p;
        }catch(IOException e){throw new IllegalArgumentException("R35_ROUTE_WIRE",e);}
    }
    private static int top(double[] p){return (int)(ResearchSurfaceR35.rank(p)[0]&2047);}
    static double advantage(double p,double q,double both,double w){
        check(w>0&&Double.isFinite(w)&&p>=0&&q>=0&&q<=1&&p<=1&&both>=0&&
                both<=Math.min(p,q)+1e-12&&p+q-both<=1+1e-12,"JOINT");
        return (q-both-w*(p-both))/(1+(w-1)*p);
    }
    static String choice(boolean early,boolean pulse,long age,double margin,double delta){
        check(Double.isFinite(margin)&&Double.isFinite(delta),"SCORE");
        if(!early)return "BACKGROUND";
        if(pulse)return "PULSE";
        if(age>0&&age<=600000)return "FOLLOW";
        return margin>EPS&&delta>EPS?"SLOW":"SKIP";
    }

    // A fixed public structural score. The fitted coefficients of the
    // historic private challenger do not appear in this public protocol.
    // The triple of prequential residual signs is a separate diagnostic.
    private static double margin(double[] x,double gap,boolean alarm,boolean differs){
        double structure=0;
        for(int j=0;j<8;j++)structure+=.75*x[j]+.25*x[j+8];
        return structure/8*(.75+.25*gap)-.01*(1-gap)-(alarm?.015:0)-(differs?.005:0);
    }
    static final class Decision {
        final Arm arm;
        final Input input;
        final ResearchExpertBankR35.Forecast original;
        final int natural,slow,on,off,rescue,selected,primary;
        final boolean pulse;
        final long lastPulse;
        final double p,q,both,gap,delta,margin,shortTerm,midTerm,longTerm,gene;
        final String why,signal,modelHash,id;
        private final double[] x,contributions;
        private final byte[] proof;
        private Decision(FrozenRouteLedger model,Input in,long previousPulse,GenePoolR35 genes){
            arm=model.arm;input=in;modelHash=StatsR27.sha256(model.encode());
            check(model.through<in.due&&previousPulse>=0&&previousPulse<in.due,"FUTURE");
            check((arm==Arm.evolve)==(genes!=null),"GENE_OWNER");
            original=model.bank.predict(in.bank);
            natural=top(original.combine(ResearchExpertBankR35.RELATION,1));
            on=top(original.combine(ResearchExpertBankR35.RELATION,3));
            off=top(original.combine(ResearchExpertBankR35.RELATION,0));
            boolean diff=on!=off;
            pulse=(in.early||arm.pulse)&&in.risk.alarm&&diff;
            lastPulse=pulse?in.due:previousPulse;
            double[] prob=model.slow.predict(in.bank.components);
            slow=top(prob);
            p=ResearchSurfaceR35.sum(prob,natural);q=ResearchSurfaceR35.sum(prob,slow);
            both=model.slow.both(in.bank.components,ResearchSurfaceR35.mask(natural),ResearchSurfaceR35.mask(slow));
            delta=advantage(p,q,both,MULTIPLIER);
            gap=Math.min(1,((arm.standard?in.due-5000:in.cut)-in.bank.matrix.latestFirst)/60000d);
            check(gap>0&&gap<=1,"SLACK");
            x=RouteDynamicsR35.contrast(in.roots,natural,slow);
            margin=margin(x,gap,in.risk.alarm,diff);
            contributions=model.dynamics.contributions(x,in.cut);
            shortTerm=mean(0);midTerm=mean(1);longTerm=mean(2);
            signal=shortTerm>0&&midTerm>0&&longTerm>0?"POSITIVE":
                    shortTerm<0&&midTerm<0&&longTerm<0?"NEGATIVE":"MIXED";
            rescue=model.dynamics.alternative(natural,slow,in.cut);
            String reason=choice(in.early,pulse,lastPulse==0?-1:in.due-lastPulse,margin,delta);
            primary="SLOW".equals(reason)?slow:("PULSE".equals(reason)||"FOLLOW".equals(reason)?natural:-1);
            gene=genes==null?0:genes.value(contributions);
            boolean swap=arm==Arm.evolve&&"SLOW".equals(reason)&&gene<0;
            selected=swap?natural:primary;why=swap?"GENE_NATURAL":reason;
            proof=serialize(genes==null?"":genes.digest(),previousPulse);id=StatsR27.sha256(proof);
        }
        private double mean(int j){double m=0;for(int i=j*16;i<j*16+16;i++)m+=contributions[i];return m/16;}
        double[] terms(){return contributions.clone();}
        double[] differences(){return x.clone();}
        String ticket(){return selected<0?"PASS":ResearchSurfaceR35.ticket(selected);}
        byte[] proof(){return proof.clone();}
        private byte[] serialize(String tree,long previous){
            try{
                ByteArrayOutputStream b=new ByteArrayOutputStream(1300);
                try(DataOutputStream out=new DataOutputStream(b)){
                    out.writeUTF(arm.name());out.writeUTF(modelHash);out.writeUTF(original.digest);
                    out.writeUTF(input.bank.matrix.digest);out.writeUTF(tree);
                    out.writeLong(input.due);out.writeLong(input.cut);out.writeBoolean(input.early);
                    out.writeBoolean(input.risk.available);out.writeBoolean(input.risk.alarm);
                    out.writeBoolean(pulse);out.writeLong(previous);out.writeLong(lastPulse);
                    for(int i:new int[]{natural,slow,on,off,input.naive,rescue,primary,selected})out.writeShort(i);
                    for(double v:new double[]{input.risk.risk,p,q,both,gap,delta,margin,shortTerm,midTerm,longTerm,gene})
                        out.writeDouble(v);
                    out.writeUTF(signal);out.writeUTF(why);
                    for(double a:x)out.writeDouble(a);
                    for(double a:contributions)out.writeDouble(a);
                }
                return b.toByteArray();
            }catch(IOException e){throw new IllegalStateException(e);}
        }
    }

    Decision step(Input in,long lastPulse,GenePoolR35 genes){return new Decision(this,in,lastPulse,genes);}
    FrozenRouteLedger applyReceipt(Decision past,int[] truth){
        SlowFilter.permutation(truth);check(past.arm==arm,"CROSS_ARM");
        if(arm==Arm.frozen||!(past.input.early||arm.slow))return this;
        boolean early=past.input.early;
        return new FrozenRouteLedger(arm,Math.max(through,past.input.due),
            (early||arm.expert)?bank.applyReceipt(past.original,truth):bank,
            slow.applyReceipt(past.input.bank.components,truth),
            early?dynamics.applyReceipt(past.input.cut,past.x,ResearchSurfaceR35.hit(past.natural,truth),
                ResearchSurfaceR35.hit(past.slow,truth),truth):dynamics);
    }
}
