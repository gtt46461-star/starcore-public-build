package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;
import static com.ethk3.novaonepro.SettlementArchiveR35.*;

/**
 * A CP12 header has no usable issue interval. Discover its members from a
 * verified stream, then re-open the same stream on a targeted repair. The
 * locator is a hint and never authorizes a draw, settlement or prediction.
 */
final class SettlementArchiveRecoveryR35 {
    static final String L="r35_cold_locator",Q="r35_cold_scan",B="r35_cold_read";
    static final String RETRY="r35_cold_retry";
    static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("COLD_INPUT",new String[]{
        "CREATE TABLE "+L+"(archive TEXT NOT NULL,target TEXT NOT NULL,source TEXT NOT NULL,source_id INTEGER NOT NULL,"
                +"generation INTEGER NOT NULL,key_hash TEXT NOT NULL,row_hash TEXT NOT NULL,manifest TEXT NOT NULL,"
                +"terminal INTEGER NOT NULL,PRIMARY KEY(archive,target)) WITHOUT ROWID",
        "CREATE INDEX r35_cold_target ON "+L+"(target,source)",
        "CREATE TABLE "+Q+"(archive TEXT PRIMARY KEY,manifest TEXT NOT NULL,checked INTEGER NOT NULL,retry_at INTEGER NOT NULL,"
                +"failure TEXT NOT NULL) WITHOUT ROWID",
        "CREATE TABLE "+RETRY+"(archive TEXT NOT NULL,target TEXT NOT NULL,retry_at INTEGER NOT NULL,reason TEXT NOT NULL,"
                +"PRIMARY KEY(archive,target)) WITHOUT ROWID",
        "CREATE TABLE "+B+"(archive TEXT NOT NULL,target TEXT NOT NULL,row_hash TEXT NOT NULL,verified INTEGER NOT NULL,"
                +"input TEXT NOT NULL,PRIMARY KEY(archive,target)) WITHOUT ROWID"},
            AdditiveDomainR35.appendOnly(L,"archive=NEW.archive AND target=NEW.target"),
            AdditiveDomainR35.appendOnly(B,"archive=NEW.archive AND target=NEW.target"));
    private static final String TYPES="('"+D+"','"+C+"','"+T+"','"+O+"')";
    private static final String AVAILABLE="a.state IN('VERIFIED','REFERENCED','PRUNED')";
    private static String pending(String key){
        return "(EXISTS(SELECT 1 FROM "+T+" t WHERE t.target_issue="+key+" AND t.status IN('PENDING','RETRY_WAIT','RUNNING'))"
            +" OR EXISTS(SELECT 1 FROM "+O+" o WHERE o.target_issue="+key+" AND o.pre_draw_frozen=1 AND o.settled=0)"
            +" OR EXISTS(SELECT 1 FROM r24_post_retry p WHERE p.target="+key+" AND p.state IN('RUNNING','RETRY')))";
    }
    private static String get(SQLiteDatabase db,String sql,String... args){
        try(Cursor c=db.rawQuery(sql,args)){return c.moveToFirst()?c.getString(0):"";}
    }
    private static boolean exists(SQLiteDatabase db,String sql,String... args){return "1".equals(get(db,sql,args));}
    private static boolean table(SQLiteDatabase db,String name){
        return exists(db,"SELECT 1 FROM main.sqlite_master WHERE name=? AND type='table'",name);
    }

    // Shared with the final expiry compare-and-swap. A previously unexamined
    // page must not disappear before the recovery owner can identify its rows.
    static String expires(String alias){
        return "("+alias+".source_table NOT IN "+TYPES+" OR (EXISTS(SELECT 1 FROM "+Q+" q WHERE q.archive="
                +alias+".archive_id AND q.manifest="+alias+".manifest_hash AND q.failure='') AND NOT EXISTS(SELECT 1 FROM "
                +L+" l WHERE l.archive="+alias+".archive_id AND "+pending("l.target")+")))";
    }
    static boolean protectedPage(SQLiteDatabase db,String source,String id){
        return relevant(source)&&(!table(db,Q)||!exists(db,"SELECT 1 FROM "+A+" a WHERE a.archive_id=? AND "+expires("a"),id));
    }
    static boolean priorTerminal(SQLiteDatabase db,String target){
        return table(db,L)&&exists(db,"SELECT 1 FROM "+L+" WHERE target=? AND terminal=1 LIMIT 1",target);
    }
    private static String awake(){
        return " AND NOT EXISTS(SELECT 1 FROM "+RETRY+" f WHERE f.archive=l.archive AND f.target=l.target AND f.retry_at>?)";
    }
    static String next(SQLiteDatabase db,long now){
        if(!table(db,A)||!table(db,M))return "";
        String at=Long.toString(now);
        // Fill the exact-member index for every actionable page in publication order.
        String page=get(db,"SELECT a.archive_id FROM "+A+" a LEFT JOIN "+Q+" q ON q.archive=a.archive_id WHERE "
                +AVAILABLE+" AND a.source_table IN "+TYPES+" AND (q.archive IS NULL OR q.manifest<>a.manifest_hash"
                +" OR (q.failure<>'' AND q.retry_at<=?)) ORDER BY a.created_at,a.archive_id LIMIT 1",at);
        if(!page.isEmpty())return page;
        return get(db,"SELECT a.archive_id FROM "+A+" a JOIN "+L+" l ON l.archive=a.archive_id JOIN "+Q
                +" q ON q.archive=l.archive WHERE "+AVAILABLE+" AND q.retry_at<=? AND q.failure='' AND "+pending("l.target")
                +" AND ((l.source='"+D+"' AND NOT EXISTS(SELECT 1 FROM "+DrawDependencyInputCP12.SOURCE+" WHERE issue=l.target))"
                +" OR (l.source='"+C+"' AND NOT EXISTS(SELECT 1 FROM "+C+" WHERE target_issue=l.target)"
                +" AND EXISTS(SELECT 1 FROM "+DrawDependencyInputCP12.SOURCE+" WHERE issue=l.target)))"
                +awake()+" ORDER BY q.checked,l.target LIMIT 1",at,at);
    }
    static void failure(SQLiteDatabase db,String id,long now,String reason){
        DOMAIN.require(db);
        String version=get(db,"SELECT manifest_hash FROM "+A+" WHERE archive_id=?",id);
        if(!version.isEmpty())db.execSQL("INSERT OR REPLACE INTO "+Q+" VALUES(?,?,?,?,?)",
                new Object[]{id,version,now,now+60000L,reason});
    }
    private static void need(boolean value,String code)throws IOException{
        if(!value)throw new IOException("R35_COLD_"+code);
    }
    static void recheck(SQLiteDatabase db,SettlementArchiveR35 page)throws IOException{
        DOMAIN.require(db);
        Meta old=page.meta,live=new Meta(db,old.id);
        need(old.table.equals(live.table)&&old.manifest.equals(live.manifest)&&old.hash.equals(live.hash)
                &&old.summaryHash.equals(live.summaryHash)&&old.count==live.count&&old.schema.equals(live.schema),"PAGE_CHANGED");
        var members=live.members(db);
        for(int i=0;i<members.size();i++){
            var a=members.get(i);var b=page.rows.get(i).index;
            need(a.rowId==b.rowId&&a.generation==b.generation&&a.rowHash.equals(b.rowHash)
                    &&a.keyHash.equals(b.keyHash)&&Arrays.equals(a.key(),b.key()),"ROW_CHANGED");
        }
    }
    private static boolean terminal(Row row)throws IOException{
        if(O.equals(row.table))return row.integer("settled")==1;
        if(!T.equals(row.table))return false;
        return Arrays.asList("COMPLETED","NO_PREDRAW_CANONICAL_TERMINAL","INVALID_DRAW_TERMINAL","FAILED_TERMINAL")
                .contains(row.text("status"));
    }
    static final class Rejected extends IOException{
        final String target;
        Rejected(String target,IOException e){super(e.getMessage(),e);this.target=target;}
    }
    static void defer(SQLiteDatabase db,String id,Rejected error,long now){
        DOMAIN.require(db);
        db.execSQL("INSERT OR REPLACE INTO "+RETRY+" VALUES(?,?,?,?)",
                new Object[]{id,error.target,now+60000L,error.getMessage()});
    }
    static int apply(SQLiteDatabase db,SettlementArchiveR35 page,long now)throws IOException{
        recheck(db,page);
        String id=page.meta.id;
        boolean known=exists(db,"SELECT 1 FROM "+L+" WHERE archive=? LIMIT 1",id);
        if(!known){
            for(Row row:page.rows){
                var i=row.index;
                db.execSQL("INSERT INTO "+L+" VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{id,row.target,row.table,
                        i.rowId,i.generation,i.keyHash,i.rowHash,page.meta.manifest,terminal(row)?1:0});
            }
        }
        db.execSQL("INSERT OR REPLACE INTO "+Q+" VALUES(?,?,?,0,'')",new Object[]{id,page.meta.manifest,now});
        if(!known||!(D.equals(page.meta.table)||C.equals(page.meta.table)))return 0;
        int count=0;
        Set<String> required=new HashSet<>();
        try(Cursor c=db.rawQuery("SELECT l.target FROM "+L+" l WHERE l.archive=? AND "+pending("l.target")
                        +awake(),new String[]{id,Long.toString(now)})){
            while(c.moveToNext())required.add(c.getString(0));
        }
        for(Row row:page.rows){
            if(count>=4)break;
            if(!required.contains(row.target))continue;
            boolean has=exists(db,"SELECT 1 FROM "+DrawDependencyInputCP12.SOURCE+" WHERE issue=?",row.target);
            if(D.equals(row.table)?has:!has||exists(db,"SELECT 1 FROM "+C+" WHERE target_issue=?",row.target))continue;
            try{
                need(exists(db,"SELECT 1 FROM "+L+" WHERE archive=? AND target=? AND manifest=? AND row_hash=?",
                        id,row.target,page.meta.manifest,row.index.rowHash),"LOCATOR");
                need(!exists(db,"SELECT 1 FROM "+L+" WHERE target=? AND source=? AND row_hash<>? LIMIT 1",
                        row.target,row.table,row.index.rowHash),"REVISION_CONFLICT");
                String input=D.equals(row.table)?DrawDependencyInputCP12.restoreColdR35(db,row,now):canonical(db,row,now);
                String prior=get(db,"SELECT input FROM "+B+" WHERE archive=? AND target=?",id,row.target);
                if(prior.isEmpty())db.execSQL("INSERT INTO "+B+" VALUES(?,?,?,?,?)",
                        new Object[]{id,row.target,row.index.rowHash,now,input});
                else need(prior.equals(input),"OLD_INPUT_CHANGED");
            }catch(IOException bad){throw new Rejected(row.target,bad);}
            count++;
        }
        return count;
    }

    private static String canonical(SQLiteDatabase db,Row row,long now)throws IOException{
        var original=DrawDependencyInputCP12.originalsR24(db,Collections.singleton(row.target)).get(row.target);
        need(original!=null,"MISSING_DRAW");
        Models.Draw draw=original.draw();
        String hash=row.text("canonical_draw_hash");
        need("CONFIRMED_CANONICAL_DRAW".equals(row.text("status"))&&row.integer("source_count")>0
                &&row.integer("conflict_count")==0&&row.integer("updated_at")>0&&row.integer("updated_at")<=now
                &&Batch2ContractCoreR926.isSha256(row.text("evidence_hash"))&&DrawHashR36.matchesPersisted(hash,1,draw),
                "UNCONFIRMED");
        try(Cursor c=db.rawQuery("SELECT draw_hash FROM "+T+" WHERE target_issue=?",new String[]{row.target})){
            if(c.moveToFirst())need(DrawHashR36.matchesPersisted(c.getString(0),1,draw),"TASK_REVISED");
        }
        try(Cursor c=db.rawQuery("SELECT permutation FROM "+DbHelper.TABLE_R811_DRAW_PROVENANCE+" WHERE parsed_issue=?",
                new String[]{row.target})){
            while(c.moveToNext())need(DrawHashR36.sha256V2(draw).equals(
                    DrawCanonicalizerR811.hashFromPermutation(row.target,c.getString(0))),"LIVE_REVISED");
        }
        db.execSQL("INSERT INTO "+C+"("+String.join(",",CONFIRMED)+") VALUES(?,?,?,?,?,?,?)",row.values());
        SettlementTruthR35 restored=SettlementTruthR35.read(db,row.target);
        need(original.hash.equals(restored.input),"READ_BACK");
        return restored.input;
    }
    static int scan(DbStore store,long deadline)throws IOException{
        if(store==null||RealtimePressureGateR811.hasActiveCriticalWork()||SettlementExecutionGateR819.isActive())return 0;
        SQLiteDatabase db=store.readable();
        String id=next(db,System.currentTimeMillis());
        if(id.isEmpty())return 0;
        File root=store.contextForR26().getFilesDir();
        var writer=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.SETTLEMENT,"R35_SETTLEMENT_COLD_PAGE");
        try(ReportInputsLeaseCP12 lock=ReportInputsLeaseCP12.acquire(root)){
            RetentionRowCodecCP5.CancelCheck stop=()->{
                if(Thread.currentThread().isInterrupted()||RealtimePressureGateR811.hasActiveCriticalWork()
                        ||TimeSourceR811.monoNowMs()>=deadline)throw new InterruptedIOException("R35_COLD_YIELD");
            };
            SettlementArchiveR35 page;
            try{page=SettlementArchiveR35.open(db,root,id,stop);stop.check();}
            catch(InterruptedIOException yield){return 0;}
            catch(IOException error){
                String code=error.getMessage();
                String reason=code!=null&&code.matches("[A-Z_0-9]{1,100}")?code:"R35_COLD_IO";
                store.coordinatorR36().runAtomicWriteOrThrowF01(writer,w->{failure(w,id,System.currentTimeMillis(),reason);return 0;});
                return 0;
            }
            try{
                return store.coordinatorR36().runAtomicWriteOrThrowF01(writer,w->apply(w,page,System.currentTimeMillis()));
            }catch(DatabaseCoordinator.WriteRejectedR31 rejected){
                if(rejected.commitOutcome!=DatabaseCoordinator.CommitOutcome.ROLLED_BACK
                        ||!(rejected.getCause() instanceof IOException))throw rejected;
                IOException problem=(IOException)rejected.getCause();
                return store.coordinatorR36().runAtomicWriteOrThrowF01(writer,w->{
                    long now=System.currentTimeMillis();
                    if(problem instanceof Rejected)defer(w,id,(Rejected)problem,now);
                    else failure(w,id,now,"R35_COLD_PAGE_CHANGED");
                    return 0;
                });
            }
        }
    }
}
