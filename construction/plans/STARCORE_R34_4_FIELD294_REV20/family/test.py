"""REV20. No writes to source trees. Default is JDK 17+ and Python sqlite3 only."""
import argparse,hashlib,json,os,re,shutil,sqlite3,subprocess,tempfile
from pathlib import Path as P
D=P(__file__).resolve().parent
J=P('app/src/main/java/com/ethk3/novaonepro/r952')
E='EvolutionControllerR952.java'
M='ModernFamilyFactoryCP12.java'
ASSET='app/src/main/assets/cp4_atom_registry.jsonl'
JAVA=['java','-m','jdk.compiler/com.sun.tools.javac.Main','-proc:none','-encoding','UTF-8']
def need(ok,why):
    if not ok: raise ValueError(why)
def dig(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def compile_part(a,tmp):
    """Extract actual selector, parameters, cache logic and original JSON/SHA implementations."""
    src=a.candidate/J
    m=(tmp/J/M).read_text()
    def part(text,x,y):return text[text.index(x):text.index(y,text.index(x))]
    def get(name):return (src/(name+'.java')).read_text()
    seed=get('ModernSeedFactoryCP12')
    labels=re.search(r'public static final String\[\] LABELS=[^;]+;',get('AtomRegimePolicyCP12')).group()
    enum=part(get('CandidateAstR952'),'public enum Family','public final int formatVersion')
    code='''package com.ethk3.novaonepro.r952;
import java.util.*;
import com.ethk3.novaonepro.V51ChecksumEngine;
public class Selector20 {
 static class ResearchWorkBudgetR927 {static void checkpoint(){}}
 static class CandidateAstR952 {'''+enum+'''}
 static class AtomRegimePolicyCP12 {'''+labels+'''}
 '''+re.search(r'private static final int\[\] WINDOWS=[^;]+;',m).group()+part(seed,' static void need(boolean',' static String hex(')+part(m,' static Set<String> familyAtomIdsR20',' private static final class Builder')+'''
 static class Builder {
  final List<Object> nodes=new ArrayList<>();
  final Map<String,String> constants=new HashMap<>(),atomNodes=new HashMap<>();
  boolean reuse;
 '''+part(m,'  void reuseExistingNodes(','  String node(')+part(m,'  static Map<String,Object> markovParams','  String vector(')+'''
 }
 public static void main(String[] args){
  Builder b=new Builder();
  b.nodes.add(fields("id","n0","operator","ATOM","outputType","DOUBLE","atomId","X"));
  b.nodes.add(fields("id","n1","operator","NUMERIC_TO_DOUBLE","parents",Arrays.asList("n0")));
  b.reuseExistingNodes(Collections.singleton("CP4:n0"));
  need(b.atomNodes.isEmpty(),"override leakage");
  b.nodes.add(fields("id","n2","operator","ATOM","outputType","DOUBLE","atomId","X"));
  b.reuseExistingNodes(Collections.singleton("CP4:n0"));
  need("n2".equals(b.atomNodes.get("X")),"ordinary reuse");
  for(int pos=1;pos<=10;pos++)for(CandidateAstR952.Family f:CandidateAstR952.Family.values()){
   System.out.println(pos+" "+f+" "+String.join(",",familyAtomIdsR20(pos,f)));
  }
 }
}'''
    java=tmp/'Selector20.java';java.write_text(code)
    subprocess.run(JAVA+['-d',tmp,java,src/'StrictCanonicalJson.java',src.parent/'V51ChecksumEngine.java'],check=True)
    out=subprocess.check_output(['java','-cp',tmp,'com.ethk3.novaonepro.r952.Selector20'],text=True)
    v={}
    for line in out.splitlines():
        pos,name,keys=line.split(' ')
        v[int(pos),name]=keys.split(',') if keys else []
    need(len(v)==150 and max(map(len,v.values()))==120,'family vocabulary')
    return v
def tests(a,tmp):
    src=(tmp/J/E).read_text()
    need('"NEW_FAMILY".equals(action.operator)' in src and 'familyRegistryR20(store.readable(), parent, secondary,' in src and 'if (!required.isEmpty()) throw' in src and 'bytes > byteLimit' in src,'controller dispatch')
    need('b.reuseExistingNodes(MatrixBindingsCP12.nodeIds(seed,seed.graphSpec.manifest))' in (tmp/J/M).read_text(),'qualified binding')
    keys=compile_part(a,tmp)
    s=src.split('String ELIGIBLE_ATOMS = ',1)[1].split(';',1)[0].replace('"+LongCandidateLifecycleR81.SPEC+"','research_long_spec_source_r81').replace('"+LongScaleSummaryR80.HEAD+"','research_long_head_r80')
    sql=''.join(re.findall(r'"([^"]*)"',s))
    chunks=re.findall(r'\.append\("([^"]+)"\)',src.split('StringBuilder sql = new StringBuilder(ELIGIBLE_ATOMS)',1)[1].split('List<AtomSpecCP4> result',1)[0])
    need(chunks==[' AND a.atom_id IN (?', ',?',') ORDER BY a.atom_id'],'SQL fragments')
    con=sqlite3.connect(':memory:')
    con.executescript("""CREATE TABLE research_atom_spec_v2(atom_id TEXT PRIMARY KEY,spec_hash,params_json,output_type,min_history,missing_policy,state,position INTEGER,spec_version);
    CREATE TABLE research_long_spec_source_r81(epoch_hash,atom_id,spec_hash);
    CREATE TABLE research_long_head_r80(epoch_hash,singleton,status);""")
    def read(pos,ids=None):
        q=sql+(' ORDER BY a.atom_id LIMIT 4097' if ids is None else chunks[0]+chunks[1]*(len(ids)-1)+chunks[2])
        return list(con.execute(q,[str(pos)]+(ids or [])))
    def cost(rows):return sum(len(r[2].encode('utf-16le'))+512 for r in rows)
    with (a.candidate/ASSET).open() as stream:
        for line in stream:
            row=json.loads(line);s=row['spec']
            con.execute('INSERT INTO research_atom_spec_v2 VALUES(?,?,?,?,?,?,?,?,?)',(row['atomId'],row['specHash'],json.dumps(s,separators=(',',':'),sort_keys=True),row['outputType'],row['minimumHistory'],row['missingPolicy'],row['state'],s['position'],s['version']))
    lease=96*1024*1024//64
    before=[];after=[];bounds=[]
    for pos in range(1,11):
        pool=read(pos);before.append(cost(pool))
        need(len(pool)==2522 and cost(pool)>lease,'legacy capacity')
        for (position,name),ids in keys.items():
            if position!=pos:continue
            extra=[r[0] for r in pool if r[0] not in ids][:256]
            rows=read(pos,ids+extra)
            need(sorted(ids+extra)==[r[0] for r in rows] and cost(rows)<lease,'mandatory refs '+name)
            after.append(cost(rows));bounds.append(len(rows))
    ids=keys[1,'REGIME']
    baseline=read(1,ids)
    con.executemany("INSERT INTO research_atom_spec_v2 SELECT ?,spec_hash,params_json,output_type,min_history,missing_policy,state,position,spec_version FROM research_atom_spec_v2 WHERE atom_id=?",[(f'Z{i:05d}',ids[0])for i in range(1575)])
    need(len(read(1))==4097 and read(1,ids)==baseline,'unrelated keys')
    con.execute("UPDATE research_atom_spec_v2 SET state='RETIRED' WHERE atom_id=?",(ids[0],))
    need(len(read(1,ids))==119,'retirement guard')
    con.close()
    return dict(selectors=len(keys),maxKeys=120,syntheticParentRefs=256,peakRows=max(bounds),peakBytes=max(after),fullBytesRange=[min(before),max(before)],lease96MiB=lease,unrelated4097='SAME_ROWS',retired='EXCLUDED',cache='RAW_AND_CAST_EXCLUDED_ORDINARY_REUSED',vocabulary={name:len(ids)for (p,name),ids in keys.items()if p==1})
def host(a,tmp):
    folder=tmp/'host';fixed=tmp/'fixed'
    cp=os.pathsep.join(map(str,[folder,a.classes.resolve(strict=True),a.android.resolve(strict=True)]))
    fixture=a.candidate/'verification/canonical/tests/audit_cp12/runtime_research/tests/MutationOperatorsCP12Test.java'
    subprocess.run(JAVA+['-cp',cp,'-d',folder,fixture,D/'Proof20.java'],check=True)
    subprocess.run(JAVA+['-cp',cp,'-d',fixed,tmp/J/M,tmp/J/E],check=True)
    def run(mode,c):
        return subprocess.check_output(['java','-Xmx256m','-cp',c,'com.ethk3.novaonepro.r952.Proof20',a.candidate/ASSET,mode],text=True).split()
    base=run('before',cp);patched=run('patched',str(fixed)+os.pathsep+cp)
    need(base[0]==patched[0] and base[1:]==['480','0','1','78','11'] and patched[1:]==['480','120','2','78','11'],'compiler control')
    return dict(ordinaryDigest=base[0],constructorCases=480,proposalCases=12,frequencyTransitionAuditCollision=True,minimumHistory=[50,51],distinctHashes=78,auditShapes=11,matrixInteractionDistinctInputs=[1,2],scope='HOST_REAL_COMPILER_CONTROLLED_PARENTS_NOT_TRAINING')
def main():
    p=argparse.ArgumentParser()
    for k in ('source','candidate','plan','field','classes','android'):p.add_argument('--'+k,type=P,required=k not in ('classes','android'))
    a=p.parse_args()
    need(bool(a.classes)==bool(a.android),'--classes and --android together')
    field={r['table']:r for r in json.loads((a.field/'DIAGNOSTIC_SCOPE.json').read_bytes())['recentEvidence']}
    rows=field['research_action_v2']
    need(rows['complete'] and len(rows['rows'])==7 and all(r['operator']=='CREATE'for r in rows['rows']),'scope')
    need(field['research_atom_spec_v2']['exportedRows']==5000 and field['research_atom_spec_v2']['totalRows']==25350,'atom evidence')
    del field,rows
    need('ATOM_REGISTRY_CAPACITY' in (a.plan/'family/NOTES.md').read_text(),'revision 19')
    need(dig(a.source/ASSET)==dig(a.candidate/ASSET),'asset drift')
    with tempfile.TemporaryDirectory() as d:
        tmp=P(d);(tmp/J).mkdir(parents=True)
        for n,h,g in [(E,'a9fde03623ead3e743dc130eb3724cdc8fd57aae7f7f61bfe3b043b929b7010e',None),(M,'c16995874dc30b572cc8229281338199d9ce83e82c8d5030642f4f77070b6e98','e67045d38db088c5e11234c02ee8ea92cbe2683b114e77bd4811fd8b758b84f9')]:
            need(dig(a.source/J/n)==h and dig(a.candidate/J/n)==(g or h),'remap '+n)
            shutil.copyfile(a.candidate/J/n,tmp/J/n)
        patch=D/'family20.patch'
        subprocess.run(['git','apply','--whitespace=error',patch],cwd=tmp,check=True)
        print(json.dumps(dict(scope='EXTRACTED_JAVA_SQLITE_NOT_DEVICE',field={'create':7,'newFamily':0,'atomExported':5000},patchSha256=dig(patch),assetSha256=dig(a.source/ASSET),test=tests(a,tmp),fullHost=host(a,tmp) if a.android else 'SEPARATE'),indent=2,sort_keys=True))
if __name__=='__main__':main()
