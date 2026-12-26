package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import java.util.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.REVISION;

/** Durable input references for the existing CP12 IMPORT owner. Neither a
 * training scheduler nor a source of prediction or statistical authority. */
public final class RuleStreamR24 {
    private RuleStreamR24(){}
    static final String INDEX="r24_seed_index", STREAM="r24_rule_stream", WORK="r24_rule_work",
            WHEEL="r24_rule_turn", SOURCE="research_molecule_seed_v2";
    static final int PAGE=128,SEATS=40;
    static final long LEASE_MS=45000L;
    private static final String OWNER=UUID.randomUUID().toString();
    static final String[] RECIPES={"L R SUBTRACT","L R MULTIPLY","L R ADD","L R MAXIMUM L ABS_DIFFERENCE"};
    static void require(boolean condition,String problem){if(!condition)throw new IllegalStateException(problem);}
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+INDEX+"(entry INTEGER PRIMARY KEY,position INTEGER NOT NULL,"
                +"ordinal INTEGER NOT NULL,seed_hash TEXT NOT NULL UNIQUE,source_hash TEXT NOT NULL,revision TEXT NOT NULL,"
                +"UNIQUE(position,ordinal),CHECK(position BETWEEN 1 AND 10 AND ordinal>0 AND entry>0))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+STREAM+"(rule TEXT NOT NULL,program TEXT NOT NULL,position INTEGER NOT NULL,"
                +"cursor INTEGER NOT NULL DEFAULT 0,turn INTEGER NOT NULL DEFAULT 0,created INTEGER NOT NULL,"
                +"PRIMARY KEY(rule,position),CHECK(cursor>=0 AND position BETWEEN 1 AND 10))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+WORK+"(work_id TEXT PRIMARY KEY,rule TEXT NOT NULL,position INTEGER NOT NULL,"
                +"pair_no INTEGER NOT NULL,left_entry INTEGER NOT NULL,right_entry INTEGER NOT NULL,queued_at INTEGER NOT NULL,"
                +"state TEXT NOT NULL,available INTEGER NOT NULL DEFAULT 0,generation INTEGER NOT NULL DEFAULT 0,"
                +"owner TEXT,boot TEXT,until_mono INTEGER,until_wall INTEGER,observer TEXT,observed INTEGER,"
                +"started INTEGER,updated INTEGER NOT NULL,reason TEXT,source_issue TEXT,action_id TEXT UNIQUE,"
                +"ast_hash TEXT,ast TEXT,task_id TEXT,UNIQUE(rule,position,pair_no),CHECK(left_entry<>right_entry))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_rule_ready ON "+WORK+"(state,available,updated)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_rule_ast ON "+WORK+"(ast_hash)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+WHEEL+"(singleton INTEGER PRIMARY KEY CHECK(singleton=1),"
                +"pulse INTEGER NOT NULL,revision INTEGER NOT NULL,dispatch INTEGER NOT NULL)");
        db.execSQL("INSERT OR IGNORE INTO "+WHEEL+" VALUES(1,0,0,0)");
        for(String table:new String[]{INDEX,STREAM,WORK}){
            String fixed=table.equals(INDEX)?"":table.equals(STREAM)?" OF rule,program,position,created":
                " OF work_id,rule,position,pair_no,left_entry,right_entry,queued_at";
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_stable BEFORE UPDATE"+fixed+" ON "+table+
                    " BEGIN SELECT RAISE(ABORT,'R24_STREAM_IDENTITY'); END");
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_no_delete BEFORE DELETE ON "+table+
                    " BEGIN SELECT RAISE(ABORT,'R24_STREAM_KEEP'); END");
        }
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_rule_bound BEFORE UPDATE OF ast,ast_hash,source_issue,action_id ON "
                +WORK+" WHEN OLD.action_id IS NOT NULL BEGIN SELECT RAISE(ABORT,'R24_RULE_BOUND'); END");
        RuleSearchR24.install(db);
    }
    /** Keep lane 13 eligible beyond the finite foundation cursor. Never use
     * existence of a delayed work item as evidence of runnable work. */
    public static boolean afterFoundation(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN(?,?,?,?)",
                new String[]{WHEEL,WORK,SOURCE,ResearchTaskQueueR967.TABLE})){
            if(!c.moveToFirst()||c.getInt(0)!=4)return false;
        }
        if(!ResearchDirectorR952.trainingQueueHasCapacityR65(db))return false;
        return ready(db,ModernSeedFactoryCP12.TOTAL,System.currentTimeMillis(),
                TimeSourceR811.monoNowMs(),IssueTimelineWriterR30.bootId())
                || RuleSearchR24.canExpand(db,System.currentTimeMillis());
    }
    static boolean ready(SQLiteDatabase db,int verified,long wall,long mono,String boot){
        if(verified<=0)return false;
        if(number(db,"SELECT coalesce(max(entry),0) FROM "+INDEX)<verified
                ||number(db,"SELECT revision FROM "+WHEEL+" WHERE singleton=1")<RECIPES.length)return true;
        int active=0;
        try(Cursor c=db.rawQuery("SELECT boot,until_mono,observer,coalesce(observed,-1) FROM "+WORK+
                " WHERE state='BUILDING' LIMIT "+SEATS,null)){
            while(c.moveToNext()){
                if(!"HELD".equals(LeaseClockR24.decision(c.getString(0),boot,c.getLong(1),
                        c.getString(2),c.getLong(3),mono,LEASE_MS)))return true;
                active++;
            }
        }
        if(active>=SEATS)return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+WORK+" WHERE state IN('WAIT','QUEUED') AND available<=? LIMIT 1",
                new String[]{""+wall})){if(c.moveToFirst())return true;}
        if(number(db,"SELECT count(*) FROM "+WORK+" WHERE state IN('WAIT','BUILDING','QUEUED')")>=2*SEATS)return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+STREAM+" s WHERE cursor<(SELECT coalesce(max(ordinal),0)"
                +"*(coalesce(max(ordinal),0)-1) FROM "+INDEX+" i WHERE i.position=s.position) LIMIT 1",null)){
            return c.moveToFirst();
        }
    }
    static long number(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){require(c.moveToFirst(),"R24_RULE_SCAN");return c.getLong(0);}
    }
    /** Copy pointers, never unbounded graph bodies. The anti-join also finds a
     * late arrival whose content hash sorts before every already visited key. */
    static int appendPage(SQLiteDatabase db,int verifiedLimit,long deadline){
        require(db.inTransaction(),"R24_RULE_TX");
        long after=number(db,"SELECT coalesce(max(entry),0) FROM "+INDEX);
        int limit=(int)Math.min(PAGE,verifiedLimit-after);if(limit<=0)return 0;
        long[] ends=new long[11];
        for(int i=1;i<=10;i++)ends[i]=number(db,"SELECT coalesce(max(ordinal),0) FROM "+INDEX+" WHERE position="+i);
        List<Object[]> rows=new ArrayList<>();
        boolean bound=SeedBindingR35.catalog(db);
        if(bound){
            ModernSeedFactoryCP12.Checkpoint cp=ModernSeedFactoryCP12.readCheckpoint(db);
            require(cp!=null&&cp.scan.fullyVerified()&&cp.baseRow==verifiedLimit&&cp.material.row==verifiedLimit
                    &&SeedBindingR35.current(db,cp),"R35_RULE_PREFIX_MOVED");
        }
        String sql="SELECT s.position,s.seed_hash,s.source_hash FROM "+SOURCE+" s"
                +(bound?SeedBindingR35.JOIN:"")+" WHERE s.state='VALIDATED'"
                +" AND s.compiler_revision=? AND NOT EXISTS(SELECT 1 FROM "+INDEX+" i WHERE i.seed_hash=s.seed_hash)"
                +(bound?" ORDER BY l.seq LIMIT ?":" ORDER BY s.seed_hash LIMIT ?");
        try(Cursor c=db.rawQuery(sql,new String[]{REVISION,Integer.toString(limit)})){
            while(c.moveToNext()&&System.nanoTime()<deadline){
                int p=c.getInt(0);String h=c.getString(1),source=c.getString(2);
                require(p>0&&p<=10&&h.matches("[0-9a-f]{64}")&&source.matches("[0-9a-f]{64}"),"R24_RULE_INPUT");
                rows.add(new Object[]{after+rows.size()+1,p,++ends[p],h,source,REVISION});
            }
        }
        for(int at=0;at<rows.size();at+=64){
            StringBuilder statement=new StringBuilder("INSERT INTO "+INDEX+" VALUES");
            ArrayList<Object> values=new ArrayList<>();
            for(int i=at;i<Math.min(at+64,rows.size());i++){
                if(i>at)statement.append(',');
                statement.append("(?,?,?,?,?,?)");Collections.addAll(values,rows.get(i));
            }
            db.execSQL(statement.toString(),values.toArray());
        }
        return rows.size();
    }
    static void appendRule(SQLiteDatabase db,RuleProgramR24 program,long now){
        require(db.inTransaction(),"R24_RULE_TX");
        for(int position=1;position<=10;position++)
            db.execSQL("INSERT OR IGNORE INTO "+STREAM+"(rule,program,position,created) VALUES(?,?,?,?)",
                    new Object[]{program.id,program.program,position,now});
    }
    /** Visit the least recently served nonempty stream. The pair number is
     * committed together with the work. No modulo or page offset is persisted. */
    static String enqueue(SQLiteDatabase db,long now) {
        require(db.inTransaction(),"R24_RULE_TX");
        String pick="SELECT s.rule,s.program,s.position,s.cursor FROM "+STREAM+" s JOIN "
                +"(SELECT position,max(ordinal) AS n FROM "+INDEX+" GROUP BY position) z ON z.position=s.position "
                +" WHERE s.cursor<z.n*(z.n-1) ORDER BY s.turn,s.position,s.created,s.rule LIMIT 1";
        String rule,recipe;long cursor;int pos;
        try(Cursor c=db.rawQuery(pick,null)){
            if(!c.moveToFirst())return null;
            rule=c.getString(0);recipe=c.getString(1);pos=c.getInt(2);cursor=c.getLong(3);
        }
        RuleProgramR24 program=new RuleProgramR24(recipe);
        require(rule.equals(program.id),"R24_RULE_CHANGED");
        int[] pair=RuleProgramR24.pair(cursor);
        long next=cursor+1;
        if(program.symmetric){
            // The reversed half-block is a proven alias of exactly these
            // operands. Skip it without iterating over the entire half-block.
            require(pair[0]>pair[1],"R24_EXPECT_LOWER_TRIANGLE");
            if(pair[1]==pair[0]-1)next+=pair[1];
        }
        long left=entry(db,pos,pair[0]),right=entry(db,pos,pair[1]);
        String work=V51ChecksumEngine.sha256("R24_PAIR_V1|"+rule+'|'+pos+'|'+left+'|'+right);
        db.execSQL("INSERT INTO "+WORK+"(work_id,rule,position,pair_no,left_entry,right_entry,queued_at,state,updated)"
                +" VALUES(?,?,?,?,?,?,?,'QUEUED',?)",new Object[]{work,rule,pos,cursor,left,right,now,now});
        db.execSQL("UPDATE "+WHEEL+" SET dispatch=dispatch+1 WHERE singleton=1");
        db.execSQL("UPDATE "+STREAM+" SET cursor=?,turn=(SELECT dispatch FROM "+WHEEL+")"
                +" WHERE rule=? AND position=? AND cursor=?",new Object[]{next,rule,pos,cursor});
        require(number(db,"SELECT changes()")==1,"R24_RULE_CURSOR_CAS");
        return work;
    }
    private static long entry(SQLiteDatabase db,int position,int ordinal){
        try(Cursor c=db.rawQuery("SELECT entry FROM "+INDEX+" WHERE position=? AND ordinal=?",
                new String[]{""+position,""+ordinal})){
            require(c.moveToFirst(),"R24_RULE_MISSING_LINK");return c.getLong(0);
        }
    }
    static final class Ticket {
        final String work,rule,program,action,selection,ast,astHash,boot;
        final long generation,left,right,until;
        final int position;
        Ticket(Cursor c,long mono){
            work=c.getString(0);program=c.getString(1);position=c.getInt(2);left=c.getLong(3);right=c.getLong(4);
            generation=c.getLong(5)+1;action=c.getString(6);selection=c.getString(7);ast=c.getString(8);astHash=c.getString(9);
            boot=IssueTimelineWriterR30.bootId();until=mono+LEASE_MS;
            rule=c.getString(10);
            require(new RuleProgramR24(program).id.equals(rule),"R24_RULE_TICKET_DRIFT");
        }
    }
    static Ticket claim(SQLiteDatabase db,long wall,long mono){
        require(db.inTransaction(),"R24_RULE_TX");
        String boot=IssueTimelineWriterR30.bootId();
        List<String[]> leases=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT work_id,generation,boot,until_mono,observer,coalesce(observed,-1) FROM "
                +WORK+" WHERE state='BUILDING' LIMIT "+SEATS,null)){
            while(c.moveToNext())leases.add(new String[]{c.getString(0),c.getString(1),c.getString(2),
                    c.getString(3),c.getString(4),c.getString(5)});
        }
        int active=leases.size();
        for(String[] row:leases){
            String status=LeaseClockR24.decision(row[2],boot,Long.parseLong(row[3]),row[4],Long.parseLong(row[5]),mono,LEASE_MS);
            if("HELD".equals(status))continue;
            if("OBSERVE".equals(status)){
                db.execSQL("UPDATE "+WORK+" SET observer=?,observed=? WHERE work_id=? AND generation=?",
                        new Object[]{boot,mono,row[0],row[1]});continue;
            }
            db.execSQL("UPDATE "+WORK+" SET state='QUEUED',owner=NULL,reason=?,available=0 WHERE work_id=? AND generation=?",
                    new Object[]{status,row[0],row[1]});active--;
        }
        if(active>=SEATS)return null;
        Ticket t;
        try(Cursor c=db.rawQuery("SELECT w.work_id,s.program,w.position,w.left_entry,w.right_entry,w.generation,"
                +"w.action_id,w.source_issue,w.ast,w.ast_hash,s.rule FROM "+WORK+" w JOIN "+STREAM+
                " s ON s.rule=w.rule AND s.position=w.position WHERE w.state IN('QUEUED','WAIT') AND w.available<=?"
                +" ORDER BY w.updated,w.queued_at,w.work_id LIMIT 1",new String[]{""+wall})){
            if(!c.moveToFirst())return null;t=new Ticket(c,mono);
        }
        db.execSQL("UPDATE "+WORK+" SET state='BUILDING',owner=?,generation=?,boot=?,until_mono=?,until_wall=?,"
                +"observer=NULL,observed=NULL,started=coalesce(started,?),updated=? WHERE work_id=? AND generation=?",
                new Object[]{OWNER,t.generation,boot,t.until,wall+LEASE_MS,wall,wall,t.work,t.generation-1});
        require(number(db,"SELECT changes()")==1,"R24_RULE_CLAIM_CAS");return t;
    }
    static boolean owns(SQLiteDatabase db,Ticket t,long mono){
        if(t==null||!db.inTransaction()||mono>=t.until||!IssueTimelineWriterR30.bootId().equals(t.boot))return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+WORK+" WHERE work_id=? AND generation=? AND owner=?"
                +" AND boot=? AND until_mono=? AND state='BUILDING'",
                new String[]{t.work,""+t.generation,OWNER,t.boot,""+t.until})){
            return c.moveToFirst();
        }
    }
    static void release(SQLiteDatabase db,Ticket t,String state,String reason,String task,long now,long delay){
        require(owns(db,t,TimeSourceR811.monoNowMs()),"R24_RULE_STALE_TICKET");
        db.execSQL("UPDATE "+WORK+" SET state=?,available=?,updated=?,owner=NULL,reason=?,task_id=? WHERE work_id=? AND generation=?",
                new Object[]{state,now+delay,now,reason,task,t.work,t.generation});
        require(number(db,"SELECT changes()")==1,"R24_RULE_RELEASE_CAS");
    }
}
