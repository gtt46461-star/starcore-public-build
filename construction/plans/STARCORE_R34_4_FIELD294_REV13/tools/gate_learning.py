"""Read 296 sources + asset. Only synthetic rows in memory and a disposable JVM harness.
No Android execution, candidate promotion or receipt generation. Requires JDK 21, Python 3.
"""
import hashlib, json, sqlite3, subprocess, sys, tempfile
from pathlib import Path

if not __debug__:
    raise SystemExit("Run without -O")
main = Path(sys.argv[1]).resolve() / "app/src/main"
def sha(data):
    return hashlib.sha256(data).hexdigest()
def source(name, digest):
    data = (main / "java/com/ethk3/novaonepro/r952" / (name+".java")).read_bytes()
    assert sha(data)==digest,name
    return data.decode().splitlines()
R=source("RollingLearnerR343","ecacc61dacaccbe86e7cccf09ccb17f425dce8a0e33d67b50c90244ff879b471")
F=source("ModernFamilyFactoryCP12","c16995874dc30b572cc8229281338199d9ce83e82c8d5030642f4f77070b6e98")
C=source("CandidateCompilerR952","200c062dae290825d78cf32db3a7a7c76c93b2b71bb86d5857212130de3d7d2f")
T=source("DevelopmentTrainerCP9","96c9b80b9b5510c555492301ac467da65bd0593c04101bb0b9bf99142e4e1ee7")
I=source("DevelopmentInputCP9","1a92a86044d3967175aedf279819dbf9c5f7188e1e251e9151974b3791a3a1f8")
registry=(main/"assets/cp4_atom_registry.jsonl").read_bytes()
assert sha(registry)=="57673f6000cd5db5ae4be162430086753c879b8c63d5ef1d2bb521169cdcdefe"
catalog=[json.loads(line) for line in registry.splitlines()]
bank=[a for a in catalog if a["spec"]["family"]=="FREQUENCY" and a['spec']['params']=={"window":500,"digit":0} and a['spec']['position']==1]
assert len(bank)==1 and bank[0]["minimumHistory"]==500 and "20,120,500" in F[87]
db=sqlite3.connect(":memory:")
db.executescript("""
CREATE TABLE r952_candidate(candidate_id,ast,structural_hash,state,created_at);
CREATE TABLE research_training_protocol_v2(candidate_id,protocol_hash,validation_last);
CREATE TABLE research_development_receipt_v2(protocol_hash);
CREATE TABLE research_rolling_head_r343(candidate_id,version_id,through_issue,last_reason,updated_at);
CREATE TABLE research_rolling_version_r343(candidate_id,state,cutoff_issue);
CREATE TABLE research_molecule_seed_v2(seed_hash,source_seed_id,source_hash,graph_json,compiler_revision,state,position INTEGER);
CREATE TABLE used(family,source_hash,variant,state,PRIMARY KEY(family,source_hash),UNIQUE(family,variant));
INSERT INTO r952_candidate VALUES('old','legacy','x','NURSERY',0),('fixed','AST3:fixed','y','NURSERY',1),('linear','AST3:linear','z','NURSERY',2);
INSERT INTO research_training_protocol_v2 VALUES('fixed','f','202611010001'),('linear','l','202611010001');
""")
q=R[125].split('String sql="')[1].split('";')[0].replace('"+HEAD+"','research_rolling_head_r343').replace('"+VERSION+"','research_rolling_version_r343')
def eligible(t=2):
    issue='20261101000'+str(t)
    return [row[0] for row in db.execute(q,(1,issue,issue))]
assert eligible()==[]
db.execute("INSERT INTO research_development_receipt_v2 VALUES('f')")
assert eligible()==['fixed'] and '!=ModelKind.FIXED_GRAPH' in T[119]
db.execute("INSERT INTO research_development_receipt_v2 VALUES('l')")
assert eligible(1)==[] and eligible()==['fixed','linear']
result={"scope":"fixture_only_no_promotion","original_join":{"no_receipt":[],"fixed_receipt_only":["fixed"],"at_validation_end":eligible(1),"later":eligible()}}
asset=(main/"assets/research/cp4_molecule_seeds.jsonl").read_bytes()
assert sha(asset)=="b4ab9a61e2a36a4a426d0588ffb52350a25c09165273f802b9aa4c63e3c726ad"
rows=[]
for line in asset.splitlines():
    r=json.loads(line)
    g=json.dumps(r['graph'],sort_keys=True,separators=(',',':'))
    assert sha(g.encode())==r['graphHash']
    rows.append((r['graphHash'],r['seedId'],r['sourceSha256'],g,"CP12_SEED_AST3_1","VALIDATED",r['graph']['position']))
assert len(rows)==4200
ins="INSERT INTO research_molecule_seed_v2 VALUES(?,?,?,?,?,?,?)"
legacy=F[40].split('rawQuery("')[1].split('",new String')[0]
args=("CP12_SEED_AST3_1",1)
db.executemany(ins,rows[:1303])
first=db.execute(legacy,args+(0,)).fetchone()[0]
db.execute("INSERT INTO used VALUES('LINEAR',?,0,'REGISTERED')",(first,))
db.executemany(ins,rows[1303:])
next_old=db.execute(legacy,args+(1,)).fetchone()[0]
assert first==next_old and "NO_OP_EXISTING_SOURCE" in F[187]
def propose(variant,verified):
    prev=db.execute("SELECT source_hash FROM used WHERE family='LINEAR' AND variant=? AND state='PROPOSED'",(variant,)).fetchone()
    if prev:return prev[0]
    if not verified:return None
    row=db.execute("""SELECT seed_hash FROM research_molecule_seed_v2 s WHERE compiler_revision=? AND position=? AND state='VALIDATED'
        AND NOT EXISTS (SELECT 1 FROM used u WHERE u.family='LINEAR' AND u.source_hash=s.seed_hash) ORDER BY seed_hash LIMIT 1""",args).fetchone()
    return row[0] if row else None
assert propose(10,False) is None
fresh=propose(10,True)
assert fresh and fresh!=first
db.execute("INSERT INTO used VALUES('LINEAR',?,10,'PROPOSED')",(fresh,))
assert propose(10,True)==fresh and propose(20,True) not in (first,fresh)
result['source_choice']={"variant0_at_1303":first,"variant10_at_4200":next_old,"reference_variant10":fresh,"reference_retry":propose(10,True),"unverified_new":propose(20,False)}

def span(lines,a,b):
    return '\n'.join(lines[a-1:b])+'\n'
harness="""
import java.util.*;
class Gate {
 enum ModelKind {SOFTMAX_LINEAR, OVR_LOGISTIC, MLP_D32_16_10, FIXED_GRAPH, HISTOGRAM_TREE, EXPERT_HEDGE}
 enum Phase {TRAIN,DONE}
 static class Dataset {Gate shape=new Gate();}
 ModelKind kind; int featureN=1,inputDimension=2,expertN; int[] treeFeature,left,right; double[] weights,treeLeafP,treeCut;
 static class State {
 int epoch,patience,hitN,bestHitN,selectedEpoch,row,batchN;long steps; boolean hasBest; Phase phase;
 double ce,brier,bestCE,bestBrier;double[] weights,m,v,grad,best;byte[] tape={},bestTape;
 State(int n){weights=new double[n];m=new double[n];v=new double[n];grad=new double[n];}
 State snap(){State r=new State(weights.length);r.weights=weights.clone();r.m=m.clone();r.v=v.clone();r.steps=steps;return r;}
 }
""" +span(I,44,47)+span(C,232,282)+span(C,290,307)+span(C,495,500)+span(T,159,164)+"""
 static void select(Dataset d,State s){
""" +span(T,132,136)+"""
 }
 static void train(Dataset d,State s,int actual){
 d.shape.weights=s.weights;s.grad=d.shape.lossGradient(new double[]{.5,1},actual);s.batchN=1;update(d,s);
 }
 public static void main(String[] args){
 for(int total:new int[]{541,920}){try{new Split(total,500);throw new AssertionError();}catch(IllegalArgumentException e){need("WAIT_HISTORY".equals(e.getMessage()),"history");}}
 for(int n=921;n<925;n++){Split x=new Split(n,500);need(x.trainN==n-621&&x.validationEnd==n&&x.trainEnd==n-121,"split");}
 Dataset d=new Dataset();d.shape.kind=ModelKind.SOFTMAX_LINEAR; State a=new State(30),b=new State(30);
 for(int i:new int[]{1,2,3}){train(d,a,i);System.out.println(Arrays.toString(a.weights));}
 int n=0;for(int i:new int[]{1,3,1,2,2,3})if(i==n+1){train(d,b,i);n++;if(n==1)b=b.snap();}
 need(b.steps==3&&Arrays.equals(a.weights,b.weights),"resume");
 State cold=new State(30);train(d,cold,3);need(!Arrays.equals(a.weights,cold.weights),"cold");
 d.shape.kind=ModelKind.MLP_D32_16_10;
 State mixed=new State(794),matched=null,control=new State(794);
 for(int i=0;i<4;i++){
 train(d,mixed,i==0?1:2);mixed.ce=240+i;select(d,mixed);
 if(i==0)matched=mixed.snap();
 }
 need(mixed.phase==Phase.DONE&&mixed.selectedEpoch==0&&mixed.steps==4&&matched.steps==1&&Arrays.equals(mixed.weights,matched.weights),"pre");
 train(d,control,1);train(d,control,1);train(d,mixed,1);train(d,matched,1);
 need(Arrays.equals(matched.weights,control.weights)&&mixed.weights[784]!=matched.weights[784],"post");
 System.out.println(mixed.weights[784]);System.out.println(matched.weights[784]);System.out.println(control.weights[784]);
 }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    (Path(tmp)/'Gate.java').write_text(harness)
    out=subprocess.check_output(["java","-XX:-UsePerfData","Gate.java"],cwd=tmp,text=True).splitlines()
assert len(out)==6 and len(set(out[:3]))==3
result["original_split_H500"]={"held":[541,920],"minimum":921,"cutoff_label_role":"VALIDATION","trainN":[300,301,302,303]}
result['numeric']={"linear_shas_java_arrays":[sha(x.encode()) for x in out[:3]],"retry_sequence":[1,3,1,2,2,3],"applied":[1,2,3],"cold_differs":True,
                   "adam_bias_after_identical_next_step":{"mixed":out[3],"paired":out[4],"control":out[5]}}
print(json.dumps(result,indent=2,sort_keys=True))
