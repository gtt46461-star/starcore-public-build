"""Count invocation sites and reconstruct conservative route screens on a known signed APK.
Uses Android Open Source Project DEX format and Dalvik instruction format, fixed archive only.
https://source.android.com/docs/core/runtime/dex-format
https://source.android.com/docs/core/runtime/dalvik-bytecode
"""
from pathlib import Path
from collections import Counter,defaultdict,deque
import gzip,csv,hashlib,struct,io,zipfile,sys,xml.etree.ElementTree as ET,argparse,json
R=Path(__file__).resolve().parents[1]
OLD=R.with_name('STARCORE_R34_4_FIELD294_REV10')
sys.path.insert(0,str(OLD/'tools'))
import reopen_candidate_296 as original
def check(v,s):
    if not v:raise ValueError(s)
def walk(d,graph,owners,sites,alloc,extends,fields,definitions,stats,dispatch):
    i32=lambda i:struct.unpack_from('<I',d,i)[0]
    i16=lambda i:struct.unpack_from('<H',d,i)[0]
    def uleb(p):
        n=0
        for a in range(5):
            x=d[p];p+=1;n|=(x&127)<<(7*a)
            if x<128:return n,p
        raise ValueError(p)
    check(d[:4]==b'dex\n' and i32(32)==len(d) and d[12:32]==hashlib.sha1(d[32:]).digest(),'dex')
    def string(i):
        _,p=uleb(i32(i32(60)+i*4))
        return d[p:d.index(b'\x00',p)].decode('utf8','backslashreplace')
    ts=[string(i32(i32(68)+4*k)) for k in range(i32(64))]
    def types(pos):
        if pos:return [ts[i16(pos+4+2*k)] for k in range(i32(pos))]
        return []
    protos=[]
    for k in range(i32(72)):
        pos=i32(76)+12*k
        protos.append('('+''.join(types(i32(pos+8)))+')'+ts[i32(pos+4)])
    mids=[]
    for k in range(i32(88)):
        a,b,c=struct.unpack_from('<HHI',d,i32(92)+k*8)
        mids.append((ts[a],string(c),protos[b]))
    widths=[0]*256
    for a,b,n in [(0,1,1),(2,2,2),(3,3,3),(4,4,1),(5,5,2),(6,6,3),(7,7,1),(8,8,2),(9,9,3),(10,18,1),
                  (19,19,2),(20,20,3),(21,22,2),(23,23,3),(24,24,5),(25,26,2),(27,27,3),(28,28,2),
                  (29,30,1),(31,32,2),(33,33,1),(34,35,2),(36,38,3),(39,40,1),(41,41,2),(42,44,3),
                  (45,61,2),(68,109,2),(110,114,3),(116,120,3),(123,143,1),(144,175,2),
                  (176,207,1),(208,226,2),(250,251,4),(252,253,3),(254,255,2)]:
        for v in range(a,b+1):widths[v]=n
    def scan(m,p):
        n=i32(p+12);p+=16;end=p+2*n
        stats['codeUnits']+=n
        while p<end:
            op=d[p];size=widths[op]
            if not size:raise ValueError(op)
            if not op and d[p+1]:
                kind=d[p+1];num=i16(p+2)
                if kind==1:size=4+2*num
                elif kind==2:size=2+4*num
                elif kind==3:size=4+(num*i32(p+4)+1)//2
                else:raise ValueError(kind)
                stats['payloads']+=1
            elif 110<=op<=114 or 116<=op<=120 or 250<=op<=251:
                callee=mids[i16(p+2)]
                graph[m].add(callee);sites[m[0],callee[0]]+=1
                stats['invocations']+=1
                if op in (110,114,116,120):dispatch[m].add(callee)
            elif op in [252,253]:stats['custom']+=1
            elif op==34:alloc[m].add(ts[i16(p+2)])
            elif 0x60<=op<=0x6d:fields[m].add(ts[i16(i32(84)+i16(p+2)*8)])
            p+=size*2
        check(p==end,'instruction extent')
    for k in range(i32(96)):
        a,flags,superid,itf,source,_,offset,_=struct.unpack_from('<8I',d,i32(100)+32*k)
        cl=ts[a]; check(cl in owners and cl not in extends,cl)
        extends[cl]=set(types(itf))
        if superid!=0xffffffff:extends[cl].add(ts[superid])
        if not offset:continue
        sizes=[]
        for j in range(4):x,offset=uleb(offset);sizes.append(x)
        for j in range((sizes[0]+sizes[1])*2):_,offset=uleb(offset)
        for count in sizes[2:]:
            idx=0
            for j in range(count):
                delta,offset=uleb(offset);flags,offset=uleb(offset);code,offset=uleb(offset)
                idx+=delta;m=mids[idx];check(m[0]==cl and m not in definitions,'methods')
                definitions[m]=(flags,bool(code))
                if code:scan(m,code)
def closure(seeds,graph):
    prev={k:None for k in sorted(seeds)};q=deque(prev)
    while q:
        k=q.popleft()
        for v in sorted(graph.get(k,())):
            if v not in prev:prev[v]=k;q.append(v)
    return prev
def readtab(name):
    with gzip.open(OLD/'audit'/name,'rt',encoding='utf8') as f:return list(csv.DictReader(f,delimiter='\t'))
def run(source,artifacts,table=None,dump=None):
    paths=[artifacts/(str(key)+'.zip') for key,_,_ in original.ARCHIVES]
    receipt=original.check(paths)
    mapping=readtab('star_dex_classes.tsv.gz')
    owners={'L'+x['descriptor_class']+';':x['source_path'] for x in mapping}
    prev={x['source']:x for x in readtab('product_bytecode.tsv.gz')}
    graph=defaultdict(set);sites=Counter();alloc=defaultdict(set);parents={};fields=defaultdict(set);defs={};stats=Counter();dispatch=defaultdict(set)
    with zipfile.ZipFile(paths[0]) as signed,zipfile.ZipFile(io.BytesIO(signed.read(original.APK))) as apk:
        for name in sorted(x for x in apk.namelist() if x.endswith('.dex')):walk(apk.read(name),graph,owners,sites,alloc,parents,fields,defs,stats,dispatch)
    check(len(parents)==len(mapping) and len(prev)==1409,'classes')
    ns='{http://schemas.android.com/apk/res/android}name'
    manifest=ET.parse(source/'app/src/main/AndroidManifest.xml')
    roots={}
    for element in manifest.iter():
        if element.tag in ['application','service','receiver','activity','provider']:
            cl=element.get(ns)
            if cl.startswith('.'):cl='com.ethk3.novaonepro'+cl
            roots['L'+cl.replace('.','/')+';']=element.tag
    check(len(roots)==27 and not roots.keys()-owners.keys(),'manifest')
    # Strict upper-level (file) comparison to earlier javac site counts.
    fg=defaultdict(set);ig=defaultdict(set);counts=defaultdict(Counter)
    for (a,b),n in sites.items():
        f=owners.get(a);g=owners.get(b)
        if f in prev:
            counts[f]['calls']+=n
            if g in prev and f!=g:fg[f].add(g);ig[g].add(f);counts[g]['incoming']+=n
    fileReach=closure({owners[c] for c in roots},fg)
    # Exact invocations plus a distinct, intentionally wider screen for callbacks.
    direct={m:s & defs.keys() for m,s in graph.items()}
    init={m[0]:m for m in defs if m[1]=='<clinit>'}
    callbacks=defaultdict(set)
    for m,(flags,code) in defs.items():
        if code and not (flags&0xa) and m[1]!='<init>' and (m[1] in {'run','call','handleMessage','accept','apply','get','test','invoke','compute','execute','doInBackground','acceptResult','write','read'} or m[1].startswith('on')):callbacks[m[0]].add(m)
    wide=defaultdict(set)
    for m in defs:
        wide[m].update(direct.get(m,()))
        for cl in alloc.get(m,()):wide[m].update(callbacks[cl])
        for cl in {m[0]}|fields.get(m,set())|alloc.get(m,set())|{v[0] for v in direct.get(m,())}:
            if cl in init:wide[m].add(init[cl])
    def entry(m):return m[1] in {'<init>','<clinit>','query','insert','getType','delete','update','openFile','call'} or m[1].startswith('on')
    rootMethods={m for m in defs if m[0] in roots and entry(m)}
    service={m for m in rootMethods if m[0].endswith('/AutoFetchService;')}
    narrow=closure(service,direct);scope=closure(service,wide);allRoots=closure(rootMethods,wide)
    # Include virtual implementations only for in-bundle application contracts.
    overrides=defaultdict(set)
    for m,(flags,hascode) in defs.items():
        if flags&0xa or not hascode or m[1].startswith('<'):continue
        for a in closure(parents[m[0]],parents):
            other=(a,m[1],m[2])
            if other in defs and a.startswith('Lcom/ethk3/novaonepro/'):
                overrides[other].add(m)
    expanded={m:set(v) for m,v in wide.items()}
    for m,invokes in dispatch.items():
        for t in invokes:expanded[m].update(overrides.get(t,()))
    serviceExtra=closure(service,expanded); manifestExtra=closure(rootMethods,expanded)
    for m,(_,code) in defs.items():
        f=owners[m[0]]
        if f not in prev:continue
        counts[f].update(virtual=int(m in manifestExtra),svcVirtual=int(m in serviceExtra),methods=1,code=int(code),fromAny=int(m in allRoots),serviceDirect=int(m in narrow),serviceModel=int(m in scope))
    labels=Counter();delta=Counter()
    rows=['source\tmethods\twithCode\tcallSites\tincomingCrossFileSites\tdistinctSources\tsvcExactMethods\tsvcCallbackModelMethods\tallEntryModelMethods\tmanifestFilePath\tjavacFilePath\ttriage\tsvcPlusVirtual\tmanifestPlusVirtual']
    for f,r in sorted(prev.items()):
        c=counts[f];via=bool(r['manifest_roots_via_file_call_edges'] or r['manifest_component'])
        label='SERVICE_EXACT' if c['serviceDirect'] else 'SERVICE_MODEL' if c['serviceModel'] else 'OTHER_ENTRY_MODEL' if c['fromAny'] else 'FILE_EDGE_ONLY' if f in fileReach else 'NO_FILE_PATH'
        labels[label]+=1;delta[str(int(via))+str(int(f in fileReach))]+=1
        rows.append('\t'.join(map(str,[f,c['methods'],c['code'],c['calls'],c['incoming'],len(ig[f]),c['serviceDirect'],c['serviceModel'],c['fromAny'],int(f in fileReach),int(via),label,c['svcVirtual'],c['virtual']])))
    if table:table.write_text('\n'.join(rows)+'\n')
    def sig(m):return m[0][1:-1].split('/')[-1]+'.'+m[1]+m[2]
    if dump:
        dump.write_text('\n'.join('\t'.join(map(str,[sig(m),int(m in narrow),int(m in scope),int(m in allRoots),';'.join(sig(v) for v in sorted(direct.get(m,())))])) for m in sorted(defs))+'\n')
    targets='DecisionGateEngine.decideV51B12 DbStore.insertAuthorizedTradeWithinCanonicalR915 V51Repository.commitCanonicalBundleVerifiedR368 SettlementEngine.executeFromCoordinatorR815 OosAfterDrawWriterR36.settleFrozenWithinTransaction ResearchDirectorR952.capturePredraw ResearchDirectorR952.onSettlementCompleted ResearchDirectorR952.pulse ResearchDirectorR952.commitTrainingLabel ResearchLearningContinuityR912.pulseWithinR927 RollingLearnerR343.trainSlice ResearchEvolutionStoreR930.putFrontier FrequencyQualityFrontierR930.frontier ResearchIdeaFoundryR906.create FailureRepairLoopR930.minimalChild AtomQualityGraphR930.observe DeepModelFamilyR929.chooseChampion'.split()
    evidence={}
    def short(m):return m[0][1:-1].split('/')[-1]+'.'+m[1]
    for m in sorted(defs):
        if short(m) not in targets:continue
        callers=sorted(sig(t) for t in graph if m in graph[t])
        path=[];cur=m
        while cur in scope:
            a=scope[cur]
            edge='ROOT' if a is None else 'INVOKE' if cur in direct.get(a,()) else 'CLASS_INIT' if cur[1]=='<clinit>' else 'POSSIBLE_CALLBACK'
            path.append([edge,sig(cur)]);cur=a
        evidence[sig(m)]=dict(callers=callers,serviceModelPath=path[::-1],manifestModel=m in allRoots,plusVirtual=m in manifestExtra)
    check(len(evidence)==len(targets),'target method not found '+str(set(targets)-{m.split('(')[0] for m in evidence}))
    special={}
    for f in prev:
        if f not in fileReach and counts[f]['fromAny']:
            special[f]=sorted(set(m[1] for m in allRoots if owners[m[0]]==f))
    methods=Counter()
    for m in defs:
        if owners[m[0]] not in prev:continue
        methods['all']+=1
        if m in narrow:methods['svcExact']+=1
        if m in scope:methods['svcModel']+=1
        if m in allRoots:methods['manifestModel']+=1
    no_direct=Counter()
    for f in prev:
        if f not in fileReach:
            no_direct['initOrCallback' if counts[f]['fromAny'] else 'possibleDispatch' if counts[f]['virtual'] else 'noRoute']=no_direct.get('initOrCallback' if counts[f]['fromAny'] else 'possibleDispatch' if counts[f]['virtual'] else 'noRoute',0)+1
    return dict(noDirectFilePath=no_direct,methodCounts=methods,selectedMethods=evidence,extraScreen=special,scope='296_SIGNED_STATIC_INVOKES_AND_PRIOR_CONTROLLED_RUN_ONLY',receipts=receipt,classes=len(parents),methodDefinitions=len(defs),
                withCode=sum(c for _,c in defs.values()),instructions=stats,rootFiles=len(roots),appSourceFiles=len(prev),classification=labels,
                priorJavacVsSignedFilePath=delta,javaMemberDigest=hashlib.sha256(('\n'.join(rows)+'\n').encode()).hexdigest())
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for k in ['source','artifacts','table','dump']:p.add_argument('--'+k,type=Path,required=k in ['source','artifacts'])
    print(json.dumps(run(**vars(p.parse_args())),indent=2,sort_keys=True))
