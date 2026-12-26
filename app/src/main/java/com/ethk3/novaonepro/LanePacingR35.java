package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.util.HashSet;
import java.util.Set;

/** One bounded recovery hint per maintenance owner. It can reduce a unit of
 * work, never grant a lease, release a pin, change training data, or ACK work.
 * The input hash and business cursor survive grant generation changes. */
final class LanePacingR35 {
    final int lane;
    final String key,before;
    final long stalled,started;
    long prepared,finished;
    private LanePacingR35(int lane,String key,String before,long stalled){
        this.lane=lane;this.key=key;this.before=before;this.stalled=stalled;
        started=TimeSourceR811.monoNowMs();
    }
    private static String first(SQLiteDatabase db,String sql,String... args){
        try(Cursor c=db.rawQuery(sql,args.length==0?null:args)){
            return !c.moveToFirst()||c.isNull(0)?"":c.getString(0);
        }
    }
    private static String stored(SQLiteDatabase db,String key){
        return first(db,"SELECT state_value FROM app_state WHERE state_key=?",key);
    }
    private static void add(StringBuilder out,String s){out.append('|').append(s.length()).append(':').append(s);}
    private static String witness(SQLiteDatabase db,int lane,String cursor){
        StringBuilder out=new StringBuilder("r35");
        add(out,cursor);
        // Never count the director wheel, a lease, a wake timestamp or a retry
        // as work. Only committed checkpoints affect page size.
        if(lane==13){
            Set<String> present=new HashSet<>();
            try(Cursor c=db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name IN ("
                    +"'research_atom_catalog_import_cp12','research_molecule_import_checkpoint_cp12',"
                    +"'r24_training_applied','r24_scdev_block','research_projection_ack_v2')",null)){
                while(c.moveToNext())present.add(c.getString(0));
            }
            String[][] sources={
                {"research_atom_catalog_import_cp12","asset_sha256||':'||next_row||':'||prefix_sha256"},
                {"research_molecule_import_checkpoint_cp12","source_hash||':'||scan_row||':'||material_row||':'||material_prefix"},
                {"r24_training_applied","task_id||':'||page_key||':'||output_hash"},
                {"r24_scdev_block","task||':'||hi||':'||proof"},
                {"research_projection_ack_v2","consumer||':'||through_issue||':'||result_hash"}};
            for(String[] source:sources){
                if(!present.contains(source[0]))continue;
                String value=first(db,"SELECT "+source[1]+" FROM "+source[0]+" ORDER BY rowid DESC LIMIT 1");
                if(!value.isEmpty()){add(out,source[0]);add(out,value);}
            }
        }else if(lane==7||lane==17){
            String[] keys=lane==7?new String[]{"r932_ablation_current","r932_ablation_module","r932_ablation_cursor"}
                    :new String[]{"r947_evolution_issue","r947_evolution_stage","r947_evolution_completed_through"};
            try(Cursor c=db.rawQuery("SELECT state_key,state_value FROM app_state WHERE state_key IN(?,?,?) ORDER BY state_key",keys)){
                while(c.moveToNext()){add(out,c.getString(0));add(out,String.valueOf(c.getString(1)));}
            }
        }
        return V51ChecksumEngine.sha256(out.toString());
    }
    static LanePacingR35 claim(SQLiteDatabase db,Lease task){
        if(!ResearchTaskQueueR967.MAINTENANCE.equals(task.kind)
                ||first(db,"SELECT name FROM sqlite_master WHERE type='table' AND name='app_state'").isEmpty())return null;
        int lane=Integer.parseInt(task.candidate.substring(5));
        String key="r35_maintenance_"+lane;
        String prior=stored(db,key),before=witness(db,lane,task.cursor);
        long stalled=0;
        if(!prior.isEmpty()){
            String[] parts=prior.split("[|]",-1);
            if(parts.length!=10||!"r35".equals(parts[0]))throw new IllegalStateException("R35_LANE_CORRUPT");
            if(task.id.equals(parts[1])&&task.inputHash.equals(parts[2])&&before.equals(parts[3])){
                long previous=Long.parseLong(parts[4]);
                if(previous<=0||previous>=task.generation)throw new IllegalStateException("R35_LANE_GENERATION");
                stalled=Long.parseLong(parts[5]);
                if(stalled<0||stalled>previous)throw new IllegalStateException("R35_LANE_STALL");
                // Lost receipt or process death cannot turn repeated empty
                // grants into fresh work on an unchanged input.
                stalled+=task.generation-previous-1;
            }
        }
        return new LanePacingR35(lane,key,before,stalled);
    }
    void record(SQLiteDatabase db,Lease task,String cursor){
        String after=witness(db,lane,cursor);
        long empty=before.equals(after)?stalled+1:0;
        long now=TimeSourceR811.monoNowMs();
        String value="r35|"+task.id+"|"+task.inputHash+"|"+after+"|"+task.generation+"|"+empty
                +"|"+prepared+"|"+finished+"|"+Math.max(0L,now-started)+"|"+(empty==0?"CURSOR_CHANGED":"UNCHANGED");
        db.execSQL("INSERT OR REPLACE INTO app_state(state_key,state_value,updated_at) VALUES(?,?,?)",
                new Object[]{key,value,TimeSourceR811.wallNowMs()});
        if(!value.equals(stored(db,key)))throw new IllegalStateException("R35_LANE_PACE_READBACK");
    }
    /** Only split work at the owner's existing rollback-safe page boundary. */
    static int page(long empty,int limit){
        if(limit<1)throw new IllegalArgumentException("R35_PAGE_LIMIT");
        if(empty<2)return limit;
        if(empty>=8)return 1;
        return Math.max(1,limit>>(int)(empty/2));
    }
}
