package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.r952.DevelopmentProductionCP12;
import java.util.*;
import static com.ethk3.novaonepro.ResearchTaskQueueR967.*;

/** A bounded tie-breaker on the original ready predicate, never an owner.
 * The writer sees immutable hints only after releasing the page-cache monitor. */
public final class PreparedTurnsR24 {
    private PreparedTurnsR24(){}
    public static final String SERVICE="r24_prepared_turn";
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+SERVICE+"(turn INTEGER PRIMARY KEY AUTOINCREMENT,"
                +"task TEXT NOT NULL UNIQUE,prefer INTEGER NOT NULL CHECK(prefer IN(0,1)),"
                +"matched INTEGER NOT NULL CHECK(matched IN(0,1)),generation INTEGER NOT NULL,"
                +"previous_turn INTEGER,waited_ms INTEGER NOT NULL,claimed_at INTEGER NOT NULL)");
    }
    public static final class Hint {
        final String task,protocol,input,cursor,action,path;
        final long prior;
        public Hint(String task,String protocol,String input,String cursor,String action,String path,long prior){
            this.task=task;this.protocol=protocol;this.input=input;this.cursor=cursor;
            this.action=action;this.path=path;this.prior=prior;
        }
        boolean matches(Lease l,String store){
            return path.equals(store)&&task.equals(l.id)&&protocol.equals(l.sequence)&&input.equals(l.inputHash)
                    &&cursor.equals(l.cursor)&&action.equals(l.authorityRef)&&l.generation>prior;
        }
    }
    static final class Turn {
        private final List<Hint> hints;
        final boolean prefer;
        private final String path;
        Turn(SQLiteDatabase db){
            if(!db.inTransaction())throw new IllegalStateException("R24_TURN_WRITER");
            path=db.getPath();
            try(Cursor c=db.rawQuery("SELECT prefer FROM "+SERVICE+" ORDER BY turn DESC LIMIT 1",null)){
                prefer=c.moveToFirst()&&c.getInt(0)==0;
            }
            hints=DevelopmentProductionCP12.hintsR24(path);
            if(hints.size()>4)throw new IllegalStateException("R24_TURN_PAGE_CAP");
        }
        String order(List<String> args){
            if(!prefer||hints.isEmpty())return "";
            StringBuilder sql=new StringBuilder("CASE WHEN ");
            int count=0;
            for(Hint h:hints){
                if(!path.equals(h.path))continue;
                if(count++>0)sql.append(" OR ");
                sql.append("(t.task_id=? AND t.stream_seq=? AND t.input_hash=? AND t.cursor=?"
                        +" AND t.authority_ref=? AND t.generation>=CAST(? AS INTEGER))");
                Collections.addAll(args,h.task,h.protocol,h.input,h.cursor,h.action,Long.toString(h.prior));
            }
            return count==0?"":sql.append(" THEN 0 ELSE 1 END,").toString();
        }
        void record(SQLiteDatabase db,Lease l,long now){
            boolean match=false;
            for(Hint hint:hints)if(hint.matches(l,path)){match=true;break;}
            // The last turn persists even if the application restarts. Replacement
            // keeps only the last service for an individual task, never a result.
            db.execSQL("INSERT OR REPLACE INTO "+SERVICE+"(task,prefer,matched,generation,previous_turn,waited_ms,claimed_at)"
                    +" SELECT t.task_id,?,?,?,s.turn,MAX(0,?-COALESCE(s.claimed_at,t.created_at)),?"
                    +" FROM "+TABLE+" t LEFT JOIN "+SERVICE+" s ON t.task_id=s.task"
                    +" WHERE t.task_id=? AND t.status='RUNNING' AND t.generation=?",
                    new Object[]{prefer?1:0,match?1:0,l.generation,now,now,l.id,l.generation});
            try(Cursor c=db.rawQuery("SELECT changes()",null)){
                if(!c.moveToFirst()||c.getInt(0)!=1)throw new IllegalStateException("R24_TURN_STALE");
            }
        }
    }
    public static List<Map<String,Object>> waits(SQLiteDatabase db,long now){
        List<Map<String,Object>> waiting=new ArrayList<>();
        String sql="SELECT t.task_id,t.generation,t.cursor,COALESCE(s.claimed_at,t.created_at),s.turn,"
                +"(SELECT max(turn) FROM "+SERVICE+"),s.prefer,s.matched FROM "+TABLE+" t LEFT JOIN "+SERVICE
                +" s ON t.task_id=s.task WHERE "+readyPredicate()+" ORDER BY COALESCE(s.claimed_at,t.created_at),t.task_id";
        try(Cursor c=db.rawQuery(sql,readyArgsCP4("TRAIN_CANDIDATE",now))){
            while(c.moveToNext()){
                Map<String,Object> item=new LinkedHashMap<>();
                item.put("task",c.getString(0));item.put("generation",c.getLong(1));item.put("cursor",c.getString(2));
                item.put("ageMs",Math.max(0,now-c.getLong(3)));
                item.put("sinceLastClaimTurns",c.isNull(4)?null:c.getLong(5)-c.getLong(4));
                item.put("lastPreparedPreference",c.isNull(6)?null:c.getInt(6));
                item.put("lastHintMatch",c.isNull(7)?null:c.getInt(7));
                waiting.add(item);
            }
        }
        return waiting;
    }
}
