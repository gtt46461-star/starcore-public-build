package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.CardLedgerR35;
import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CardInputs35.*;
import static com.ethk3.novaonepro.strategyv2.CardTreeR35.*;
import static com.ethk3.novaonepro.strategyv2.CardFieldR35.*;
import static com.ethk3.novaonepro.strategyv2.CardWindowR35.*;

/** Separate process. No trace file is opened. Read the dispatch recipe
 * and checkpoint bytes, independently refit, check every parameter,
 * recompute every vote including rejected clones and repeat each deletion.
 * Uses the production math but no writer, packet decoder or vote encoder. */
public final class CardReader35 {
    private final List<int[]> accepted=new ArrayList<>();
    private final Set<String> expressions=new HashSet<>(),kernels=new HashSet<>();
    private final List<Object> rows=new ArrayList<>();
    private final Map<String,CardTreeR35> bank=new HashMap<>();
    private final CardFieldR35 zero=new CardFieldR35();
    private static final class Run {
        final CardTreeR35 fitted,raw;
        final List<CardTreeR35> drops=new ArrayList<>();
        final int[] actions=new int[N],proposal=new int[N],untrained=new int[N];
        final int[][] without;
        final String start,expected;
        final byte[] weights;
        String execution;
        Run(CardFieldR35 field,CardFieldR35 cold,String attempt,Law law,Node node,CardTreeR35[] parents,
            String expected,byte[] weights){
            fitted=new CardTreeR35(attempt,field,law,node,parents);
            raw=new CardTreeR35(attempt,cold,law,node,parents);
            start=raw.state();this.expected=expected;this.weights=weights;
            without=new int[parents.length][N];
            for(int i=0;i<parents.length;i++){
                List<CardTreeR35> kept=new ArrayList<>(Arrays.asList(parents));
                kept.remove(i);
                drops.add(new CardTreeR35(hash("READER_REMOVED",attempt,i),field,law,node,
                        kept.toArray(new CardTreeR35[0])));
            }
        }
        void train(Input x,int[] label,String plan){
            Vote vote=fitted.update(x,label);
            if(execution==null)execution=hash("FIRST_STEP",plan,fitted.trial,fitted.phenotype,x.x.target,
                    start,vote.proposal,vote.action,fitted.state());
            for(CardTreeR35 d:drops)d.update(x,label);
        }
        void done(){
            fitted.seal();for(var d:drops)d.seal();
            assertEquals(READOUT,fitted.updates());
            assertArrayEquals(weights,fitted.coefficients());assertEquals(expected,fitted.state());
        }
        void read(Input x,int i){
            int signed=encode(fitted.distribution(x));
            proposal[i]=Math.abs(signed);actions[i]=Math.max(0,signed);
            untrained[i]=Math.abs(encode(raw.distribution(x)));
            for(int k=0;k<drops.size();k++)without[k][i]=Math.abs(encode(drops.get(k).distribution(x)));
        }
        Map<String,Object> output(){
            var r=new TreeMap<String,Object>();
            r.put("trial",fitted.trial);r.put("execution",execution);r.put("phenotype",fitted.phenotype);
            r.put("mechanism",fitted.law.name());r.put("kernel",fitted.kernel);r.put("op",fitted.operation());
            r.put("parents",Arrays.asList(fitted.edges));r.put("actions",actions);r.put("proposal",proposal);
            r.put("untrained",untrained);r.put("before",start);r.put("state",fitted.state());
            r.put("updates",fitted.updates());
            List<Object> removed=new ArrayList<>();
            for(int j=0;j<drops.size();j++){
                Map<String,Object> item=new TreeMap<>();
                item.put("parent",fitted.edges[j]);item.put("state",fitted.parents[j].state());
                item.put("without",without[j]);removed.add(item);
            }
            r.put("drops",removed);
            return r;
        }
    }
    // Positive = act. Negative = full alternate proposal under abstention.
    static int encode(double[] q){
        double best=-1,gap=0;int chosen=0;
        for(int p=0;p<10;p++){
            int[] order=new int[10];
            for(int d=0;d<10;d++){
                int k=d;
                while(k>0&&q[10*p+d]>q[10*p+order[k-1]]){order[k]=order[k-1];k--;}
                order[k]=d;
            }
            int[] a=Arrays.copyOf(order,3);Arrays.sort(a);
            double total=q[p*10+a[0]]+q[p*10+a[1]]+q[p*10+a[2]];
            if(total<=best)continue;
            best=total;gap=q[p*10+order[2]]-q[p*10+order[3]];
            int rank=1;
            for(int i=0;i<a[0];i++)rank+=(9-i)*(8-i)/2;
            for(int j=a[0]+1;j<a[1];j++)rank+=9-j;
            rank+=a[2]-a[1]-1;
            chosen=120*p+rank;
        }
        return best>.3000000001&&gap>1e-10?chosen:-chosen;
    }
    private boolean retain(Run x){
        if(!expressions.add(x.fitted.phenotype))return false;
        int nonempty=0;
        for(int v:x.actions)if(v!=0)nonempty++;
        if(nonempty==0)return false;
        for(int[] old:accepted){
            int common=0,union=0;
            for(int i=0;i<N;i++){
                boolean same=old[i]!=0&&old[i]==x.actions[i];
                if(same)common++;
                if(x.actions[i]!=0)union++;
                if(!same&&old[i]!=0)union++;
            }
            if(20*common>=19*union)return false;
        }
        accepted.add(x.actions);
        return true;
    }
    private List<Run> dispatch(SQLiteDatabase db,Cursor h,CardFieldR35 field,int g)throws Exception{
        int slots=h.getInt(16);
        Map<?,?> detail=(Map<?,?>)JsonR27.parse(h.getString(18));
        List<?> weight=(List<?>)detail.get("read");
        int total=0;for(Object v:weight)total+=((Number)v).intValue();
        long seed=Long.parseLong(hash("DRAW",h.getString(6),h.getLong(9),g).substring(0,15),16);
        String episode=hash(CardFactoryR35.ABI,COMMIT,h.getString(6),g,slots,h.getLong(9),h.getString(12),h.getString(1));
        assertEquals(episode,h.getString(11));
        List<Run> runs=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT dispatch,arm,trial,mechanism,parents,trained,substr(raw,1,256) FROM "
                +CardLedgerR35.TRIAL+" WHERE epoch=? ORDER BY dispatch",new String[]{h.getString(0)})){
            while(c.moveToNext()){
                int index=runs.size(),s=index%slots;
                assertEquals(index,c.getInt(0));
                String arm=index>=slots?"FIXED":"FEEDBACK";
                assertEquals(arm,c.getString(1));
                String key=index>=slots?new CardFactoryR35.Plan().key:h.getString(12);
                String trial=hash("ATTEMPT",episode,arm,key,s);
                assertEquals(trial,c.getString(2));
                int base=Math.floorMod((int)(seed>>>32)+s,LAWS.length);
                int number=base;
                if(index<slots/4){
                    int sum=0;number=-1;
                    do{sum+=((Number)weight.get(++number)).intValue();}
                    while(2*sum*LAWS.length<=(2*base+1)*total);
                }
                Law law=LAWS[number];assertEquals(law.name(),c.getString(3));
                var parentIds=(List<?>)JsonR27.parse(c.getString(4));
                CardTreeR35[] parents=new CardTreeR35[parentIds.size()];
                for(int i=0;i<parents.length;i++){parents[i]=bank.get(parentIds.get(i));assertNotNull(parents[i]);}
                var in=new DataInputStream(new ByteArrayInputStream(c.getBlob(6)));
                assertEquals(0x43503301,in.readInt());
                Node node=NODES[(s/LAWS.length+g-1)%NODES.length];assertEquals(node.name(),in.readUTF());
                in.readLong();in.readUTF();int len=in.readInt();assertTrue(len>0&&len<=72);
                byte[] raw=new byte[len];in.readFully(raw);
                runs.add(new Run(field,zero,trial,law,node,parents,c.getString(5),raw));
            }
        }
        assertEquals(2*slots,runs.size());
        return runs;
    }
    @Test public void reconstruct()throws Exception{
        var result=base("reader");
        var data=load("history.bin");var w=first(data,SplitR27.of(data,null));
        assertEquals(w.probe,result.get("probe"));
        int count=0,attempts=0;
        try(var db=SQLiteDatabase.openOrCreateDatabase(DIR.resolve("controlled.db").toFile(),null);
            var c=db.rawQuery("SELECT * FROM "+CardLedgerR35.EPOCH+" ORDER BY round",null)){
            String expected=new CardFactoryR35.Plan().key;
            while(c.moveToNext()){
                int g=++count;
                assertEquals(COMMIT,c.getString(4));assertEquals(g,c.getInt(3));assertEquals(w.probe,c.getString(6));
                assertEquals(expected,c.getString(12));expected=c.getString(13);
                var period=w.next(w.base+(g-1)*WIDTH);
                assertEquals(period.first,c.getLong(9));assertEquals(period.last,c.getLong(10));
                assertEquals(period.prefix,c.getString(7));
                var model=new CardFieldR35();
                for(int t=period.fit;t<period.head;t++)model.train(period.at(t),data.draws[t]);
                assertArrayEquals(c.getBlob(19),model.checkpoint());
                var runs=dispatch(db,c,model,g);
                for(int t=period.head;t<period.score;t++){
                    var input=new Input(period.at(t));
                    for(int i=0;i<runs.size();i++)runs.get(i).train(input,data.draws[t],
                            i<c.getInt(16)?c.getString(12):new CardFactoryR35.Plan().key);
                }
                for(Run r:runs)r.done();
                assertEquals(c.getString(14),runs.get(0).execution);
                if(g==4)break;
                for(int i=0;i<N;i++){
                    Input x=new Input(w.probe(i));
                    for(Run r:runs)r.read(x,i);
                }
                for(Run r:runs){
                    attempts++;
                    if(!retain(r))continue;
                    bank.put(r.fitted.trial,r.fitted);kernels.add(r.fitted.kernel);rows.add(r.output());
                }
                System.out.println("SYNTHETIC_REPLAY generation="+g+" cumulative="+attempts+" representatives="+rows.size());
            }
        }
        assertEquals(4,count);
        result.put("scope","INDEPENDENT_REPLAY_29");result.put("rows",rows);
        result.put("kernels",CardChallenges35.run(kernels));
        write("replay.json",result);
    }
}
