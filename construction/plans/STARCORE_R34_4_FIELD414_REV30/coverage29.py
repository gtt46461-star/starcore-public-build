"""414-only cross-check. Read data, never execute AST, SQL or attachments. Only aggregates are returned."""
import hashlib, json, math, re, sys, zipfile
from collections import Counter
from pathlib import Path

def require(ok, why):
    if not ok:
        raise ValueError(why)

def keyed(rows, key):
    d = {x[key]:x for x in rows}
    require(len(d)==len(rows), 'duplicate '+key)
    return d

def canonical(a, bind):
    # Only the ordered reachable pure operator tree, optionally with per-node typed bindings.
    index=keyed(a['nodes'],'id')
    links={}
    if bind:
        for x in a['featureManifest']['matrixSpecRefs']:
            rule,i=x['partitionRule'].rsplit('/',1)
            require(i in index and i not in links,'bad node reference')
            links[i]=[x['type'],rule,x['manifest']]
    memo={};active=set()
    def visit(i):
        if i in memo:return memo[i]
        require(i not in active,'cycle')
        active.add(i)
        node=index[i]
        token=[{k:v for k,v in node.items() if k not in ('id','parents')},links.get(i),[visit(j) for j in node['parents']]]
        memo[i]=hashlib.sha256(json.dumps(token,sort_keys=True).encode()).hexdigest()
        active.remove(i)
        return memo[i]
    sig=visit(a['outputId'])
    require(links.keys()<=memo.keys(),'dangling binding')
    return sig,Counter(n['operator'] for k,n in index.items() if k not in memo)

def examine(d):
    tables={r['table']:r['rows'] for r in d['tables']}
    data={r['table']:r.get('rows',[]) for r in d['recentEvidence']}
    def rows(t):
        key='research_'+t
        require(tables[key]==len(data[key]),'incomplete '+t)
        return data[key]
    atom=data['research_atom_spec_v2']
    mol=rows('molecule_import_checkpoint_cp12')[0]
    require(int(mol['material_row'])==tables['research_molecule_seed_v2']==int(rows('molecule_import_cp12')[0]['next_row']),'material')
    registry=dict(atom_rows=tables['research_atom_spec_v2'],atom_excerpt=len(atom),excerpt_state=Counter(a['state'] for a in atom),
                  molecule_stage={k:int(mol[k]) for k in ('expected_rows','scan_row','material_row')},factor_arms=tables['r24_factor_arm'])
    specs=keyed(rows('matrix_spec_cp12'),'matrix_id')
    by_manifest=keyed(list(specs.values()),'spec_manifest_hash')
    c=keyed(rows('matrix_checkpoint_v2'),'matrix_id')
    t=rows('matrix_terminal_cp12');terminal={x['matrix_id'] for x in t}
    require(terminal<=specs.keys() and c.keys()<=specs.keys(),'orphan matrix')
    require(all(x['reason']=='MATRIX_INPUT_EXPIRED_WITHOUT_PROJECTION' for x in t),'terminal type')
    require(all(x['feature_manifest_hash']==specs[k]['spec_manifest_hash'] and all(x[f]==specs[k][f] for f in ('matrix_type','partition_key','window_size','schema_hash')) for k,x in c.items()),'matrix binding')
    require(all(x['payload'].startswith('[BINARY_PAYLOAD_NOT_INCLUDED') for x in c.values()),'binary scope')
    groups={}
    for k,s in specs.items():
        name=s['matrix_type']+'_'+s['window_size']
        label=('checkpoint' if k in c else 'absent')+('_and_terminal' if k in terminal else '')
        groups.setdefault(name,Counter())[label]+=1
    actions=keyed(rows('action_v2'),'action_id')
    families=keyed(rows('family_creation_cp12'),'family')
    require(set(actions)=={x['action_id'] for x in families.values()},'actions')
    report={};simple=set();bound=set();refs={};atoms=set();uses=0
    for family,row in families.items():
        a=json.loads(row['ast'].removeprefix('AST3:'))
        require(a['family']==family and a['modelKind']=='FIXED_GRAPH' and int(a['position'])==1,'family')
        p,orphans=canonical(a,False);q,_=canonical(a,True)
        simple.add(p);bound.add(q)
        f=a['featureManifest']
        uses+=len(f['atomSpecHashes']);atoms.update(f['atomSpecHashes'])
        action=actions[row['action_id']]
        if row['state']=='REGISTERED':require(action['child_id']==row['candidate_id'],'child mismatch')
        report[family]=dict(nodes=len(a['nodes']),unreachable=orphans,required_history=f['requiredHistory'],
            binding_count=len(f['matrixSpecRefs']),family_state=row['state'],action=action['state'])
        if f['matrixSpecRefs']:
            refs[family]=set()
            for v in f['matrixSpecRefs']:
                spec=by_manifest[v['manifest']]
                require(spec['matrix_type']==v['type'] and spec['window_size']=='50','binding type')
                refs[family].add(spec['matrix_id'])
    require(set(refs)=={'REGIME','TRANSITION'} and refs['REGIME']==refs['TRANSITION'],'reference overlap')
    merged=refs['TRANSITION']
    present=[x for k,x in c.items() if k in merged]
    u,v=[json.loads(families[n]['ast'][5:]) for n in ('FREQUENCY','TRANSITION')]
    require(canonical(u,False)[0]==canonical(v,False)[0] and canonical(u,True)[0]!=canonical(v,True)[0],'binding contrast')
    # Two controlled changes. A dead leaf should be ignored, a changed binding must change the bound identity.
    old=canonical(v,True)[0]
    v['nodes'][0]['atomId']='DEAD_TEST'
    require(old==canonical(v,True)[0],'dead node sensitivity')
    v['featureManifest']['matrixSpecRefs'][0]['manifest']='WRONG_TEST'
    require(old!=canonical(v,True)[0],'binding sensitivity')
    out=dict(registry=registry,cp12_families=report,one_model_kind_one_position=True,raw_graph_kinds=len(simple),bound_graph_kinds=len(bound),
        atom_manifest_references=uses,distinct_atom_hashes=len(atoms),
        cp12_matrices=dict(specs=len(specs),checkpoints=len(c),terminal_rows=len(t),terminal_specs=len(terminal),overlap=len(terminal&c.keys()),
          groups=groups,largest_sample=max(int(x['sample_count']) for x in c.values()),binary_replayed=False),
        shared_transition=dict(specs=len(merged),checkpoints=len(present),samples=sorted(int(x['sample_count']) for x in present),
            distinct_through_issues=len({x['through_issue'] for x in present}),
            prior_to_family_source=all(x['through_issue']<families[n]['source_issue'] for x in present for n in refs)))
    return out

def moments(doc,d):
    inventory=keyed(doc['matrixInventoryR34']['rows'],'id')
    typed=keyed(doc['r930TypedSnapshotsR34'],'id')
    require(set(typed)=={k for k in inventory if k.startswith('R930:')},'matrix scopes')
    draws={x['issue'] for t in d['recentEvidence'] if t['table']=='draws' for x in t['rows']}
    stats={};endpoints=set()
    for name,x in typed.items():
        if 'payload' not in x:continue
        p=x['payload'];endpoints.add(p['inputThrough'])
        require(p['unit']==inventory[name]['typedContract']['unit'] and p['role']=='SELECT','unit/role')
        if name.endswith('RESOURCE_EFFICIENCY'):
            require(p['columns']==['ACTUAL_CPU_MS','OBSERVED_QUANTA','MEMORY_BYTES_UNKNOWN','QUEUE_WAIT_MS_UNKNOWN'] and
                all(row==[True,True,False,False] for row in p['present']) and
                len(p['rows'])==len(p['present'])==13 and p['presentCells']==26 and p['totalCells']==52,'units')
            stats['RESOURCE_EFFICIENCY']=dict(tasks=len(p['rows']),cells=p['totalCells'],observed_cells=p['presentCells'])
            continue
        m=p['values'];s=p['support'];w=len(m[0]);n=len(m)
        require(n==10 and all(map(all,p['present'])) and n*w==p['presentCells']==p['totalCells'],'typed mask')
        require(all(len(row)==w for row in m+s) and len(s)==n,'shape')
        groups=[range(w)]
        if name.endswith('CROSS_POSITION_FLOW'):
            lag=[int(re.fullmatch('sourcePosition[0-9]+@lag([0-9]+)',k).group(1)) for k in p['columns']]
            groups=[[i for i,v in enumerate(lag) if v==ell] for ell in sorted(set(lag))]
            require(len(groups)==4 and all(len(g)==10 for g in groups),'lag groups')
            z=[[(a+.1)*b for a,b in zip(row,s[i])] for i,row in enumerate(m)]
            require(all(abs(sum(row[j] for j in g))<1e-10 for row in m for g in groups),'row balance')
        else:
            z=[[a*(b+10)-1 for a,b in zip(row,s[i])] for i,row in enumerate(m)]
        require(all(math.isfinite(x) and abs(x-round(x))<1e-9 and round(x)>=0 for row in z for x in row),'integer counts')
        require(all(sum(round(row[j]) for row in z)==s[0][j] and all(b[j]==s[0][j] for b in s) for j in range(w)),'column conservation')
        if name.endswith('REVERSE_REASONING'):
            require(sum(s[0])==p['details']['calendarIssues'],'conditional population')
        else:
            require(all(sum(round(row[j]) for j in g)==p['details']['calendarIssues'] for g in groups for row in z),'row conservation')
        stats[name.split(':')[1]]=dict(cells=n*w,cell_support_sum=sum(map(sum,s)),calendar=p['details']['calendarIssues'],
            signed_negative_cells=sum(a<0 for row in m for a in row),groups=len(groups))
    return dict(typed_states=Counter(y['state'] for y in typed.values()),inventory_snapshots=sum(y['retainedSnapshotCount']for y in inventory.values()),
        inventory_sources=len(inventory),consumed=sum(y['consumed'] for y in inventory.values()),distinct_endpoints=len(endpoints),
        endpoints_in_hot_draws=len(endpoints&draws),checks=stats,
        missing_snapshots_by_prior_hint=Counter((y.get('historicalOrUnprovenReceiptR24') or {}).get('status','NO_HINT') for y in inventory.values() if not y['retainedSnapshotPresent']))

def views(report,upgrade):
    objects=keyed(report['objectIndex']['researchCharts']['objects'],'id')
    alt=keyed([x for x in upgrade['capabilityRepairR32']['rows'] if x['group']=='researchCharts'],'id')
    require(set(objects)==set(alt)=={'R%02d'%i for i in range(1,19)},'views')
    out={};counts=Counter()
    for k,x in objects.items():
        require(all(x[j]==alt[k][j] for j in ('currentSourceProducedFrames','actualSourceConsumptionReceipts','consumer','consumed')),'reports')
        z=x['chartObservationR24'];r=z.get('retained')
        if r is not None:
            require(r['committedRows']==x['currentSourceProducedFrames'],'frame count')
            counts.update({j:r[j] for j in ('committedRows','verifiedFrames','drawableFrames','researchEligibleFrames')})
        else:
            require(z['directOriginal'] and z['researchEligibility']=='NOT_APPLICABLE_READ_ONLY','read only')
            counts['separate_direct_rows']+=x['currentSourceProducedFrames']
        out[k]=dict(source_frames=x['currentSourceProducedFrames'],born=x['actualSourceConsumptionReceipts'],
            non_born=x['actualSourceNonBornActionReceipts'],consumer=x['consumer'],
            **{j:z[j] for j in ('shown','status','verifiedSource','canDraw','drawableNodes','drawableEdges','finiteSamples')})
    budget=objects['R16']['consumptionEvidenceR343']['budgetExecutionWindows']
    require(budget['hasEarlier'],'bounded history')
    windows=keyed(budget['windows'],'task')
    fields='read grantedMs parked wait progress workUnits products trained born accepted changed closed'.split()
    require(all(w['read']==w['parked']+w['wait']+w['progress'] for w in windows.values()),'work accounting')
    require(len({w['sourceRun'] for w in windows.values()})==1,'budget lineage')
    return dict(views=out,frame_counts=counts,readable_and_verified=sum(x['canDraw'] and x['verifiedSource'] for x in out.values()),
        limited_R16_windows={k:{j:w[j] for j in fields} for k,w in windows.items()})

if __name__=='__main__':
    path=Path(sys.argv[1])
    with path.open('rb') as f:
        require(hashlib.file_digest(f,'sha256').hexdigest()=='a6800c0bb8ec40815801bc364f5182e8aacac5c66918952a488eb50ace44fe59','414 only')
    with zipfile.ZipFile(path) as z:
        load=lambda name:json.loads(z.read(name+'.json'))
        data=load('DIAGNOSTIC_SCOPE')
        result=dict(scope='414_RETAINED_EVIDENCE_ONLY',**examine(data),matrices=moments(load('STRATEGY_MATRICES'),data),
                    **views(load('R30_REPORT'),load('UPGRADE_DIAGNOSIS')))
    print(json.dumps(result,ensure_ascii=False,indent=2,sort_keys=True))
