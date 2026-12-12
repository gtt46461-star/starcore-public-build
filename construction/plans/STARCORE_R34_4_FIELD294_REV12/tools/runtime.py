#!/usr/bin/env python3
"""Read-only 296 W03 counterexamples. Python 3.11, JDK 21. No Android/network required.
Usage: python3 -B runtime.py /path/to/296
"""
import hashlib, json, sqlite3, subprocess, sys, tempfile, re
from pathlib import Path
p=Path(sys.argv[1])/'app/src/main/java/com/ethk3/novaonepro'
fingerprints="""
d530e049523e7c9b50b3a51e448fd4f74678def669093d538ed62dec76aab68d  AnalysisRequestStoreR36.java
b198b0c464656bb9b06e037bf0e75f821da67fe6a64d5c39fe274b4b7ae68054  DbHelper.java
76600928570ce1dfb2425304202af3ae7b6d6045f4519c3b0ef0df76472b31e9  AppConfig.java
623e77e276f89b4faa552977e24171dac812c24caf2808c65913292d931eda22  Models.java
b306cabb79519524b55addef239b37dcbedd289c6cab2ba81040cf488e872104  RealtimePressureGateR811.java
ecdf12c667c45ace66a772e12289f4e09080b744ccf0e797f9edd6c03783460f  AnalysisSingleFlightR36.java
6e66c8fea001e90dd5d9c39ef52bc94a2487186eb741234a821caf7e49f8a06a  R36AnalysisLeasePolicyR365.java
b2b1b7114c4d54249404d59213ba14bb07b42291ac50ea38601844aa957ef6e7  ProviderFreshnessGateR3611.java
67c771616b09a6ca7a6e0af6191dc8f91b6a7c42e163466212a6b776565f7837  TargetIssueResolver.java
19d66006b6aed1526565da938a69c246b27199a4333e92f5f4c1cee39d1a5951  V50Enums.java
7eab28db8d9f9b2cb7ecd8c8e4c33e05da76ad619e769e1894b0c2af6123284d  V51ChecksumEngine.java
3d9b97fd2fedae1c25b7053230479a9ee02ada0236d051f7e5af26ef1a412056  AutoFetchService.java
"""
for record in fingerprints.strip().splitlines():
    digest,name=record.split()
    if hashlib.sha256((p/name).read_bytes()).hexdigest()!=digest:
        raise ValueError('296 source identity mismatch: '+name)

def span(name,*ranges):
    rows=(p/(name+'.java')).read_text(encoding='utf8').splitlines()
    return ''.join('\n'.join(rows[a-1:b])+'\n' for a,b in ranges)
# Unmodified Java methods. Substitute only clock, transport-independent environment,
# coordinator, Android sqlite bindings & telemetry. Wire the actual SQL to sqlite3 :memory:.
support=r'''
package com.ethk3.novaonepro;
import java.util.*;
import java.io.*;
class AppConfig {
 static final String LOTTERY_CODE="Binance1-PK10", API_LINE_PRIMARY="P", API_LINE_BACKUP="B", R36_RUNTIME_REPAIR_VERSION="296";
 static final int MIN_NUMBER=1, MAX_NUMBER=10, NUMBER_COUNT=10;
''' +span('AppConfig',(160,161),(174,174),(2257,2259))+'''
}
class Models {
''' +span('Models',(1833,1868))+'''
 }
}
class TimeSourceR811 {
 static long monoNowMs(){return 10000;}
 static class Skew {boolean excessive;long deltaMs;}
 static Skew detectSkew(){return new Skew();}
}
class RuntimeResourceAuditR927 {static void checkpoint(String s){}}
class DbHelper {
 static final String TABLE_R36_ANALYSIS_REQUEST="v57_analysis_request_r36", TABLE_DRAWS="draws", TABLE_R35_SHADOW_OBSERVATION="v57_shadow_observation_r35";
}
class ContentValues extends LinkedHashMap<String,Object>{}
class Cursor {
 String[] fields;
 Cursor(String[] fields){this.fields=fields;}
 boolean moveToFirst(){return fields!=null;}
 long getLong(int i){return Long.parseLong(fields[i]);}
 String getString(int i){return fields[i];}
 void close(){}
}
class SQLiteDatabase {
 static BufferedReader input=new BufferedReader(new InputStreamReader(System.in));
 String[] send(String sql,String... params) {
   try {
    System.out.println("SQL\\t"+sql+"\\t"+String.join("\\t",params));
    String reply=input.readLine();
    return reply.equals("-")?null:reply.split("\\t",-1);
   }catch(IOException e){throw new RuntimeException(e);}
 }
 Cursor rawQuery(String sql,String[] args){return new Cursor(send(sql,args));}
 int update(String table,ContentValues cv,String where,String[] args){
   var values=new ArrayList<String>();
   for(Object v:cv.values())values.add(v.toString());
   values.addAll(Arrays.asList(args));
   return Integer.parseInt(send("UPDATE "+table+" SET "+String.join("=?,",cv.keySet())+"=? WHERE "+where,values.toArray(String[]::new))[0]);
 }
}
class DatabaseCoordinator {
 static final String GAME_CODE=AppConfig.LOTTERY_CODE;
 static class TransactionContext {}
 interface TransactionCallable<T> {T call(SQLiteDatabase db,TransactionContext tx);}
 static class TransactionResult<T> {boolean success=true;T value;String code;}
 static class B03CoordinatorSnapshot {String lastError;}
 B03CoordinatorSnapshot snapshotB03(){return new B03CoordinatorSnapshot();}
 <T> TransactionResult<T> runTransaction(String a,String b,String c,TransactionCallable<T> fn,Object ignored){
    TransactionResult<T> r=new TransactionResult<>(); r.value=fn.call(new SQLiteDatabase(),new TransactionContext());return r;
 }
}
class DbStore {
 Models.Draw base,head;
 Models.Draw getDrawByIssue(String issue){return base;}
 Models.Draw getLatestDraw(){return head;}
 DatabaseCoordinator coordinatorR36(){return new DatabaseCoordinator();}
 SQLiteDatabase readable(){return new SQLiteDatabase();}
}
''' + span('AnalysisRequestStoreR36',(8,20),(170,178),(481,687),(994,1019),(1095,1310),(1333,1345))+'''
}
class Trial {
 static String a="202612060424",b="202612060425",c="202612060426",ha="a".repeat(64),hb="b".repeat(64);
 static Models.Draw draw(String issue,long open){
    var d=new Models.Draw();d.issue=issue;d.openTime=open;d.numbers=new int[]{1,2,3,4,5,6,7,8,9,10};return d;
 }
 static void out(String key,Object value){System.out.println("OBS\\t"+key+"\\t"+value);}
 public static void main(String[] args){
   long now=System.currentTimeMillis(), deadline=now+50000;
   for(long age:new long[]{59999,60000,95000,125001}){
    for(String hint:new String[]{"",a,b,c})
      out("RT12-1/"+age+"/"+(hint.isEmpty()?"empty":hint),ProviderFreshnessGateR3611.evaluateLatestPollR75(draw(b,now-age),hint,now).code);
   }
   var flight=AnalysisSingleFlightR36.shared();
   var old=new AnalysisSingleFlightR36.Request(a,b,1,now-1,deadline-1000,"",ha,"");
   var newer=new AnalysisSingleFlightR36.Request(b,c,2,now,deadline,"",hb,"");
   var first=flight.submit(old);
   // Deterministic schedule: accepted post removed before run(). New instance's handler is alive.
   out("RT12-2/firstStart",first.startNow);
   out("RT12-2/cancel",flight.cancelIfNoProgress(first.lease.acquiredMonoAt+31000));
   out("RT12-2/reapLive",flight.reapDeadWorker(first.lease.acquiredMonoAt+31000,false).status);
   out("RT12-2/nextStart",flight.submit(newer).startNow);
   out("RT12-2/pending",flight.pendingTarget());out("RT12-2/owner",flight.currentLease().targetIssue);
   out("RT12-2/active",flight.activeCount());out("RT12-2/pressure",RealtimePressureGateR811.hasActiveCriticalWork());
   out("RT12-2/reapDeadControl",flight.reapDeadWorker(first.lease.acquiredMonoAt+31000,true).status);
   out("RT12-2/afterReap",flight.activeCount());
   var store=new DbStore();store.base=store.head=draw(a,deadline-60000);
   var requests=new AnalysisRequestStoreR36(store);
   var db=new SQLiteDatabase();
   String table=DbHelper.TABLE_R36_ANALYSIS_REQUEST;
   db.send("INSERT INTO draws VALUES(?,?,0)",a,""+store.base.openTime);
   db.send("INSERT INTO "+table+"(base_issue,target_issue,status,generation,request_at,deadline_at,request_hash,lease_owner,lease_until) VALUES(?,?,'RUNNING',2,?,?,?,'NEW',?)",a,b,""+now,""+deadline,hb,""+(now+20000));
   out("RT12-3/oldResult",requests.claimDetailed(old,"OLD",now).code);
   out("RT12-3/current",String.join("|",db.send("SELECT generation,status,lease_owner,lease_until FROM "+table+" WHERE target_issue=?",b)));
   db.send("UPDATE "+table+" SET status='CANONICAL_COMMITTED' WHERE target_issue=?",b);
   var active=new AnalysisSingleFlightR36.Request(a,b,2,now,deadline,"",hb,"");
   out("RT12-4/actualFrozenRows",db.send("SELECT count(*) FROM v57_shadow_observation_r35 WHERE target_issue=?",b)[0]);
   out("RT12-4/claim",requests.claimDetailed(active,"NEW",now).code);
   db.send("UPDATE "+table+" SET status='REQUESTED' WHERE target_issue=?",b);
   out("RT12-4/normalClaim",requests.claimDetailed(active,"NEW",now).code);
   db.send("UPDATE "+table+" SET status='REQUESTED', lease_owner='',lease_until=0 WHERE target_issue=?",b);
   store.head=draw(c,now);
   db.send("INSERT INTO draws VALUES(?,?,0)",c,""+now);
   for(int n=1;n<=3;n++){
     var req=requests.latestRunnable(now);String reason="";
     try{req=requests.refreshExecutionWindow(req,12000L,now,"SINGLE_FLIGHT_SUBMIT");}
     catch(IllegalStateException ex){reason=ex.getMessage();}
     var take=flight.submit(req);
     try{requests.claimDetailed(req,take.lease.ownerId,now);}
     catch(IllegalStateException ex){out("RT12-5/repeat"+n,req.targetIssue+"|"+reason+"|"+ex.getMessage());}
     finally{flight.releaseAndTakeNext(take.lease);}
   }
 }
}
'''
pressure=span('RealtimePressureGateR811',(1,87))+'''
 static void beginCrossProcess(String owner,long g){}
 static void endCrossProcess(String owner,long g){}
 static void renewCrossProcess(String owner,long g){}
}
'''
db=sqlite3.connect(':memory:')
for lo,hi,table in [(6968,6980,'v57_analysis_request_r36'),(6881,6898,'v57_shadow_observation_r35')]:
    ddl=''.join(re.findall('"([^"]*)"',span('DbHelper',(lo,hi))))
    db.execute(ddl.replace('IF NOT EXISTS ','IF NOT EXISTS '+table,1))
db.execute('CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,dirty INTEGER)')
results={}
with tempfile.TemporaryDirectory() as directory:
    d=Path(directory)
    for unit in ['V50Enums','V51ChecksumEngine','TargetIssueResolver','ProviderFreshnessGateR3611','AnalysisSingleFlightR36','R36AnalysisLeasePolicyR365']:
        name=unit+'.java'
        (d/name).write_bytes((p/name).read_bytes())
    (d/'AnalysisRequestStoreR36.java').write_text(support,encoding='utf-8')
    (d/'RealtimePressureGateR811.java').write_text(pressure,encoding='utf-8')
    subprocess.run(['java','--module','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-d','.',*[f.name for f in sorted(d.glob('*.java'))]],cwd=d,check=True)
    with subprocess.Popen(['java','-cp','.', 'com.ethk3.novaonepro.Trial'],cwd=d,text=True,stdin=subprocess.PIPE,stdout=subprocess.PIPE) as proc:
        try:
            for line in proc.stdout:
                op,sql,*args=line.removesuffix('\n').split('\t')
                if op=='OBS':
                    results[sql]=args[0]
                elif op=='SQL':
                    cur=db.execute(sql,args)
                    reply=cur.fetchone() if cur.description else (cur.rowcount,)
                    print('-' if reply is None else '\t'.join(map(str,reply)),file=proc.stdin,flush=True)
                else: raise RuntimeError(line)
        finally:
            proc.stdin.close()
        if proc.wait()!=0:raise RuntimeError('Host JVM failed')
db.close()
expected={'RT12-1/59999/202612060425':'FRESH','RT12-1/60000/202612060425':'FRESH','RT12-1/95000/202612060426':'AWAITING_NEXT_ISSUE','RT12-1/95000/202612060425':'FRESH','RT12-1/95000/202612060424':'FRESH','RT12-1/125001/202612060425':'OPEN_TIME_STALE',
          'RT12-2/nextStart':'false','RT12-2/active':'1','RT12-2/pressure':'true','RT12-2/afterReap':'0',
          'RT12-3/current':'2|EXPIRED||0','RT12-3/oldResult':'FIXED_PERIOD_DEADLINE_EXPIRED',
          'RT12-4/actualFrozenRows':'0','RT12-4/claim':'CANONICAL_ALREADY','RT12-4/normalClaim':'CLAIMED',
          **{'RT12-5/repeat'+str(i):'202612060425|F01_REQUEST_BASE_SUPERSEDED|F01_REQUEST_BASE_SUPERSEDED' for i in range(1,4)}}
if not expected.items()<=results.items(): raise ValueError(results)
print(json.dumps(results,indent=2,sort_keys=True))
