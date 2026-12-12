package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.r952.WindowClockR24.*;

/** Bounded read-only index for development admission. Never carries labels or
 * predictions. Stored digest comparisons are a screening step only. The
 * original CP12 loader still authenticates and hashes every ordered draw. */
final class WindowIndexR24 {
    static final int CLEAN=1,AUTHORITY=2,COMPLETE=4;
    private static final Map<SQLiteDatabase,WindowIndexR24> HOT=new WeakHashMap<>();
    private WindowClockR24 version;
    private long first,last;
    private final byte[] flags=new byte[5000];
    private final long[] opens=new long[5000];
    private final boolean rolling;
    private final Streak authority=new Streak(),settled=new Streak();
    private WindowIndexR24(boolean rolling){this.rolling=rolling;}
    int reads;
    int mask(long at){return at>=first&&at<=last?flags[slot(at)]:0;}
    long open(long at){return at>=first&&at<=last?opens[slot(at)]:0;}
    private static int slot(long n){return (int)Math.floorMod(n,5000L);}
    static String issue(long n){return n<1?"BEFORE_CALENDAR":TargetIssueResolver.fromSequenceOrdinalSU1(n);}
    // One immutable caller snapshot. Serialize only the read-side cache, never a writer.
    static WindowIndexR24 snapshot(SQLiteDatabase db,WindowClockR24 clock,long lo,long hi,boolean rolling){
        if(db.inTransaction()||hi<1||hi<lo||hi-lo>=5000)throw new IllegalArgumentException("R24_WINDOW_BOUNDS");
        lo=Math.max(1,lo);
        WindowIndexR24 index;
        synchronized(HOT){index=rolling?null:HOT.remove(db);}
        // An index checked out by another reader cannot be mutated underneath it.
        if(index==null)index=new WindowIndexR24(rolling);
        index.reads=0;
        if(!index.advance(db,clock,lo,hi)){
            index=new WindowIndexR24(rolling);
            index.first=lo;index.last=hi;
            index.load(db,lo,hi);
        }
        index.version=clock;
        return index;
    }
    void release(SQLiteDatabase db){
        if(!rolling)synchronized(HOT){HOT.put(db,this);}
    }
    int longest(boolean requireCompletion){return (requireCompletion?settled:authority).best();}
    private boolean advance(SQLiteDatabase db,WindowClockR24 next,long lo,long hi){
        if(rolling||version==null||lo<first||hi<last||lo>last+1||next.token<version.token
                ||next.token-version.token>SIZE)return false;
        Set<Long> refresh=new TreeSet<>();
        if(next.token!=version.token){
            long seen=version.token;
            boolean raw=false,canonical=false;
            try(Cursor c=db.rawQuery("SELECT token,item,issue FROM "+RING+" WHERE token>? ORDER BY token",
                    new String[]{Long.toString(seen)})){
                while(c.moveToNext()){
                    if(c.getLong(0)!=++seen)return false;
                    String item=c.getString(1);
                    if(PRE.equals(item))continue; // precise program references are always read separately
                    String key=c.getString(2);
                    if(!TargetIssueResolver.isValid(key))return false;
                    raw|="draws".equals(item);canonical|=AUTH.equals(item);
                    long at=TargetIssueResolver.sequenceOrdinalSU1(key);
                    if(at>=lo&&at<=last)refresh.add(at);
                }
            }
            if(seen!=next.token||(!raw&&version.generation!=next.generation)
                    ||(!canonical&&!raw&&version.canonical!=next.canonical))return false;
        }else if(!version.same(next,true))return false;
        for(long i=first;i<lo;i++)put(i,0,0);
        first=lo;
        for(long i:refresh){put(i,0,0);load(db,i,i);}
        long previous=last;
        last=hi;
        if(hi>previous)load(db,previous+1,hi);
        return true;
    }
    private void load(SQLiteDatabase db,long lo,long hi){
        String source=rolling?DrawDependencyInputCP12.SOURCE:DbHelper.TABLE_DRAWS;
        String sql="SELECT d.issue,d.dirty,d.open_time,c.status,c.canonical_draw_hash,d.draw_hash_v2,"
                +"EXISTS(SELECT 1 FROM "+TASK+" t WHERE t.target_issue=d.issue AND t.status='COMPLETED')"
                +" FROM "+source+" d LEFT JOIN "+AUTH+" c ON c.target_issue=d.issue"
                +" WHERE d.issue>=? AND d.issue<=? ORDER BY d.issue";
        long previous=lo-1;
        try(Cursor c=db.rawQuery(sql,new String[]{issue(lo),issue(hi)})){
            while(c.moveToNext()){
                String key=c.getString(0);
                if(!TargetIssueResolver.isValid(key))throw new DevelopmentProductionCP12.Wait("WAIT_AUTHORITATIVE_DRAW");
                long at=TargetIssueResolver.sequenceOrdinalSU1(key);
                if(at<=previous||at<lo||at>hi)throw new DevelopmentProductionCP12.Wait("WAIT_AUTHORITATIVE_DRAW");
                previous=at;reads++;
                int mask=(c.getInt(1)==0&&!c.isNull(1))?CLEAN:0;
                String sha=c.getString(4),stored=c.getString(5);
                if(mask==CLEAN&&"CONFIRMED_CANONICAL_DRAW".equals(c.getString(3))&&sha!=null&&sha.length()==64
                        &&(sha.equals(stored)||legacy(db,source,key,sha)))mask|=AUTHORITY;
                if(c.getInt(6)==1)mask|=COMPLETE;
                put(at,mask,c.getLong(2));
            }
        }
    }
    // Resolve only older stored identities. No number is used as a selection criterion.
    private static boolean legacy(SQLiteDatabase db,String source,String key,String sha){
        try(Cursor c=db.rawQuery("SELECT open_time,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 FROM "+source+" WHERE issue=?",
                new String[]{key})){
            if(!c.moveToFirst())return false;
            Models.Draw d=new Models.Draw();d.issue=key;d.openTime=c.getLong(0);
            for(int i=0;i<10;i++)d.numbers[i]=c.getInt(i+1);
            return d.isValid()&&(sha.equals(DrawHashR36.sha256(d))||sha.equals(DrawHashR36.sha256V2(d)));
        }
    }
    private void put(long at,int mask,long open){
        int i=slot(at);
        authority.change(at,(flags[i]&3)==3,(mask&3)==3);
        settled.change(at,flags[i]==7,mask==7);
        flags[i]=(byte)mask;opens[i]=open;
    }
    // Disjoint runs, with a multiset of lengths. A single append or correction
    // splits or joins at most two runs, independent of the history length.
    static final class Streak {
        final TreeMap<Long,Long> end=new TreeMap<>();
        final TreeMap<Integer,Integer> sizes=new TreeMap<>();
        int best(){return sizes.isEmpty()?0:sizes.lastKey();}
        void change(long at,boolean before,boolean after){
            if(before==after)return;
            Map.Entry<Long,Long> l=end.floorEntry(at);
            if(!after){
                long a=l.getKey(),b=l.getValue();remove(a);add(a,at-1);add(at+1,b);
            }else{
                long a=at,b=at;
                if(l!=null&&l.getValue()==at-1){a=l.getKey();remove(a);}
                if(end.containsKey(at+1)){b=end.get(at+1);remove(at+1);}
                add(a,b);
            }
        }
        void add(long a,long b){
            if(a>b)return;
            end.put(a,b);int n=(int)(b-a+1);sizes.put(n,sizes.getOrDefault(n,0)+1);
        }
        void remove(long a){
            int n=(int)(end.remove(a)-a+1),k=sizes.get(n);
            if(k==1)sizes.remove(n);else sizes.put(n,k-1);
        }
    }
}
