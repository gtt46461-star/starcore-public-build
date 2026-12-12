"""OW03. Run production SQL and Java projection with the same observed inputs."""
from pathlib import Path
import argparse,json,re,sqlite3,subprocess,tempfile,sys
if not __debug__:raise RuntimeError('Run without -O')
cli=argparse.ArgumentParser()
cli.add_argument('--source',type=Path,required=True)
root=cli.parse_args().source/'app/src/main/java/com/ethk3/novaonepro'
def get(n): return (root/(n+'.java')).read_text()
def cut(t,start,end):
    i=t.index(start)
    return t[i:t.index(end,i)]
def fn(t,s):return cut(t,s,'\n    }')+'\n    }'
db=get('DbStore')
m=get('Models')
ui=get('UiFormatter')
main=get('MainActivity')
c=sqlite3.connect(':memory:')
c.executescript("""
CREATE TABLE trades(target_issue TEXT NOT NULL UNIQUE,action TEXT,stat_scope TEXT,settled INTEGER,result TEXT,hit INTEGER,pnl REAL);
CREATE TABLE draws(issue TEXT NOT NULL UNIQUE,dirty INT);
CREATE TABLE v57_shadow_observation_r35(target_issue TEXT PRIMARY KEY,game_code TEXT,pre_draw_frozen INT,decision_action TEXT,settled INT,hit_label INT);
""")
def populate():
    for i in range(1,11):
        issue=str(i).zfill(12)
        c.execute('INSERT INTO draws VALUES(?,0)',(issue,))
        if i<=3:c.execute("INSERT INTO trades VALUES(?,'BET','REAL_TRADE',?,?,?,?)",(issue,int(i!=3),['WIN','MISS','PENDING'][i-1],int(i==1),[2,-1,88][i-1]))
        c.execute("INSERT INTO v57_shadow_observation_r35 VALUES(?,'Binance1-PK10',1,?,?,?)",(issue,'BET' if i<=3 else 'SHADOW',int(i!=3),int(i in (1,4))))
if 'REAL_LEDGER_R17' not in db:
    populate()
    def rawsql(s):
        s=s.replace('DbHelper.TABLE_TRADES','"trades"').replace('DbHelper.TABLE_R35_SHADOW_OBSERVATION','"v57_shadow_observation_r35"')
        return ''.join(re.findall(r'"([^"]*)"',s))
    raw=db[db.index('public Models.RuntimeStats getRuntimeStats()'):]
    bets=c.execute(rawsql(cut(raw,'SELECT COUNT(*) AS bet_count'.join(['"','']),'new String[]')),('BET','REAL_TRADE','WIN','MISS')).fetchone()[0]
    shadow=c.execute(rawsql(cut(raw,'"SELECT COUNT(1),','null);'))).fetchone()[0]
    print(json.dumps(dict(oldSettledShownAsTotal=bets,oldShadow=shadow)))
    assert bets==2 and shadow==10
    sys.exit(1)
for reader in [db,get('ReportReadContextCP4')]:
    method=cut(reader,'public Models.RuntimeStats getRuntimeStats()','return stats;')
    assert 'DbStore.REAL_LEDGER_R17' in method and 'DbStore.readLedgerR17(c, stats)' in method and 'stats.openTrades =' not in method
program='''
class DbHelper {
 static String TABLE_DRAWS="draws",TABLE_TRADES="trades",TABLE_R35_SHADOW_OBSERVATION="v57_shadow_observation_r35";
}
class AppConfig { static int FREQ_WINDOW_SHORT=100; }
class V51Repository { static String GAME_CODE="Binance1-PK10"; }
class Cursor {
 String[] values;
 Cursor(String[] raw){values=raw;}
 boolean moveToFirst(){return values.length>0;}
 int getInt(int i){return Integer.parseInt(values[i]);}
 double getDouble(int i){return Double.parseDouble(values[i]);}
}
class Models {
'''+cut(m,'public static final class RuntimeStats {','        public boolean hasRealBet()')+'''
}}
class UiFormatter {
 static String probability(double v){return v+"";}
 static String money(double v){return v+"";}
'''+fn(ui,'public static String statsLine1(Models.RuntimeStats stats)')+fn(ui,'public static String statsLine2(Models.RuntimeStats stats)')+'''
}
class Run {
 static class LightSnapshot {}
 static String stateOf(Object s,String k){return "";}
 static String getFieldText(Object s,String k){return "";}
 static String buildV20StateKey(Object s){return "";}
 static String buildDynamicCausalStateKey(Object s){return "";}
'''+fn(main,'private String buildStatsRenderKey(')+cut(db,'static final String VALID_SETTLED_R17','    public Models.RuntimeStats getRuntimeStats()')+'''
 public static void main(String[] a) {
  if(a.length==0){System.out.println(REAL_LEDGER_R17);return;}
  Models.RuntimeStats stats=new Models.RuntimeStats();
  readLedgerR17(new Cursor(a),stats);
  stats.recalc();
  System.out.println(UiFormatter.statsLine1(stats));
  System.out.println(UiFormatter.statsLine2(stats));
  System.out.println(stats.frequency+"|"+stats.shadowObservationCount+"|"+stats.shadowHitCount);
  Run p=new Run(); String k=p.buildStatsRenderKey(stats,null);stats.freq100+=0.01;
  if(k.equals(p.buildStatsRenderKey(stats,null)))throw new AssertionError("stale key");
  try {readLedgerR17(null,stats);throw new AssertionError("read failure");}catch(IllegalStateException ok){}
 }
}'''
with tempfile.TemporaryDirectory() as d:
    p=Path(d)/'Run.java';p.write_text(program)
    subprocess.run(['javac','-proc:none','-encoding','UTF-8',str(p)],check=True)
    def go(*a):return subprocess.check_output(['java','-cp',d,'Run',*map(str,a)],text=True).strip()
    sql=go()
    def row():return c.execute(sql,('Binance1-PK10',100)).fetchone()
    assert go(*row()).count('暂无样本')==2
    populate()
    v=row()
    assert v==(3,2,1,1,1,10,7,7,1,10,3),v
    out=go(*v)
    assert '真实出手 3  待结 1  已结 2  命中 1  未中 1' in out and '已结胜率 0.5' in out and '3/10' in out and out.endswith('0.3|7|1'),out
    c.executescript("""
    INSERT INTO trades VALUES('000000000011','BET','REAL_TRADE',0,'PENDING',0,0);
    INSERT INTO trades VALUES('000000000012','BET','REAL_TRADE',1,'WIN',0,999);
    INSERT INTO trades VALUES('000000000013','HOLD','REAL_TRADE',1,'WIN',1,999);
    INSERT INTO draws VALUES('000000000011',1);
    INSERT INTO v57_shadow_observation_r35 VALUES('11','X',1,'SHADOW',1,1);
    INSERT INTO v57_shadow_observation_r35 VALUES('12','Binance1-PK10',0,'SHADOW',1,1);
    INSERT INTO v57_shadow_observation_r35 VALUES('13','Binance1-PK10',1,'HOLD',1,1);
    """)
    assert row()==(5,2,1,1,2,11,7,7,1,10,3)
    assert '待核 1' in go(*row())
    c.executemany('INSERT INTO draws VALUES(?,0)',[(str(i).zfill(12),) for i in range(12,112)])
    assert row()[-2:]==(100,0)
    print(json.dumps(dict(open=1,settled=2,committed=3,win=1,miss=1,shadow=7,rate=0.5,window=0.3,emptyRead='NO_SAMPLE',unmatched=1,windowAfterShift=[100,0])))
