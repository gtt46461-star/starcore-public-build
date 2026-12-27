package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.ReplayLedgerR35;
import java.util.*;
import static com.ethk3.novaonepro.ReplayLedgerR35.*;
import static com.ethk3.novaonepro.strategyv2.GrantR24.*;

/** Enroll after any research-producer rebind. Compare the original child,
 * resource, owner fence and sequence before crediting a completed replay.
 * A replay can complete without a usable budget attribution. */
final class ReplayGrantR35 {
    private ReplayGrantR35(){}
    private static final int PAGE=48;
    private static String placeholders(int n){return String.join(",",Collections.nCopies(n,"?"));}
    private static void changes(SQLiteDatabase db,int n,String operation){
        try(Cursor c=db.rawQuery("SELECT changes()",null)){
            require(c.moveToFirst()&&c.getLong(0)==n,operation);
        }
    }
    static void enroll(ResearchWriteQueueR27.Batch batch,List<String> keys,String dataset,int gen){
        if(keys.isEmpty())return;
        batch.grantRowsR35+=keys.size();
        batch.guardAfter(db->{
            var claim=RuntimeCoordinatorR26.currentClaimR30();
            if(claim==null||claim.executionR24==null||!"r27-evolution".equals(claim.task))return 0;
            ReplayLedgerR35.require(db);
            for(int start=0;start<keys.size();start+=PAGE){
                var inputs=keys.subList(start,Math.min(keys.size(),start+PAGE));
                List<Object> bind=new ArrayList<>(Arrays.asList(dataset,gen));bind.addAll(inputs);
                db.execSQL("INSERT INTO "+ORIGIN+"(child,dataset,generation,grant_id,fence,seq,version,mixed,born) "+
                        "SELECT b.child,b.dataset,b.generation,b.grant_id,b.fence,b.seq,g.version,b.mixed,b.born FROM "+
                        CHILD+" b JOIN "+TABLE+" g ON g.id=b.grant_id JOIN r27_policy p ON p.policy_hash=b.child "+
                        "AND p.birth_generation=b.generation AND p.created_at=b.born AND p.dataset_hash=b.dataset "+
                        "WHERE p.state='BORN' AND b.dataset=? AND b.generation=? AND b.child IN ("+
                        placeholders(inputs.size())+")",bind.toArray());
                changes(db,inputs.size(),"ORIGIN_WRITE");
                for(Row row:load(db,dataset,gen,inputs).values())
                    require(row.linked&&row.empty&&row.saved==null,"ORIGIN_READ");
            }
            return 0;
        });
    }

    private static final class Row{
        final String child,saved;
        final boolean registered,present,mixed,linked,empty;
        final Long train,select,at,stamp;
        final long born,begin,end;
        private static Long number(Cursor c,int i){return c.isNull(i)?null:c.getLong(i);}
        Row(Cursor c){
            child=c.getString(0);registered=!c.isNull(1);present=!c.isNull(2);born=c.getLong(3);
            mixed=c.getInt(4)!=0;linked=c.getInt(5)==1;
            train=number(c,6);select=number(c,7);at=number(c,8);
            empty=train==null&&select==null&&at==null;
            saved=c.getString(9);begin=c.getLong(10);end=c.getLong(11);stamp=number(c,12);
        }
        boolean exact(long a,long b){
            return train!=null&&train==a&&select!=null&&select==b&&at!=null&&at>=born;
        }
        String status(long a,long b,long now){
            if(!registered)return "NO_OWNER";
            if(!present)return "MISSING";
            if(!linked)return "OWNER_CHANGED";
            if(empty&&now>=born)return mixed?"MIXED":"APPLIED";
            if(exact(a,b))return mixed?"MIXED":"REPLAY";
            return "CONFLICT";
        }
        void prior(long a,long b){
            require(begin==a&&end==b,"REPLAY_CALENDAR_CONFLICT");
            if(stamp!=null)require(linked&&exact(a,b)&&stamp.equals(at)&&mixed=="MIXED".equals(saved),
                    "REPLAY_ORIGIN_CONFLICT");
        }
    }
    private static final String SAME="b.grant_id=o.grant_id AND b.fence=o.fence AND b.seq=o.seq "+
            "AND b.mixed=o.mixed AND b.born=o.born AND g.version=o.version";
    private static Map<String,Row> load(SQLiteDatabase db,String dataset,int generation,List<String> wanted){
        List<String> args=new ArrayList<>(Arrays.asList(dataset,Integer.toString(generation)));
        var q=new StringBuilder("WITH wanted(child) AS (VALUES ");
        for(String id:wanted){
            if(args.size()>2)q.append(',');
            args.add(id);q.append("(?").append(args.size()).append(')');
        }
        q.append(") SELECT w.child,o.grant_id,b.grant_id,o.born,o.mixed,(").append(SAME)
                .append(" AND p.policy_hash IS NOT NULL),b.train_through,b.select_through,b.trained,")
                .append("t.result,t.train_through,t.select_through,t.trained FROM wanted w ");
        for(String item:new String[]{ORIGIN+" o",CHILD+" b",FIT+" t"}){
            String k=item.substring(item.length()-1);
            q.append("LEFT JOIN ").append(item).append(" ON ").append(k).append(".child=w.child AND ")
                    .append(k).append(".dataset=?1 AND ").append(k).append(".generation=?2 ");
        }
        q.append("LEFT JOIN ").append(TABLE).append(" g ON g.id=b.grant_id ")
                .append("LEFT JOIN r27_policy p ON p.policy_hash=w.child AND p.dataset_hash=?1 AND p.birth_generation=?2 ")
                .append("AND p.created_at=b.born AND p.state<>'REJECTED'");
        var out=new LinkedHashMap<String,Row>();
        try(Cursor c=db.rawQuery(q.toString(),args.toArray(new String[0]))){
            while(c.moveToNext()){
                Row r=new Row(c);
                require(out.put(r.child,r)==null,"DUPLICATE_BIRTH");
            }
        }
        require(out.size()==wanted.size()&&out.keySet().containsAll(wanted),"BIRTH_SET");
        return out;
    }
    static void trained(ResearchWriteQueueR27.Batch batch,List<String> ids,String dataset,int gen,long train,long select){
        if(ids.isEmpty())return;
        require(train<select,"FIT_CALENDAR");
        batch.grantRowsR35+=ids.size();
        batch.guardAfter(db->{
            ReplayLedgerR35.require(db);
            long now=System.currentTimeMillis();
            for(int i=0;i<ids.size();i+=PAGE)
                update(db,ids.subList(i,Math.min(i+PAGE,ids.size())),dataset,gen,train,select,now);
            return 0;
        });
    }
    private static void update(SQLiteDatabase db,List<String> ids,String dataset,int gen,long a,long b,long now){
        var before=load(db,dataset,gen,ids);
        var expected=new LinkedHashMap<String,String>();
        var write=new ArrayList<String>();
        List<Object> records=new ArrayList<>();
        for(Row r:before.values()){
            if(r.saved!=null){r.prior(a,b);continue;}
            String reason=r.status(a,b,now);
            boolean applied="APPLIED".equals(reason)||"MIXED".equals(reason)&&r.empty;
            if(applied)write.add(r.child);
            Long stamp=applied?Long.valueOf(now):("REPLAY".equals(reason)||"MIXED".equals(reason)?r.at:null);
            Collections.addAll(records,r.child,dataset,gen,a,b,stamp,reason);
            expected.put(r.child,reason);
        }
        if(expected.isEmpty())return;
        if(!write.isEmpty()){
            List<Object> args=new ArrayList<>(Arrays.asList(a,b,now,dataset,gen));args.addAll(write);
            db.execSQL("UPDATE "+CHILD+" SET train_through=?,select_through=?,trained=? "+
                    "WHERE dataset=? AND generation=? AND trained IS NULL AND train_through IS NULL AND select_through IS NULL "+
                    "AND child IN ("+placeholders(write.size())+")",args.toArray());
            changes(db,write.size(),"FIT_WRITE");
        }
        db.execSQL("INSERT INTO "+FIT+"(child,dataset,generation,train_through,select_through,trained,result) VALUES "+
                String.join(",",Collections.nCopies(expected.size(),"(?,?,?,?,?,?,?)")),records.toArray());
        changes(db,expected.size(),"FIT_RECEIPT_WRITE");
        var after=load(db,dataset,gen,ids);
        for(Row r:after.values()){
            var old=before.get(r.child);
            require(Objects.equals(expected.getOrDefault(r.child,old.saved),r.saved),"FIT_READ");
            r.prior(a,b);
            if(write.contains(r.child))require(Objects.equals(r.at,now),"FIT_UPDATED_AT");
            else require(Objects.equals(r.at,old.at)&&Objects.equals(r.train,old.train)&&Objects.equals(r.select,old.select),
                    "FIT_OVERWROTE_ORIGINAL");
        }
    }

    /** A missing or reassigned row must not disappear from the denominator
     * of the original window, or become usable by its replacement. */
    static Set<String> excluded(SQLiteDatabase db,GrantR24 g){
        if(!RankedResultR24.has(db,ORIGIN))return Collections.emptySet();
        var excluded=new HashSet<String>();
        String where=" WHERE b.grant_id=?1 AND (o.grant_id IS NOT NULL OR t.child IS NOT NULL) AND "+
                "(o.grant_id IS NULL OR NOT ("+SAME+") OR (t.child IS NULL AND (b.trained IS NOT NULL OR b.train_through IS NOT NULL "+
                "OR b.select_through IS NOT NULL)) OR (t.child IS NOT NULL AND (t.trained IS NULL OR t.trained IS NOT b.trained "+
                "OR t.train_through IS NOT b.train_through OR t.select_through IS NOT b.select_through)))";
        String join=" ON b.child=o.child AND b.dataset=o.dataset AND b.generation=o.generation ";
        String query="SELECT o.child FROM "+ORIGIN+" o LEFT JOIN "+CHILD+" b"+join+
                "WHERE o.grant_id=?1 AND (b.child IS NULL OR b.grant_id<>o.grant_id) UNION ALL "+
                "SELECT b.child FROM "+CHILD+" b LEFT JOIN "+ORIGIN+" o"+join+
                "JOIN "+TABLE+" g ON g.id=b.grant_id LEFT JOIN "+FIT+" t ON t.child=b.child "+
                "AND t.dataset=b.dataset AND t.generation=b.generation"+where+" LIMIT "+(GrantWindowR24.MAX_BIRTHS+1);
        try(Cursor c=db.rawQuery(query,new String[]{Long.toString(g.id)})){
            while(c.moveToNext())excluded.add(c.getString(0));
        }
        return excluded;
    }
}
