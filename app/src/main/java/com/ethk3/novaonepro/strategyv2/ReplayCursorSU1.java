package com.ethk3.novaonepro.strategyv2;
import java.io.*;

/** A period cursor survives both budget yields and process death. The current period commits last. */
public final class ReplayCursorSU1 implements AutoCloseable {
    public final String text;
    public final double coverage;
    public final boolean margin;
    public final int start,end;
    public final int probeEnd;
    public final TrainingFidelitySU1 fidelity;
    public int cursor;
    public final HistoricalReplayEngineSU1.Replay replay;
    private final int[][] draws;
    private final ProgramTreeSU1.Node program;
    private final AtomLiftSU1 atoms;
    private final ScoreHistoryCacheSU1 cache=new ScoreHistoryCacheSU1(2048);
    private ProgramTreeSU1.Context root;
    private boolean done;
    // Ordinary score offsets and completed replays keep their original wire
    // bytes. Only a suspended second pass needs a tagged, out-of-range
    // offset. A legacy reader will reject this state instead of skipping it.
    private static final int GATING_R35=0x53350000;
    private static final int BLOCK=50;
    private int nextGate;
    public ReplayCursorSU1(int[][] draws,String text,double coverage,boolean margin,int start,int end){
        this(draws,text,coverage,margin,start,end,end);
    }
    public ReplayCursorSU1(int[][] draws,String text,double coverage,boolean margin,int start,int end,int probeEnd){
        this(draws,text,coverage,margin,start,end,probeEnd,TrainingFidelitySU1.FULL);
    }
    public ReplayCursorSU1(int[][] draws,String text,double coverage,boolean margin,int start,int end,int probeEnd,TrainingFidelitySU1 fidelity){
        if(fidelity==null)throw new IllegalArgumentException("SU1_TRAINING_FIDELITY");this.fidelity=fidelity;
        if(start<1||end<=start||end>draws.length||draws.length>20000||!(coverage>0&&coverage<=1))
            throw new IllegalArgumentException("SU1_REPLAY_CURSOR");
        this.draws=draws;this.text=ProgramTextSU1.canonical(text);this.coverage=coverage;this.margin=margin;this.start=start;this.end=end;
        if(probeEnd<=start||probeEnd>end)throw new IllegalArgumentException("SU1_PROBE_RANGE");this.probeEnd=probeEnd;
        nextGate=start;
        cursor=coverage>=.999?start:Math.max(0,start-720);program=ProgramTreeSU1.parse(text);atoms=new AtomLiftSU1(draws);replay=new HistoricalReplayEngineSU1.Replay(end);
    }
    public boolean advance(BudgetTokenSU1 budget){
        if(done)return true;
        if(cursor<end)root=new ProgramTreeSU1.Context(draws,cursor,atoms,cache,budget).withTrainingFidelity(fidelity);
        for(;cursor<end;cursor++){
            budget.checkpointOrYield();double[][] scores=program.score(root.atTarget(cursor));int[] action=ProgramTreeSU1.action(scores);
            double gate=HistoricalReplayEngineSU1.gateValue(scores,action[0],margin);int mask=(1<<(action[1]-1))|(1<<(action[2]-1))|(1<<(action[3]-1));
            replay.gate[cursor]=gate;replay.position[cursor]=action[0];replay.mask[cursor]=mask;replay.hit[cursor]=(mask&(1<<(draws[cursor][action[0]-1]-1)))!=0;
            int probe=BehaviorSignatureSU1.probeIndex(cursor,start,probeEnd);if(probe>=0)replay.probeScores[probe]=BehaviorSignatureSU1.scoreHash(scores);
        }
        while(nextGate<end){
            budget.checkpointOrYield();
            int block=nextGate,limit=Math.min(block+BLOCK,end);
            double threshold=coverage>=.999?Double.NEGATIVE_INFINITY:
                    HistoricalReplayEngineSU1.quantileLinear(replay.gate,Math.max(0,block-720),block,1-coverage);
            for(int t=block;t<limit;t++)replay.act[t]=replay.gate[t]>=threshold;
            nextGate=limit; // publish only the complete block
        }
        done=true;return true;
    }
    boolean completeR35(){return done&&cursor==end&&nextGate==end;}
    private int wirePosition(){
        return !done&&nextGate>start?GATING_R35|nextGate:cursor;
    }
    // The current period is still in flight until cursor moves. Allocating
    // the program or rebuilding its cache is not progress.
    int completedRowsR35(){
        return cursor-(coverage>=.999?start:Math.max(0,start-720))+(nextGate-start);
    }
    public void write(DataOutput out)throws IOException{
        out.writeUTF(text);out.writeDouble(coverage);out.writeBoolean(margin);out.writeInt(start);out.writeInt(end);out.writeInt(probeEnd);out.writeInt(wirePosition());out.writeBoolean(done);
        for(int t=coverage>=.999?start:Math.max(0,start-720);t<cursor;t++){out.writeDouble(replay.gate[t]);out.writeByte(replay.position[t]);out.writeShort(replay.mask[t]);out.writeBoolean(replay.hit[t]);out.writeBoolean(replay.act[t]);}
        for(String hash:replay.probeScores)out.writeUTF(hash==null?"":hash);
    }
    public static ReplayCursorSU1 read(DataInput in,int[][] draws)throws IOException{return read(in,draws,TrainingFidelitySU1.FULL);}
    public static ReplayCursorSU1 read(DataInput in,int[][] draws,TrainingFidelitySU1 fidelity)throws IOException{
        ReplayCursorSU1 c=new ReplayCursorSU1(draws,in.readUTF(),in.readDouble(),in.readBoolean(),in.readInt(),in.readInt(),in.readInt(),fidelity);
        boolean loaded=false;
        try{
            int cursor=in.readInt(),finished=in.readUnsignedByte();
            if((cursor&0xffff0000)==GATING_R35){
                int block=cursor&0xffff;
                if(finished!=0||block<=c.start||block>=c.end||(block-c.start)%BLOCK!=0)
                    throw new IOException("SU1_REPLAY_CHECKPOINT_BLOCK");
                cursor=c.end;c.nextGate=block;
            }
            if(cursor<c.cursor||cursor>c.end||finished>1||(finished==1&&cursor!=c.end))
                throw new IOException("SU1_REPLAY_CHECKPOINT_RANGE");
            for(int t=c.cursor;t<cursor;t++){
                double gate=in.readDouble();int pos=in.readByte(),mask=in.readShort();
                boolean hit=in.readBoolean(),act=in.readBoolean();
                if(!Double.isFinite(gate)||pos<1||pos>10||(mask&~1023)!=0||Integer.bitCount(mask)!=3
                        ||hit!=((mask&(1<<(draws[t][pos-1]-1)))!=0))
                    throw new IOException("SU1_REPLAY_CHECKPOINT_ROW");
                c.replay.gate[t]=gate;c.replay.position[t]=pos;c.replay.mask[t]=mask;
                c.replay.hit[t]=hit;c.replay.act[t]=act;
            }
            for(int i=0;i<64;i++){String hash=in.readUTF();c.replay.probeScores[i]=hash.isEmpty()?null:HashingSU1.sha(hash);}
            c.cursor=cursor;c.done=finished==1;
            if(c.done)c.nextGate=c.end;
            loaded=true;return c;
        }finally{if(!loaded)c.close();}
    }
    @Override public void close(){atoms.close();cache.clear();}
}
