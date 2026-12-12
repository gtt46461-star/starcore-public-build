"""W06–W07. Two SQL cutoffs, atom budget, crossover source probe. --android adds the full compiler test."""
from pathlib import Path as P
import collections, argparse, sqlite3, tempfile, hashlib, json, re, subprocess, sys, shutil, os
D=P(__file__).resolve().parent
J=P("app/src/main/java/com/ethk3/novaonepro")
F='ResearchFeedbackCP12.java'
M='r952/MutationGraphCP12.java'
E='r952/EvolutionControllerR952.java'
def require(v,k):
    if not v:raise ValueError(k)
def dig(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def extract(src,token):
    m=re.search(r'rawQuery\("('+re.escape(token)+r'[^"]+)"',src)
    require(m,token);return m.group(1)
def cutoff(old,new):
    con=sqlite3.connect(':memory:')
    con.executescript("""
      CREATE TABLE research_action_v2(action_id PRIMARY KEY,finding_id,state);
      CREATE TABLE research_finding_v2(finding_id PRIMARY KEY,candidate_version);
      CREATE TABLE research_action_input_boundary_cp12(action_id PRIMARY KEY,source_issue TEXT NOT NULL);
      CREATE TABLE research_cp4_frozen_lifetime(lifetime_id PRIMARY KEY,candidate_key);
      CREATE TABLE r967_frozen_candidate_all(candidate_id PRIMARY KEY,learner_id);
      CREATE TABLE r952_candidate(candidate_id PRIMARY KEY,ast,created_issue TEXT NOT NULL,state);
      CREATE TABLE research_result_v2(action_id,verdict);
      INSERT INTO research_finding_v2 VALUES ('f','v');
      INSERT INTO research_cp4_frozen_lifetime VALUES ('v','algorithm:frozen');
      INSERT INTO r967_frozen_candidate_all VALUES ('frozen','parent');
      INSERT INTO r952_candidate VALUES ('parent','AST3:{"family":"LINEAR"}','202612010100','ACTIVE');
    """)
    queries=[(extract(x,'SELECT COUNT(*) FROM research_action_v2 a JOIN research_finding_v2'),extract(x,'SELECT COUNT(*) FROM r952_candidate WHERE ast LIKE')) for x in (old,new)]
    def sample():
        v=[]
        for first,second in queries:
            row=[]
            for sql,args in [(first,['AST3:%"family":"LINEAR"%','202612010100']),(second,['AST3:%"family":"TREE"%'])]:
                if sql.count('?')==len(args)+1:args.append('202612010104')
                row.append(con.execute(sql,args).fetchone()[0])
            v.append(row)
        return v
    def add(i):
        con.execute("INSERT INTO research_action_v2 VALUES (?,'f','NO_OP')",(i,))
        con.execute('INSERT INTO research_action_input_boundary_cp12 VALUES (?,?)',(i,'20261201010'+str(i)))
    for i in (2,4):add(i)
    start=sample()
    add(5)
    con.execute("""INSERT INTO r952_candidate VALUES ('later','AST3:{"family":"TREE"}','202612010105','ACTIVE')""")
    late=sample()
    con.execute("""INSERT INTO r952_candidate VALUES ('on_boundary','AST3:{"family":"TREE"}','202612010104','ACTIVE')""")
    add(1)
    current=sample()
    con.execute("UPDATE research_action_v2 SET state='EVALUATED' WHERE action_id=2")
    con.execute("INSERT INTO research_result_v2 VALUES (2,'CONFIRMED')")
    residual=sample()
    con.close()
    require(start==[[2,0],[2,0]] and late==[[3,1],[2,0]] and current==[[4,2],[3,1]] and residual==[[3,2],[2,1]],'cutoff control')
    return dict(order='[base, patched] x [unconfirmed actions, TREE count]',before=start,afterFutureAppend=late,afterVisibleAppend=current,afterLaterStateChange=residual,asOfStateReplay='NOT_FIXED_BY_SOURCE_BOUND')
def registry(app):
    src=(app/J/E).read_text()
    require('ORDER BY a.atom_id LIMIT 4097' in src and 'result.size() >= 4096 || bytes > byteLimit' in src and 'Math.min(4L<<20,RuntimeMemoryGuardR811.algorithmAtomMatrixBudget().limit/2)' in src,'registry policy')
    require('Math.min(16L<<20,maxMemory/16)' in (app/J/'r952/MemoryBudgetCP4.java').read_text(),'heap')
    sql=src.split('String ELIGIBLE_ATOMS = ',1)[1].split(';',1)[0].replace('"+LongCandidateLifecycleR81.SPEC+"','research_long_spec_source_r81').replace('"+LongScaleSummaryR80.HEAD+"','research_long_head_r80')
    sql=''.join(re.findall(r'"([^"]*)"',sql))
    con=sqlite3.connect(':memory:')
    con.executescript("""CREATE TABLE research_atom_spec_v2(atom_id TEXT PRIMARY KEY,spec_hash,params_json,output_type,min_history,missing_policy,state,position,spec_version);
    CREATE TABLE research_long_spec_source_r81(epoch_hash,atom_id,spec_hash);
    CREATE TABLE research_long_head_r80(epoch_hash,singleton,status);""")
    file=app/'app/src/main/assets/cp4_atom_registry.jsonl'
    with file.open() as handle:
        for line in handle:
            row=json.loads(line);s=row['spec']
            con.execute("INSERT INTO research_atom_spec_v2 VALUES (?,?,?,?,?,?,?,?,?)",(row['atomId'],row['specHash'],json.dumps(s,separators=(',',':'),sort_keys=True,ensure_ascii=False),row['outputType'],row['minimumHistory'],row['missingPolicy'],row['state'],s['position'],s['version']))
    def budget(pos,mb):
        total=min(16<<20,(mb<<20)//16);lease=min(4<<20,(total-total//2)//2)
        cost=0
        for k,row in enumerate(con.execute(sql+' ORDER BY a.atom_id LIMIT 4097',(pos,)),1):
            cost+=len(row[2].encode('utf-16le'))+512
            if k>4096 or cost>lease:return [k,cost,'WAIT']
        return [k,cost,'FIT']
    tests={str(n):[budget(pos,n) for pos in range(1,11)] for n in (96,128,256)}
    require([sum(x[2]=='FIT' for x in group) for group in tests.values()]==[0,10,10],'lease control')
    require(all(x[0]==2522 for x in tests['256']),'asset population')
    # Shape-only capacity fixture. Extra IDs are not valid new atom implementations.
    con.executemany("INSERT INTO research_atom_spec_v2 SELECT ?,spec_hash,params_json,output_type,min_history,missing_policy,state,position,spec_version FROM research_atom_spec_v2 WHERE position=1 AND state='DISCOVERED' AND atom_id LIKE 'ATOM2-%' LIMIT 1",[(f'Z{n:05d}',) for n in range(4097-2522)])
    expanded=budget(1,256)
    require(expanded[0]==4097 and expanded[2]=='WAIT','4k row control')
    # Frozen catalog scan reference; a shared watermark alone cannot retain lost historical states.
    con.execute('CREATE TEMP TABLE snapshot AS '+sql,(1,))
    con.execute('CREATE UNIQUE INDEX fixedKey ON snapshot(atom_id)')
    last='';seen=set();pages=0
    while True:
        rows=con.execute('SELECT atom_id FROM snapshot WHERE atom_id>? ORDER BY atom_id LIMIT 128',(last,)).fetchall()
        if not rows:break
        seen.update(rows);pages+=1;last=rows[-1][0]
    require((pages,len(seen))==(33,4097),'keyset reference')
    con.close()
    return dict(assetSha256=dig(file),atoms=25350,eligiblePerPosition=2522,positionsFitAt96_128_256MiB=[0,10,10],estimatedBytesByPosition=[r[1]for r in tests['256']],synthetic4097=expanded[-1],referencePages=pages,uniqueIds=len(seen))
def patched(a,tmp):
    for n,h in [(F,'8b21db6e6362a5161b9ebbb9ddf88ded4954640b102e41854a8bea2ef269c449'),(M,'5f5d8be8ef4671c96564358dc84582dcb82412e4a6458e7269b75115a5af4d20'),(E,'a9fde03623ead3e743dc130eb3724cdc8fd57aae7f7f61bfe3b043b929b7010e')]:
        require(dig(a.source/J/n)==dig(a.candidate/J/n)==h,'remap '+n)
        p=tmp/J/n;p.parent.mkdir(parents=True,exist_ok=True)
        shutil.copyfile(a.candidate/J/n,p)
    subprocess.run(['git','apply','--whitespace=error',D/'family19.patch'],cwd=tmp,check=True)
    old=(a.candidate/J/F).read_text();mut=(tmp/J/M).read_text()
    require('CROSSOVER_SAME_TYPE' not in old and 'FIXED_TWO_EXPERT_MIX' in old,'dispatch')
    require('transferMatrixBindingsR19(root,peer.graphSpec.canonicalObject(),mapping)' in mut and 'CROSSOVER_MATRIX_PRIMARY_UNREACHABLE' in mut,'matrix')
    return cutoff(old,(tmp/J/F).read_text())
def main():
    ap=argparse.ArgumentParser()
    for arg in ['source','candidate','field','plan','android','classes']:ap.add_argument('--'+arg,type=P,required=arg not in ('android','classes'))
    a=ap.parse_args()
    d=json.loads((a.field/'DIAGNOSTIC_SCOPE.json').read_bytes())
    field={x['table']:x for x in d['recentEvidence']}
    act=field['research_action_v2'];atoms=field['research_atom_spec_v2']
    require(act['complete'] and len(act['rows'])==7 and all(x['operator']=='CREATE'for x in act['rows']),'action baseline')
    require(atoms['totalRows']==25350 and atoms['exportedRows']==5000 and not atoms['complete'],'sample')
    del d,field
    with tempfile.TemporaryDirectory() as temp:
        tmp=P(temp)
        output=dict(sourceCutoff=patched(a,tmp),registry=registry(a.candidate),field=dict(create=7,crossover=0,atomRowsExported=5000),patchSha256=dig(D/'family19.patch'),scope='SOURCE_SQL_AND_CAPACITY_FIXTURES_NOT_DEVICE',java='SEPARATE_RUN')
        if a.android:
            from compile19 import verify
            output['java']=verify(a,tmp)
        print(json.dumps(output,indent=2,sort_keys=True))
if __name__=='__main__':main()
