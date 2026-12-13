package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/** P14. Observe the original draw in Grow.pick without an additional RNG call.
 * A different pick is a change in sampling, not proof of better predictions. */
final class AtomSamplingR24 {
    static final String KEY="atomPicksR24";
    static final int LIMIT=20;
    static final class Source {
        final String run,dataset,operator,states;
        final long revision;
        final Map<String,Double> weights;
        Source(String run,String dataset,String operator,long revision,Map<Integer,String> raw){
            this.run=run;this.dataset=dataset;this.operator=operator;this.revision=revision;
            Map<String,String> by=new TreeMap<>();
            for(Map.Entry<Integer,String> row:raw.entrySet())by.put(row.getKey().toString(),row.getValue());
            states=StatsR27.sha256(JsonR27.write(by));weights=Collections.unmodifiableMap(AtomScoreR27.leafWeights(raw));
        }
    }
    // A publication can change between the in-memory refresh and step two.
    // Load the active publication only for this step and pin both queries
    // to its run id. A different dataset contributes no sampling prior.
    static Source load(SQLiteDatabase db,String dataset){
        String run=AtomPublicationStoreR31.activeRun(db,"SCORES");
        if(run==null)return null;
        Source source=stored(db,run,dataset);
        if(source==null||!AtomPublicationStoreR31.OPERATOR.equals(source.operator))return null;
        try{ResearchInputPinR30R1.require(db,dataset,source.revision);}
        catch(ResearchStoreR30R1.StaleResearch corrected){return null;}
        return run.equals(AtomPublicationStoreR31.activeRun(db,"SCORES"))?source:null;
    }
    static Source stored(SQLiteDatabase db,String run,String dataset){
        Map<Integer,String> states=new LinkedHashMap<>();
        long revision=-1;String operator=null;
        try(Cursor c=db.rawQuery("SELECT s.atom_index,s.state,r.source_revision,r.operator_version,s.entry_index "+
                "FROM r31_atom_result_run r JOIN r31_atom_score_stage s ON r.run_id=s.run_id AND r.dataset_hash=s.dataset_hash "+
                "WHERE r.run_id=? AND r.kind='SCORES' AND r.state='PUBLISHED' AND r.dataset_hash=? ORDER BY s.entry_index LIMIT 166",
                new String[]{run,dataset})){
            int[] eligible=com.ethk3.novaonepro.AtomReplayR27.eligible();
            while(c.moveToNext()){
                int i=states.size();
                if(i>=eligible.length||c.getLong(4)!=i||c.getLong(0)!=eligible[i])return null;
                String state=c.getString(1);
                if(!AtomScoreR27.USEFUL.equals(state)&&!AtomScoreR27.HARMFUL.equals(state)
                        &&!AtomScoreR27.NEUTRAL.equals(state)&&!AtomScoreR27.MASKED_MISSING.equals(state))return null;
                states.put(c.getInt(0),state);revision=c.getLong(2);operator=c.getString(3);
            }
            if(states.size()!=eligible.length||states.size()!=165||operator==null||revision<0)return null;
        }
        return new Source(run,dataset,operator,revision,states);
    }

    final Source source;
    final List<Map<String,Object>> examples=new ArrayList<>();
    int sampled,changed,begin,ordinal;
    String family;
    AtomSamplingR24(Source source){this.source=source;}
    void begin(String f,int index){family=f;ordinal=index;begin=examples.size();}
    static int select(String[] kinds,Map<String,Double> weights,double u){
        double total=0;
        for(String k:kinds)total+=weights.getOrDefault(k,1d);
        double cursor=u*total;
        for(int i=0;i<kinds.length;i++)if((cursor-=weights.getOrDefault(kinds[i],1d))<=0)return i;
        return kinds.length-1;
    }
    void draw(String[] kinds,double u,int picked){
        if(family==null)return;
        sampled++;
        int normal=select(kinds,Collections.emptyMap(),u);
        if(kinds[picked].equals(kinds[normal]))return;
        changed++;
        if(examples.size()>=LIMIT)return;
        Map<String,Object> example=new LinkedHashMap<>();
        example.put("origin",family);example.put("slot",ordinal);example.put("draw",sampled);
        example.put("pool",new ArrayList<>(Arrays.asList(kinds)));example.put("uniform",Double.toHexString(u));
        example.put("equal",normal);example.put("selected",picked);
        examples.add(example);
    }
    void finish(PolicySpecR27 spec){
        for(int i=begin;i<examples.size();i++)examples.get(i).put("submitted",spec==null?null:spec.policyHash());
        family=null;
    }
    void save(Map<String,Object> stats,int generation,String build){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("run",source.run);m.put("dataset",source.dataset);m.put("revision",source.revision);
        m.put("operator",source.operator);m.put("states",source.states);
        m.put("generation",generation);m.put("build",build);
        m.put("sampled",sampled);m.put("changed",changed);m.put("examples",examples);
        m.put("scope","ALLOCATED_FAMILY_CALLS_ONLY");m.put("digest",StatsR27.sha256(JsonR27.write(m)));
        stats.put(KEY,m);
    }
}
