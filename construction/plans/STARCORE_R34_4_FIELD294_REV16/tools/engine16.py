"""Construct only in-memory cases. Use JDK 21, 296 baseline and 294 report. No app writes."""
from pathlib import Path
import sqlite3, subprocess, json, hashlib, tempfile, argparse, re, datetime, collections
def require(x):
    if not x: raise ValueError('engine baseline or replay changed')
def digest(b):return hashlib.sha256(b).hexdigest()
def section(t,i,k=None):return '\n'.join(t.splitlines()[i-1:k])+'\n'
def ordinal(i):
    return datetime.datetime.strptime(i[:8],'%Y%m%d').toordinal()*1440+int(i[8:])
def history(tab,src):
    def table(name,field):
        items=tab[name]; y={r[field]:r for r in items}
        require(len(y)==len(items));return y
    d=table('draws','issue')
    t=table('v57_settlement_task_r36','target_issue')
    c=table('v57_draw_canonical_r811','target_issue')
    raw=src['DevelopmentProductionCP12']
    sql=section(raw,152,152).split('rawQuery("')[1].split('",new String')[0]
    sql=sql.replace('"+DbHelper.TABLE_DRAWS+"','draws').replace('"+DbHelper.TABLE_R36_SETTLEMENT_TASK+"','v57_settlement_task_r36')
    db=sqlite3.connect(':memory:')
    db.executescript('CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER);CREATE TABLE v57_settlement_task_r36(target_issue TEXT PRIMARY KEY,status TEXT);')
    db.executemany('INSERT INTO draws VALUES(?,?)',[(i,v['dirty'])for i,v in d.items()])
    db.executemany('INSERT INTO v57_settlement_task_r36 VALUES(?,?)',[(i,v['status'])for i,v in t.items()])
    periods=sorted(d);rows=[];longest=clean=streak=done=0;probes=collections.Counter()
    for k,i in enumerate(periods):
        dr=d[i];a=c.get(i,{})
        n=ordinal(i)
        if k and n!=last+1:clean=done=0
        last=n
        sha=digest('|'.join(['R815_DRAW_V2',i]+[str(int(dr['n'+str(j)])) for j in range(1,11)]).encode())
        if dr['dirty']=='0' and a.get('status')=='CONFIRMED_CANONICAL_DRAW' and a.get('canonical_draw_hash')==sha==dr['draw_hash_v2']:clean+=1
        else:clean=0
        done=done+1 if clean and t.get(i,{}).get('status')=='COMPLETED' else 0
        longest=max(longest,clean);streak=max(streak,done)
        for h in (20,500):
            size=h+421
            if clean>=size:
                z=db.execute(sql,(periods[k-size+1],i)).fetchone()
                probes[str(h)+'_eligibleBeforeSettlementCheck']+=1
                probes[str(h)+'_afterSettlementCheck']+=int(not z)
    db.close()
    return dict(hot=len(d),cleanLongest=longest,currentCleanSuffix=clean,completedLongest=streak,windows=probes,
        taskStatus=collections.Counter(t.get(i,{}).get('status','UNKNOWN')for i in periods))
def teachers(tab,src):
    m=src['ModernFamilyFactoryCP12'];hist=src['HistoricalTrainingReceiptCP12']
    sq=section(m,155,155).split('rawQuery("')[1].split('",new String')[0].replace('"+ResearchEvaluationRunR967.EVAL+"','evaluation')
    wq=section(hist,130,130).split('rawQuery("')[1].split('",new String')[0].replace('"+ResearchEvaluationRunR967.ALL+"','evaluation')
    db=sqlite3.connect(':memory:')
    db.executescript('''CREATE TABLE evaluation(candidate_id TEXT PRIMARY KEY,learner_id TEXT,ast TEXT,model_payload TEXT,created_at INTEGER,structural_hash TEXT,model_hash TEXT,trained_until_issue TEXT);
CREATE TABLE r952_candidate(candidate_id TEXT PRIMARY KEY,state TEXT);
CREATE TABLE r958_frozen_predraw(candidate_id TEXT,target_issue TEXT,record_hash TEXT,context_hash TEXT,captured_at INTEGER,frozen_context TEXT);
CREATE INDEX target_idx ON r958_frozen_predraw(target_issue);''')
    for j in range(4):
        cid='T'+str(j)
        db.execute('INSERT INTO r952_candidate VALUES(?,?)',(cid,'ACTIVE'))
        db.execute('INSERT INTO evaluation VALUES(?,?,?,?,?,?,?,?)',(cid,cid,'AST3:{"family":"LINEAR","position":1,"version":3}','placeholder',j,cid,cid,str([90,93,500,508][j])))
        db.executemany('INSERT INTO r958_frozen_predraw VALUES(?,?,?,?,?,?)',((cid,str(n),'r','c',n*1000-10,'placeholder')for n in range([101,101,501,509][j],522)))
    def order():return [x[0]for x in db.execute(sq,('%,"position":1,"version":3}',))]
    original=order()
    # all model/context fields are synthetic. Only the retrieval and time boundaries are replayed here.
    def count(pair,end):
        idx=list(range(end-420,end-120))+list(range(end-119,end+1))
        return sum(set(pair).issubset({r[0] for r in db.execute(wq,(str(k),str(k*1000)))}) for k in idx)
    first=count(original[:2],521)
    db.executemany('INSERT INTO r958_frozen_predraw VALUES(?,?,?,?,?,?)',(('T'+str(j),str(n),'r','c',n*1000-10,'placeholder')for j in range(4)for n in range(522,551)))
    r=dict(mobilePendingTeachers=sum(x['last_reason']=='WAIT_FROZEN_TEACHER'for x in tab['research_family_cursor_cp12']),
        mobilePredraw=len(tab['r958_frozen_predraw']),mobileEvaluation=len(tab['r967_frozen_evaluation_v2']),
        syntheticTeacherOrder=original,selectedPairOverlap=first,oldPairOverlap=count(original[-2:],521),
        newerRowsSameBoundary=count(original[:2],521),laterBoundary=count(original[:2],550))
    require(original==['T3','T2','T1','T0'] and r['oldPairOverlap']==420)
    require('String sourceIssue=saved==null?latest:saved.issue' in m and 'WAIT_BOUND_FEATURE_HISTORY' in hist)
    db.close()
    return r
def catalog(tab,src,asset):
    old=tab['research_molecule_import_checkpoint_cp12'][0]; n=int(old['material_row'])
    base=tab['research_molecule_import_cp12'][0]
    require(digest(asset)==old['source_hash']==base['source_hash'] and n==int(base['next_row']))
    m=src['ModernFamilyFactoryCP12']
    sq=section(m,41,41).split('rawQuery("')[1].split('",new String')[0]
    revision=re.search('REVISION="([^"]+)"',src['ModernSeedFactoryCP12'])[1]
    db=sqlite3.connect(':memory:')
    db.execute('CREATE TABLE research_molecule_seed_v2(seed_hash TEXT PRIMARY KEY,source_seed_id TEXT,source_hash TEXT,graph_json TEXT,position INTEGER,state TEXT,compiler_revision TEXT)')
    rows=[]
    for b in asset.splitlines():
        x=json.loads(b)
        data=json.dumps(x['graph'],sort_keys=True,ensure_ascii=False,separators=(',',':'))
        require(digest(data.encode())==x['graphHash'])
        rows.append((x['graphHash'],x['seedId'],x['sourceSha256'],data,x['graph']['position'],'VALIDATED',revision))
    require(len(rows)==4200 and 'int position=variant%10+1' in m and 'int digit=variant%10;' in m)
    def pick():
        return [db.execute(sq,(revision,str(i%10+1),str(i//10))).fetchone()[0] for i in range(40)]
    db.executemany('INSERT INTO research_molecule_seed_v2 VALUES(?,?,?,?,?,?,?)',rows[:n])
    before=pick()
    db.executemany('INSERT INTO research_molecule_seed_v2 VALUES(?,?,?,?,?,?,?)',rows[n:])
    after=pick()
    cases=[]
    for k in range(10,40,10):
        out=before[:k]+after[k:]
        cases.append(dict(switchAfter=k,unique=len(set(out)),duplicates=40-len(set(out))))
    db.close()
    return dict(catalogRows=len(rows),reconstructedPrefix=n,perPosition=collections.Counter(str(r[4])for r in rows[:n]),
        changesForSameSlot=sum(a!=b for a,b in zip(before,after)),fullSelectedByOneFamily=len(set(after)),
        fiveLabelsUniqueSources=len(set(after*5)),positionAndAddedDigitPairs=len(set((i%10+1,i%10)for i in range(40))),growingCatalog=cases,
        pendingBeforeCheckpoint=sum(x['last_reason']=='WAIT_MOLECULE_CATALOG_VERIFICATION'and int(x['updated_at'])<int(old['updated_at']) for x in tab['research_family_cursor_cp12']))

def java(source,src):
    pkg='com.ethk3.novaonepro'
    pre='package '+pkg+';\n'
    imports=pre+'import java.util.*;import java.io.*;import java.security.*;import java.nio.*;import java.nio.charset.StandardCharsets;import '+pkg+'.CandidateCompilerR952.*;\n'
    def read(name,start,end=None):return section(src[name],start,end)
    def cc(a,b):return read('CandidateCompilerR952',a,b)
    def dev(a,b):return read('DevelopmentInputCP9',a,b)
    probe=r'''
class Header {String canonical="{\"bindings\":[],\"build\":\"probe\",\"game\":\"PK10\",\"revision\":\"SCDEV1\",\"scheduleRevision\":\"TARGET_ISSUE_RESOLVER_R980\",\"sourceManifestHash\":\""+"0".repeat(64)+"\"}",hash=V51ChecksumEngine.sha256(canonical);}
class DevelopmentInputCP9 {
__CODEC__
 static Split split(int n){return new Split(n,20);}
}
class TrainingCodeIdentityR964{static String SHA256="3".repeat(64);}
class DevelopmentProductionCP12 {
__HEX__
 static long dev(String inputHash){
   long seed; String actionId="1".repeat(64);
   class Ast{String structuralHash="2".repeat(64);}Ast ast=new Ast();
__DEV__
   return seed;
 }
 static long rolling(DevelopmentInputCP9.Receipt encoded){
   String[] identity={"1".repeat(64),"","2".repeat(64),""};
   String cutoff="202601010441";
__ROLL__
   return seed;
 }
}
class Test {
 static String h="0".repeat(64);
 static List<Models.Draw> rows(boolean swap){
  List<Models.Draw> list=new ArrayList<>();
  for(int i=1;i<=441;i++){
    Models.Draw r=new Models.Draw(); r.openTime=1767225600000L+i*60000L;
    r.issue=String.format(Locale.ROOT,"20260101%04d",i);
    for(int k=0;k<10;k++)r.numbers[k]=1+(k+i)%10;
    if(i==441&&swap){int x=r.numbers[0];r.numbers[0]=r.numbers[1];r.numbers[1]=x;}
    list.add(r);
  }
  return list;
 }
 static double[] values(DevelopmentTrainerCP9.State state)throws Exception{
   var f=DevelopmentTrainerCP9.State.class.getDeclaredField("weights");f.setAccessible(true);
   return ((double[])f.get(state)).clone();
 }
 static Object[] run(List<Models.Draw> draws,long seed)throws Exception{
   var sp=DevelopmentInputCP9.split(draws.size());
   ModelKind k=ModelKind.MLP_D32_16_10;
   int[] emptyI={};double[] emptyD={};
   Modern m=new Modern(k,CandidateAstR952.Family.NEURAL,2,1,0,sp.trainN,seed,draws.get(440).issue,h,h,h,h,
      new double[1],new double[]{1},new double[Modern.expectedWeights(k,2,1,0)],emptyI,emptyD,emptyI,emptyI,emptyD,List.of());
   List<DevelopmentTrainerCP9.Row> a=new ArrayList<>();
   for(int i=sp.trainFirst;i<draws.size();i++)if(i!=sp.embargo){
     var q=draws.get(i);
     a.add(new DevelopmentTrainerCP9.Row(q.issue,h,new double[]{draws.get(i-1).numbers[0]},new boolean[]{true},q.numbers[0]));
   }
   var d=new DevelopmentTrainerCP9.Dataset(m,h,h,List.of("n0"),List.of("REJECT"),a,sp.trainN);
   var s=DevelopmentTrainerCP9.start(d);
   while(s.phase()!=DevelopmentTrainerCP9.Phase.TRAIN)DevelopmentTrainerCP9.step(d,s);
   var first=values(s);while(s.phase()!=DevelopmentTrainerCP9.Phase.VALIDATE)DevelopmentTrainerCP9.step(d,s);
   var last=values(s);long steps=s.optimizerSteps();
   var restart=DevelopmentTrainerCP9.restore(d,DevelopmentTrainerCP9.checkpoint(d,s));
   while(!s.complete())DevelopmentTrainerCP9.step(d,s);
   while(!restart.complete())DevelopmentTrainerCP9.step(d,restart);
   if(!Arrays.equals(values(restart),values(s))||!s.orderedPredictionHash().equals(restart.orderedPredictionHash()))throw new AssertionError();
   return new Object[]{first,last,steps,s.optimizerSteps(),s.selectedEpoch(),s.validationHits()};
 }
 static int diff(Object l,Object r){double[] a=(double[])l,b=(double[])r;int n=0;for(int i=0;i<a.length;i++)if(a[i]!=b[i])n++;return n;}
 public static void main(String[] args)throws Exception{
   var a=rows(false);var b=rows(true);var sp=DevelopmentInputCP9.split(441);
   var left=DevelopmentInputCP9.write(new ByteArrayOutputStream(),new Header(),a);
   var right=DevelopmentInputCP9.write(new ByteArrayOutputStream(),new Header(),b);
   System.out.println("indexes="+Arrays.toString(new int[]{sp.trainFirst,sp.trainEnd,sp.embargo,sp.validationFirst,sp.validationEnd}));
   if(left.inputHash.equals(right.inputHash))throw new AssertionError();
   for(int i=0;i<3;i++){
     long p=i==0?DevelopmentProductionCP12.dev(left.inputHash):i==1?DevelopmentProductionCP12.rolling(left):51L;
     long q=i==0?DevelopmentProductionCP12.dev(right.inputHash):i==1?DevelopmentProductionCP12.rolling(right):51L;
     Object[] v=run(a,p),w=run(b,q);
     System.out.println("pair"+i+"="+Arrays.toString(new Object[]{p!=q,diff(v[0],w[0]),diff(v[1],w[1]),v[2],v[3],w[3]}));
   }
 }
}
'''
    probe=probe.replace('__CODEC__',dev(11,11)+dev(44,47)+dev(74,84)+dev(91,97)+dev(100,102))
    probe=probe.replace('__HEX__',read('DevelopmentProductionCP12',443,443)).replace('__DEV__',read('DevelopmentProductionCP12',79,80)).replace('__ROLL__',read('RollingLearnerR343',171,172))
    with tempfile.TemporaryDirectory() as tmp:
        def put(name,code):(Path(tmp)/(name+'.java')).write_text(code,encoding='utf-8')
        put('V51ChecksumEngine',read('V51ChecksumEngine',1,32)+'}')
        for name in ['V50Enums','TargetIssueResolver']:put(name,src[name])
        put('Models',pre+'class Models{'+read('Models',1833,1868)+'}} class AppConfig{static String LOTTERY_CODE,API_LINE_PRIMARY; static int NUMBER_COUNT=10;static boolean isValidNumber(int n){return n>=1&&n<=10;}} class DatabaseCoordinator{static String GAME_CODE;}')
        put('CandidateAstR952',pre+'class CandidateAstR952{'+read('CandidateAstR952',14,15)+read('CandidateAstR952',59,71)+'}')
        put('CandidateCompilerR952',imports+'class CandidateCompilerR952{'+cc(74,159)+cc(167,176)+cc(232,317)+cc(495,501))
        put('DevelopmentTrainerCP9',pre+(read('DevelopmentTrainerCP9',2,200)+read('DevelopmentTrainerCP9',202)).replace(pkg+'.r952.CandidateCompilerR952',pkg+'.CandidateCompilerR952'))
        put('Test',imports+probe)
        subprocess.run(['javac','-encoding','UTF-8','-nowarn','-d',tmp,*sorted(Path(tmp).glob('*.java'))],check=True)
        out=subprocess.check_output(['java','-cp',tmp,pkg+'.Test'],text=True)
    parsed={k:json.loads(v)for k,v in (item.split('=',1)for item in out.splitlines())}
    require(parsed['pair0'][1]>0 and parsed['pair1'][1]>0 and parsed['pair2'][:3]==[False,0,0])
    return dict(splitZeroBased=parsed['indexes'],columns=['seedChanged','differentInitialWeights','differentWeightsBeforeValidation1','stepsAtValidation1','totalStepsA','totalStepsB'],dev=parsed['pair0'],rolling=parsed['pair1'],fixedSeed=parsed['pair2'],restartMatched=6)

def main(root,field):
    j=root/'app/src/main/java/com/ethk3/novaonepro'
    paths=[j/'r952'/(k+'.java')for k in ['ModernFamilyFactoryCP12','ModernSeedFactoryCP12','DevelopmentProductionCP12','HistoricalTrainingReceiptCP12','DevelopmentInputCP9','DevelopmentTrainerCP9','CandidateCompilerR952','CandidateAstR952','RollingLearnerR343']]
    paths+=[j/(k+'.java')for k in ['Models','TargetIssueResolver','V50Enums','V51ChecksumEngine']]
    src={p.stem:p.read_text(encoding='utf8')for p in paths}
    data=(field/'DIAGNOSTIC_SCOPE.json').read_bytes()
    t={x['table']:x['rows'] for x in json.loads(data)['recentEvidence']}
    return dict(scope='294 aggregate + 296 isolated Java and SQL; no device or qualification',javaSha256={p.name:digest(p.read_bytes())for p in paths},
       reportScopeSha256=digest(data),EN01=history(t,src),EN02=teachers(t,src),EN03=java(root,src),EN04=catalog(t,src,(root/'app/src/main/assets/research/cp4_molecule_seeds.jsonl').read_bytes()))
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for k in ('source','field'):p.add_argument('--'+k,type=Path,required=True)
    a=p.parse_args();print(json.dumps(main(a.source,a.field),ensure_ascii=False,indent=2,sort_keys=True))
