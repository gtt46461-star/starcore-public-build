package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.*;
import java.util.*;
import java.util.function.LongSupplier;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The source of a predraw row is its first immutable canonical binding, not a
 * lookup of the last request for that issue. Read after the draw transaction
 * has returned. readAt is an upper bound on commit time, never a backdate.
 */
final class VisibleHistoryR35 {
    private static final int MAGIC=0x35354801;
    private static final int[] WINDOWS={3,5,10,20,24,30,50,64,100,120,200,300,500,1000,2000,3400,5000};
    private static final String EVENT=RuntimeEventLedgerR926.TABLE_EVENT;
    private static final String LOOKUP=
        "SELECT d._id,d.issue,d.open_time,d.fetch_time,d.first_seen_at,d.source_line,d.dirty,"
        +"d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10,d.draw_hash_v2,d.draw_hash_version,"
        +"c.status,c.canonical_draw_hash,c.conflict_count,"
        +"e.seq,e.attempt_id,e.epoch_id,e.created_at,e.payload_text,e.payload_hash,"
        +"f.http_code,f.endpoint,f.source_line,f.status,f.payload_hash,f.response_hash,"
        +"f.request_at,f.received_at,f.received_mono_ms,f.received_boot_id "
        +"FROM main.draws d LEFT JOIN main."+DbHelper.TABLE_R811_DRAW_CANONICAL+" c ON c.target_issue=d.issue "
        +"LEFT JOIN main."+EVENT+" e ON e.seq=(SELECT x.seq FROM main."+EVENT+" x "
        +"WHERE x.game_code=? AND x.target_issue=d.issue AND x.event_type='FETCH_CANONICAL_BINDING_R82' "
        +"AND x.stage='DRAW_COMMIT_LINKED' ORDER BY x.seq LIMIT 1) "
        +"LEFT JOIN main."+SchemaRevisionR925.TABLE_FETCH_LEDGER+" f ON f.request_id=e.attempt_id "
        +"WHERE d.issue<=? ORDER BY d.issue DESC LIMIT ?";

    private static final class Rejected extends IllegalStateException {
        Rejected(String reason){super(reason);}
    }
    private static void need(boolean ok,String code){if(!ok)throw new Rejected(code);}
    private static boolean hash(String s){
        if(s==null||s.length()!=64)return false;
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(!((c>='0'&&c<='9')||(c>='a'&&c<='f')))return false;
        }
        return true;
    }
    private static String sha(String s){return V51ChecksumEngine.sha256(s);}
    private static String str(Cursor c,int i){return c.isNull(i)?"":c.getString(i);}
    private static byte[] digest(String s){
        need(hash(s),"R35_HASH_ENCODING");
        byte[] b=new byte[32];
        for(int i=0;i<32;i++)b[i]=(byte)(Character.digit(s.charAt(2*i),16)*16+Character.digit(s.charAt(2*i+1),16));
        return b;
    }
    private static final class Row {
        final Models.Draw value;
        final long first,seq,started,received,mono,validated;
        final byte[] source;
        Row(Models.Draw value,long first,long seq,long started,long received,long mono,long validated,byte[] source){
            this.value=value;this.first=first;this.seq=seq;this.started=started;this.received=received;
            this.mono=mono;this.validated=validated;this.source=source;
        }
        void validate(long planned,long cutoff){
            need(LiveWindowR35.supports(value,planned,cutoff),"R35_HISTORY_CLOCK_OR_SOURCE");
            need(seq>0&&started>0&&received>=Math.max(started,Math.max(planned,value.openTime))&&mono>0
                    &&first>=received&&first<=value.fetchTime&&value.fetchTime<=validated&&validated<cutoff,
                    "R35_HISTORY_VISIBILITY");
        }
        void write(DataOutputStream out)throws IOException{
            Models.Draw d=value;
            out.writeLong(d.id);out.writeLong(d.openTime);out.writeLong(d.fetchTime);out.writeLong(first);
            out.writeByte(AppConfig.API_LINE_PRIMARY.equals(d.sourceLine)?1:2);
            for(int v:d.numbers)out.writeByte(v);
            out.writeLong(seq);out.writeLong(started);out.writeLong(received);out.writeLong(mono);out.writeLong(validated);
            out.write(source);
        }
        static Row decode(DataInputStream in,String issue)throws IOException{
            Models.Draw d=new Models.Draw();d.issue=issue;
            d.id=in.readLong();d.openTime=in.readLong();d.fetchTime=in.readLong();long first=in.readLong();
            int line=in.readUnsignedByte();need(line==1||line==2,"R35_SOURCE_LINE");
            d.sourceLine=line==1?AppConfig.API_LINE_PRIMARY:AppConfig.API_LINE_BACKUP;
            for(int i=0;i<10;i++)d.numbers[i]=in.readUnsignedByte();
            Row r=new Row(d,first,in.readLong(),in.readLong(),in.readLong(),in.readLong(),in.readLong(),new byte[32]);
            in.readFully(r.source);
            return r;
        }
        boolean same(Row r){
            return value.id==r.value.id&&value.issue.equals(r.value.issue)&&value.openTime==r.value.openTime
                &&value.fetchTime==r.value.fetchTime&&value.sourceLine.equals(r.value.sourceLine)
                &&Arrays.equals(value.numbers,r.value.numbers)&&first==r.first&&seq==r.seq&&started==r.started
                &&received==r.received&&mono==r.mono&&validated==r.validated&&Arrays.equals(source,r.source);
        }
    }

    // A Cursor can silently turn 4294967297, 1.5 or "1" into 1. The
    // comparison must bind the stored values, including on a prefix hit.
    private static long integer(Cursor c,int column){
        need(c.getType(column)==Cursor.FIELD_TYPE_INTEGER,"R35_HISTORY_INTEGER");
        return c.getLong(column);
    }
    private static int exactInt(Cursor c,int column){
        long n=integer(c,column);
        need(n==(int)n,"R35_HISTORY_INTEGER_RANGE");
        return (int)n;
    }

    // Reuse only deterministic parsing and digest computations over identical
    // canonical bindings. Every comparison still opens the source joins, checks
    // all 38 projected values and applies its own planned time and cutoff.
    // A decoded history, an incomplete row or a late result cannot seed a slot.
    private static final class Binding {
        final String database,revision,request,fingerprint,http,payload,eventHash,boot;
        final int code;
        final Row row;
        Binding(String database,Row row,String revision,String request,String fingerprint,
                String http,String payload,String eventHash,int code,String boot){
            this.database=database;this.row=row;this.revision=revision;this.request=request;
            this.fingerprint=fingerprint;this.http=http;this.payload=payload;
            this.eventHash=eventHash;this.code=code;this.boot=boot;
        }
        boolean matches(String owner,Models.Draw d){
            Models.Draw previous=row.value;
            return database.equals(owner)&&previous.id==d.id&&previous.issue.equals(d.issue)
                    &&previous.fetchTime==d.fetchTime&&previous.openTime==d.openTime
                    &&previous.sourceLine.equals(d.sourceLine)&&Arrays.equals(previous.numbers,d.numbers);
        }
    }
    private static final java.util.concurrent.atomic.AtomicReferenceArray<Binding> BINDINGS=
            new java.util.concurrent.atomic.AtomicReferenceArray<>(256);

    private static Row row(Cursor c,long planned,long cutoff){
        return row(c,planned,cutoff,null);
    }
    private static Row row(Cursor c,long planned,long cutoff,String database){
        Models.Draw d=new Models.Draw();
        d.id=integer(c,0);d.issue=str(c,1);d.openTime=integer(c,2);d.fetchTime=integer(c,3);
        d.sourceLine=str(c,5);d.dirty=exactInt(c,6);
        for(int i=0;i<10;i++)d.numbers[i]=exactInt(c,7+i);
        need(R36AnalysisHistoryPolicyR364.eligible(d),"R35_HISTORY_DIRTY");
        int slot=(int)(d.id&255L);
        Binding prior=database==null?null:BINDINGS.get(slot);
        if(prior!=null&&!prior.matches(database,d))prior=null;
        String revision=prior==null?DrawHashR36.sha256V2(d):prior.revision;
        need(!c.isNull(18)&&exactInt(c,18)==DrawHashR36.CURRENT_VERSION&&revision.equals(str(c,17))
            &&"CONFIRMED_CANONICAL_DRAW".equals(str(c,19))&&revision.equals(str(c,20))
            &&!c.isNull(21)&&exactInt(c,21)==0,"R35_HISTORY_REVISION");
        need(!c.isNull(22)&&!c.isNull(25),"R35_HISTORY_NO_ORIGINAL_BINDING");
        long seq=integer(c,22),validated=integer(c,25);
        String request=str(c,23),fingerprint=str(c,24),payload=str(c,26),eventHash=str(c,27);
        boolean parsed=prior!=null&&prior.request.equals(request)&&prior.fingerprint.equals(fingerprint)
                &&prior.payload.equals(payload)&&prior.eventHash.equals(eventHash);
        need(seq>0&&(parsed||(!request.isEmpty()&&hash(fingerprint)&&hash(eventHash)
            &&payload.length()<=4096&&sha(payload).equals(eventHash))),"R35_HISTORY_NO_ORIGINAL_BINDING");
        String endpoint=LiveWindowR35.endpoint(d.sourceLine),state=str(c,31),http=str(c,32),boot=str(c,37);
        int code=c.isNull(28)?0:exactInt(c,28);
        need(!endpoint.isEmpty()&&endpoint.equals(str(c,29))&&code>=200&&code<300
            &&(d.sourceLine.equals(str(c,30))||("HTTP_OK_BODY_RECEIVED".equals(state)&&str(c,30).isEmpty()))
            &&("HTTP_PAYLOAD_ACCEPTED".equals(state)||"HTTP_OK_BODY_RECEIVED".equals(state)
                ||"BUSINESS_ACCEPTED".equals(state)||"ACCEPTED_DUPLICATE".equals(state))
            &&hash(http)&&http.equals(str(c,33))&&!boot.isEmpty(),"R35_HISTORY_HTTP");
        parsed=parsed&&prior.http.equals(http);
        if(!parsed)try{
            JSONObject o=new JSONObject(payload);
            String raw=o.getString("draw_raw_sha256");
            need(hash(raw)&&"HTTP_CANONICAL_BINDING_R82_1".equals(o.getString("version"))
                &&request.equals(o.getString("request_id"))&&http.equals(o.getString("http_payload_sha256"))
                &&fingerprint.equals(o.getString("draw_fingerprint"))&&revision.equals(o.getString("draw_hash"))
                &&exact(o,"draw_rowid",d.id)&&d.issue.equals(o.getString("issue"))
                &&exact(o,"draw_at",d.openTime)&&exact(o,"draw_observed_at",d.fetchTime)
                &&d.sourceLine.equals(o.getString("source"))
                &&fingerprint.equals(FetchLedgerR925.drawFingerprintR82(d,raw)),"R35_HISTORY_BINDING_CONFLICT");
        }catch(JSONException invalid){throw new Rejected("R35_HISTORY_BINDING_FORMAT");}
        boolean same=parsed&&prior.code==code&&prior.boot.equals(boot);
        Row r=new Row(d,integer(c,4),seq,integer(c,34),integer(c,35),integer(c,36),validated,
                same?prior.row.source:digest(sha("R35.HTTP.1|"+eventHash+"|"+endpoint+"|"+code+"|"+boot)));
        r.validate(planned,cutoff);
        if(!same&&database!=null&&payload.length()<=1536&&boot.length()<=128)
            BINDINGS.set(slot,new Binding(database,r,revision,request,fingerprint,http,payload,eventHash,code,boot));
        return r;
    }
    private static boolean exact(JSONObject o,String name,long expected)throws JSONException{
        Object value=o.get(name);
        return (value instanceof Integer||value instanceof Long)&&((Number)value).longValue()==expected;
    }

    final String database,target,gap,reason,boot,id;
    final long cutoff,readAt,readMono,latest,first;
    final int depth;
    private final List<Row> rows;
    private final byte[] bytes;

    private VisibleHistoryR35(String database,String target,String gap,String reason,String boot,
                      long cutoff,long at,long elapsed,List<Row> newestFirst){
        need(database!=null&&database.matches("[a-f0-9-]{36}")&&TargetIssueResolver.isValid(target)
              &&!boot.isEmpty()&&boot.length()<=128&&at>0&&elapsed>0&&at<cutoff,"R35_HISTORY_READBACK_LATE");
        this.database=database;this.target=target;this.gap=gap;this.reason=reason;this.boot=boot;
        this.cutoff=cutoff;readAt=at;readMono=elapsed;rows=Collections.unmodifiableList(new ArrayList<>(newestFirst));
        depth=rows.size();
        long high=0;
        for(Row r:rows)high=Math.max(high,r.validated);
        need(high<=at,"R35_HISTORY_CLOCK_INVERSION");
        latest=Math.max(at,high);
        first=depth==0?0:rows.get(0).received;
        bytes=encode();id=StatsR27.sha256(bytes);
    }

    static final int ROW_BYTES=115;
    /** Parse the unchanged portion off the critical interval. Cache only a
     * digest of each raw projection, including the exact HTTP binding payload.
     * One ordered cursor refreshes it or rejects the old prefix on revision. */
    static final class Prefix {
        final VisibleHistoryR35 source;
        final List<String> signatures;
        Prefix(VisibleHistoryR35 source,List<String> signatures){
            this.source=source;this.signatures=signatures;
        }
    }
    private static String signature(Cursor row){
        StringBuilder wire=new StringBuilder(1600);
        for(int i=0;i<38;i++){
            if(row.isNull(i)){wire.append("-1:");continue;}
            String part=row.getString(i);
            wire.append(row.getType(i)).append('/').append(part.length()).append(':').append(part);
        }
        return sha(wire.toString());
    }
    static Prefix prepare(SQLiteDatabase db,String current,LongSupplier wall,LongSupplier mono){
        need(!db.inTransaction(),"R35_PREFIX_UNCOMMITTED");
        String owner=RuntimeObservationScopeR341.databaseIdentity(db);
        long cutoff=StageClock.cutoff(current,StageClock.Lane.BACKGROUND);
        String expected=TargetIssueResolver.previous(current),reason="END";
        long p=StageClock.due(current)-60000L;
        List<Row> rows=new ArrayList<>();
        List<String> signatures=new ArrayList<>();
        try(Cursor c=lookup(db,expected,4999)){
            while(c.moveToNext()){
                if(!expected.equals(str(c,1))){reason="GAP";break;}
                try{rows.add(row(c,p,cutoff));}
                catch(Rejected failure){reason=failure.getMessage();break;}
                signatures.add(signature(c));
                expected=TargetIssueResolver.previous(expected);p-=60000L;
                if((rows.size()&63)==0)need(wall.getAsLong()<cutoff-1000L,"R35_PREFIX_YIELD");
            }
        }
        if(rows.size()==4999){expected="";reason="LIMIT";}
        return new Prefix(new VisibleHistoryR35(owner,current,expected,reason,IssueTimelineWriterR30.bootId(),
                cutoff,wall.getAsLong(),mono.getAsLong(),rows),signatures);
    }
    static VisibleHistoryR35 extend(SQLiteDatabase db,String issue,long cutoff,Prefix prefix,
                                     LongSupplier wall,LongSupplier mono){
        need(!db.inTransaction(),"R35_PREFIX_UNCOMMITTED");
        String base=TargetIssueResolver.previous(issue);
        if(prefix==null||!base.equals(prefix.source.target)||prefix.source.depth<11)
            return capture(db,issue,5000,cutoff,wall,mono);
        VisibleHistoryR35 old=prefix.source;
        need(old.database.equals(RuntimeObservationScopeR341.databaseIdentity(db))
                &&old.boot.equals(IssueTimelineWriterR30.bootId()),"R35_PREFIX_DATABASE");
        List<Row> rows=new ArrayList<>();
        boolean changed=false;
        try(Cursor c=lookup(db,base,5000)){
            if(!c.moveToNext()||!base.equals(str(c,1)))return null;
            rows.add(row(c,StageClock.due(base),cutoff));
            for(int n=0;n<old.depth;n++){
                if(!c.moveToNext()||!prefix.signatures.get(n).equals(signature(c))){changed=true;break;}
                rows.add(old.rows.get(n));
                if((n&127)==0)need(wall.getAsLong()<cutoff,"R35_PREFIX_LATE");
            }
            if(!changed&&rows.size()<5000&&c.moveToNext()&&old.gap.equals(str(c,1)))changed=true;
        }
        if(changed)return capture(db,issue,5000,cutoff,wall,mono);
        need(old.readAt<cutoff,"R35_PREFIX_LATE");
        return new VisibleHistoryR35(old.database,issue,old.gap,old.reason,old.boot,cutoff,wall.getAsLong(),mono.getAsLong(),rows);
    }
    static VisibleHistoryR35 capture(SQLiteDatabase db,String target,int limit,long cutoff){
        return capture(db,target,limit,cutoff,TimeSourceR811::wallNowMs,TimeSourceR811::monoNowMs);
    }
    static VisibleHistoryR35 capture(SQLiteDatabase db,String target,int limit,long cutoff,LongSupplier wall,LongSupplier mono){
        need(!db.inTransaction(),"R35_HISTORY_UNCOMMITTED_READ");
        need(limit>=1&&limit<=5000&&cutoff<=StageClock.cutoff(target,StageClock.Lane.BACKGROUND),
                "R35_HISTORY_RANGE");
        String owner=RuntimeObservationScopeR341.databaseIdentity(db);
        String base=TargetIssueResolver.previous(target),expected=base,reason="END";
        List<Row> result=new ArrayList<>();
        long p=StageClock.due(target)-60000L;
        try(Cursor c=lookup(db,base,limit)){
            while(c.moveToNext()){
                if(!expected.equals(str(c,1))){reason="GAP";break;}
                try{result.add(row(c,p-60000L*result.size(),cutoff,limit<=240?owner:null));}
                catch(Rejected failure){reason=failure.getMessage();break;}
                expected=TargetIssueResolver.previous(expected);
            }
        }
        if(result.size()==limit){expected="";reason="LIMIT";}
        String boot=IssueTimelineWriterR30.bootId();
        long elapsed=mono.getAsLong(),returned=wall.getAsLong();
        return new VisibleHistoryR35(owner,target,expected,reason,boot,cutoff,returned,elapsed,result);
    }
    // A revealed result can arrive after leaving the hot tail. Match its
    // first canonical HTTP binding, not the most recent duplicate transport.
    private static final String RESULT_LOOKUP=LOOKUP.replace("FROM main.draws d ",
            "FROM main."+DrawDependencyInputCP12.SOURCE+" d ")
            .replace("WHERE d.issue<=? ORDER BY d.issue DESC LIMIT ?","WHERE d.issue=?");
    static long received(SQLiteDatabase db,SettlementTruthR35 truth,long observed){
        String issue=truth.draw.issue;
        try(Cursor c=db.rawQuery(RESULT_LOOKUP,new String[]{BinanceGameContract.GAME_CODE,issue})){
            if(!c.moveToFirst())return 0L;
            Row checked=row(c,StageClock.due(issue),observed);
            need(truth.hash.equals(DrawHashR36.sha256V2(checked.value))&&truth.first==checked.first
                    &&truth.draw.openTime==checked.value.openTime&&!c.moveToNext(),"R35_RECEIPT_SOURCE_CONFLICT");
            return checked.received;
        }catch(Rejected invalid){return 0L;}
    }

    // B11 runs in the owning decision transaction. Verify the same row as the
    // freeze, including its first committed R82 binding and its receipt. A
    // later duplicate GET must never take its place in the data certificate.
    static String originalRequest(SQLiteDatabase db,String base,long open,long inclusive){
        if(open<=0L||inclusive<open||inclusive==Long.MAX_VALUE)return "";
        try(Cursor c=BudgetedQueryR927.query(db,LOOKUP,
                new String[]{BinanceGameContract.GAME_CODE,base,"1"})){
            if(!c.moveToFirst()||!base.equals(str(c,1)))return "";
            Row checked=row(c,StageClock.due(base),inclusive+1L);
            return checked.value.openTime==open?str(c,23):"";
        }catch(Rejected invalid){return "";}
    }

    private static Cursor lookup(SQLiteDatabase db,String base,int limit){
        return db.rawQuery(LOOKUP,new String[]{BinanceGameContract.GAME_CODE,base,Integer.toString(limit)});
    }
    void recheck(SQLiteDatabase db){
        need(db.inTransaction(),"R35_SOURCE_WITHOUT_TX");
        compare(db);
    }
    void compare(SQLiteDatabase db){
        need(depth>0&&database.equals(RuntimeObservationScopeR341.databaseIdentity(db)),"R35_SOURCE_OWNER");
        String base=TargetIssueResolver.previous(target);
        long planned=StageClock.due(target)-60000L;
        try(Cursor c=lookup(db,base,depth)){
            for(Row original:rows){
                need(c.moveToNext()&&original.same(row(c,planned,cutoff,depth<=240?database:null)),"R35_HISTORY_CHANGED");
                planned-=60000L;
            }
        }
    }

    int support(int width){return R36AnalysisHistoryPolicyR364.observed(depth,width);}
    boolean alarmAvailable(){return depth>=48;}
    Map<Integer,Integer> supports(){
        Map<Integer,Integer> result=new LinkedHashMap<>();
        for(int n:WINDOWS)result.put(n,support(n));
        return Collections.unmodifiableMap(result);
    }
    List<Models.Draw> history(){
        return Collections.unmodifiableList(new AbstractList<Models.Draw>(){
            public int size(){return depth;}
            public Models.Draw get(int i){return rows.get(depth-i-1).value.copy();}
        });
    }
    // Internal latest-first row order is kept private. A matrix sees only
    // the admitted chronology and its per-row receipt and validation times.
    long firstAt(int i){return rows.get(depth-i-1).first;}
    long visibleAt(int i){return rows.get(depth-i-1).validated;}
    int digitAt(int i,int position){return rows.get(depth-i-1).value.numbers[position]-1;}
    long firstMono(){return depth==0?0:rows.get(0).mono;}
    long fetchStarted(){return depth==0?0:rows.get(0).started;}
    long validated(){return depth==0?0:rows.get(0).validated;}
    long baseEvent(){return depth==0?0:rows.get(0).seq;}
    byte[] body(){return bytes.clone();}
    private byte[] encode(){
        try{
            ByteArrayOutputStream buffer=new ByteArrayOutputStream();
            try(DataOutputStream out=new DataOutputStream(buffer)){
                out.writeInt(MAGIC);out.writeUTF(StageClock.PROTOCOL);out.writeUTF(database);out.writeUTF(target);
                out.writeUTF(boot);out.writeUTF(gap);out.writeUTF(reason);
                out.writeLong(cutoff);out.writeLong(readAt);out.writeLong(readMono);out.writeInt(depth);
                for(Row r:rows)r.write(out);
            }
            return buffer.toByteArray();
        }catch(IOException impossible){throw new IllegalStateException("R35_SOURCE_ENCODE",impossible);}
    }
    static VisibleHistoryR35 decode(byte[] bytes,String expectedHash,String owner,String issue){
        need(bytes!=null&&bytes.length<=640*1024&&StatsR27.sha256(bytes).equals(expectedHash),"R35_INPUT_DIGEST");
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes))){
            need(in.readInt()==MAGIC&&StageClock.PROTOCOL.equals(in.readUTF())
                &&owner.equals(in.readUTF())&&issue.equals(in.readUTF()),"R35_INPUT_IDENTITY");
            String boot=in.readUTF(),gap=in.readUTF(),reason=in.readUTF();
            long cutoff=in.readLong(),wall=in.readLong(),mono=in.readLong();int count=in.readInt();
            need(count>=0&&count<=5000&&cutoff<=StageClock.cutoff(issue,StageClock.Lane.BACKGROUND),"R35_INPUT_RANGE");
            ArrayList<Row> rows=new ArrayList<>();
            long planned=StageClock.due(issue)-60000L;
            String base=TargetIssueResolver.previous(issue);
            for(int i=0;i<count;i++){
                Row row=Row.decode(in,base);row.validate(planned,cutoff);rows.add(row);
                base=TargetIssueResolver.previous(base);planned-=60000L;
            }
            need(in.read()==-1&&("LIMIT".equals(reason)?gap.isEmpty():base.equals(gap)),"R35_INPUT_TRAILING");
            VisibleHistoryR35 result=new VisibleHistoryR35(owner,issue,gap,reason,boot,cutoff,wall,mono,rows);
            need(expectedHash.equals(result.id),"R35_INPUT_ROUNDTRIP");
            return result;
        }catch(IOException invalid){throw new IllegalStateException("R35_INPUT_DECODE",invalid);}
    }
}
