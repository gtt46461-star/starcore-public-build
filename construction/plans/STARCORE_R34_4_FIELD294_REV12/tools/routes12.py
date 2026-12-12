"""Reconstruct shortest explicit call paths and show which files only have a callback hypothesis."""
import sys, csv, gzip, json
from pathlib import Path
from collections import defaultdict, deque, Counter
from scope12 import tab,save_tsv,check,REV,sha
def run(src,out):
    out.mkdir(parents=True,exist_ok=True)
    files={int(r['file_id']):r for r in tab('file_review')}
    ms={int(r['method_id']):r for r in tab('methods')}
    ix={(r['class'],r['name_and_descriptor']):k for k,r in ms.items()}
    roots=sorted(i for i,m in ms.items() if m['root_kind'])
    direct=defaultdict(list);opt=defaultdict(list);field=defaultdict(set)
    calls=Counter();byfile=defaultdict(list);owners={}
    for k,m in ms.items():
        f=int(m['file_id']);byfile[f].append(k);owners[m['class']]=f
    for r in tab('field_sites'):
        x=int(r['caller_id']);y=owners[r['declared_owner']]
        if int(ms[x]['file_id'])!=y:field[y].add(x)
    alts={ix[(r['declared_owner'],r['descriptor'])]:list(map(int,r['possible_method_ids'].split(','))) for r in tab('dispatch') if (r['declared_owner'],r['descriptor']) in ix}
    for r in tab('call_sites'):
        x=int(r['caller_id']);y=int(r['callee_id']);kind=r['opcode'];line=int(r['source_line'])
        direct[x].append((y,line,kind))
        if ms[x]['file_id']!=ms[y]['file_id']:calls[int(ms[y]['file_id'])]+=1
        if kind in ('I','V'):
            for alt in alts.get(y,()):opt[x].append((alt,line,'dispatch?'))
    for r in tab('async_pairs'):opt[int(r['caller_id'])].append((int(r['candidate_callback_id']),0,'callback?'))
    def bfs(rs,maybe):
        parent={i:(0,0,'root',0,i) for i in rs};q=deque(rs)
        while q:
            x=q.popleft()
            for y,line,kind in direct[x]+(opt[x] if maybe else []):
                if y not in parent:
                    parent[y]=(x,line,kind,parent[x][3]+1,parent[x][4]);q.append(y)
        return parent
    strict=bfs(roots,False);others=bfs(roots,True)
    groups=defaultdict(list)
    for r in roots:groups[ms[r]['root_kind']].append(r)
    sets={g:set(bfs(v,True)) for g,v in groups.items()}
    check(set(strict)=={i for i,m in ms.items() if m['direct_path']=='1'},'explicit call graph')
    check(all(ms[i]['possible_path']=='1' for i in others),'unsupported edge')
    totals=Counter()
    output=[['id','path','review_waves','mother_cards','rev11_static','rev12_witness','reachable_root_types_in_model','direct_ms','expanded_ms','external_call_sites','field_callers_in_model','root_class','witness_method','witness_chain','ref11_port_to_verify']]
    for i,r in sorted(files.items()):
        chosen=lambda graph:sorted((graph[m][3],m) for m in byfile[i] if m in graph)
        a,b=chosen(strict),chosen(others)
        fs={x for x in field[i] if x in others}
        why='DIRECT' if a else 'DISPATCH_OR_CALLBACK' if b else 'FIELD_ONLY' if fs else 'NO_PATH_IN_REDUCED_GRAPH'
        graph=strict if a else others
        totals[why]+=1;path=[];method=root=''
        if a or b:
            cur=(a or b)[0][1];method=ms[cur]['name_and_descriptor'].split('(')[0]
            root=ms[graph[cur][4]]['class'].split('/')[-1]
            while cur:
                p,ln,op,_,_=graph[cur]
                path.append(f'{p}@{ln}>{op}>{cur}' if p else f'root:{cur}');cur=p
        elif fs:path=['field-caller:'+str(min(fs))]
        g='|'.join(k for k,v in sorted(sets.items()) if any(m in v for m in byfile[i]))
        output.append([i,r['path'],r['owner_waves'],r['original_card_ids'],r['static_evidence'],why,g,len(a),len(b),calls[i],len(fs),root,method,' '.join(reversed(path)),r['candidate_receiver_to_test']])
    save_tsv(out/'witness12.tsv.gz',output)
    # Decode every inherited declaration span against the current repository, including unexpanded C.
    prev=None;counts=Counter()
    for decl in tab('source_declarations'):
        if decl['path']!=prev:
            prev=decl['path'];raw=(src/prev).read_bytes()
        check(sha(raw[int(decl['byte_start']):int(decl['byte_end_exclusive'])])==decl['body_sha256'],prev)
        counts[decl['grammar']]+=1
    result=dict(revision=REV,groups=totals,methods=len(ms),strict_methods=len(strict),expanded_methods=len(others),roots=len(roots),
        root_types={k:len(v) for k,v in groups.items()},declared_spans=counts,
        previous_only=sum(r['possible_path']=='1' and x not in others for x,r in ms.items()))
    (out/'routes12.json').write_text(json.dumps(result,sort_keys=True,indent=2)+'\n')
    return result
if __name__=='__main__':print(run(Path(sys.argv[1]),Path(sys.argv[2])))
