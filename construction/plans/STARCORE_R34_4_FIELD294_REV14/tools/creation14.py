#!/usr/bin/env python3
"""Read-only W07 counterexamples. Uses pinned methods, no Android/database access."""
import argparse, collections, hashlib, json, pathlib, re, subprocess, tempfile

P=pathlib.Path
HASH={
'ResearchFeedbackCP12':'8b21db6e6362a5161b9ebbb9ddf88ded4954640b102e41854a8bea2ef269c449',
'V51ChecksumEngine':'7eab28db8d9f9b2cb7ecd8c8e4c33e05da76ad619e769e1894b0c2af6123284d',
'MutationGraphCP12':'5f5d8be8ef4671c96564358dc84582dcb82412e4a6458e7269b75115a5af4d20',
'ModernFamilyFactoryCP12':'c16995874dc30b572cc8229281338199d9ce83e82c8d5030642f4f77070b6e98',
'StrictCanonicalJson':'51cb0f19962a38b381728b3792c2f880b0fdae69cb9f80ebd00c40f457db92f5',
'CreationChangeKindR343':'781c3484587c1a88aef7f04c267eefbf5382cc19f43e661fd9a850bf739b1379',
'EvolutionControllerR952':'a9fde03623ead3e743dc130eb3724cdc8fd57aae7f7f61bfe3b043b929b7010e'}
def check(ok,why):
    if not ok: raise ValueError(why)
def read_checked(file,sha):
    b=file.read_bytes()
    check(hashlib.sha256(b).hexdigest()==sha,'unrecognized bytes: '+file.name)
    return b.decode()
def evidence(folder):
    d=json.loads(read_checked(folder/'DIAGNOSTIC_SCOPE.json','250872d5fbb72784376f01fda98c79b61f2ea349efe9a969d41b40de885c5ffa'))
    u=read_checked(folder/'UPGRADE_DIAGNOSIS.md','94282c8927291b8817e8d73abb558e563a0a0412b8a52cf9ba8347cd25f76241')
    rows={v['table']:v for v in d['recentEvidence']}
    counts={v['table']:v['rows'] for v in d['tables']}
    def full(name):
        r=rows[name]
        check(r['complete'] and counts[name]==len(r['rows']),name)
        return r['rows']
    roots={}
    for row in full('research_family_creation_cp12'):
        check(row['ast'].startswith('AST3:'),'format')
        roots[row['family']]=json.loads(row['ast'][5:])
    check(len(roots)==7,'seeds')
    def hist(values):return dict(sorted(collections.Counter(values).items()))
    data=dict(source=d['sourceCommit'],
        candidate_states=hist(x['state'] for x in full('r952_candidate')),
        actions=hist(x['operator']+'|'+x['state'] for x in full('research_action_v2')),
        cursor_reasons=hist(x['last_reason'] or 'EMPTY' for x in full('research_family_cursor_cp12')),
        numeric_weight_nodes={k:sum(n['operator'].startswith('WEIGHTED') for n in g['nodes']) for k,g in roots.items()},
        regime_nodes=sum(n['outputType']=='REGIME' for g in roots.values() for n in g['nodes']),
        objects={s:hist(re.findall(r'- capabilities/'+s+r'[0-9A-Z_]+ · (\S+)',u)) for s in ['F','E','I','MATRIX:R930:']},
        rows={t:counts[t] for t in ('research_atom_spec_v2','research_molecule_seed_v2','research_formal_observation_cp12','research_action_proposal_cp12','research_action_result_binding_cp12','research_result_v2','research_matrix_checkpoint_v2','research_matrix_snapshot_r930')})
    return roots,data
def fixtures():
    def graph(cross):
        nodes=[];refs=[];ids=[]
        def add(op,typ,parents,aid=''):
            name='n'+str(len(nodes))
            nodes.append(dict(operator=op,outputType=typ,stage='FROZEN_PREDRAW',unit='dimensionless',id=name,parents=parents,parameters=[],atomId=aid))
            return name
        for d in range(10):
            aid='ATOM2-'+format(d,'024x')
            name=add('ATOM','DOUBLE',[],aid)
            if cross:
                name=add('ATOM','DOUBLE',[],aid)
                refs.append(dict(type='TransitionMatrix',partitionRule=f'CP12/50/CROSSNEXT/latestSmoothedRow~{d}/{name}'))
            ids.append(name)
        return dict(modelKind='FIXED_GRAPH',normalizerPolicy='TRAIN_ONLY_ZSCORE_V1',inputDimension=10,
          experts=[],nodes=nodes,featureOutputIds=[],outputId=add('NORMALIZE_POSITIVE','SCORE_VECTOR10',[add('PACK10','SCORE_VECTOR10',ids)]),
          featureManifest=dict(missingPolicyPerFeature=[],matrixSpecRefs=refs))
    return {'FREQUENCY':graph(False),'TRANSITION':graph(True)}
def probe(source,roots):
    a=source/'app/src/main/java/com/ethk3/novaonepro'
    texts={k:read_checked((a if k in ('V51ChecksumEngine','ResearchFeedbackCP12') else a/'r952')/(k+'.java'),v) for k,v in HASH.items()}
    def span(k,i,j):return '\n'.join(texts[k].splitlines()[i-1:j])+'\n'
    def klass(k):return texts[k][texts[k].index('public final class '):].replace('public final class ','final class ',1)
    m='MutationGraphCP12';c='CreationChangeKindR343'
    check('lease.cursor,reason,delayMs' in span('EvolutionControllerR952',126,126),'cursor')
    code='''import java.util.*;import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.security.MessageDigest;
class Probe {
 static final List<Object> nodes=new ArrayList<>();
 static final Map<String,String> atomNodes=new HashMap<>(),constants=new HashMap<>();
 static String str(Map<String,Object> o,String k){return (String)o.get(k);}
 '''+span(c,9,11)+span(c,64,92)+span('ResearchFeedbackCP12',148,148)+span(m,114,118)+span(m,126,132)+span(m,134,134)+span(m,136,137)+span(m,139,140)+span(m,162,169)+span('ModernFamilyFactoryCP12',317,318)+'''
 static String clip(Map<String,Object> original,int attempt) {
     String actionId=V51ChecksumEngine.sha256("creation14:bounded-search");
     '''+span(m,29,29)+'''
     var g=deep(original);
     subtree(g,random,Collections.emptyList());
     return String.valueOf(list(map(nodes(g).get(nodes(g).size()-1)).get("parameters")).get(1));
 }
 static void require(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args) throws Exception {
    var f=StrictCanonicalJson.readObject(Files.readString(Path.of(args[0])));
    var t=StrictCanonicalJson.readObject(Files.readString(Path.of(args[1])));
    Map<String,Map<String,Object>> specs=new TreeMap<>();
    for(Object n:nodes(f))if("ATOM".equals(map(n).get("operator")))specs.put(str(map(n),"atomId"),fields("family","FREQUENCY"));
    String h=shapeObject(f,specs);require(!h.isEmpty()&&h.equals(shapeObject(t,specs)));
    var facts=new TreeMap<String,Object>();
    facts.put("CR01_equal_shape_using_same_primitive",true);
    var errors=new TreeMap<String,Integer>();
    for(String msg:List.of("RESIDUAL","DRIFT","LATENCY")){
       String which=primaryMutationOperatorCP12(msg,msg.equals("DRIFT")?200:50,0,msg.equals("DRIFT")?.2:0,.1,msg.equals("LATENCY")?701.0:null,false);
       for(int i=0;i<32;i++){
           var copy=deep(f);Random rng=new Random(i);
           try{
               switch(which){
                 case "WEIGHT_MUTATION": if(!weight(copy,rng))throw new IllegalArgumentException("NO_WEIGHTED_NODE_FOR_WEIGHT_MUTATION");break;
                 case "REGIME_GATE_MUTATION":regimeGate(copy,rng);break;
                 case "MODEL_STRUCTURE_MUTATION":reduceCost(copy,rng);break;
                 default:throw new AssertionError(which);
               }
               throw new AssertionError(which);
           }catch(IllegalArgumentException e){errors.merge(e.getMessage(),1,Integer::sum);}
       }
    }
    require(errors.size()==3&&errors.values().stream().allMatch(n->n==32));
    facts.put("CR02_operator_rejections",errors);
    var positive=deep(f);
    List<Object> inputs=new ArrayList<>(List.of("n0","n1"));
    positive.put("featureOutputIds",inputs);positive.put("modelKind","SOFTMAX_LINEAR");positive.put("outputId","@MODEL");
    reduceCost(positive,new Random(0));require(inputs.size()==1);
    facts.put("CR02_drop_control_remaining_features",inputs.size());
    List<String> attempts=new ArrayList<>();
    '''+span(m,27,27)+'''
        attempts.add(clip(f,attempt));
    }
    var occupied=new HashSet<>(attempts.subList(0,3));int first=0;
    while(first<32&&occupied.contains(attempts.get(first)))first++;
    require(first>=3&&first<32);
    for(int round=0;round<5;round++)for(int i=0;i<3;i++)require(occupied.contains(clip(f,i)));
    facts.put("CR03_first_free_attempt_zero_based",first);
    facts.put("CR03_distinct_attempt_indices_after_5x3_restart",3);
    nodes.addAll(nodes(t));new Probe().reuseExistingNodes();
    List<Object> refs=list(map(t.get("featureManifest")).get("matrixSpecRefs"));
    int bound=0;
    for(Object o:refs){
        String rule=str(map(o),"partitionRule"),key=rule.substring(rule.lastIndexOf('/')+1);
        String at=str(map(nodes.get(Integer.parseInt(key.substring(1)))),"atomId");
        if(key.equals(atomNodes.get(at)))bound++;
    }
    require(bound==10);
    facts.put("CR04_matrix_entries_overwriting_raw_cache",bound);
    var dest=deep(f);String src=str(map(refs.get(0)),"partitionRule");
    String id=src.substring(src.lastIndexOf('/')+1);
    String newId=appendReachable(dest,t,id).get(id);
    require(newId!=null&&!newId.equals(id)&&list(map(dest.get("featureManifest")).get("matrixSpecRefs")).isEmpty());
    facts.put("CR05_donor_to_destination",id+"->"+newId);
    facts.put("CR05_copied_refs_by_appendReachable",0);
    System.out.println(StrictCanonicalJson.writeContext(facts));
 }
}
'''+klass('StrictCanonicalJson')+'\n'+klass('V51ChecksumEngine')
    with tempfile.TemporaryDirectory() as tmp:
        root=P(tmp)
        (root/'Probe.java').write_text(code)
        for name in ('FREQUENCY','TRANSITION'):
            (root/name).write_text(json.dumps(roots[name],separators=(',',':'),sort_keys=True))
        out=subprocess.run(['java','-Xmx192m','Probe.java','FREQUENCY','TRANSITION'],cwd=tmp,text=True,stdout=subprocess.PIPE,timeout=60,check=True)
        return json.loads(out.stdout)
def reference(roots):
    """Small corrected contracts for the two graph kinds in this probe only."""
    import copy
    f,t=roots['FREQUENCY'],roots['TRANSITION']
    def keys(g):
        # This is an illustrative shape key. It must NOT authorize execution or merge models.
        by_id={}
        for ref in g['featureManifest']['matrixSpecRefs']:
            version,window,source,metric,node=ref['partitionRule'].split('/')
            check(node not in by_id,'duplicate matrix binding')
            by_id[node]=(ref['type'],version,source,metric.split('~')[0])
        shape={};cache={}
        for n in g['nodes']:
            i=n['id'];role=by_id.get(i,('RAW','FREQUENCY')) if n['operator']=='ATOM' else ()
            if role:cache[(n['atomId'],role)]=i
            shape[i]=(n['operator'],n['outputType'],n['stage'],n['unit'],role,tuple(shape[j] for j in n['parents']))
        return shape[g['outputId']],cache
    sf,cf=keys(f)
    st,ct=keys(t)
    check(sf!=st and len(ct)==20 and len(cf)==10,'cannot separate source roles')
    name_change=copy.deepcopy(t)
    name_change['family']='RENAMED'
    check(keys(name_change)[0]==st,'rename')
    # Reattach a single imported leaf in a new manifest. A full compiler must also
    # rebuild all hashes and validate the complete graph before any production use.
    ref=t['featureManifest']['matrixSpecRefs'][0]
    prefix,old=ref['partitionRule'].rsplit('/',1);new='n'+str(len(f['nodes']))
    remapped={**ref,'partitionRule':prefix+'/'+new}
    check(old!=new and ref['partitionRule']==prefix+'/'+old and remapped['partitionRule'].endswith('/'+new),'remap')
    # 51 valid draws, with the same position 1 in the two experiments. Change only
    # the last known selector, preserving all 50 historical transition pairs.
    history=[[(i+j)%10 for j in range(10)] for i in range(51)]
    def values(rows):
        here=rows[:51]
        src=here[-1][1]
        hist=[here[i][0] for i in range(1,51) if here[i-1][1]==src]
        return [sum(r[0]==1 for r in here[-50:])/50,(hist.count(1)+.5)/(len(hist)+5)]
    other=copy.deepcopy(history)
    other[-1][1],other[-1][2]=other[-1][2],other[-1][1]
    check(values(history)==[.1,.55] and values(other)==[.1,.05],'control')
    check(values(history+[list(range(10))])==values(history+[list(reversed(range(10)))]),'PIT')
    # A resource bound of three attempts per slice; no attempt is replayed after commit.
    cursor=0;seen=[]
    for _ in range(5):
        for _ in range(3):
            seen.append(cursor)
            if cursor==4:break
            cursor+=1
        if cursor==4:break
    check(seen==[0,1,2,3,4],'cursor')
    return dict(shape_separates_sources=sf!=st,raw_and_matrix_cache_size=len(ct),
          ref_remap=old+'->'+new,reference_attempts=seen,before=values(history),after=values(other))

def main():
    p=argparse.ArgumentParser()
    p.add_argument('--source',type=P,required=True)
    p.add_argument('--field',type=P)
    args=p.parse_args()
    result={'synthetic':probe(args.source,fixtures()),'reference':reference(fixtures())}
    if args.field:
        roots,result['field_counts']=evidence(args.field)
        result['field_graphs_in_host_probe']=probe(args.source,roots)
        check(reference(roots)==result['reference'],'reference disagrees')
    print(json.dumps(result,indent=2,sort_keys=True))
if __name__=='__main__':main()
