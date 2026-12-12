"""Audit CP12, typed transfer, R930 and SU2. No database writes outside isolated SQLite."""
import argparse,collections as C,hashlib,json,re,sqlite3,subprocess,tempfile
from pathlib import Path
def check(q):
    if not q:raise ValueError('unexpected source or report')
def h(b):return hashlib.sha256(b).hexdigest()
def quoted(s):return re.findall(r'"([^"]+)"',s)
def lines(s,a,b):return '\n'.join(s.splitlines()[a-1:b])
def field294(root,field,J):
    rows={x['table']:x['rows'] for x in json.loads((field/'DIAGNOSTIC_SCOPE.json').read_bytes())['recentEvidence']}
    u=json.loads((field/'UPGRADE_DIAGNOSIS.json').read_bytes())['capabilityRepairR32']['rows']
    gaps={x['id']:x['firstKnownGap'] for x in u if x['id'].startswith('MATRIX:')}
    data=json.loads((field/'R30_REPORT.json').read_bytes())['snapshotWatermark']['tables']
    tensor=re.findall(r'contract\("R930:([A-Z_]+)","([^"]+)","([^"]+)","([^"]+)"\)',J('strategyv2/MatrixTensorR30R1'))
    check(len(tensor)==19 and {f'MATRIX:R930:{x[0]}' for x in tensor}|{'MATRIX:SU2:LEARNED_FACTOR_TEACHER_CHECKPOINT'}==set(gaps))
    matrix=J('r952/MatrixProjectionCP12')
    types=re.findall(r'\w+Matrix',matrix.split('enum Type {')[1].split('}')[0])
    source=lines(J('r952/MatrixSourceRouterCP12'),61,67)
    specs=rows['research_matrix_spec_cp12']; cps=rows['research_matrix_checkpoint_v2']
    earliest=min(x['issue'] for x in rows['draws'])
    detail={}
    for name in types:
        sample=[x for x in cps if x['matrix_type']==name]
        branch=next((line.split('input=')[1].split('(')[0] for line in source.splitlines() if 'case '+name+':' in line),'EVENT')
        detail[name]=dict(specs=sum(x['matrix_type']==name for x in specs),checkpoints=len(sample),
            source=branch,samples=[int(x['sample_count'])for x in sorted(sample,key=lambda x:x['matrix_id'])],
            beforeEarliestHot=sum(x['through_issue']<earliest for x in sample))
    check(len(types)==20 and all(x['matrix_type'] in types for x in specs+cps))
    index={x['matrix_id']:x for x in specs}
    matched=sum(x['matrix_id'] in index and all(x[k]==index[x['matrix_id']][k] for k in ('matrix_type','partition_key','schema_hash','window_size')) and x['feature_manifest_hash']==index[x['matrix_id']]['spec_manifest_hash'] for x in cps)
    result=dict(cp12=detail,metadataMatched=matched,cp12Total=[len(specs),len(cps)],regimeReceipts=len(rows['research_matrix_regime5_cp12']),pairRows=len(rows['research_fixed_pair_r932']),
        binaryUnavailable=sum(str(x['payload']).startswith('[BINARY_PAYLOAD_NOT_INCLUDED') for x in cps),
        matrixGaps=gaps,registeredOutputs={k:data[k]['rows'] for k in ['research_matrix_snapshot_r930','su2_matrix_snapshot']},tensorContracts=tensor)
    a=rows['research_atom_catalog_import_cp12'][0];b=rows['research_molecule_import_checkpoint_cp12'][0]
    ar=(root/'app/src/main/assets/cp4_atom_registry.jsonl').read_bytes()
    br=(root/'app/src/main/assets/research/cp4_molecule_seeds.jsonl').read_bytes()
    check(h(ar)==a['asset_sha256']==a['prefix_sha256'] and h(br)==b['source_hash']==b['scan_prefix'])
    count=int(b['material_row']);check(h(br[:int(b['material_offset'])])==b['material_prefix'])
    atoms=[json.loads(x)for x in ar.splitlines()];seeds=[json.loads(x)for x in br.splitlines()]
    atomids={x['atomId']:x['spec']['position'] for x in atoms}
    check(len(atomids)==len(atoms)==int(a['expected_rows']) and len(seeds)==int(b['scan_row']))
    for x in seeds:
        g=x['graph'];check(x['graphHash']==h(json.dumps(g,sort_keys=True,separators=(',',':'),ensure_ascii=False).encode()))
        for y in g['nodes']:
            if y['op']=='ATOM':check(atomids[y['atomId']]==g['position'])
    ages=[int(b['updated_at'])-int(x['updated_at']) for x in rows['research_family_cursor_cp12'] if x['last_reason']=='WAIT_MOLECULE_CATALOG_VERIFICATION']
    factory=J('r952/ModernFamilyFactoryCP12')
    q=quoted(lines(factory,41,41))[0]
    check('variant/10' in lines(factory,41,41) and 'LIMIT=40' in factory and 'variant%10+1' in factory)
    def visits(n):
        db=sqlite3.connect(':memory:')
        db.execute('create table research_molecule_seed_v2(seed_hash text,source_seed_id text,source_hash text,graph_json text,compiler_revision text,state text,position integer)')
        db.executemany("insert into research_molecule_seed_v2 values (?,?,?,?,'compiled','VALIDATED',?)",[(x['graphHash'],x['seedId'],x['sourceSha256'],'{}',x['graph']['position'])for x in seeds[:n]])
        z={db.execute(q,('compiled',str(i%10+1),str(i//10))).fetchone()[0] for i in range(40)}
        db.close();return z
    def cardinality(picked):
        values=[x['graph'] for x in seeds if x['graphHash'] in picked]
        return dict(uniqueSeeds=len(values),referencedAtoms=len({t['atomId']for y in values for t in y['nodes'] if t['op']=='ATOM'}),
                    operatorSequences=len({tuple(n['op']for n in y['nodes'])for y in values}))
    first=visits(count);allseeds=visits(len(seeds))
    result['MX05']=dict(atomRows=len(atoms),seedRows=len(seeds),prefixRows=count,matchedPrefixBytes=int(b['material_offset']),
       firstCounts=C.Counter(x['graph']['position']for x in seeds[:count]),olderWaitMs=sorted(ages),slices=[cardinality(first),cardinality(allseeds),cardinality({x['graphHash'] for x in seeds})],both=len(first&allseeds))
    return result

def queries(J):
    atom=J('strategyv2/AtomPublicationStoreR31');ctx=J('strategyv2/ResearchContextR30R1')
    q=quoted(lines(atom,207,209));q=q[0]+'r342_typed_generation_rule'+''.join(q[1:])
    db=sqlite3.connect(':memory:');db.execute(quoted(lines(atom,25,25))[0])
    for i in range(1,9):
        db.execute('insert into r342_typed_generation_rule values (?,?,?,?,?,?,?,?,?)',(str(i)*64,'a'*64,'b'*64,1,'abi',1,10,'fixture',i))
    rows=[x[0][0] for x in db.execute(q,('abi','c'*64,'20'))]
    check(rows==list('8765') and ctx.count('typedRulesR342.get(0)')==2)
    typed=J('strategyv2/TypedGenerationRuleR342');check('variants.size() < 2' in typed and 'mask = 1;' in typed)
    allrows=[x[0][0] for x in db.execute(q.split(' LIMIT')[0],('abi','c'*64,'20'))]
    db.close()
    router=J('r952/MatrixSourceRouterCP12')
    q1=quoted(lines(router,131,131))[0]
    q2=lines(router,152,152).split('="')[1].split('";')[0]
    for constant,value in [('TABLE_R36_SETTLEMENT_TASK','v57_settlement_task_r36'),('TABLE_DRAWS','draws')]:
        check(constant+' = "'+value+'"' in J('DbHelper'));q2=q2.replace('"+DbHelper.'+constant+'+"',value)
    db=sqlite3.connect(':memory:')
    db.executescript('''
    CREATE TABLE research_matrix_checkpoint_v2(matrix_id,through_issue);
    CREATE TABLE research_matrix_input_cp12(matrix_id,source_issue);
    CREATE TABLE research_fixed_pair_r932(window_id,target_issue,candidate_hash,position,n1,n2,n3,selected_hit_p,calibration_hash,frozen_at,candidate_hit,settled_at);
    CREATE TABLE research_fixed_window_r932(window_id,structural_hash,formal_plan_revision);
    CREATE TABLE research_cp4_window_binding(window_id,plan_hash,lifetime_id,first_issue,last_issue,stage);
    CREATE TABLE research_cp4_frozen_lifetime(lifetime_id,identity_hash,first_issue,last_issue);
    CREATE TABLE v57_settlement_task_r36(target_issue,settlement_hash,completed_at,status);
    CREATE TABLE draws(issue,open_time,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,dirty);
    ''')
    a,b='202612120001','202612120002'
    for k in [a,b]:
        db.execute('insert into v57_settlement_task_r36 values(?,?,?,?)',(k,'c'*64,115,'COMPLETED'))
    db.execute('insert into draws values(?,100,1,2,3,4,5,6,7,8,9,10,0)',(b,))
    for v in ('a','b'):
        db.execute('insert into research_fixed_window_r932 values(?,?,?)',(v,v*64,'R967_FORMAL_PLAN_V1'))
        db.execute('insert into research_cp4_window_binding values(?,?,?,?,?,1)',(v,'d'*64,v,a,b))
        db.execute('insert into research_cp4_frozen_lifetime values(?,?,?,?)',(v,'e'*64,a,b))
        for k in [a,b]:
            db.execute('insert into research_fixed_pair_r932 values(?,?,?,1,1,2,3,0.4,?,50,1,110)',(v,k,h((k+v).encode()),'f'*64))
    args=('a'*64,'b'*64,'1'*64,'1'*64)
    visits=[db.execute(q1,args).fetchone()[0] for _ in range(4)]
    def count(k):return sum(len(list(db.execute(q2,(v*64,k)))) for v in 'ab')
    check(visits==[a]*4 and count(a)==0 and count(b)==2)
    control=db.execute(q1.replace('ORDER BY a.target_issue','AND a.target_issue>? ORDER BY a.target_issue'),(*args,a)).fetchone()[0]
    result=dict(MX01=dict(returned=rows,lookups=ctx.count('typedRulesR342.get(0)'),selectedIfAllValid=rows[0],eligiblePastFourIfFirstPageInvalid=allrows[4:]),MX03=dict(attempts=len(visits),sameOldest=len(set(visits))==1,rowsOld=count(a),rowsLater=count(b),keysetReachesLater=control==b))
    db.close();return result

def jvm(root,J):
    with tempfile.TemporaryDirectory() as z:
        temp=Path(z)
        src=root/'app/src/main/java/com/ethk3/novaonepro'
        tensors=J('strategyv2/MatrixTensorR30R1')
        (temp/'MatrixTensorR30R1.java').write_text(lines(tensors,1,46)+'\n}')
        research=J('strategyv2/MatrixResearchR30R1');ctx=J('strategyv2/ResearchContextR30R1')
        method=lines(research,42,77)
        method=method[:method.index('        try{t=producer.produce();')]+'        t=producer.produce();\n'+method[method.index('        if(t==null)'):]
        snippet=lines(research,11,36)+method+'\n'+lines(ctx,263,267)
        (temp/'Types.java').write_text('package com.ethk3.novaonepro; class Models{static class Draw{String issue;long openTime;boolean isValid(){throw new AssertionError();}}} class AppConfig{static String LOTTERY_CODE;} class DatabaseCoordinator{static String GAME_CODE;}')
        code=r'''package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import com.ethk3.novaonepro.r952.*;
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;
class Probe {
 final Map<String,Map<String,Object>> frames=new HashMap<>();
 void use(String name){if(!name.equals("MATRIX:NUMBER_POSITION_COMPATIBILITY"))throw new AssertionError();}
 @SuppressWarnings("unchecked") void axisTest(int mode)throws Exception{
  String kind="NUMBER_POSITION_COMPATIBILITY",id=StatsR27.sha256("dataset");
  List<String> fields=labels("position",10);
  double[][] vals=new double[10][10];long[][] nn=new long[10][10];
  for(int j=0;j<10;j++)for(int k=0;k<10;k++){vals[j][k]=0.1;nn[j][k]=300;}
  for(int j=0;j<10;j++){
   vals[j][0]+=j==0?.045:-.005;
   for(int k=1;k<10;k++)vals[j][k]-=(vals[j][0]-.1)/9;
  }
  if(mode==1){
   Collections.swap(fields,0,1);
   for(int j=0;j<10;j++){double d=vals[j][0];vals[j][0]=vals[j][1];vals[j][1]=d;}
  }
  Map<String,Object> det=new HashMap<>();det.put("calendarIssues",mode==2?2:300);
  if(mode==2){vals[0][0]=7;det.put("unitR31","SECONDS");}
  MatrixTensorR30R1.Tensor t=new MatrixTensorR30R1.Tensor(kind,"SELECT",id,id,"202611020400","202611020401",1,labels("number",10),fields,vals,nn,det);
  OutcomeR31 o=produceR31(kind,false,id,1,()->t);
  frames.put("MATRIX:"+kind,(Map<String,Object>)JsonR27.parse(t.payload));
  System.out.println(o.status+" "+position(new StatsR27.SplitMix(0),10));
 }
 static void regimes(){
  Spec spec=new Spec(Type.ConditionalTransitionMatrix,"position:1|lag:1|regime:1|regimePolicy:"+hash("CP12_ATOM_REGIME_ARGMAX5_V1"),50,hash("test"));
  State full=empty(spec),partial=empty(spec);
  try(AtomWindowCP4 w=new AtomWindowCP4(new MemoryBudgetCP4(16L<<20))){
   for(int i=1;i<=150;i++){
    if(i>100){
     int best=-1,j=0;double hi=-1;
     for(String name:new String[]{"LOW_ENTROPY","HIGH_ENTROPY","TRENDING","MEAN_REVERTING","DRIFTING"}){
      AtomEvaluatorCP4.Result r=AtomEvaluatorCP4.evaluate(new AtomEvaluatorCP4.Spec("REGIME_SCORE",50,0,0,0,0,0,0,0,.5,name),w,null,i);
      if(!r.present)throw new AssertionError(r.reason);
      if(r.value>hi){hi=r.value;best=j;}j++;
     }
     if(best!=1)throw new AssertionError("not high entropy");
     Sample row=new Sample(i,0,(i-1)%10,i%10,best,0,0,0,0,0);
     apply(full,i,row,null);if(i>=141)apply(partial,i,row,null);
    }
    w.append(i,i%10);
   }
  }
  for(State original:new State[]{full,partial}){
   State s=decode(spec,encode(original));Map<String,double[]> m=metrics(s);
   System.out.println(s.throughOrdinal()+" "+s.samples()+" "+m.get("rowSupport1_9")[0]+" "+m.get("row1_9")[0]);
  }
 }
 public static void main(String[] args)throws Exception{regimes();for(int j=0;j<3;j++)new Probe().axisTest(j);}
'''
        (temp/'Probe.java').write_text(code+snippet+'\n}')
        files=['TargetIssueResolver','V50Enums','strategyv2/StatsR27','strategyv2/JsonR27','r952/MatrixMetricsCP11','r952/MatrixProjectionCP12','r952/AtomWindowCP4','r952/AtomEvaluatorCP4','r952/MemoryBudgetCP4']
        subprocess.run(['javac','-encoding','UTF-8','-d',temp,*[src/(name+'.java') for name in files],*temp.glob('*.java')],check=True)
        out=subprocess.check_output(['java','-cp',temp,'com.ethk3.novaonepro.strategyv2.Probe']).decode().splitlines()
        check(out[2:]==['PRODUCED 1','PRODUCED 2','PRODUCED 1'])
        return dict(MX02=dict(full=out[0].split(),partial=out[1].split()),MX04=out[2:])
def main():
    args=argparse.ArgumentParser()
    for k in ['source','field']:args.add_argument('--'+k,type=Path,required=True)
    p=args.parse_args();hashes={}
    def J(name):
        raw=(p.source/'app/src/main/java/com/ethk3/novaonepro'/(name+'.java')).read_bytes()
        hashes[name]=h(raw);return raw.decode()
    result=field294(p.source,p.field,J)
    for key in ['TargetIssueResolver','V50Enums','strategyv2/StatsR27','strategyv2/JsonR27','r952/MatrixMetricsCP11','r952/AtomWindowCP4','r952/AtomEvaluatorCP4','r952/MemoryBudgetCP4','r952/MatrixHistoricalDrawCP12','r952/MatrixBindingsCP12','r952/AtomRegimePolicyCP12','FrozenCandidateAdapterR958','r952/ModernSeedFactoryCP12','strategyv2/MatrixRegistryR30','strategyv2/MatrixEvidenceR30R1']:J(key)
    result.update(queries(J));result.update(jvm(p.source,J));result['files']=hashes
    print(json.dumps(result,ensure_ascii=False,indent=2,sort_keys=True))
if __name__=='__main__':main()
