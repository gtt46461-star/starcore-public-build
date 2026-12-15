package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/** Companion full-search trials. Running these after the primary calendar
 * never changes its threshold, endpoint, errors or real permissions. */
final class FactorySpectrumR24 {
    static final String PANEL="r24-factory-tier",CELLS="r24-factory-unit";
    private static final int[] TIERS={34,37,40};
    static Map<String,Object> registration(){
        var all=new LinkedHashMap<String,Object>();
        for(int tier:TIERS)all.put(""+tier,Arrays.asList(FactoryCapabilityExperimentR31.protocolHash(tier),
                FactoryDesignR24.strength(tier),FactoryDesignR24.preflight(tier)));
        return all;
    }
    static String[] units(Map<String,Object> artifact){
        String group=String.valueOf(artifact.get("sourceCommit"))+":"+FactoryDesignR24.VERSION+":";
        return new String[]{group+"input/"+artifact.get("inputSha256"),group+"seed/"+artifact.get("dataSeed"),
                group+"seed/"+artifact.get("searchSeed")};
    }
    static void verifyUnit(SQLiteDatabase db,String id,Map<String,Object> artifact,String encoded){
        verifyLink(db,id,artifact,StatsR27.sha256(encoded));
    }
    static void verifyLink(SQLiteDatabase db,String id,Map<String,Object> artifact,String digest){
        if(!FactoryDesignR24.digest(digest))throw new IllegalArgumentException("R24_FACTORY_UNIT_DIGEST");
        String expected=JsonR27.write(Arrays.asList(id,digest));
        for(String key:units(artifact))
            if(!expected.equals(EvidenceContractStoreR31.read(db,CELLS,key)))
                throw new IllegalArgumentException("R24_FACTORY_UNIT_LINK");
    }
    static void original(SQLiteDatabase db,ResearchWriteQueueR27.Batch b,String id,Map<String,Object> artifact,
                         String encoded,long at){
        if(encoded==null||!FactoryDesignR24.digest(artifact.get("inputSha256")))
            throw new IllegalStateException("R24_FACTORY_INPUT_IDENTITY");
        String seal=StatsR27.sha256(encoded);
        // One key per actual input across all tiers of a source and protocol.
        for(String key:units(artifact)){
            if(EvidenceContractStoreR31.read(db,CELLS,key)!=null)throw new IllegalStateException("R24_FACTORY_REUSED_UNIT");
            EvidenceContractStoreR31.sameBefore(db,b,CELLS,key,null);
            b.add("INSERT INTO r27_chart_cache VALUES(?,?,?,?)",CELLS,key,JsonR27.write(Arrays.asList(id,seal)),at);
        }
        b.guardBefore(write->LineageLedgerR24.number(write,"SELECT 1 FROM r27_chart_cache WHERE panel_id='r31-factory-trial' AND key=?",id)<0?0:-1);
        b.add("INSERT INTO r27_chart_cache VALUES('r31-factory-trial',?,?,?)",id,encoded,at);
    }
    static void advance(SQLiteDatabase db,ResearchWriteQueueR27.Batch batch,
                        EvidenceContractStoreR31.Registration registration,long now){
        for(int tier:TIERS){
            String id=registration.factoryKey()+":TIER:"+tier;
            String prior=EvidenceContractStoreR31.read(db,PANEL,id);
            if(prior!=null){
                var status=EvidenceContractStoreR31.map(prior);
                EvidenceContractStoreR31.requireRecordHash(status);
                if(!registration.binding.equals(status.get("binding"))||
                        !FactoryCapabilityExperimentR31.protocolHash(tier).equals(status.get("protocolHash")))
                    throw new IllegalArgumentException("R24_SPECTRUM_SCOPE");
                if(Boolean.TRUE.equals(status.get("complete")))continue;
            }
            String old=FactoryCapabilityStoreR31.read(db,id);
            if((prior==null)!=(old==null))throw new IllegalStateException("R24_SPECTRUM_ORIGINAL");
            if(prior!=null&&!StatsR27.sha256(old).equals(EvidenceContractStoreR31.map(prior).get("checkpointHash")))
                throw new IllegalStateException("R24_SPECTRUM_CHECKPOINT");
            try(var state=old==null?new FactoryCapabilityExperimentR31(registration.source,tier):
                    FactoryCapabilityExperimentR31.restore(FactoryFramesR24.open(db,batch,id,old,true))){
                if(!registration.source.equals(state.source())||state.tier()!=tier||state.complete())
                    throw new IllegalStateException("R24_FACTORY_TIER_IDENTITY");
                state.step();
                var row=state.pendingArtifact();
                if(row!=null){
                    String key=id+":SIGNAL:"+row.get("seed");
                    String encoded=FactoryFramesR24.original(batch,key,JsonR27.write(row),now);
                    original(db,batch,key,row,encoded,now);
                    Q08CompanionR24.stage(db,batch,registration,tier,row,encoded,now);
                }
                String next=FactoryFramesR24.checkpoint(batch,id,state.storeSnapshot(),now);
                batch.guardBefore(write->Objects.equals(old,FactoryCapabilityStoreR31.read(write,id))?0:-1);
                batch.add("INSERT OR REPLACE INTO r27_chart_cache VALUES('r31-factory',?,?,?)",id,next,now);
                var summary=state.summary();
                var doc=header(registration,tier,summary,state.complete(),next);
                EvidenceContractStoreR31.sameBefore(db,batch,PANEL,id,prior);
                batch.add("INSERT OR REPLACE INTO r27_chart_cache VALUES(?,?,?,?)",PANEL,id,JsonR27.write(doc),now);
                return;
            }
        }
    }
    static Map<String,Object> header(EvidenceContractStoreR31.Registration registration,int tier,
                                     Map<String,Object> summary,boolean complete,String next){
        Map<String,Object> doc=new LinkedHashMap<>();
        for(String name:new String[]{"protocolHash","sourceCommit","designSensitivity","completedTrials","failedTrials",
                "detectionStages","distinctRandomizationUnits","status","realPermission","naturalQuality"})doc.put(name,summary.get(name));
        doc.put("tier",tier);doc.put("complete",complete);doc.put("binding",registration.binding);
        doc.put("checkpointHash",StatsR27.sha256(next));doc.put("recordSha256",EvidenceContractStoreR31.recordHash(doc));
        return doc;
    }
    private FactorySpectrumR24(){}
}
