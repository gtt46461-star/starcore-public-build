package com.ethk3.novaonepro;

import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.research.slowstage.StageClock.Lane;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.*;
import java.util.*;

/** An ordered content-addressed input. Every row, time and source byte can
 * be reconstructed after the main history has advanced or been archived. */
final class ShadowFrameR35 {
    static final String GAME=StageClock.PROTOCOL;
    static final String ABI="R35.natural.10x10.v1";
    private static final int MAGIC=0x53333501, BLOCK=64, UNIT=VisibleHistoryR35.ROW_BYTES;
    final String game,target,session,version,modelHash,id;
    final Lane lane;
    final long feedback,published,deadline;
    final VisibleHistoryR35 source;
    private final byte[] wire;

    /** Position-by-number Dirichlet prior. A cold start has no pseudo-outcomes
     * or carried scores. Its 100 actual concentrations are sealed for replay. */
    static byte[] seed(){
        java.nio.ByteBuffer b=java.nio.ByteBuffer.allocate(808);
        b.putInt(10).putInt(10);
        for(int k=0;k<100;k++)b.putDouble(1d);
        return b.array();
    }
    static final String SEED_HASH=StatsR27.sha256(seed());

    static final class State {
        final String version,hash;
        final long feedback,published;
        State(StageClock ledger,String game,String target,long seedAt){
            version=ledger.version(game);
            StageClock.Model m=ledger.model(game,version);
            if(m==null){
                need(seedAt>0,"SEED_UNPUBLISHED");
                hash=SEED_HASH;feedback=0;published=seedAt;
            }else{
                need(ABI.equals(m.abi)&&TargetIssueResolver.compare(m.through,target)<0
                        &&TargetIssueResolver.compare(m.issue,target)<0,"PARENT_SCOPE");
                hash=m.digest;feedback=m.feedback;published=m.published;
            }
        }
    }
    static void need(boolean ok,String code){if(!ok)throw new IllegalStateException("R35_FRAME_"+code);}

    private ShadowFrameR35(String game,String session,Lane lane,VisibleHistoryR35 source,
                            String version,String hash,long feedback,long published,long deadline,byte[] wire){
        this.game=game;this.session=session;this.lane=lane;this.source=source;target=source.target;
        this.version=version;modelHash=hash;this.feedback=feedback;this.published=published;
        this.deadline=deadline;this.wire=wire;id=StatsR27.sha256(wire);
        need(source.depth>=12&&source.depth<=5000&&source.first>=StageClock.due(target)-60000L
                &&published>=feedback&&published<source.cutoff&&source.latest<source.cutoff,"VISIBILITY");
        LiveWindowR35 w=LiveWindowR35.verified(source.history().get(source.depth-1),target);
        need(w!=null&&source.cutoff==(lane==Lane.EARLY?w.cutoff:StageClock.cutoff(target,lane))
                &&deadline==(lane==Lane.EARLY?w.deadline:StageClock.deadline(target,lane)),"CLOCK");
    }

    // Keep only the two short edges in the manifest. Full 64-row slices
    // start at fixed calendar offsets and are shared across rolling windows.
    private static void pack(StageClock ledger,VisibleHistoryR35 source,DataOutputStream out)throws IOException{
        byte[] raw=source.body();
        int header=raw.length-source.depth*UNIT;
        need(header>0&&header<2048,"HEADER");
        int leading=(int)((TargetIssueResolver.sequenceOrdinalSU1(source.target)-1)%BLOCK);
        int edge=header+Math.min(leading,source.depth)*UNIT;
        int count=(raw.length-edge)/(BLOCK*UNIT),offset=edge;
        Map<String,byte[]> pages=new LinkedHashMap<>();
        if(out!=null){
            out.writeUTF(source.id);out.writeInt(edge);out.write(raw,0,edge);out.writeInt(count);
        }
        for(int k=0;k<count;k++){
            byte[] piece=Arrays.copyOfRange(raw,offset,offset+UNIT*BLOCK);
            String key=StatsR27.sha256(piece);
            pages.put(key,piece);
            if(out!=null)out.writeUTF(key);
            offset+=UNIT*BLOCK;
        }
        ledger.retain(pages);
        if(out!=null){out.writeInt(raw.length-offset);out.write(raw,offset,raw.length-offset);}
    }
    static void prepare(StageClock ledger,VisibleHistoryR35 prefix){
        try{pack(ledger,prefix,null);}catch(IOException e){throw new IllegalStateException("R35_FRAME_PREFIX",e);}
    }

    static ShadowFrameR35 create(StageClock ledger,String game,String session,Lane lane,VisibleHistoryR35 source,
                                  State parent,long deadline){
        need(ledger.owner().equals(source.database)&&!ledger.quarantined(game),"OWNER");
        need(!session.isEmpty()&&session.length()<=128&&parent.version.equals(ledger.version(game)),"SESSION");
        try{
            ByteArrayOutputStream b=new ByteArrayOutputStream();
            try(DataOutputStream out=new DataOutputStream(b)){
                out.writeInt(MAGIC);out.writeUTF(ABI);out.writeUTF(game);out.writeUTF(source.target);
                out.writeUTF(session);out.writeUTF(lane.name());
                out.writeUTF(parent.version);out.writeUTF(parent.hash);out.writeLong(parent.feedback);
                out.writeLong(parent.published);out.writeLong(deadline);
                pack(ledger,source,out);
            }
            return new ShadowFrameR35(game,session,lane,source,parent.version,parent.hash,
                    parent.feedback,parent.published,deadline,b.toByteArray());
        }catch(IOException e){throw new IllegalStateException("R35_FRAME_ENCODE",e);}
    }

    StageClock.Commit freeze(StageClock ledger,long now){return freeze(ledger,now,null);}
    StageClock.Commit freeze(StageClock ledger,long now,
            com.ethk3.novaonepro.research.slowstage.TrialStoreR35.Seal trial){
        need(ledger.owner().equals(source.database)&&now<=source.cutoff,"DEADLINE");
        return ledger.freeze(game,target,lane,now,source.first,source.latest,feedback,published,
                source.depth,id,version,wire,source.cutoff,trial);
    }
    static ShadowFrameR35 read(StageClock ledger,String game,String target,Lane lane){
        StageClock.Frame receipt=ledger.frame(game,target,lane);
        need(receipt!=null,"NOT_FROZEN");
        byte[] wire=ledger.original(game,target,lane,true);
        need(receipt.id.equals(StatsR27.sha256(wire)),"IDENTITY");
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(wire))){
            need(in.readInt()==MAGIC&&ABI.equals(in.readUTF())&&game.equals(in.readUTF())
                    &&target.equals(in.readUTF()),"PROTOCOL");
            String session=in.readUTF();need(lane.name().equals(in.readUTF()),"LANE");
            String version=in.readUTF(),hash=in.readUTF();
            long feedback=in.readLong(),published=in.readLong(),deadline=in.readLong();
            String original=in.readUTF();
            int n=in.readInt();need(n>0&&n<=2048+BLOCK*UNIT,"LEADING");
            byte[] edge=new byte[n];in.readFully(edge);
            ByteArrayOutputStream raw=new ByteArrayOutputStream(receipt.depth*UNIT+256);raw.write(edge);
            int count=in.readInt();need(count>=0&&count<=5000/BLOCK,"BLOCKS");
            for(int k=0;k<count;k++){
                byte[] block=ledger.slice(in.readUTF());
                need(block.length==UNIT*BLOCK,"BLOCK_LENGTH");
                raw.write(block);
            }
            int rest=in.readInt();need(rest>=0&&rest<UNIT*BLOCK&&rest%UNIT==0,"TAIL");
            byte[] suffix=new byte[rest];in.readFully(suffix);raw.write(suffix);
            need(in.read()==-1,"TRAILING");
            VisibleHistoryR35 source=VisibleHistoryR35.decode(raw.toByteArray(),original,ledger.owner(),target);
            need(receipt.version.equals(version)&&receipt.depth==source.depth&&receipt.first==source.first
                    &&receipt.latest==source.latest&&receipt.published==published&&receipt.feedback==feedback
                    &&receipt.at<=source.cutoff&&Math.max(published,source.latest)<receipt.at,"RECEIPT");
            StageClock.Model m=ledger.model(game,version);
            if(m==null)need(SEED_HASH.equals(hash)&&feedback==0,"INITIAL");
            else need(m.digest.equals(hash)&&ABI.equals(m.abi)&&m.feedback==feedback&&m.published==published
                    &&TargetIssueResolver.compare(m.through,target)<0,"MODEL");
            return new ShadowFrameR35(game,session,lane,source,version,hash,feedback,published,deadline,wire);
        }catch(IOException e){throw new IllegalStateException("R35_FRAME_DECODE",e);}
    }
}
