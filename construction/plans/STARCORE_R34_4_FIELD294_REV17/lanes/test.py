"""Read the production lane predicates, compile them, then replay persisted queue states."""
from pathlib import Path
import argparse,subprocess,tempfile,sqlite3,re,json
p=argparse.ArgumentParser();p.add_argument('--source',type=Path,required=True)
src=p.parse_args().source/'app/src/main/java/com/ethk3/novaonepro'
s=(src/'ResearchLearningContinuityR912.java').read_text()
m=(src/'SettlementPostCommitSidecarR909.java').read_text()
c=(src/'ResearchPredrawCaptureR923.java').read_text()
def check(condition,msg):
    if not condition:raise AssertionError(msg)
if 'return Result.fail("R27_LEGACY_RESEARCH_RETIRED_BY_SWITCH")' in s:
    raise SystemExit('OW05 original whole-queue early return disabled shared owners')
for token in ['if(!allowed(legacy,lane))continue','if(!allowed(legacy,hotLanes[index]))continue','laneFilter(legacy,true)','laneFilter(legacy,false)','if(!token.equals(switchToken(db)))','ResearchOutboxDrainR906.drain','SettlementPostCommitSidecarR909.mirrorOnly','ResearchDirectorR952.pulse','if(!legacy)return !pendingCaptureTarget']:
    check(token in s,token)
check('ResearchTaskQueueR967.yield(db,task,task.cursor,"YIELD_SWITCH_CHANGED"' in s,'mode fence')
check(m.index('if (mirrorOnly ||')<m.index('AlgorithmInventionLabR908.settleDraw'),'old fanout')
check(c.index('ResearchDirectorR952.capturePredraw')<c.index('CP12_CAPTURE_REVIEWED')<c.index('GlobalResearchScheduleR932.prepareExecutionFirst'),'capture split')
check((src/'ResearchOutboxDrainR906.java').is_file(),'requires W04')
methods=s[s.index('private static final int[] SHARED'):s.index('private static boolean hasReadyFeedback(')]
with tempfile.TemporaryDirectory() as tmp:
    source=Path(tmp)/'Probe.java'
    source.write_text('class Probe { static final int CONTINUITY_LANES=22; '+methods+'''
        public static void main(String[] args) {
            for(boolean mode:new boolean[]{false,true}){
                int n=0;
                for(int lane=-1;lane<=22;lane++){
                    if(allowed(mode,lane)!=(lane>=0&&lane<22&&(mode||lane==0||lane==2||lane==3||lane==13)))throw new AssertionError();
                    if(allowed(mode,lane))n++;
                }
                if(n!=laneCount(mode))throw new AssertionError();
                System.out.println(laneFilter(mode,false));System.out.println(laneFilter(mode,true));
            }
        }
    }''')
    closed,tasks,opened,alltasks=subprocess.check_output(['java',str(source)],text=True).splitlines()
    path=Path(tmp)/'queue.db'
    con=sqlite3.connect(path)
    con.executescript("CREATE TABLE lane(lane INTEGER PRIMARY KEY,desired_issue TEXT,served_issue TEXT,active_task_id TEXT);CREATE TABLE task(candidate_id TEXT,available_at INT);")
    con.executemany('INSERT INTO lane VALUES(?,?,?,?)',[(lane,'008','008' if lane in [0,2,3,13] else '007','' if lane in [0,2,3,13] else 'paused') for lane in range(22)])
    con.executemany('INSERT INTO task VALUES(?,?)',[('lane:18',1),('lane:21',2)])
    con.commit();con.close()
    con=sqlite3.connect(path)
    reviewed=re.search(r'SELECT COUNT\(\*\) FROM "\+ResearchTaskQueueR967.LANE\s*\+"( WHERE served_issue[^"]+)',s).group(1)
    def count(where):return con.execute('SELECT COUNT(*) FROM lane'+reviewed+where,('008',)).fetchone()[0]
    def wake(where):return con.execute('SELECT MIN(available_at) FROM task WHERE 1'+where).fetchone()[0]
    check(count(closed)==4 and wake(tasks)==None,'old-only restart woke disabled lanes')
    check(count(opened)==4 and wake(alltasks)==1,'paused work lost')
    for lane in [0,2,3,13]:
        con.execute('UPDATE lane SET active_task_id="todo" WHERE lane=?',(lane,))
        con.execute('INSERT INTO task VALUES(?,10)',('lane:'+str(lane),))
        check(count(closed)==3 and wake(tasks)==10,'mixed queue')
        con.rollback()
    con.execute('DELETE FROM task')
    con.execute("INSERT INTO task VALUES('lane:13',20)")
    check(wake(tasks)==20,'training-only queue')
    con.close()
    print(json.dumps(dict(restart=True,legacyOnlyWake=False,openCount=22,closedLanes=[0,2,3,13],trainingOnlyWake=True,scope='extracted Java policy + SQLite queue fixture + static branch checks')))
