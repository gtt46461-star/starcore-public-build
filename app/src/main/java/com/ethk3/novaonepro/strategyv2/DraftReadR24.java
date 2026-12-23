package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.util.JsonReader;
import android.util.JsonToken;
import java.io.IOException;
import java.io.StringReader;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionPublicationStoreR31.CursorState;

/** Display only. A complete, committed cursor can be read even before the
 * research owner starts. Never restore an evolution loop, train a model,
 * execute a policy, or acquire the database writer from the chart reader. */
public final class DraftReadR24 {
    public static final class Entry {
        public final int slot,position;
        final String idea,strategy;
        public final String state,method,expression,rule,origin,policy;
        Entry(int index,PolicySpecR27 spec,String status){
            slot=index;
            position=BoardProgramR24.root(spec)?0:spec.position;
            state=status;
            policy=spec.policyHash();
            method=FormulaDescriptionR24.training(spec);
            expression=spec.ast.toString();
            rule=TrainingReadR24.Row.rule(spec);
            var family=new FormulaMechanismR24(spec);
            origin=TrainingReadR24.Row.lineage(spec,family);
            idea=family.substantive?family.idea:"";
            strategy=family.substantive?family.strategy:"";
        }
        public String title(){
            return "提案 "+slot+" · "+(position==0?"十位联选":"位置 "+position)+" · "+state;
        }
    }
    public final CandidateBatchR24 batch;
    public final List<Entry> proposals;
    public final int invalid;
    public static final class Structure {
        public final int ideas,strategies,programs,base;
        Structure(List<Entry> entries,boolean onlyBoard){
            Set<String> families=new HashSet<>(),methods=new HashSet<>(),hashes=new HashSet<>();
            int other=0;
            for(var e:entries){
                if(onlyBoard&&e.position!=0)continue;
                if(e.idea.isEmpty()){other++;continue;}
                families.add(e.idea);methods.add(e.strategy);hashes.add(e.policy);
            }
            ideas=families.size();strategies=methods.size();programs=hashes.size();base=other;
        }
        public String text(){
            return "按结构去重 · 思路族 "+ideas+" · 策略族 "+strategies+
                    "\n不同公式标识 "+programs+(base==0?"":" · 另有基础或对照 "+base+" 条");
        }
    }
    public final Structure all,joint;
    private final String cursorHash,manifestHash;

    private DraftReadR24(CursorState c,String manifest,CandidateBatchR24.Count count,
                         ArrayList<Entry> items){
        cursorHash=c.hash();manifestHash=manifest;
        batch=new CandidateBatchR24(count,c.dataset,c.generation,c.step,c.updatedAt);
        proposals=Collections.unmodifiableList(items);
        invalid=batch.candidates-items.size();
        all=new Structure(items,false);joint=new Structure(items,true);
    }

    private static void check(boolean ok){
        if(!ok)throw new IllegalStateException("R24_DRAFT_READBACK");
    }
    // Read bytes with the same digest, chunk-order, ownership and size
    // checks as the research runtime. Parse only after releasing the snapshot.
    public static final class Source {
        private final CursorState cursor;
        private final String manifest,json;
        private final DraftReadR24 prior;
        private Source(CursorState owner,String hash,String text,DraftReadR24 cached){
            cursor=owner;manifest=hash;json=text;prior=cached;
        }
        public DraftReadR24 decode(Runnable poll){
            poll.run();
            if(prior!=null)return prior;
            try(JsonReader reader=new JsonReader(new StringReader(json))){
                return parse(cursor,manifest,reader,poll);
            }catch(IOException malformed){
                throw new IllegalStateException("R24_DRAFT_DOCUMENT",malformed);
            }
        }
    }

    /** Called inside the screen's read-only transaction. No legacy inline or
     * partial publication is offered as an independently verified draft. */
    public static Source read(SQLiteDatabase db,String owner,String dataset,int generation,
                              int step,long at,DraftReadR24 prior,Runnable poll){
        check(step==3||step==4);
        check(at>0&&generation>=0&&owner!=null&&owner.matches("[a-f0-9]{64}"));
        poll.run();
        try(var c=db.rawQuery("SELECT length(CAST(snapshot AS BLOB)) FROM r27_evolution_cursor WHERE loop=?",
                new String[]{RuntimeR27.LOOP})){
            check(c.moveToFirst()&&c.getLong(0)<=4096&&!c.moveToNext());
        }
        CursorState position=CursorState.capture(db,RuntimeR27.LOOP);
        String p=EvolutionPublicationStoreR31.SNAPSHOT_PREFIX;
        check(position.exists&&position.generation==generation&&position.step==step&&dataset.equals(position.dataset)
                &&at==position.updatedAt&&owner.equals(position.hash())&&position.snapshot.startsWith(p));
        String id=position.snapshot.substring(p.length());
        check(id.matches("[0-9a-f]{64}"));
        String hash;
        try(var row=db.rawQuery("SELECT snapshot_hash FROM r31_evolution_publication WHERE publication_id=? "+
                "AND loop=? AND dataset_hash=? AND generation=? AND step=? AND rng_state=? AND state='COMPLETE'",
                new String[]{id,position.loop,dataset,Integer.toString(generation),Integer.toString(step),Long.toString(position.rng)})){
            check(row.moveToFirst());
            hash=row.getString(0);
            check(hash!=null&&hash.matches("[a-f0-9]{64}")&&!row.moveToNext());
        }
        // Only reuse a projection that this same screen already verified for
        // exactly this cursor and immutable manifest. Never persist UI state.
        if(prior!=null&&owner.equals(prior.cursorHash)&&hash.equals(prior.manifestHash))
            return new Source(position,hash,null,prior);
        String text=EvolutionPublicationStoreR31.readChunksR24(db,id,poll);
        check(hash.equals(StatsR27.sha256(text)));
        poll.run();
        return new Source(position,hash,text,null);
    }
    private static long number(JsonReader in)throws IOException{
        check(in.peek()==JsonToken.NUMBER);
        return Long.parseLong(in.nextString());
    }
    private static String string(JsonReader in)throws IOException{
        check(in.peek()==JsonToken.STRING);
        return in.nextString();
    }
    private static String status(String code,long step){
        if(step==3)return "待校验";
        switch(code){
        case "BORN":return "通过校验";
        case "NO_OP":return "行为未变";
        case "REJECTED":return "校验未通过";
        case "DUPLICATE_BEHAVIOR":return "重复";
        case "DEFERRED_CREATION_BUDGET":return "延后评分";
        default:return "未确认";
        }
    }
    private static DraftReadR24 parse(CursorState c,String hash,JsonReader in,Runnable poll)throws IOException{
        var count=new CandidateBatchR24.Count();
        var rows=new ArrayList<Entry>();
        Set<String> fields=new HashSet<>();
        int keys=0;
        in.beginObject();
        while(in.hasNext()){
            poll.run();
            String key=in.nextName();
            check(fields.add(key));
            switch(key){
            case "datasetHash":check(c.dataset.equals(string(in)));keys++;break;
            case "generation":check(c.generation==number(in));keys++;break;
            case "step":check(c.step==number(in));keys++;break;
            case "rng":check(c.rng==number(in));keys++;break;
            case "pending":
                keys++;
                in.beginArray();
                while(in.hasNext()){
                    poll.run();
                    String spec=null,state=null;
                    Set<String> seen=new HashSet<>();
                    in.beginObject();
                    while(in.hasNext()){
                        String name=in.nextName();
                        check(seen.add(name));
                        if("spec".equals(name)){
                            if(in.peek()==JsonToken.NULL)in.nextNull();else spec=string(in);
                        }else if("state".equals(name))state=string(in);
                        else in.skipValue();
                    }
                    in.endObject();
                    check(state!=null&&seen.contains("spec"));
                    PolicySpecR27 policy=spec==null?null:PolicySpecR27.parse(spec);
                    count.add(policy,state);
                    if(policy==null)continue;
                    // A rejected proposal can lack a displayable recipe. It
                    // never receives a fabricated id, method or chart.
                    try{rows.add(new Entry(count.slots,policy,status(state,c.step)));}
                    catch(IllegalArgumentException|IllegalStateException|IndexOutOfBoundsException malformed){
                        if(!"REJECTED".equals(state))throw malformed;
                    }
                }
                in.endArray();break;
            default:in.skipValue();
            }
        }
        in.endObject();
        check(keys==5&&in.peek()==JsonToken.END_DOCUMENT);
        poll.run();
        return new DraftReadR24(c,hash,count,rows);
    }
}
