package com.ethk3.novaonepro;

import com.ethk3.novaonepro.FrozenRouteLedger.*;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.research.slowstage.TrialStoreR35;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.util.*;
import java.io.*;
import java.util.zip.*;

/** Bounded research wire types. No Java deserialization or executable payloads. */
final class TrialStateR35 {
    static final String ABI="R35.TRIAL.PUBLIC.1";
    static final String SCOPE=StageClock.PROTOCOL+".trial.public.v1";
    static final Arm[] ARMS=Arm.values();
    private static final int MAGIC=0x54333501;
    static void need(boolean ok,String code){if(!ok)throw new IllegalStateException("R35_STUDY_"+code);}
    interface Writer {void write(DataOutputStream out)throws IOException;}
    interface Reader<T> {T read(DataInputStream in)throws IOException;}
    static byte[] write(Writer writer){
        try{
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(DataOutputStream out=new DataOutputStream(bytes)){
                out.writeInt(MAGIC);writer.write(out);
            }
            return bytes.toByteArray();
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    static <T>T read(byte[] bytes,Reader<T> reader){
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes))){
            need(in.readInt()==MAGIC,"ABI");T result=reader.read(in);need(in.read()==-1,"TRAILING");
            return result;
        }catch(IOException e){throw new IllegalStateException("R35_STUDY_WIRE",e);}
    }
    private static void blob(DataOutputStream out,byte[] b)throws IOException{out.writeInt(b.length);out.write(b);}
    private static byte[] blob(DataInputStream in)throws IOException{
        int n=in.readInt();need(n>0&&n<=131072,"SIZE");
        byte[] b=new byte[n];in.readFully(b);return b;
    }
    // Retain exact doubles. The common part of the eight independent
    // models compresses well. Never use compressor-specific bytes to
    // compare numerical states across versions of Android.
    static byte[] pack(byte[] raw){
        try{
            ByteArrayOutputStream b=new ByteArrayOutputStream();
            Deflater d=new Deflater(1);
            try(DeflaterOutputStream z=new DeflaterOutputStream(b,d)){z.write(raw);}
            finally{d.end();}
            return b.toByteArray();
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    static byte[] unpack(byte[] wire){
        try(InflaterInputStream z=new InflaterInputStream(new ByteArrayInputStream(wire))){
            ByteArrayOutputStream raw=new ByteArrayOutputStream(32768);
            byte[] buf=new byte[8192];int n;
            while((n=z.read(buf))!=-1){
                need(raw.size()+n<=524288,"EXPANSION");raw.write(buf,0,n);
            }
            return raw.toByteArray();
        }catch(IOException e){throw new IllegalStateException("R35_STUDY_ZLIB",e);}
    }
    static int[] truth(StageClock.Sample s){
        String[] row=s.result.split("-");need(row.length==10,"DRAW");
        int[] y=new int[10];for(int i=0;i<10;i++)y[i]=Integer.parseInt(row[i])-1;
        SlowFilter.permutation(y);return y;
    }
    static String sample(StageClock.Sample s,long ack,String action,String projection){
        return StatsR27.sha256(write(out->{
            for(String v:new String[]{SCOPE,s.game,s.issue,s.lane.name(),s.frameId,s.frozenVersion,s.action,s.result,
                s.revision,s.drawHash,action,projection})out.writeUTF(v);
            for(long t:new long[]{s.depth,s.firstVisible,s.received,s.settled,s.completed,ack})out.writeLong(t);
        }));
    }
    static final class Models {
        final long first,through,count;
        private final FrozenRouteLedger[] states;
        Models(){
            states=new FrozenRouteLedger[ARMS.length];
            for(Arm a:ARMS)states[a.ordinal()]=new FrozenRouteLedger(a);
            first=through=count=0;
        }
        private Models(long first,long through,long n,FrozenRouteLedger[] states){
            need(n>=0&&first>=0&&first<=through&&through-first>=60000L*(n-1)&&(through-first)%60000==0
                &&(n>0?first>0:through==0),"CURSOR");
            this.first=first;this.through=through;count=n;this.states=states;
            for(Arm a:ARMS){
                var f=states[a.ordinal()];
                need(f.arm==a&&f.through<=through&&f.slow.count<=count&&
                    (!a.slow||f.through==through&&f.slow.count==count),"ARM_CURSOR");
            }
        }
        boolean continuous(){return count>0&&through-first==60000L*(count-1);}
        FrozenRouteLedger get(Arm a){return states[a.ordinal()];}
        Models update(Decisions past,int[] y){
            long at=past.input.due;need(at>through,"ORDER");
            var next=new FrozenRouteLedger[ARMS.length];
            for(Arm a:ARMS)next[a.ordinal()]=get(a).applyReceipt(past.get(a),y);
            return new Models(count==0?at:first,at,count+1,next);
        }
        byte[] encode(){
            return write(out->{
                out.writeUTF("models");out.writeLong(first);out.writeLong(through);out.writeLong(count);
                for(var m:states)blob(out,m.encode());
            });
        }
        String digest(){return StatsR27.sha256(encode());}
        static Models readModel(byte[] raw){
            return read(raw,in->{
                need(in.readUTF().equals("models"),"KIND");long first=in.readLong(),last=in.readLong(),n=in.readLong();
                FrozenRouteLedger[] models=new FrozenRouteLedger[ARMS.length];
                for(Arm a:ARMS)models[a.ordinal()]=FrozenRouteLedger.read(blob(in),a);
                return new Models(first,last,n,models);
            });
        }
        static Models from(TrialStoreR35.Checkpoint parent){
            if(parent==null)return new Models();
            var m=readModel(unpack(parent.copy()));
            need(m.through==parent.through&&m.continuous()==parent.continuous
                &&version(parent.prior,parent.assessment,m).equals(parent.version),"CHECKPOINT");
            parent.arms.check(m);
            return m;
        }
    }
    static String version(String prior,String assessment,Models next){
        return StatsR27.sha256(SCOPE+"|"+prior+"|"+assessment+"|"+next.digest());
    }
    /** Persist the last committed pulse, not a count of intervening calls. */
    static final class Prior {
        final int n;
        final GenePoolR35 genes;
        private final long[] pulses;
        Prior(){n=0;genes=new GenePoolR35();pulses=new long[ARMS.length];}
        Prior(int n,GenePoolR35 genes,long[] pulses){
            this.n=n;this.genes=genes;this.pulses=pulses.clone();
            need(n>=0&&pulses.length==ARMS.length,"PRIOR");
        }
        void writeTo(DataOutputStream out)throws IOException{
            out.writeInt(n);blob(out,genes.encode());for(long due:pulses)out.writeLong(due);
        }
        static Prior decode(DataInputStream in)throws IOException{
            int n=in.readInt();var genes=GenePoolR35.read(blob(in));long[] pulses=new long[ARMS.length];
            for(int j=0;j<pulses.length;j++)pulses[j]=in.readLong();
            return new Prior(n,genes,pulses);
        }
        static Prior last(TrialStoreR35.Record last,TrialStoreR35.Record projection){
            if(last==null)return new Prior();
            Prior prior=read(unpack(last.copy()),in->{
                need(in.readUTF().equals("decisions"),"KIND");in.readUTF();
                var p=decode(in);
                for(Arm a:ARMS)blob(in);
                return p;
            });
            if(projected(projection)){
                long t=read(projection.copy(),in->{
                    need(in.readUTF().equals("projection"),"KIND");in.readUTF();
                    long pulse=in.readLong();blob(in);return pulse;
                });
                prior.pulses[Arm.inline.ordinal()]=t;
            }
            return prior;
        }
        Prior prepare(long fence,List<byte[]> recent,boolean early){
            if(!early||n%GenePoolR35.BLOCK!=0)return this;
            List<GenePoolR35.Observation> rows=new ArrayList<>(recent.size());
            for(byte[] row:recent)rows.add(read(row,GenePoolR35.Observation::read));
            return new Prior(n,genes.nominate(n,fence,rows),pulses);
        }
    }
    static final class Binding {
        final Prior history;
        final String model,reason,sample,previous,identity;
        final long received;
        Binding(Prior h,String model,String reason,String sample,long at,String previous,String identity){
            history=h;this.model=model;this.reason=reason;this.sample=sample;received=at;
            this.previous=previous;this.identity=identity;
        }
        byte[] encode(){
            return write(out->{
                out.writeUTF("binding");history.writeTo(out);
                out.writeUTF(model);out.writeUTF(reason);out.writeUTF(sample);out.writeLong(received);
                out.writeUTF(previous);out.writeUTF(identity);
            });
        }
        static Binding decode(TrialStoreR35.Seal s){
            return read(s.copy(),in->{
                need(in.readUTF().equals("binding"),"KIND");
                return new Binding(Prior.decode(in),in.readUTF(),in.readUTF(),in.readUTF(),in.readLong(),in.readUTF(),in.readUTF());
            });
        }
    }
    static boolean projected(TrialStoreR35.Record r){return r!=null&&"TEMPORARY_ONLY".equals(r.reason);}
    static byte[] projectedBytes(String seal,Decision d){
        return write(out->{
            out.writeUTF("projection");out.writeUTF(seal);out.writeLong(d.lastPulse);blob(out,d.proof());
        });
    }
    static final class Decisions {
        final Input input;
        final Prior after;
        final String binding;
        private final Decision[] all;
        Decisions(String sealed,Binding b,Models m,Input input){
            this.input=input;binding=sealed;
            need(m.digest().equals(b.model),"BOUND_MODEL");
            all=new Decision[ARMS.length];long[] pulses=new long[ARMS.length];
            for(Arm a:ARMS){
                Decision d=run(m.get(a),input,b.history);
                all[a.ordinal()]=d;pulses[a.ordinal()]=d.lastPulse;
            }
            after=new Prior(b.history.n+(input.early?1:0),b.history.genes,pulses);
        }
        private Decisions(Decisions ordinary,Decision temporary){
            input=ordinary.input;binding=ordinary.binding;after=ordinary.after;
            need(temporary.arm==Arm.inline&&temporary.input==input,"INLINE_OWNER");
            all=ordinary.all.clone();all[Arm.inline.ordinal()]=temporary;
        }
        Decisions projectedDecision(Decision temporary){return new Decisions(this,temporary);}
        Decision get(Arm a){return all[a.ordinal()];}
        static Decision run(FrozenRouteLedger m,Input input,Prior history){
            return m.step(input,history.pulses[m.arm.ordinal()],m.arm==Arm.evolve?history.genes:null);
        }
        byte[] encode(){
            return write(out->{
                out.writeUTF("decisions");out.writeUTF(binding);after.writeTo(out);
                for(Decision d:all)blob(out,d.proof());
            });
        }
        byte[] observation(int[] truth,long seen){
            if(!input.early)return new byte[0];
            Decision d=get(Arm.evolve);
            int difference=(ResearchSurfaceR35.hit(d.slow,truth)?1:0)-(ResearchSurfaceR35.hit(d.natural,truth)?1:0);
            var o=new GenePoolR35.Observation(d.id,input.cut,seen,difference,d.terms());
            return write(o::write);
        }
        String assessment(StageClock.Sample s,long ack,TrialStoreR35.Record action,TrialStoreR35.Record projection,int[] y){
            return StatsR27.sha256(write(out->{
                out.writeUTF(sample(s,ack,action.digest,projection==null?"":projection.digest));
                out.writeUTF(binding);out.writeInt(input.naive);out.writeBoolean(ResearchSurfaceR35.hit(input.naive,y));
                for(Decision d:all){
                    out.writeUTF(d.id);
                    for(int ticket:new int[]{d.natural,d.slow,d.rescue,d.selected})
                        out.writeByte(ticket<0?-1:ResearchSurfaceR35.hit(ticket,y)?1:0);
                }
            }));
        }
    }
}
