package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import java.io.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.CardRowsR35.*;
import static com.ethk3.novaonepro.strategyv2.CardTreeR35.*;
import static com.ethk3.novaonepro.strategyv2.CardWindowR35.*;
import static com.ethk3.novaonepro.strategyv2.CardEvidenceR35.*;
import static com.ethk3.novaonepro.strategyv2.CardFieldR35.*;
import static com.ethk3.novaonepro.CardLedgerR35.TRIAL;

/** Self-contained numerical head, training and removal votes, and every
 * outcome for every branch. The frozen field is owned once per epoch.
 * No objects are deserialized from the database. */
final class CardPacketR35 {
    static final String INSERT="INSERT INTO "+TRIAL+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
    static final int MAGIC=0x43503301;
    final Object[] args;
    final String digest;
    CardPacketR35(Trial trial,int index,int slots){
        CardTreeR35 m=trial.model;
        int count=0;for(int moves:trial.tested.acts)count+=moves;
        args=new Object[]{m.trial,"",index,index<slots?"FEEDBACK":"FIXED",trial.execution,m.law.name(),
                m.kernel,m.phenotype,m.operation(),JsonR27.write(Arrays.asList(m.edges)),m.state(),
                trial.reason,m.updates(),count,trial.tested.total,trial.tested.maxMiss,trial.aided()?1:0,
                null,encode(trial)};
        args[17]=digest=seal(args);
    }
    static String seal(Object[] args){
        return hash("HEAD",args[0],Arrays.asList(args).subList(2,17),StatsR27.sha256((byte[])args[18]));
    }
    private static byte[] encode(Trial t){
        ByteArrayOutputStream bytes=new ByteArrayOutputStream(12288);
        try(DataOutputStream out=new DataOutputStream(bytes)){
            out.writeInt(MAGIC);out.writeUTF(t.model.node.name());out.writeLong(t.model.through());
            out.writeUTF(t.before);
            byte[] fitted=t.model.coefficients();
            out.writeInt(fitted.length);out.write(fitted);
            t.actions.write(out);
            for(int v:t.untrained)out.writeShort(v);
            for(int j=0;j<t.dropped.length;j++){
                out.writeUTF(t.model.parents[j].state());
                out.writeUTF(t.remove[j].state());
                byte[] drop=t.remove[j].coefficients();
                out.writeInt(drop.length);out.write(drop);
                for(int v:t.dropped[j])out.writeShort(v);
            }
            t.tested.write(out);t.naive.write(out);t.frozen.write(out);
            for(int j=0;j<t.remove.length;j++){t.predecessor[j].write(out);t.without[j].write(out);}
            if(t.remove.length==2)t.equal.write(out);
        }catch(IOException e){throw new IllegalStateException(e);}
        return bytes.toByteArray();
    }
    static int[] proposals(DataInputStream in)throws IOException{
        int[] row=new int[N];
        for(int i=0;i<N;i++){row[i]=in.readUnsignedShort();require(row[i]>=1&&row[i]<=1200);}
        return row;
    }
    private static void coefficients(DataInputStream in,CardTreeR35 model,String state,long through)throws IOException{
        int length=in.readInt();require(length==model.coefficients().length);
        byte[] bytes=new byte[length];in.readFully(bytes);
        model.load(bytes,state,READOUT,through);
    }
    private static void tape(DataInputStream in,Tape tape,CardWindowR35 window,int start)throws IOException{
        for(int j=0;j<VALIDATE;j++){
            int move=in.readUnsignedShort();int label=in.readByte();
            require(move<=1200);
            tape.add(j,move,in.readDouble(),window.d.draws[start+j]);
            require(tape.labels[j]==label);
        }
    }
    static Object[] frame(Cursor c,int index,String epoch){
        require(c.getColumnCount()==19&&epoch.equals(c.getString(1))&&c.getInt(2)==index
                &&c.getInt(12)==READOUT);
        Object[] args=new Object[19];
        for(int j=0;j<18;j++){
            if(j==2||j>=12&&j<=16)args[j]=c.getInt(j);
            else args[j]=c.getString(j);
        }
        byte[] raw=c.getBlob(18);
        require(raw.length<32768);
        args[18]=raw;
        require(seal(args).equals(args[17]));
        return args;
    }
    static void checkNaive(Tape naive){
        for(int i=0;i<VALIDATE;i++)require(naive.moves[i]==1&&naive.q[i]==.3);
    }
    static final class Recorded {
        final String digest,execution,arm,reason,before,stored;
        final CardTreeR35 model;
        final Actions votes;
        final int[] untrained;
        final int[][] drops;
        final Tape score,naive;
        Recorded(Object[] args,int index,String epoch,CardFieldR35 field,CardFactoryR35.History history,
                 CardWindowR35 window,CardWindowR35.Segment range,int slots){
            require(args[1].equals(epoch)&&(int)args[2]==index);
            byte[] raw=(byte[])args[18];
            digest=(String)args[17];execution=(String)args[4];arm=(String)args[3];reason=(String)args[11];
            require(arm.equals(index<slots?"FEEDBACK":"FIXED"));
            try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(raw))){
                require(in.readInt()==MAGIC);
                Node node=Node.valueOf(in.readUTF());
                long through=in.readLong();
                require(through==window.d.ordinals[range.score-1]);
                before=in.readUTF();
                List<?> names=(List<?>)JsonR27.parse((String)args[9]);
                require(names.size()<=2);
                CardTreeR35[] ancestors=new CardTreeR35[names.size()];
                for(int i=0;i<names.size();i++){
                    ancestors[i]=history.parents.get(names.get(i));
                    require(ancestors[i]!=null&&history.donors.contains(ancestors[i]));
                }
                model=new CardTreeR35((String)args[0],field,Law.valueOf((String)args[5]),node,ancestors);
                require(model.kernel.equals((String)args[6])&&model.phenotype.equals((String)args[7])
                        &&model.operation().equals((String)args[8]));
                stored=(String)args[10];coefficients(in,model,stored,through);
                votes=Actions.read(in);
                untrained=proposals(in);drops=new int[ancestors.length][];
                for(int i=0;i<ancestors.length;i++){
                    require(ancestors[i].state().equals(in.readUTF()));
                    coefficients(in,model.drop(i),in.readUTF(),through);
                    drops[i]=proposals(in);
                }
                require(reason.equals(history.archive.decide(model,votes,untrained,drops,before)));
                score=new Tape();tape(in,score,window,range.score);
                naive=new Tape();tape(in,naive,window,range.score);
                checkNaive(naive);
                boolean aided=score.dominates(naive);
                for(int i=0;i<1+2*ancestors.length+(ancestors.length==2?1:0);i++){
                    Tape other=new Tape();
                    tape(in,other,window,range.score);
                    aided&=score.dominates(other);
                }
                require((aided?1:0)==(int)args[16]);
                require(in.read()==-1&&score.total==(int)args[14]&&score.maxMiss==(int)args[15]
                        &&score.acts[0]+score.acts[1]+score.acts[2]==(int)args[13]);
            }catch(IOException e){throw new IllegalStateException("R35_CARD_DAMAGED_HEAD",e);}
        }
    }
}
