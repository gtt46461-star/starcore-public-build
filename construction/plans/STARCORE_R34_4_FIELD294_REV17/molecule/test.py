"""W07 MX05. Re-run the production seed query and bindings on the original catalog."""
import argparse, hashlib, json, sqlite3, re, subprocess, tempfile
from pathlib import Path

FAMILIES=['LINEAR','LOGISTIC','TREE','NEURAL','HYBRID']
def check(ok,message):
    if not ok: raise AssertionError(message)
def run(root,work):
    app=root/'app/src/main'
    java=app/'java/com/ethk3/novaonepro/r952'
    factory=(java/'ModernFamilyFactoryCP12.java').read_text()
    imports=(java/'ModernSeedFactoryCP12.java').read_text()
    registry=(java/'ResearchMigrationRegistryR952.java').read_text()
    asset=(app/'assets/research/cp4_molecule_seeds.jsonl').read_bytes()
    check(hashlib.sha256(asset).hexdigest()==re.search(r'ASSET_SHA="([a-f0-9]{64})"',imports)[1],'asset drift')
    rev=re.search('String REVISION="([^"]+)"',imports)[1]
    creation=re.search('CREATION="([^"]+)"',factory)[1]
    ddl=json.loads(next(x for x in registry.splitlines() if 'CREATE TABLE IF NOT EXISTS research_molecule_seed_v2(' in x).strip().rstrip(','))
    creationDDL=next(x for x in factory.splitlines() if 'CREATE TABLE IF NOT EXISTS "+CREATION+"(' in x).strip()[len('db.execSQL('):-2]
    select=factory.split('guardVerifiedPrefixR343(db);',1)[1].split('try(Cursor c=db.rawQuery(',1)[1].split(')){',1)[0]
    # Run both the original OFFSET variant and the candidate anti-join without translating their parameters.
    probe='''import java.util.*;
class Probe {
 enum Family{'''+','.join(FAMILIES)+'''}
 static final String REVISION="'''+rev+'''",CREATION="'''+creation+'''";
 static void rawQuery(String sql,String[] args){System.out.println(sql+"\\t"+String.join("\\t",args));}
 public static void main(String[] unused){
  System.out.println('''+creationDDL+''');
  for(Family family: Family.values()) for(int variant=0;variant<40;variant++){
   int position=variant%10+1;
   rawQuery('''+select+''');
  }
 }
}'''
    (work/'Probe.java').write_text(probe)
    generated=subprocess.check_output(['java',str(work/'Probe.java')],text=True).splitlines()
    check(len(generated)==201,'query count')
    db=sqlite3.connect(work/'db.sqlite')
    db.executescript(ddl)
    db.execute(generated[0])
    rows=[]
    for line in asset.splitlines():
        entry=json.loads(line)
        graph=entry['graph']
        raw=json.dumps(graph,sort_keys=True,ensure_ascii=False,separators=(',',':'))
        check(hashlib.sha256(raw.encode()).hexdigest()==entry['graphHash'],'graph drift')
        rows.append((entry['graphHash'],entry['seedId'],graph['position'],raw,rev,entry['sourceSha256']))
    check(len(rows)==4200,'size')
    def put(a,b):
        db.executemany("INSERT INTO research_molecule_seed_v2 VALUES(?,?,?,?,'SCALAR','VALIDATED',?,?,NULL,1)",rows[a:b])
    def lookup(fam,i):
        sql,*args=generated[1+FAMILIES.index(fam)*40+i].split('\t')
        selected=db.execute(sql,args).fetchone()
        if selected is None:return None
        check(json.loads(selected[3])['position']==i%10+1,'wrong position')
        return selected[0]
    def register(fam,i,h,state='REGISTERED'):
        key=fam+str(i)
        db.execute("INSERT INTO "+creation+" VALUES(?,?,?,?,?,?,?,?,?,'',1,1)",
                   (fam,h,i,'f'*64,'isolated select test','action'+key,'candidate'+key,'202612120001',state))
    def originalOrder(count,i):
        return sorted(x[0] for x in rows[:count] if x[2]==i%10+1)[i//10]
    def exercise(fam,start,stop,visited):
        for i in range(start,stop):
            h=lookup(fam,i)
            check(h and h==lookup(fam,i),'retry changes selected seed before commit')
            if h not in visited:
                register(fam,i,h)
                visited.add(h)
    put(0,1303)
    seen={fam:set() for fam in FAMILIES}
    for fam in FAMILIES:exercise(fam,0,10,seen[fam])
    old=list(db.execute('SELECT family,variant,source_hash FROM '+creation+' ORDER BY family,variant'))
    put(1303,4200)
    db.commit()
    db.close()
    db=sqlite3.connect(work/'db.sqlite')
    after=lookup('LINEAR',10)
    oldFirst=originalOrder(1303,0)
    for fam in FAMILIES:exercise(fam,10,40,seen[fam])
    check(old==list(db.execute('SELECT family,variant,source_hash FROM '+creation+' WHERE variant<10 ORDER BY family,variant')),'source replaced')
    changed={k:len(v) for k,v in seen.items()}
    db.execute('DELETE FROM '+creation)
    static=[]
    for i in range(40):
        h=lookup('LINEAR',i)
        check(h==originalOrder(4200,i),'static input identity changed')
        static.append(h)
        register('LINEAR',i,h)
    db.execute('DELETE FROM '+creation)
    excluded=[]
    for state in ('PROPOSED','HELD','NO_OP','REGISTERED'):
        register('LINEAR',0,oldFirst,state)
        excluded.append(lookup('LINEAR',10)!=oldFirst)
        db.execute('DELETE FROM '+creation)
        register('LINEAR',0,static[0],state)
        excluded.append(lookup('LINEAR',10)==static[10])
        check(lookup('TREE',0)==static[0],'blocked unrelated family')
        db.execute('DELETE FROM '+creation)
    db.execute("UPDATE research_molecule_seed_v2 SET state='RETIRED' WHERE position=1")
    check(lookup('LINEAR',0) is None,'retired source admitted')
    db.close()
    print(json.dumps(dict(uniquePerFamilyAfterGrowth=changed,staticIdentitiesPreserved=len(static),
         oldBindingsUnchanged=len(old),allStatesExcluded=all(excluded),position1Reused=oldFirst==after),sort_keys=True),flush=True)
    check(all(excluded) and oldFirst!=after and set(changed.values())=={40},'MX05 duplicate source')
    check('saved==null?prepare(db,family,variant):saved.proposal' in factory,'saved proposal priority missing')
if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('--source',type=Path,required=True)
    with tempfile.TemporaryDirectory() as tmp:run(p.parse_args().source,Path(tmp))
