package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;

/** Addresses of candidate-specific observations, written with the original.
 * Do not filter by performance. A missing, withdrawn or damaged latest
 * eligible record stops that selection. A later observation by a different
 * parent does not supersede this candidate. */
final class ActionScopeR24 {
    static final String KEY="candidateDomainR24",TABLE="r24_candidate_domain";
    static final String DDL="CREATE TABLE IF NOT EXISTS "+TABLE+"("+
        "run_id TEXT PRIMARY KEY,view_id TEXT NOT NULL,dataset TEXT NOT NULL,revision INTEGER NOT NULL,"+
        "source_commit TEXT NOT NULL,abi TEXT NOT NULL,first_parent TEXT NOT NULL,second_parent TEXT NOT NULL,"+
        "position INTEGER NOT NULL CHECK(position BETWEEN 1 AND 10),available_at INTEGER NOT NULL,frame_hash TEXT NOT NULL)";
    static final String INDEX="CREATE INDEX IF NOT EXISTS r24_domain_by_candidate ON "+TABLE+
        "(dataset,revision,source_commit,abi,view_id,first_parent,second_parent,available_at DESC)";
    // Preserve the original 1..10 CHECK and every historical address.
    // Dynamic evidence is only admitted under its own declared domain.
    static final String FIELD="r24_field_domain";
    static final String FIELD_DDL=DDL.replace(TABLE,FIELD).replace("position BETWEEN 1 AND 10",
            "position=0 AND view_id IN ('R08','R12','R13')");
    static final String FIELD_INDEX=INDEX.replace(TABLE,FIELD).replace("r24_domain_by_candidate","r24_field_by_candidate");
    // Additive migration. Do not rewrite the existing FIELD check or move
    // any of the fixed-site R07 records during an in-place upgrade.
    static final String MOLECULE="r24_molecule_domain";
    static final String MOLECULE_DDL=DDL.replace(TABLE,MOLECULE).replace("position BETWEEN 1 AND 10",
            "position=0 AND view_id='R07' AND second_parent<>'' AND first_parent<>second_parent");
    static final String MOLECULE_INDEX=INDEX.replace(TABLE,MOLECULE).replace("r24_domain_by_candidate","r24_molecule_by_candidate");
    static final List<String> VIEWS=Arrays.asList("R05","R07","R12","R13","R08");
    static void attach(Map<String,Object> f,List<PolicySpecR27> participants){
        String view=String.valueOf(f.get("viewId"));
        if(participants.isEmpty()||!VIEWS.contains(view))return;
        PolicySpecR27 a=participants.get(0);
        PolicySpecR27 b=("R12".equals(view)||"R07".equals(view)||"R08".equals(view))&&participants.size()==2?participants.get(1):null;
        if(b!=null&&(a.position!=b.position||a.policyHash().equals(b.policyHash())))return;
        if(participants.size()>2)return;
        if(a.position==0&&(!BoardMatrixR24.accepts("OBSERVATORY:"+view,a)||
                b!=null&&!BoardMatrixR24.accepts("OBSERVATORY:"+view,b)))return;
        f.put(KEY,Arrays.asList(a.policyHash(),b==null?"":b.policyHash(),a.position));
    }
    static void append(ResearchWriteQueueR27.Batch b,Map<String,Object> f,long revision,long now){
        Object value=f.get(KEY);if(!(value instanceof List))return;
        List<?> parts=(List<?>)value;
        if(parts.size()!=3)throw new IllegalArgumentException("FRAME_SCOPE");
        boolean board=MatrixContractR24.number(parts.get(2))==0;
        boolean joint=board&&"R07".equals(f.get("viewId"));
        if(joint&&("".equals(parts.get(1))||parts.get(0).equals(parts.get(1))))throw new IllegalArgumentException("BOARD_MOLECULE_ADDRESS");
        if(board&&!joint&&!Arrays.asList("R08","R12","R13").contains(f.get("viewId")))
            throw new IllegalArgumentException("BOARD_FRAME_VIEW");
        b.add("INSERT OR IGNORE INTO "+(joint?MOLECULE:board?FIELD:TABLE)+" VALUES(?,?,?,?,?,?,?,?,?,?,?)",f.get("runId"),f.get("viewId"),f.get("datasetHash"),
                revision,BuildConfig.SOURCE_COMMIT_R26,FrozenConfirmationR30.currentSemantics(),parts.get(0),parts.get(1),parts.get(2),
                now,f.get("originalMachineFrameSha256"));
    }

    static List<PolicySpecR27> candidates(EvolutionLoopR27 loop){
        List<PolicySpecR27> members=new ArrayList<>();if(loop.champion!=null)members.add(loop.champion);
        members.addAll(loop.archive.members());return members;
    }
    private static final class Observation {
        final String run,a,b,hash;final long when;final int position;
        Observation(Cursor row){
            run=row.getString(0);a=row.getString(1);b=row.getString(2);position=row.getInt(3);when=row.getLong(4);hash=row.getString(5);
        }
    }
    final Map<String,String> rejected=new LinkedHashMap<>();
    final Map<String,Observation> chosen=new LinkedHashMap<>();
    final Map<String,Object> audit=new LinkedHashMap<>();
    final Map<String,Integer> addresses=new LinkedHashMap<>();
    final long asOf;
    final boolean scoped;
    ActionScopeR24(SQLiteDatabase db,ReplayDatasetR27 d,long revision,List<PolicySpecR27> parents,long cutoff){
        asOf=cutoff;scoped=parents!=null;
        if(!scoped)return;
        for(PolicySpecR27 p:parents){
            if(p!=null&&BoardMatrixR24.legal(p))addresses.put(p.policyHash(),p.position);
            if(addresses.size()>=128)break;
        }
        if(addresses.isEmpty())return;
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{TABLE})){
            if(!c.moveToFirst()){
                for(String view:VIEWS)rejected.put(view,"CANDIDATE_DOMAIN_SCHEMA_PENDING");
                return;
            }
        }
        String slots=String.join(",",Collections.nCopies(addresses.size(),"?"));
        boolean hasField=false,hasMolecule=false;
        if(addresses.containsValue(0))try(Cursor c=db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name IN (?,?)",new String[]{FIELD,MOLECULE})){
            while(c.moveToNext()){
                hasField|=FIELD.equals(c.getString(0));
                hasMolecule|=MOLECULE.equals(c.getString(0));
            }
        }
        // Restrict both sides by the same candidate and time fences.
        // Drop no history and never rank on the measured outcome.
        String source=hasField?"(SELECT rowid AS seq,* FROM "+TABLE+
                " UNION ALL SELECT rowid AS seq,* FROM "+FIELD+")":TABLE;
        String sql="SELECT run_id,first_parent,second_parent,position,available_at,frame_hash FROM "+source+
             " WHERE dataset=? AND revision=? AND source_commit=? AND abi=? AND view_id=? AND first_parent IN ("+slots+")"+
             " AND (second_parent='' OR second_parent IN ("+slots+")) AND available_at<=?"+
             " ORDER BY available_at DESC,"+(hasField?"seq DESC,run_id DESC":"rowid DESC")+" LIMIT 1";
        for(String view:VIEWS){
            List<String> args=new ArrayList<>(Arrays.asList(d.datasetHash,Long.toString(revision),
                    BuildConfig.SOURCE_COMMIT_R26,FrozenConfirmationR30.currentSemantics(),view));
            args.addAll(addresses.keySet());args.addAll(addresses.keySet());args.add(Long.toString(cutoff));
            String lookup=sql;
            if("R07".equals(view)&&hasMolecule){
                if(!hasField)throw new IllegalStateException("R24_INCOMPLETE_MOLECULE_SCHEMA");
                lookup=sql.replace("FROM "+FIELD+")","FROM "+MOLECULE+")");
            }
            // Match the fixed TRAIN pair by address, never by its score.
            if("R08".equals(view)&&chosen.containsKey("R12")){
                Observation dev=chosen.get("R12");
                lookup=sql.replace(" ORDER BY"," AND ((first_parent=? AND second_parent=?) OR "+
                        "(first_parent=? AND second_parent=?)) ORDER BY");
                args.addAll(Arrays.asList(dev.a,dev.b,dev.b,dev.a));
            }
            try(Cursor c=db.rawQuery(lookup,args.toArray(new String[0]))){
                if(!c.moveToFirst()){
                    String future=lookup.replace("available_at<=?","available_at>?").replace("available_at DESC","available_at ASC");
                    try(Cursor later=db.rawQuery(future,args.toArray(new String[0]))){
                        rejected.put(view,later.moveToFirst()?"NOT_YET_VISIBLE":"NO_MATCHING_PARENT");
                    }
                    continue;
                }
                Observation o=new Observation(c);chosen.put(view,o);
                String reason="MISSING_RUN";
                try(Cursor proof=db.rawQuery("SELECT r.status,EXISTS(SELECT 1 FROM r30r1_research_measure m WHERE m.run_id=r.run_id AND m.kind='INPUT_INVALIDATION'),"+
                        "EXISTS(SELECT 1 FROM r30r1_research_measure m WHERE m.run_id=r.run_id AND m.measure_key=?) FROM r30r1_analysis_run r WHERE r.run_id=?",
                        new String[]{view,o.run})){
                    if(proof.moveToFirst())reason=proof.getInt(1)!=0||!"COMMITTED".equals(proof.getString(0))?"REVOKED":
                            proof.getInt(2)==0?"MISSING_MEASURE":"OUTSIDE_CURRENT_SOURCE";
                }
                rejected.put(view,o.run+":"+reason);
                audit.put(view,Arrays.asList(o.run,o.a,o.b,o.position,o.when,asOf,"VISIBLE_MATCHING_PARENTS_DESC"));
            }
        }
    }
    String selection(List<String> args,String legacy){
        if(!scoped)return legacy;
        StringBuilder query=new StringBuilder("CASE m.measure_key ");
        for(String view:VIEWS){
            query.append(" WHEN ? THEN ?");args.add(view);args.add(chosen.containsKey(view)?chosen.get(view).run:"");
        }
        return query.append(" ELSE (").append(legacy).append(") END").toString();
    }
    void require(String view,String run,String hash,long when,Map<?,?> frame){
        if(when>asOf||when<0)throw new IllegalArgumentException("FUTURE_FRAME");
        if(!scoped||!VIEWS.contains(view))return;
        Observation o=chosen.get(view);
        if(o==null||!run.equals(o.run)||!hash.equals(o.hash)||when!=o.when||
                !Objects.equals(addresses.get(o.a),o.position)||(!o.b.isEmpty()&&!Objects.equals(addresses.get(o.b),o.position))||
                !JsonR27.write(Arrays.asList(o.a,o.b,o.position)).equals(JsonR27.write(frame.get(KEY))))
            throw new IllegalArgumentException("CANDIDATE_SCOPE_CHANGED");
        if(!Boolean.TRUE.equals(frame.get("usableResearchProduct")))throw new IllegalArgumentException("NEWEST_CANDIDATE_UNAVAILABLE");
        if("R05".equals(view)){
            if(!(frame.get("points") instanceof List))throw new IllegalArgumentException("R05_NO_PROPOSAL");
            for(Object row:(List<?>)frame.get("points"))if(!(row instanceof Map)||!o.a.equals(((Map<?,?>)row).get("parentHash")))
                throw new IllegalArgumentException("R05_CANDIDATE_MISMATCH");
        }
    }
}
