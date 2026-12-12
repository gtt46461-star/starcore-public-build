#!/usr/bin/env python3
"""W07 evidence replay and a bounded, resumable, independent synthesis example."""
import argparse, collections, copy, hashlib, json, math, random, re, sqlite3, subprocess, tempfile
from pathlib import Path
def need(ok,reason):
    if not ok: raise ValueError(reason)
def canon(x): return json.dumps(x,sort_keys=True,separators=(',',':'),ensure_ascii=False,allow_nan=False)
def digest(x):return hashlib.sha256(x if isinstance(x,bytes) else x.encode()).hexdigest()
def read(p,sha):
    raw=p.read_bytes()
    need(digest(raw)==sha,'unrecognized version '+str(p))
    return raw.decode('utf-8')
def load(s):
    source=s/'app/src/main/java/com/ethk3/novaonepro'
    sha={
        'CandidateAstR952':'fc2eb5e00c5bf51db51c7619a0ac9974884cc533c09c1f41d55632513b68a377',
        'SemanticGenomeCP12':'4cf3239a199761d13bd729b17997b232d954ae41d0afc05a7a45d51727d89993',
        'LongCandidateLifecycleR81':'00f22603a78ea8537de46252b3022ccdbda958daf2b232cda57f10e3b61db8fa',
        'PairedDiversityMetricsR81':'62e0f6c69eab63c8c927e3ae858a4ba62c5e134a1809b550e10c993c3be765b2',
        'ResearchDirectorR952':'1e330f4184950be9c7f879698c36a43040b708a7c34116c9c97b6fca6458cda4',
        'ResearchFeedbackCP12':'8b21db6e6362a5161b9ebbb9ddf88ded4954640b102e41854a8bea2ef269c449',
        'V51ChecksumEngine':'7eab28db8d9f9b2cb7ecd8c8e4c33e05da76ad619e769e1894b0c2af6123284d',
        'StrictCanonicalJson':'51cb0f19962a38b381728b3792c2f880b0fdae69cb9f80ebd00c40f457db92f5',
        'EvolutionControllerR952':'a9fde03623ead3e743dc130eb3724cdc8fd57aae7f7f61bfe3b043b929b7010e'}
    return {k:read((source if k in ('ResearchFeedbackCP12','V51ChecksumEngine','PairedDiversityMetricsR81') else source/'r952')/(k+'.java'),h) for k,h in sha.items()}
def field(path):
    d=json.loads(read(path/'DIAGNOSTIC_SCOPE.json','250872d5fbb72784376f01fda98c79b61f2ea349efe9a969d41b40de885c5ffa'))
    t={x['table']:x for x in d['recentEvidence']}
    counts={x['table']:x['rows'] for x in d['tables']}
    need(t['research_family_creation_cp12']['complete'],'missing family rows')
    f=next(x for x in t['research_family_creation_cp12']['rows'] if x['family']=='FREQUENCY')
    need(digest(f['ast'])==f['ast_hash'],'field AST hash')
    return json.loads(f['ast'][5:]),{k:counts[k] for k in ('research_family_creation_cp12','research_long_creation_r81','research_long_publication_r80','research_long_snapshot_r80','research_action_proposal_cp12','research_formal_observation_cp12')}
def rearrange(g):
    test=copy.deepcopy(g)
    a,b,pack=test['nodes'][0],test['nodes'][1],test['nodes'][10]
    need(a['operator']==b['operator']=='ATOM' and pack['operator']=='PACK10','field AST layout')
    a['atomId'],b['atomId']=b['atomId'],a['atomId']
    pack['parents'][0],pack['parents'][1]=pack['parents'][1],pack['parents'][0]
    test['featureManifest']['graphHash']=digest('CP5_GRAPH_KERNEL_V1|'+canon({k:v for k,v in test.items() if k!='featureManifest'}))
    def topo(graph):
        nodes={}
        for n in graph['nodes']:
            rec={k:v for k,v in n.items() if k not in ('id','parents')}
            rec['parents']=[nodes[p] for p in n['parents']]
            nodes[n['id']]=digest(canon(rec))
        return nodes[graph['outputId']]
    wrong=copy.deepcopy(test)
    wrong['nodes'][10]['parents']=g['nodes'][10]['parents']
    need(topo(test)==topo(g)!=topo(wrong),'position-sensitive topology')
    return test
def java(src,base,other):
    def cls(name):return src[name][src[name].index('public final class '):].replace('public final class ','final class ',1)
    def part(i,j):return '\n'.join(src['CandidateAstR952'].splitlines()[i-1:j])
    code='''import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.security.MessageDigest;import java.util.*;
class Probe {
 public static void main(String[] args)throws Exception{
  for(String file:args){
   String a=Files.readString(Path.of(file));Map<String,Object> m=StrictCanonicalJson.readObject(a.substring(5));
   if(!a.equals("AST3:"+StrictCanonicalJson.write(m))||!CandidateAstR952.hashGraphKernelWithoutManifest(m).equals(CandidateAstR952.object(m.get("featureManifest")).get("graphHash")))throw new AssertionError();
   System.out.println(SemanticGenomeCP12.hash(3,a));
  }
  for(int missing:new int[]{0,10}){
   List<PairedDiversityMetricsR81.Pair> data=new ArrayList<>();
   for(int i=0;i<100;i++){
    int a=i%2,b=1-a;if(i<2*missing)b=0;
    data.add(new PairedDiversityMetricsR81.Pair(.3,.3,a,b,a==1?7:56,b==1?13:112,"",false));
   }
   var m=PairedDiversityMetricsR81.compute(data,Set.of("X"),Set.of("Y"));
   System.out.println(m.n+" "+m.jointMiss+" "+m.residualCorrelation+" "+m.featureOverlap);
  }
 }
}
class CandidateAstR952 {'''+part(101,104)+'\n'+part(166,167)+'}\n'+'\n'.join(cls(k) for k in ['V51ChecksumEngine','StrictCanonicalJson','SemanticGenomeCP12','PairedDiversityMetricsR81'])
    with tempfile.TemporaryDirectory() as tmp:
        for name,g in [('old',base),('new',other)]: (Path(tmp)/name).write_text('AST3:'+canon(g))
        (Path(tmp)/'Probe.java').write_text(code)
        run=subprocess.run(['java','-Xmx160m','Probe.java','old','new'],cwd=tmp,text=True,stdout=subprocess.PIPE,check=True,timeout=60)
        h1,h2,*scores=run.stdout.splitlines()
    metrics=[list(map(float,r.split())) for r in scores]
    need(h1!=h2 and len(metrics)==2 and all(n==100 and jm<=.45 and rho<.5 and overlap<.8 for n,jm,rho,overlap in metrics),'java probe')
    return [h1,h2],metrics
def sql(src,ids,metrics):
    def line(name,n):return src[name].splitlines()[n-1]
    def query(name,n,start='SELECT'):
        raw=line(name,n).split('rawQuery("'+start,1)[1].split('",new String',1)[0]
        return start+raw
    db=sqlite3.connect(':memory:')
    db.executescript('''
      CREATE TABLE r952_candidate(candidate_id TEXT PRIMARY KEY,structural_hash TEXT,state TEXT,ast TEXT,semantic_hash TEXT,mechanism TEXT);
      CREATE TABLE research_action_v2(action_id TEXT,finding_id TEXT,state TEXT);
      CREATE TABLE research_finding_v2(finding_id TEXT,candidate_version TEXT);
      CREATE TABLE research_action_input_boundary_cp12(action_id TEXT,source_issue TEXT);
      CREATE TABLE research_cp4_frozen_lifetime(lifetime_id TEXT,candidate_key TEXT);
      CREATE TABLE r967_frozen_candidate_all(candidate_id TEXT,learner_id TEXT);
      CREATE TABLE research_result_v2(action_id TEXT, verdict TEXT);
      CREATE TABLE research_family_creation_cp12(family TEXT,variant INTEGER,candidate_id TEXT,ast TEXT,ast_hash TEXT,state TEXT);
    ''')
    ins="INSERT INTO r952_candidate VALUES(?,?,?,?,?,?)"
    db.execute(ins,('stored','S','VALIDATED','F',ids[0],'old'))
    q=query('ResearchDirectorR952',536)
    hits=[len(db.execute(q,(x,)).fetchall()) for x in ids];need(hits==[1,0],'semantic')
    for name,mechanism in [('a','A'),('b','B')]:
        db.execute(ins,(name,name,'VALIDATED','AST3:'+canon(dict(family='LINEAR',graph=name)),name,mechanism))
        db.execute('INSERT INTO research_cp4_frozen_lifetime VALUES(?,?)',(name,'algorithm:'+name))
        db.execute('INSERT INTO r967_frozen_candidate_all VALUES(?,?)',(name,name))
    for i in range(3):
        db.execute("INSERT INTO research_action_v2 VALUES(?,?,'NO_OP')",(str(i),str(i)))
        db.execute("INSERT INTO research_finding_v2 VALUES(?,'b')",(str(i),))
        db.execute("INSERT INTO research_action_input_boundary_cp12 VALUES(?,'202612010020')",(str(i),))
    probe=query('ResearchFeedbackCP12',215,'SELECT COUNT(*)')
    like='AST3:%"family":"LINEAR"%'
    broad=db.execute(probe,(like,'202612010010')).fetchone()[0]
    exact=db.execute(probe.replace('parent.ast LIKE ?','parent.mechanism=?'),('A','202612010010')).fetchone()[0]
    need((broad,exact)==(3,0),'family contamination')
    states=['QUALITY_PRUNED','VALIDATED'];names=['retired','available']
    for name,state in zip(names,states):db.execute(ins,(name,name,state,'test','id','K'))
    q=query('ResearchFeedbackCP12',196)
    check=query('EvolutionControllerR952',136)
    ranked=sorted((m[1],k)for k,m in zip(names,metrics) if db.execute(q,(k,)).fetchone()==(k,))
    rejected=('QUALITY_PRUNED','QUARANTINED','RESOURCE_RETIRED')
    need(all(x in line('EvolutionControllerR952',136) for x in rejected),'eligibility')
    qualified=[k for _,k in ranked if db.execute(check,(k,)).fetchone()[2] not in rejected]
    need(ranked[0][1]=='retired' and qualified==['available'],'retired override')
    L='LongCandidateLifecycleR81'
    families=re.search('FAMILIES="([^"]+)"',src[L])[1]
    def expand(q):
        return q.replace('"+FAMILIES+"',families).replace('"+ModernFamilyFactoryCP12.CREATION+"','research_family_creation_cp12').replace('"+CREATION+"','research_long_creation_r81')
    ddl=expand(line(L,22).split('ddl("')[1].rsplit('");',1)[0])
    db.execute(ddl)
    db.execute("INSERT INTO research_family_creation_cp12 SELECT 'LINEAR',0,candidate_id,ast,structural_hash,'REGISTERED' FROM r952_candidate WHERE candidate_id='a'")
    longq=expand(query(L,176));selected=[row[2]for row in db.execute(longq,('','e'*64))]
    retest=expand(query(L,122))
    need(selected==['a'] and db.execute(retest,('LINEAR',0)).fetchone()[2]!='b','long lookup')
    def attempt(variant):
        try:
            db.execute("INSERT INTO research_long_creation_r81 VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",('s'*64,'e'*64,'LINEAR',variant,'b','p'*64,'a'*64,'AST3:sample','202612010020','h','x','c','g'*64,'PROPOSED','',0,1,1))
            return True
        except sqlite3.IntegrityError as ex:
            need('variant BETWEEN 0 AND 39' in str(ex),'unexpected DDL error')
            return False
    need(not attempt(40) and attempt(39),'variant boundary')
    db.close()
    return {'OP01':{'same_output_order':True,'same_semantic_hash':False,'existing_lookup':hits},
            'OP02':{'for_A_via_family':broad,'for_A_via_mechanism':exact,'attributed_to_B':3},
            'OP03':{'fields':['n','jointMiss','residualCorrelation','featureOverlap'],'paired':metrics,'before':ranked[0][1],'eligible':qualified},
            'OP04':{'foundation_selected':selected,'open_parent_found':False,'variant_39':True,'variant_40':False}}
# Independent numeric DEV demonstration. Only dimensionless operands and binary operations.
# These AST tuples are reference expressions, never AST3 authorizations.
def key(t,shape=False):
    if isinstance(t,str):
        return 'freq' if shape and t in ('f20','f120') else t
    op,a,b=t
    if op=='diff' and isinstance(a,str) and isinstance(b,str) and {a,b}=={'f20','f120'}:
        return 'contrast_across_scales' if shape else canon(t)
    x,y=key(a,shape),key(b,shape)
    if op in ('mul','add'):x,y=sorted((x,y))
    return canon((op,x,y))
def expand(left,right):
    seen=set()
    for op in ['diff','mul','add']:
        for a in left:
            for b in right:
                if a==b:continue
                expr=(op,a,b);k=key(expr)
                if k not in seen:
                    seen.add(k)
                    yield expr
def features(prefix):
    need(len(prefix)>=120,'history')
    last=prefix[-1][1]
    sub=[prefix[j][0] for j in range(len(prefix)-50,len(prefix)) if prefix[j-1][1]==last]
    return {'f'+str(w):tuple(sum(x[0]==d for x in prefix[-w:])/w for d in range(10)) for w in (20,120)}|dict(
        gap=tuple(next((i for i,x in enumerate(reversed(prefix[-120:])) if x[0]==d),120)/120 for d in range(10)),
        cross=tuple((sub.count(d)+.5)/(len(sub)+5.) for d in range(10)),
        repeat=tuple(float(prefix[-1][0]==d) for d in range(10)))
def evaluate(expr,x):
    if isinstance(expr,str):return x[expr]
    op,a,b=expr
    A=evaluate(a,x);B=evaluate(b,x)
    if op=='add':return tuple(i+j for i,j in zip(A,B))
    if op=='mul':return tuple(i*j for i,j in zip(A,B))
    if op=='diff':return tuple(i-j for i,j in zip(A,B))
    raise ValueError(op)
def fit(expr,page):
    weight=0.;loss=0.;history=[];updates=0
    for i,(x,d) in enumerate(page):
        if i==300:continue
        v=evaluate(expr,x)
        z=[weight*y for y in v];shift=max(z)
        p=[math.exp(y-shift) for y in z];total=sum(p);p=[y/total for y in p]
        if i<300:
            weight+=.15*(v[d]-sum(y*q for y,q in zip(v,p)))
            updates+=1
        else:
            loss-=math.log(p[d]);history.append([round(k,12) for k in p])
    need(updates==300 and len(history)==120 and math.isfinite(loss),'numeric')
    return round(loss/120,10),digest(canon(history)),round(weight,10)
def reference():
    rng=random.Random(1515)
    rows=[rng.sample(range(10),10) for i in range(541)]
    # Synthetic predecessor signal, not phone performance.
    for i in range(1,len(rows)):
        if i%3==0:
            ix=rows[i].index(rows[i-1][1]);rows[i][0],rows[i][ix]=rows[i][ix],rows[i][0]
    page=[(features(rows[:i]),rows[i][0])for i in range(120,541)]
    changed=copy.deepcopy(rows);changed[330:]=reversed(changed[330:])
    need(features(changed[:330])==page[210][0],'label leak')
    leaves=tuple(page[0][0])
    need(key('f20',True)==key('f120',True) and key(('mul','cross','gap'))==key(('mul','gap','cross')),'alias')
    need(key(('diff','cross','gap'))!=key(('diff','gap','cross')),'order')
    # Use only earlier DEV labels for proposing the subsequent round.
    def wave(trees):
        proposals=list(trees)
        db=sqlite3.connect(':memory:')
        db.execute('create table seen(k text primary key,shape text,expr text,loss real,behavior text,coefficient real)')
        db.execute('create table progress(i integer)');db.execute('insert into progress values (0)');db.commit()
        n=0
        while (start:=db.execute('select i from progress').fetchone()[0])<len(proposals):
            with db:
                for t in proposals[start:start+7]:
                    score,behavior,w=fit(t,page)
                    db.execute('insert or ignore into seen values(?,?,?,?,?,?)',(key(t),key(t,True),canon(t),score,behavior,w))
                n+=1
                db.execute('update progress set i=? where i=?',(min(start+7,len(proposals)),start))
            if n==1:
                new=sqlite3.connect(':memory:');db.backup(new);db.close();db=new
        topline=db.execute('select count(*),count(distinct shape),count(distinct behavior),sum(coefficient!=0) from seen').fetchone()
        need(topline[0]==len(proposals) and topline[3]>0,'work progress')
        first=db.execute('select expr,loss from seen order by loss,k limit 1').fetchone()
        db.close()
        return dict(programs=topline[0],shape_buckets=topline[1],distinct_development_predictions=topline[2],
                    nonzero_fitted_coefficients=topline[3],slices=n,best_dev_expr=json.loads(first[0]),best_dev_logloss=first[1])
    first=wave(expand(leaves,leaves))
    parent=tuple(first['best_dev_expr'])
    second=wave(expand((parent,),leaves))
    # The second wave reuses the DEV window. Never accumulate either round as Future.
    return {'data':'SYNTHETIC_DEV_ONLY','warmup':120,'train':300,'embargo':1,'validation':120,
            'wave1':first,'wave2':second,'future_observations':0,'real_authority':False}
def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('--source',type=Path,required=True);parser.add_argument('--field',type=Path,required=True)
    args=parser.parse_args()
    graph,counts=field(args.field)
    source=load(args.source)
    out=sql(source,*java(source,graph,rearrange(graph)))
    out.update(field_counts=counts,reference=reference())
    print(json.dumps(out,sort_keys=True,indent=2))
if __name__=='__main__':main()
