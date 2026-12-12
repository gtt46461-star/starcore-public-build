package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.FamilyRegistryR26;
import java.util.ArrayList;
import java.util.List;
import static com.ethk3.novaonepro.HistoricalGenomeImportR967.*;

/** Read-only classification of original rows. The old teacher keeps its sealed
 * binding. A row can only become a fresh seed through the R970 validator and
 * the ordinary, budgeted creator. No accuracy or rank is inherited. */
public final class LegacyAgendaR24 {
    private LegacyAgendaR24(){}
    static final String TABLE="r24_program_agenda";
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(record_id TEXT PRIMARY KEY,row_hash TEXT NOT NULL,"
                +"cohort TEXT NOT NULL,mechanism TEXT NOT NULL,old_samples INTEGER NOT NULL,"
                +"state_at INTEGER NOT NULL,trained_through TEXT NOT NULL,earliest_use TEXT NOT NULL,"
                +"verdict TEXT NOT NULL,reason TEXT NOT NULL,first_seen INTEGER NOT NULL,last_turn INTEGER NOT NULL DEFAULT 0,"
                +"last_selected INTEGER,visits INTEGER NOT NULL DEFAULT 0,waiting_count INTEGER,oldest_at INTEGER)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_program_cohort ON "+TABLE+"(cohort,last_turn)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_program_mechanism ON "+TABLE+"(mechanism,last_turn)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_program_archive_binding BEFORE UPDATE OF "
                +"record_id,row_hash,cohort,mechanism,old_samples,state_at,trained_through,earliest_use,verdict,reason"
                +" ON "+TABLE+" BEGIN SELECT RAISE(ABORT,'R24_ARCHIVE_BINDING'); END");
    }
    static boolean visible(String through,long changedAt,String target,long opened){
        return TargetIssueResolver.isValid(target)&&TargetIssueResolver.isValid(through)
                &&through.compareTo(target)<0&&changedAt>0&&changedAt<opened;
    }
    static final class Entry{
        final String id,rowHash,cohort,mechanism,through,earliest,reason;
        final int n;final long stateAt;
        Entry(String id,String rowHash,String raw){
            this.id=id;this.rowHash=rowHash;
            if(!V51ChecksumEngine.sha256(raw).equals(rowHash))throw new IllegalStateException("R24_HISTORY_BYTES");
            String[] f=raw.split("\t",-1);
            if(f.length!=43)throw new IllegalStateException("R24_HISTORY_FIELDS");
            through=f[7];earliest=f[8];
            int count;long changed;
            try{count=Integer.parseInt(f[23]);changed=Long.parseLong(f[22]);}
            catch(NumberFormatException bad){count=-1;changed=0;}
            n=count;stateAt=changed;
            String result="",key="";
            boolean teacher=FamilyRegistryR26.originalProgramR24(f[3]);
            if(LegacyFlowR24.unavailable(f[19])||RetiredProgramsR24.contains(f[3]))result="ORIGINAL_RETIRED_OR_DISPUTED";
            else if(count<0||stateAt<=0||!TargetIssueResolver.isValid(through)||!TargetIssueResolver.isValid(earliest)
                    ||earliest.compareTo(through)<=0)result="INVALID_SOURCE_CLOCK_OR_DENOMINATOR";
            else try{
                AlgorithmGenomeR908 g=AlgorithmGenomeR908.parse(f[2]);
                AlgorithmGenomeVmR908.State state=AlgorithmGenomeVmR908.State.decodeStrict(f[17]);
                LegacyFlowR24 flow=LegacyFlowR24.inspect(g,state);
                if(!g.genomeId.equals(f[0])||!g.structuralHash.equals(f[3])||!state.encode().equals(f[17]))result="SOURCE_ID_DRIFT";
                else if(!flow.researchable())result=flow.disposition;
                // Structural coverage strata only, never independent mechanism counts.
                StringBuilder b=new StringBuilder("R24_LEGACY_COVERAGE|").append(flow.reachableInputs)
                    .append('|').append(flow.feedbackSlots);
                for(int i=0;i<g.scoreProgram.size();i++)if((flow.liveInstructions&(1L<<i))!=0)
                    b.append('|').append(g.scoreProgram.get(i).op.name());
                for(AlgorithmGenomeR908.Insn ins:g.updateProgram)b.append('/').append(ins.op.name());
                key=V51ChecksumEngine.sha256(b.toString());
            }catch(IllegalArgumentException problem){result="INVALID_SOURCE_PROGRAM";}
            mechanism=key;reason=result;
            cohort=teacher?"F23_ORIGINAL":n>0?"LEGACY_WITH_SAMPLES":"LEGACY_NO_SAMPLES";
        }
        void insert(SQLiteDatabase db){
            if(!db.inTransaction())throw new IllegalStateException("R24_AGENDA_TX");
            db.execSQL("INSERT OR IGNORE INTO "+TABLE+"(record_id,row_hash,cohort,mechanism,old_samples,state_at,"
                    +"trained_through,earliest_use,verdict,reason,first_seen) SELECT record_id,row_hash,?,?,?,?,?,?,"
                    +"CASE WHEN verdict='ACCEPT_RESEARCH_SEED' AND ?='' THEN 'PROBE' ELSE 'READ_ONLY' END,"
                    +"CASE WHEN verdict='ACCEPT_RESEARCH_SEED' THEN ? ELSE reason END,created_at FROM "+ARCHIVE+
                    " WHERE record_id=? AND row_hash=?",new Object[]{cohort,mechanism,n,stateAt,through,earliest,reason,reason,id,rowHash});
            try(Cursor c=db.rawQuery("SELECT row_hash FROM "+TABLE+" WHERE record_id=?",new String[]{id})){
                if(!c.moveToFirst()||!rowHash.equals(c.getString(0)))throw new IllegalStateException("R24_AGENDA_SOURCE_CAS");
            }
        }
    }
    static boolean reopen(DbStore store,long deadline){
        List<Entry> page=new ArrayList<>();
        try(Cursor c=store.readable().rawQuery("SELECT a.record_id,a.row_hash,a.raw_tsv FROM "+ARCHIVE+" a"
                +" WHERE a.source_hash=? AND NOT EXISTS(SELECT 1 FROM "+TABLE+" q WHERE q.record_id=a.record_id)"
                +" ORDER BY a.row_number LIMIT "+BATCH,new String[]{SOURCE_SHA})){
            while(c.moveToNext()&&System.nanoTime()<deadline){
                ResearchWorkBudgetR927.checkpoint();
                page.add(new Entry(c.getString(0),c.getString(1),c.getString(2)));
            }
        }
        if(page.isEmpty()||System.nanoTime()>=deadline)return false;
        return Boolean.TRUE.equals(store.coordinatorR36().runAtomicWrite("CP12_HISTORY_ARCHIVE_PAGE",db->{
            for(Entry e:page)e.insert(db);return true;
        },false));
    }
    private static final String READY=" FROM "+ARCHIVE+" a JOIN "+TABLE+" x ON x.record_id=a.record_id AND x.row_hash=a.row_hash"
            +" LEFT JOIN "+USE+" u ON a.record_id=u.record_id WHERE a.source_hash=? AND x.verdict='PROBE'"
            +" AND a.verdict='ACCEPT_RESEARCH_SEED' AND u.record_id IS NULL AND x.state_at<? AND x.earliest_use<=?";
    static List<String[]> candidates(SQLiteDatabase db,String source,String latest,long now){
        List<String[]> rows=new ArrayList<>();
        String horizon=TargetIssueResolver.next(latest).targetIssue;
        if(!TargetIssueResolver.isValid(horizon))return rows;
        try(Cursor c=db.rawQuery("SELECT a.record_id,a.source_hash,a.row_hash,a.raw_tsv,a.seed_spec,a.seed_hash,a.imported_issue"
                +READY+" ORDER BY x.visits,(SELECT max(y.last_turn) FROM "+TABLE+" y WHERE y.cohort=x.cohort),"
                +"(SELECT max(y.last_turn) FROM "+TABLE+" y WHERE y.mechanism=x.mechanism),"
                +"x.last_turn,x.first_seen,a.row_number LIMIT 8",new String[]{source,Long.toString(now),horizon})){
            while(c.moveToNext()){
                String[] row=new String[7];
                for(int i=0;i<row.length;i++)row[i]=c.getString(i);
                rows.add(row);
            }
        }
        return rows;
    }
    static void select(SQLiteDatabase db,String record,String source,String latest,long now){
        if(!db.inTransaction())throw new IllegalStateException("R24_AGENDA_TX");
        long pending,oldest;
        try(Cursor c=db.rawQuery("SELECT count(*),min(x.first_seen)"+READY,
                new String[]{source,Long.toString(now),TargetIssueResolver.next(latest).targetIssue})){
            if(!c.moveToFirst()||c.getLong(0)<1)throw new IllegalStateException("R24_EMPTY_COHORT");
            pending=c.getLong(0);oldest=c.getLong(1);
        }
        db.execSQL("UPDATE "+TABLE+" SET last_turn=(SELECT max(last_turn)+1 FROM "+TABLE+"),last_selected=?,"
                +"visits=visits+1,waiting_count=?,oldest_at=? WHERE record_id=? AND verdict='PROBE'",
                new Object[]{now,pending,oldest,record});
        try(Cursor c=db.rawQuery("SELECT changes()",null)){
            if(!c.moveToFirst()||c.getInt(0)!=1)throw new IllegalStateException("R24_AGENDA_SELECTION_CAS");
        }
    }
    static String status(String reported,int rows){
        if(!reported.isEmpty())return reported+"|inventory_rows="+rows;
        return "WORKER_KEY_MISSING|inventory_rows="+rows+"|inventory="
                +(rows==SOURCE_ROWS?"REGISTERED":rows>0&&rows<SOURCE_ROWS?"PARTIAL":rows==0?"EMPTY":"UNKNOWN");
    }
}
