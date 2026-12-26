"""Offline inventory, cross-links and arithmetic checks. No app acceptance."""
from collections import Counter
from pathlib import Path
import csv,hashlib,json,re
root=Path(__file__).resolve().parent
def must(x,s):
    if not x:raise SystemExit('FAILED '+s)
def check(x):return (root/x).read_text('utf8')
def rows(path,delimiter=','):
    with (root/path).open('r',encoding='utf-8',newline='') as f:return list(csv.DictReader(f,delimiter=delimiter))
def verify():
    names=set()
    for entry in check('SHA256SUMS').splitlines():
        h,n=entry.split('  ',1)
        must(n==Path(n).name and n not in names and not (root/n).is_symlink() and hashlib.sha256((root/n).read_bytes()).hexdigest()==h,n)
        names.add(n)
    must(names=={p.name for p in root.iterdir() if p.is_file() and p.name!='SHA256SUMS'},'inventory')
    for n in names:
        if n.endswith('.md'):
            for ref in re.findall(r'\]\(([^)]+)\)',check(n)):
                must(ref.startswith('https://') or ref.split('#')[0] in names,ref)
        if n.endswith('.py'):compile(check(n),n,'exec')
        if n.endswith('.json'):json.loads(check(n))
    data=rows('commits.tsv','\t')
    must(len(data)==351==len({r['commit'] for r in data}) and all(x['parent1']==y['commit'] for x,y in zip(data,data[1:])), 'parents')
    must(data[0]['commit']=='e60d20a39ad3fcd6173761779d892e885d47242a' and data[-1]['parent1']=='3d1743718be7905fd700856f6a336e26afe9f7c9','range')
    must(Counter(r['wave'] for r in data)=={'W%02d'%n:c for n,c in enumerate((2,1,1,3,4,53,42,46,61,138),1)},'waves')
    batches={'F%02d'%i for i in range(1,11)}
    cards=re.findall(r'^\|(\d\d\.\d)\|',check('batches.md'),re.M)
    must(len(cards)==len(set(cards))==27 and {'F'+v[:2] for v in cards}==batches,'batches')
    for file,count,key in [('checks',96,'报告键'),('metrics',44,'指标'),('objects',165,'对象'),('rules',16,'诊断')]:
        rs=rows(file+'.csv')
        must(len(rs)==len({(x.get('组'),x[key]) for x in rs})==count,file)
        must(all(x['主查批'] in batches and None not in x for x in rs),file+' route')
    q=json.loads(check('quality.json'));d=json.loads(check('lab.json'));r=json.loads(check('runtime.json'))
    must(Counter(a['414健康'] for a in rows('checks.csv'))==q['health96'],'health')
    must(Counter(a['414测量'] for a in rows('metrics.csv'))==q['measurement44'],'measurements')
    a=rows('objects.csv')
    must(Counter(x['组'] for x in a)==dict(capabilities=82,matrices=20,legacyCharts=29,researchCharts=18,logicalTables=16),'objects')
    must(sum(int(x['当前帧']) for x in a if x['组']=='researchCharts')==53 and all(x['精确消费']=='0' for x in a if x['组']=='researchCharts'),'charts')
    must(q['checked414']['N']==209 and q['checked414']['hits']==63 and d['later']==1165,'counts')
    must(sum(r['tasks_in_retained_draws'].values())==5000 and sorted(x['bound_suffix'] for x in r['pit'].values())==[12,13],'cohort')
    more=rows('tasks.csv');ns=rows('needs.csv');ss=rows('sections.csv')
    for seq,count,ks in ((more,47,['任务']),(ns,8,['需求键']),(ss,54,['来源','章节键'])):
        must(len(seq)==len(set(tuple(row[k] for k in ks) for row in seq))==count,'new scope')
        must(all(row['主责'] in cards and row.get('联验',row['主责']) in cards and None not in row for row in seq),'detail route')
    must(Counter((row['受阻标记'],row['未运行标记']) for row in more)=={('1','0'):31,('0','1'):12,('1','1'):4},'intersection')
    must(all(row['正测'] and row['反测'] and row['可授权正式']=='0' for row in ns),'no implied authority')
    rs=[row for row in ss if row['来源']=='R26_REPORT']
    must(len(rs)==45 and [sum(int(x[v] or 0) for x in rs) for v in ('子项数','INSUFFICIENT','OBSERVED','PARTIAL','NOT_DEPLOYED')]==[291,229,60,1,1],'signal counts')
    must(len(re.findall(r'^### G0[1-6]　',check('recursion_owners.md'),re.M))==6,'recursion')
    from worklist import inventory
    must(len(inventory())==463,'restart index')
    from preflight import design
    import math
    p=json.loads(check('preflight.json'));v=design()
    must(p['windows']['24']['visible']==2463 and p['windows']['3400']['endpoints']==0 and p['segments']==29,'runs')
    must(v['signal_min']==18 and v['null_max']==4 and math.isclose(v['ideal_pass_upper'],p['design']['ideal_pass_upper'],rel_tol=1e-10),'bound')
    rt=json.loads(check('runtime_delta.json'))
    must(rt['414_settled']==rt['414_projection']['LEARNING_PENDING']==rt['414_BRIDGE']['RETRY_attempts_0']==209
         and rt['414_ROLLING']['RETRY_attempts_0']==206 and len(rt['414_verified_rolling_receipts'])==3,'feedback')
    ev=json.loads(check('evolution.json'));prev=None
    def fingerprint(x):
        return hashlib.sha256(json.dumps(x,sort_keys=True,separators=(',',':')).encode()).hexdigest()
    must(ev['production_promotions']==0 and len(ev['rounds'])==3,'sandbox scope')
    for i,g in enumerate(ev['rounds']):
        must(g['epoch']==i+1 and (g['fit'],g['select'],g['review'],g['review_late_asof_next'])==(420,200,200,0),'round')
        must(g['written_budget']==fingerprint(g['proposed']) and g['proposed']['previous']==g['read_budget'],'budget digest')
        if prev:
            must(prev['written_budget']==g['read_budget'] and prev['proposed']['pool']==g['pool'] and prev['proposed']['weights']==g['weights'],'next use')
        for side in ('fixed','adaptive'):
            branch=g[side]
            must(sum(branch['draws'])==sum(branch['fates'].values())==120 and sum(branch['paired_by_op'])==branch['fates']['paired'],'slots')
        pair=g['paired_review']
        must(pair['gained']-pair['lost']==g['adaptive']['review']['hits']-g['fixed']['review']['hits'],'paired')
        must(g['changed_draws']==[0,16,37][i] and (pair['gained'],pair['lost'])==[(0,0),(47,42),(39,41)][i],'lab baseline')
        prev=g
    cards=rows('mechanisms.csv')
    must(len(cards)==24 and {x['机制'] for x in cards}=={'H%02d'%i for i in range(1,25)},'cards')
    must(len(set(x['思路'] for x in cards))==9 and all(len(x)==8 and all(x.values()) for x in cards),'cards fields')
    must({x['矩阵'] for x in cards}=={x['对象'].split(':')[-1] for x in a if x['组']=='matrices'},'matrix links')
    must(len(re.findall(r'^### [1-8]　',check('family_code.md'),re.M))==8,'code cases')
    cmd=check('CODEX.txt')
    must('REV34' in cmd and all(('\n'+x+'　') in cmd for x in batches)
         and all(x in cmd for x in ('--final','--strict','diversity.py','batch_gate.py','PRIVATE_TRACE')),'execution')
    f=json.loads(check('family_evidence.json'))
    must((f['identity']['matched_definition_hashes'],f['identity']['first_generation_edges'],f['identity']['deeper_edges'])==(54,17,0),'ancestry')
    must(f['molecules']['positive_lower']==0 and f['evolution_truth']['verifiedGenerations']==0,'effect')
    must(f['ten_position']['primaryTrainingSamplesCommitted']==0 and f['ten_position']['materializedSamples']==3250,'update')
    arcs=json.loads(check('archive.json'))
    must(arcs['cells']==2 and arcs['distinctPolicies']==1 and arcs['storedU']>arcs['competitorU']>arcs['currentU'],'counterexample')
    sim=json.loads(check('mechanism.json'));sensitivity=json.loads(check('sensitivity.json'))
    must(sim['versions_promoted']==0 and sim['split']==[340,160,120,200],'dev only')
    must(len(set(j+i for j in sensitivity['seeds'] for i in range(3)))==24,'overlapping tapes')
    for kind in ('retained','null','switch'):
        test=sim['series'][kind];rr=test['rounds']
        must(len(rr)==3 and rr[0]['adaptive']['trial_digest']==rr[0]['fixed']['trial_digest'],'tape')
        for j,arm in enumerate(('fixed','adaptive')):
            total=0
            for i,g in enumerate(rr):
                y=g[arm];st=y['next_state']
                must(y['checkpoint']==fingerprint(st) and st['arm']==arm and st['epoch']==i+1 and st['parent']==y['pool'],'checkpoint')
                must(fingerprint(st['pool'])==y['next_pool'] and y['next_rules']==st['rules'],'breeders')
                if i:must(rr[i-1][arm]['next_pool']==y['pool'] and rr[i-1][arm]['next_rules']==y['rules'],'handover')
                must(sum(y['attempts'].values())==sum(y['slots_by_model'].values())==sum(y['fates'].values())+y['action_clusters']==120,'branch conservation')
                must(sum(y['review']['blocks50'])==y['review']['hits'],'block')
                total+=y['review']['hits']
            must(total==test['hits'][j],'dev hits')
        for file in ('pilot.json','sensitivity.json'):
            ss=json.loads(check(file));z=ss['summary'][kind];arr=z['per_seed']
            must(len(arr)==8 and [t['seed'] for t in arr]==ss['seeds'] and arr[0]['hits']==test['hits'],'seeds')
            dif=[t['hits'][1]-t['hits'][0] for t in arr]
            must(dif==z['delta'] and sum(dif)/8==z['mean_delta_hits'] and z['wins']==sum(n>0 for n in dif),'seed totals')
    must(sensitivity['summary']['retained']['delta']==[13,-5,-11,7,-6,9,-4,14],'dev scope')
    readback=json.loads(check('readback.json'))
    must((readback['checked'],readback['invalid_rejected'])==(18,4)
         and sum(x['count_exact_hits'] for x in readback['review'])==185,'readback')
    from power import plan
    power=json.loads(check('power.json'))
    must(power['cases']==plan()['cases'],'fixed sample examples')
    from batch_gate import probes
    panels=rows('blueprints.csv')
    must({x['机制'] for x in panels}=={'H%02d'%i for i in range(25,33)} and len(panels)==8,'new designs')
    must(all(x.keys()==cards[0].keys() and all(x.values()) and x['矩阵'] in {r['矩阵'] for r in cards} for x in panels),'matrix reference')
    cases=rows('cases28.csv')
    must(len(cases)==20 and {x['编号'] for x in cases}=={'C%02d'%i for i in range(1,21)}
        and all(x['正例'] and x['反例'] for x in cases),'scenarios')
    probes28=probes()
    must(set(probes28)<=set(inventory()) and sum(len(v) for v in probes28.values())==104,'probes')
    must({x for x in probes28['item/07.2'] if x.startswith('H')}=={'H19','H20','H32'}
         and sum(x.startswith('H') for x in probes28['item/05.3'])==29,'roles')
    must(all(s in cmd for s in ['math28.md','upgrade28.md','blueprints.csv','cases28.csv','probe','evidence28.py']),'execution28')
    java=json.loads(check('selection_probe.json'))
    must(java['source']==data[0]['commit'],'java baseline')
    jt=java['tests']
    must(jt['window_2160']==[212]*3 and jt['window_5000']==[500,1059,1059] and jt['tail_19'][1]>.39 and jt['tail_20'][1]==0,'selection cases')
    alias=json.loads(check('alias_test.json'));ex=alias['loss_reversal']
    must((alias['old_distinct_inputs'],alias['new_distinct_inputs'],alias['actions'])==(1,10,1200)
        and alias['min_hits']==alias['max_hits']==3 and ex['A']['true_selected_hit']<ex['B']['true_selected_hit']
        and ex['A']['excess_brier']<ex['B']['excess_brier'],'alias and loss')
    trace=json.loads(check('funnel.json'))['arms']['adaptive']
    must((trace['slots'],trace['fits'],trace['accepted']['count'],trace['finalists']['count'],trace['chosen']['count'])==(2880,2798,2734,72,24),'funnel')
    cohort=trace['two_dev_windows_ge34']
    must(cohort['count']==54 and cohort['review']['rate_ge_34']==7 and abs(cohort['review']['mean_rate']-73/240)<1e-9,'development falloff')
    scan=json.loads(check('signal_scan.json'))
    must((scan['train'],scan['test'],scan['family_size'])==(1298,1165,26) and len(scan['nulls'])==2,'scan')
    must(all(z['rejected_at_05']==0 and len(z['test'])==13 and all(t['bonferroni26']>.05 for t in z['test'].values()) for z in scan['nulls'].values()),'scan controls')
    must([sum(row['k3_hits'][j] for row in scan['time_slices']) for j in range(4)]==[351,360,371,360],'scan hits')
    l=json.loads(check('route_lab.json'))
    for arm,res in l['retained_primary'].items():
        rr=[e[arm] for e in l['retained']]
        must(len(rr)==3 and all(x['out']==y['prior'] for x,y in zip(rr,rr[1:])),'state chain')
        must(res['hits']==sum(sum(x['review']['blocks50']) for x in rr)==l['retie_same_targets'][arm][0] and res['n']==600,'routes')
        if arm!='copy':must(res['selected']==0 and res['tie_selected'] is None,'zero denominator')
    must(l['retained_primary']['adaptive']==l['retained_primary']['reset'] and l['retained_primary']['adaptive']['hits']==160
        and all(x['paired']==[0,0] for x in l['retained']),'no lift')
    must(set(l['simulated'])=={'null','weak34','global37','sparse40','drift37'},'artificial')
    for condition,record in l['simulated'].items():
        pairs=record['per_panel_hits_reset_adaptive']
        must(len(pairs)==record['panels']==24 and record['matched_panels']==4,'panels')
        must(record['adaptive_vs_reset_w_t_l']==[sum(y>x for x,y in pairs),sum(y==x for x,y in pairs),sum(y<x for x,y in pairs)],'paired')
        for j,arm in enumerate(('reset','adaptive')):
            ac=record['arms'][arm]
            must(ac['n']==14400 and ac['hits']==sum(p[j] for p in pairs) and ac['expected']<=ac['oracle'] and
                 record['new_matched_hits'][arm]==sum(p[j] for p in pairs[:4]),'known law')
    from evidence28 import demo
    must(json.loads(check('evidence28.json'))==demo(),'diagnostic')
    more=rows('cases29.csv')
    must(len(more)==12 and {x['编号'] for x in more}=={'C%02d'%i for i in range(21,33)} and all(x['正例'] and x['反例'] for x in more),'29 routes')
    must(all(t in cmd for t in ('lineage29.py','delivery29.md','PRIVATE_REPLAY','cases29.csv','probeCases','--commit')),'instructions')
    c=json.loads(check('coverage29.json'));m=c['cp12_matrices']
    must((c['raw_graph_kinds'],c['bound_graph_kinds'],c['distinct_atom_hashes'])==(6,7,46) and c['shared_transition']['samples']==[1]*4,'binding')
    must((m['specs'],m['checkpoints'],m['groups']['ConditionalTransitionMatrix_300']['absent'])==(91,49,30),'matrix source')
    must(c['matrices']['checks']['CROSS_POSITION_FLOW']['signed_negative_cells']==196 and
        c['limited_R16_windows']['r27-matrices-r1']['workUnits']==0,'matrix exposure')
    must(c['readable_and_verified']==0 and c['frame_counts']['drawableFrames']==13 and len(c['views'])==18 and
        sum(int(x['canDraw']) for x in c['views'].values())==6,'drawability')
    from chart29 import selftest as charttest
    must(len(charttest()['checks'])==5,'chart roles')
    f=json.loads(check('choice29.json'));a=f['overview']['adaptive']
    must(f['review_targets']==600 and len(f['seeds'])==8 and f['primary']['adaptive']['exact_label_tie']==397 and
         a['absolute34']['defined']==0 and f['later_400']['reference30']['w_t_l']==[3,0,5],'choice')
    for tag in ('reference30','reference15','all'):
        r=a[tag]
        must(len(r['hits'])==len(r['denominators'])==8 and abs(sum(x/y for x,y in zip(r['hits'],r['denominators']))/8-r['avg_rate'])<1e-7,'choice denominator')
    k=json.loads(check('kernel29.json'))
    must(k['sealed_source_files']==9 and k['batches_identical_after_restore'],'java source')
    for mode,hit in (('joint',188),('class_grad',182)):
        q=k[mode]['review']
        must(q['n']==600 and sum(q['hits_by_window'])==q['hit']==hit and q['selected_brier_gain']<0,'neural summary')
        must([e['restored_step'] for e in k[mode]['meta']]==[270,270,324],'best optimizer')
    must(k['paired']['joint_only']-k['paired']['class_grad_only']==6 and all(z['initial_draws']==200 and
        z['replay_rows']==63000 and z['parameter_unchanged_at_tiny_lr'] for z in k['replay'].values()),'replay unit')
    l=json.loads(check('lineage29.json'))
    must(l['positive_fixture']['witnessed']==30 and len(l['negative_checks'])==12,'lineage control')
    for key in ('gate_only','tail13'):
        z=l['controls'][key]
        must(z['witnessed']==1 and z['legacy_failures']==[] and sum(e['legacy'] for e in z['epochs'])==300,'legacy guard')
    t=json.loads(check('forge29.json'))
    must(sum(t['programs_by_type'].values())==736 and t['factorization_checks']==336 and t['rule_positive_control']==5 and t['clock_min_ms']==10989,'relation bank')
    arms=('fixed','retain','allocate','rewrite','ordered','adaptive','index')
    for i,stage in enumerate(t['chain']):
        must(set(stage)==set(arms) and len({stage[k]['action_digest'] for k in arms[:-1]})==1,'action parity')
        for arm,r in stage.items():
            must(r['proposed']==120 and r['generation']==i+1 and r['n']==150,'stage scope')
            if i:must(t['chain'][i-1][arm]['saved']==r['prior'],'next read')
    must(len(t['chain'])==4 and sum(q['rewrite']['rewritten'] for q in t['chain'])==30,'generations')
    for arm in arms:
        z=t['retained'][arm]
        must(z['n']==600 and z['hits']==sum(x[arm]['hits'] for x in t['chain'])==(188 if arm=='index' else 182) and z['act']==0,'retained denominator')
    must(t['synthetic_repetitions']==24 and len(t['synthetic'])==5,'synthetic panels')
    for k,v in t['synthetic'].items():
        for arm in arms:
            z=v[arm]
            must(z['n']==14400 and math.isclose(z['hits']/z['n'],z['hit_rate'],abs_tol=1e-8)
                 and abs(sum(z['generation_known_means'])/4-z['known_mean'])<2e-8,'oracle')
            if k=='null':must(z['known_mean']==.3,'null')
    must([sum(v['priority_test']['differences'][key] for v in t['synthetic'].values()) for key in ('plan','model','action_digest')]==[9,2,2],'priority effect')
    extra=rows('cases30.csv')
    must(len(extra)==8 and {x['编号'] for x in extra}=={'C%02d'%i for i in range(33,41)}
         and all(x['正例'] and x['反例'] and x['编号'] in probes28['item/'+x['工单']] for x in extra),'rev30 cases')
    must(all(k in cmd for k in ('integration30.md','design30.md','cases30.csv','probeCases 为 104','decision30.py','PAIR_REG',
          'PAIR_FIXED','PAIR_ADAPT','PAIR_CAL','--calendar','--commit','branch30.md')),'rev30 execution')
    v=json.loads(check('channel30.json'));hist=v['history'];panels=v['controls']
    must((hist['any_exact'],hist['any_8_or_more'],sum(hist['fit_max']),sum(hist['review_for_fit']))==(0,12,1148,606),'rev30 channel')
    must([panels[n]['index']['hits'] for n in ['stable','scatter','single_site','site_shift','outside','null']]==[5418,5362,4456,4518,4411,4390],'rev30 controls')
    must(all(g['index']['n']==14400 for g in panels.values()) and
        [panels[k]['cumulative_site']['hits']-panels[k]['reset_site']['hits'] for k in ['single_site','site_shift']]==[161,-396],'rev30 memory channel')
    v=json.loads(check('ties30.json'));idx=v['arms']['index']['total'];b=idx['by_number_promoted']
    must(hist['index']['hits']==idx['actual']==188 and v['tie_positions_all_targets'] and idx['n']==600 and
         [b['0']['other_hits'],b['1']['core_hits']+b['2']['core_hits'],b['1']['other_hits']+b['2']['other_hits']]==[94,43,51]
         and abs(idx['site_and_token_mean']-178.84305556)<1e-6,'rev30 tie decomposition')
    v=json.loads(check('java_ties30.json'));a=v['original_to_java']['index']['total'];k=v['fixed_to_index']['java']
    must([v['dev_rows'],v['controls'],v['score_changes'],v['stable_sort_disagreements']]==[1800,59050,0,0] and
         (a['before'],a['after'],k['changed'],k['gain'],k['loss'])==(188,163,371,40,40),'rev30 java')
    for file,arms,others in [('branch30',['reset','keep','source','law','learn','undo'],[198]*6),
                              ('memory30',['reset','half','carry','flat','recent','learn'],[162,169,177,167,166,165])]:
        m=json.loads(check(file+'.json'));p=m['history']
        must([p[n]['hits'] for n in arms]==others and all(p[n]['act']==0 for n in arms) and m['promotions']==0
             and m['panels']==24 and len(m['rounds'])==4 and len(m['simulation'])==5,'rev30 '+file)
        for r in [p]+[x['results'] for x in m['rounds']]+[x['total'] for x in m['simulation'].values()]:
            for n in arms:
                a=r[n];target=r['learn']
                must(a['rows']==target['rows'] and 0<=a['act_hits']<=a['act']<=a['rows'] and a['act_hits']<=a['hits']<=a['rows'],'rev30 denominators')
                if n=='learn':continue
                pair=r[n+'->learn']
                must(pair['gain']-pair['loss']==target['hits']-a['hits'] and pair['gain']+pair['loss']<=pair['change']<=a['rows']
                    and pair['joint_gain']+pair['joint_loss']<=pair['joint_change']<=pair['change']
                    and pair['delta10']==10*(target['act_hits']-a['act_hits'])-3*(target['act']-a['act']),'rev30 paired')
        if file=='branch30':
            h=p['reset->learn']
            must((h['sets_changed'],h['programs_changed'],h['change'],m['checks']['matrix_tests'])==(3,0,0,800),'rev30 search')
        else:
            h=p['recent->learn'];known=m['simulation']['same10']['total']['recent->learn']
            must((h['change'],h['gain'],h['loss'],h['mass_changed'],known['joint_change'],known['joint_gain'],known['joint_loss'])==(15,2,3,300,812,82,74)
                 and m['reference_pass'] and m['review_fixed_X_pass'],'rev30 intervention')
    v=json.loads(check('decision30.json'));e=v['examples']
    must(len(v['rejected'])==24 and v['synthetic'] and not v['authorized'] and len(e)==6 and
         [e[k]['path_net'] for k in ('gain','zero','loss')]==[6,0,-6] and
         e['gate']['proposal_changed']==0 and e['zero']['update_consumed']==1,'rev30 decision')
    extra=rows('cases31.csv')
    must(len(extra)==8 and {x['编号'] for x in extra}=={'C%02d'%i for i in range(41,49)}
         and all(x['正例'] and x['反例'] and x['编号'] in probes28['item/'+x['工单']] for x in extra),'rev31 cases')
    must(all(k in cmd for k in ('revision31.md','cases31.csv','margins31.md','selector31.md','ceiling31.md','factor31.md',
          'grammar31.md','pair31.md','rolling31.md','feedback31.py','PAIR_FEEDBACK','--evidence','probeCases 为 104')),'rev31 instructions')
    z=json.loads(check('margins31.json'))
    must((z['current'],z['recursive'],z['changed']['rows'],z['position']['rows'],z['within']['neither'])==(166,165,15,11,4)
        and z['group']['3_0']['changes']['net']==-1 and z['path']['direct']==15 and z['permutation']['count']==1296
        and z['pinned_six_arms_reproduced'] and z['all']['neither']==432,'rev31 margins')
    x=json.loads(check('ceiling31.json'));a=x['groups']
    must(len(a)==8 and all(k['upper']==k['witness']>=k['grid']>=max(k['vertices']) for k in a.values())
         and [sum(t[k] for t in a.values()) for k in ('rows','grid','upper')]==[600,200,206]
         and x['totals']['upper']==206 and x['promotions']==0,'rev31 bound')
    x=json.loads(check('grammar31.json'));k=x['controls']['weak']['fate']
    must(x['history']['flow']['representatives']==952 and x['history']['factorial']==dict(pair=15,gate=9,interaction=-8,all=16)
         and x['local']['history']['paired']['global_to_local']['net']==7 and [k[j] for j in ('retained','reconstructed','selected','passed')]==[12,5,1,1],'rev31 grammar')
    x=json.loads(check('pair31.json'));r=x['history']['pooled_diagnostic']
    must(x['independent_checks']==16 and x['edge_pass']==[True,False,False,True,False] and
         [r[k] for k in ('calendarIssues','expectedCalendarIssues','bothMiss','leftOnlyHit','rightOnlyHit','bothAct')]==[600,37313,432,3,2,0]
         and not r['complementaryResearchOnly'] and abs(r['residualCorrelation']-.9791642209)<1e-9
         and all(x['synthetic'][k]['complementaryResearchOnly'] for k in ('hold','duplicate')),'rev31 pair')
    x=json.loads(check('feedback31.json'));e=x['examples']
    must(x['legacy_accepts_manual'] and x['missing_anchor_injection']==dict(legacy_consumed=1,strict='feedback_rule') and len(x['rejected'])==19
         and e['positive']['saved']==e['negative']['lost']==4 and e['nofeedback']['writes']==0 and e['positive']['consumed']==3,'rev31 feedback')
    x=json.loads(check('rolling31.json'));a=x['metadata']
    must([a[k] for k in ('used','holes','max_run','min_slack_ms','evaluation_span')]==[2460,220,113,215,37313] and x['review_suffix_test']
         and [x['cal']['all'][k]['hits'] for k in x['arms']]==[589,588,602,591,592,613,625]
         and all(sum(r[j] for r in x['cal_hits_by_quarter'])==x['cal']['all'][k]['hits'] for j,k in enumerate(x['arms'])),'rev31 rolling')
    x=json.loads(check('factor31.json'));h=x['history']
    must(x['hazard_check'] and x['path_check'] and x['review_permuted'] and x['promotions']==0
         and [h[k]['hits'] for k in ('root','pruned','fresh','pooled','equal','recursive')]==[179,174,181,178,173,180]
         and [x['controls'][k]['results']['recursive']['hits'] for k in ('null','weak','unseen_static','unseen_redraw')]==[2942,3273,3311,3015],'rev31 factor')
    for table in [h]+[v['results'] for v in x['controls'].values()]:
        for pair,entry in table.items():
            if '->' not in pair:continue
            left,right=pair.split('->')
            must(table[right]['hits']-table[left]['hits']==entry['gain']-entry['loss'] and
                 entry['joint_gain']+entry['joint_loss']<=entry['joint_changed']<=entry['changed']<=table[left]['n'],'rev31 recombination')
    x=json.loads(check('selector31.json'));h=x['history'];b=h['visibility']
    must(x['suffix'] and x['reloads']==3 and x['gradient_entries']==369 and x['promotions']==0 and
         x['seeds']==[202,184,188,184,181,190,175,183] and h['mean8']['hits']==188 and
         b['neither']==b['available']+b['uncovered']==432 and b['captured']==88 and
         x['inputs']['learn']+b['rescued_vs_old']-b['lost_vs_old']==h['deep']['hits']==202
         and all(sum(r[i] for r in x['by_round'])==h[n]['hits'] for i,n in enumerate(x['round_order'])),'rev31 network')
    extra=rows('cases32.csv')
    must(len(extra)==8 and {x['编号'] for x in extra}=={'C%02d'%i for i in range(49,57)}
         and all(x['正例'] and x['反例'] and None not in x and x['编号'] in probes28['item/'+x['工单']] for x in extra),'rev32 cases')
    must(all(k in cmd for k in ('revision32.md','cases32.csv','forward32.py','lower32.py','FWD_BUDGET','FWD_RESULTS','probeCases 为 104')),'rev32 instructions')
    for k in 'seeds shared java breed rescue rebuild router forward lower'.split():
        must(k+'32.md' in cmd and all(k+'32.'+ext in names for ext in ('py','json','md')),'rev32 files')
    x=json.loads(check('seeds32.json'));u=x['full']['hits']
    must(u==[202,184,188,184,181,190,175,183] and x['one_point']==4356 and x['replay_rows']==4800
        and x['old_miss_rescues'][0]==88 and x['prefix_pick_total']==143 and x['anchored_bps']['200']['avg']==164.25
        and x['controls']['head_only']['to_full']==dict(changed=214,saved=38,lost=53,net=-15)
        and all(168-l+r==n for l,r,n in zip(x['loss_outside_common'],x['old_miss_rescues'],u)),'initialization')
    x=json.loads(check('java32.json'))
    must(x['original_verified'] and x['stream_alignment'] and x['table']==[[188,179,175],[191,169,180],[190,207,197]]
         and x['forecast_mean9']['hit']==202 and sum(x['dev_ce_pick']['hits'])==174,'java streams')
    x=json.loads(check('rescue32.json'));b=x['conditional']['available'];r=x['routing']['deep']
    must(b['observed']==335 and abs(b['reference']-336.38959669)<1e-7 and x['clone_check'] and x['checks']['dp']==31
        and r['common_rescue']['observed']==88 and r['misses_when_available']=={'repeat_original':155,'different_but_miss':92}
        and x['routing']['mean8']['retained_on_union']==51,'coverage')
    x=json.loads(check('shared32.json'));h=x['history']
    must(x['reissue'] and x['suffix'] and x['renamed'] and x['gradient_entries']==473 and h['full']['avg']==192
         and h['head_only']['avg']==193.375 and h['history_only']['hits']==[201] and h['full_mean']['hits']==[200]
         and h['full_mean']['from_learn']==dict(change=442,saved=115,lost=80) and x['controls']['null']['full_mean']==1400
         and x['controls']['stable']['full_mean']==2304 and not x['promotions'],'shared gradient')
    x=json.loads(check('breed32.json'));a=x['history']['result']['recurse']
    must([a[k] for k in ('hits','any_rescue432','actual_rescue432','any_rescue97','actual_rescue97')]==[185,424,129,94,27]
        and x['history']['paired']['residual_to_recurse']==dict(changed=76,won=18,lost=18,net=0) and x['suffix']
        and abs(x['conditional']['2']['recurse']['reference']-128.49869962)<1e-7 and not x['promotions'],'mutation')
    x=json.loads(check('router32.json'));a=x['history']
    must([a[k]['hits'] for k in x['arms']]==[165,187,191,191,194,194] and x['geometries']==8 and x['same_prefix']
        and x['clone'] and x['duplicate_rejected'] and a['equal->recursive']==dict(changed=21,gain=5,loss=5)
        and [x['controls'][k]['scores']['recursive']['hits'] for k in ('null','weak','strong','flip')]==[2153,2458,3551,3002],'routing')
    x=json.loads(check('rebuild32.json'));a=x['controls']['null']
    must(x['identical'] and x['suffix'] and x['original']['wins']==u and x['original']['raw_hits']==13 and x['original']['raw']==56
        and [a[k] for k in ('panels','best_ge202','fixed_ge202','best_ge204','gap_ge129')]==[64,7,3,4,14],'rebuild')
    for k,t in x['panel_totals'].items():
        a=x['controls'][k]
        must(sum(map(max,t))==a['best'] and sum(map(sum,t))==a['sum8'] and len(t)==a['panels'] and
             sum(8*max(r)-sum(r)>=129 for r in t)==a['gap_ge129'] and all(len(r)==8 for r in t),'simulated panels')
    x=json.loads(check('forward32.json'));a=x['complete']
    must(x['synthetic'] and not x['authorized'] and len(x['rejected'])==22 and a['status']=='RECORDS_CONSISTENT'
        and a['paired']['net10']==7 and x['incomplete']['status']=='WAIT_EVIDENCE','forward')
    x=json.loads(check('lower32.json'));a=x['fixture'];e=x['examples']
    must(x['negative_checks']==9 and not x['authorized'] and x['synthetic'] and a['status']=='REPLAY_ONLY'
         and not a['diagnostic_pass'] and not a['checks']['stable'] and e['hold']['action_lower'] is None
         and e['wide']['action_lower']>.37 and e['same']['changed_lower'] is None and e['illustration']['net_lower']<0,'bounds')
    extra=rows('cases33.csv')
    must(len(extra)==8 and {x['编号'] for x in extra}=={'C%02d'%i for i in range(57,65)}
         and all(x['正例'] and x['反例'] and None not in x and x['编号'] in probes28['item/'+x['工单']] for x in extra),'rev33 cases')
    must(all(k in cmd for k in ('revision33.md','cases33.csv','paired33.py','MATCH_REG','MATCH_LEFT','MATCH_RIGHT','probeCases 为 104')),'rev33 instructions')
    for k in 'bottleneck credit family evolve board sampler switch repeat gate paired'.split():
        must(k+'33.md' in cmd and all(k+'33.'+ext in names for ext in ('py','json','md')),'rev33 files')
    x=json.loads(check('bottleneck33.json'));h=x['history'];d=h['paired']['simple->ensemble']
    must(x['suffix'] and x['matched'] and x['collision'] and d['common']['net']==-24 and d['outside']['net']==23
        and h['results']['CGS']['stats']['at_most_1pp']==596 and h['results']['C']['full']['avg']==200.25
        and x['controls']['fixed']['augmented']==1751 and x['controls']['fixed']['blind']==1462,'features')
    x=json.loads(check('credit33.json'));a=x['quota'];z=x['router'];q=a['hindsight']
    must(x['checked'] and x['suffix'] and x['overlap']==dict(both_changed=4,both_effect=2) and q['range']==[180,185]
        and q['paths']==1296 and q['distinct_policies']==6 and a['slices']['common']['net']==-z['slices']['common']['net']==3
        and z['locked']==444 and z['hindsight_grid']['adaptive']==209 and a['stats']['adjusted']['after']==185
        and z['stats']['adjusted']['after']==191,'recursion')
    x=json.loads(check('family33.json'));h=x['history'];d=x['contrasts']
    must(x['representatives']==x['slots']==300 and x['raw_slots']==360 and x['renamed'] and x['suffix']
        and [h[k]['hits'] for k in ('site','board','spread','switch')]==[182,179,196,198]
        and d['spread_to_switch']==dict(changed=140,won=35,lost=33,net=2) and h['switch']['old2']['selected']['observed']==138
        and h['switch']['old7']['selected']['observed']==31 and d['shared_to_switch_both_miss']['net']==24
        and d['shared_to_switch_either_hits']['net']==-26,'families')
    x=json.loads(check('evolve33.json'));h=x['history'];r=h['contrasts']
    must(x['reads']==x['undo_restore']==3 and x['suffix'] and x['promotions']==0 and [t['additions'] for t in h['tape']]==[0,7,6,8]
        and [h['totals'][k]['hits'] for k in x['arms']]==[188,168,159,160] and r['pool']['proposed']['net']==20
        and r['pool']['actual']['net']==1 and r['local']['actual']['net']==-20 and h['interaction']==21,'rewrites')
    x=json.loads(check('board33.json'));h=x['history'];d=h['dissection']
    must(x['checks']==dict(identity=True,suffix=True,renamed=True,gradient_entries=410) and sum(x['seeds'])==1553
        and d['deep']['hits']==194 and d['restricted']['hits']==165 and h['outside']==596
        and x['later']['unconditional']['hit']==624 and d['unconditional']['hits']==209
        and all(r['hits']==sum(r['rounds'])==168-r['lost168']+r['rescued432'] for r in d.values())
        and x['controls']['weak']['table']==1754 and not x['promotions'],'board')
    x=json.loads(check('sampler33.json'))
    must(x['matching_actions']==2460 and x['simulated']['counts']==dict(difference=3,joint=1,later=68,review=3,some_phase=126)
        and x['history']['later']['net']==-6 and x['history']['rest']['hits']==415,'sampling')
    x=json.loads(check('switch33.json'));h=x['history']
    must(x['suffix'] and x['retrospective_only']==224 and x['null_common_net']==-x['null_other_net'] and h['risk']['hits']==207
         and h['risk']['by_round']==[53,47,59,48] and all(r['hits']==200+r['gain']-r['loss']==200+r['common_net']+r['other_net']
             for r in h.values()) and not x['promotions'],'switch')
    x=json.loads(check('repeat33.json'));t=x['controls']
    must([h[k]['hits'] for k in x['names']]==x['source']['hits'] and t['null']['delta_ge7']==11 and t['drift30']['positive']==0
        and all(len(s['panels'])*600==s['n'] and sum(p['risk_net']>=7 for p in s['panels'])==s['delta_ge7']
                and all(sum(p['hits'][j] for p in s['panels'])==s['totals'][k] for j,k in enumerate(x['names'])) for s in t.values()),'rebuild')
    x=json.loads(check('gate33.json'));a=x['cases']
    must(not x['authorized'] and x['checks']==53 and not a['domain']['duplicate'] and not a['domain']['action_change']
        and a['missing']['missing_change']==200 and x['max_suppressed_changes']=={'500':12,'150':3,'75':1},'physical action')
    x=json.loads(check('paired33.json'));a=x['paired']
    must(not x['authorized'] and x['synthetic'] and len(x['rejected'])==16 and a['groups']==x['family']['groups']
        and a['groups']['all']['net10']==-20 and a['direct_bounds']['net']==-.25 and x['wait']['status']=='WAIT_EVIDENCE'
        and x['overlap']['status']=='WAIT_SEQUENTIAL_TIMING','arm comparison')
    extra=rows('cases34.csv')
    must(len(extra)==8 and {x['编号'] for x in extra}=={'C%02d'%i for i in range(65,73)}
         and all(x['正例'] and x['反例'] and None not in x and x['编号'] in probes28['item/'+x['工单']] for x in extra),'rev34 cases')
    must(all(k in cmd for k in ('revision34.md','cases34.csv','abilities34.csv','WindowMatrix34.java','probeCases 为 104')),'rev34 instructions')
    for k in 'capability windows temporal matrix position diverse stability select binding'.split():
        must(k+'34.md' in cmd and all(k+'34.'+ext in names for ext in ('py','json','md')),'rev34 files')
    a=rows('abilities34.csv')
    must(len(a)==14 and {r['编号'] for r in a}=={'A%02d'%i for i in range(1,15)} and all(None not in r
         and r['说明'] in names and 'item/'+r['工单'] in probes28 for r in a),'named')
    x=json.loads(check('capability34.json'));c=x['stats']['能力'];z=rows('capability34.csv')
    must(len(x['rows'])==len(z)==165 and c['event']=={'有计量':8,'未见计量':74} and c['effective']=={'未知':82}
        and c['callable']=={'是':81,'否':1} and all((y['key'],y['name'],y['gap'])==(v['编号'],v['名称'],v['首个缺口'])
        for y,v in zip(x['rows'],z)) and not x['authorized'],'capabilities')
    x=json.loads(check('binding34.json'))
    must(x['scope']=='JAVA_METADATA_ONLY' and x['methods']==x['program_checks']==3 and x['checks']==25
        and x['reasons']['MATCHED_METADATA_ONLY']==2 and x['evidence_alias_on_mutable_input'] and x['extra_field_ignored']
        and not any(x[k] for k in ('teacher_loaded','archive_verified','authorized','promotions')),'teacher')
    x=json.loads(check('windows34.json'))
    must(x['raw']==5000 and x['span']==40223 and x['segments']==29 and x['longest']==1249 and x['coverage']['24']['eligible']==2463
        and x['coverage']['1000']['eligible']==190 and x['cases']['natural']['2000'] is None and x['cases']['natural']['200']['scores']['slope']['hits']==416
        and x['cases']['same1000']['200']['scores']['slope']['hits']==65 and x['cases']['same300']['20']['scores']['slope']['hits']==331
        and x['distinct']['300']['groups']==56 and x['distinct']['1000']['groups']==63,'windows')
    tab=x['cases']['natural'];details=json.loads(check('position34.json'))['details'];z=details['1000']
    must(len(details)==14 and z['selected']==[57]+[0]*8+[133] and z['same_site']==175 and z['adjacent']==177
        and all(x['selected']==tab[w]['scores']['slope']['chosen_counts'] for w,x in details.items()),'position')
    x=json.loads(check('matrix34.json'));u=x['windows']
    must(x['rows']==19230 and x['cells']==15384000 and x['actions']==76920 and not x['authorized']
        and x['source']==hashlib.sha256((root/'WindowMatrix34.java').read_bytes()).hexdigest() and u['12']['flow_to_conditional']['net']==-40
        and all((r['hits']['frequency'],r['hits']['flow'])==(tab[w]['scores']['count']['hits'],tab[w]['scores']['flow']['hits'])
            for w,r in u.items() if r and w in tab) and sum(r['rounded_minus_exact']['frequency']['changed']
            for w,r in u.items() if r and w in tab)==1192,'rolling matrix')
    for ln in check('matrix34.md').splitlines():
        if re.match(r'^\|[0-9]+\|',ln):
            w,n,f,g,m,t,d=map(int,ln.strip('|').split('|'));v=u[str(w)]
            must(n==v['eligible'] and v['hits']==dict(frequency=f,flow=g,multi=m,conditional=t) and t-g==d,'matrix text')
    x=json.loads(check('select34.json'))
    must(x['prefix'] and x['delayed'] and x['promotions']==0 and [x['panels']['300']['scores'][a]['hits']
        for a in ('count24','cum','clock64','fallback','vote')]==[311,307,308,313,319]
        and x['panels']['300']['removed']['20']['fallback']['net']==-10 and x['panels']['1000']['scores']['fallback']['hits']==49,'window choice')
    x=json.loads(check('stability34.json'))
    must(x['overall']['holm05']==0 and x['natural']['pooled']['hypotheses']==759 and x['same300']['selected']['rolling']['hits']==218,'stability')
    x=json.loads(check('temporal34.json'))
    must(x['checks']==dict(derivatives=344,normalization=True,renamed=True,suffix=True) and x['history']['deep']['later']['hits']==569
        and x['history']['without24']['later']['to_deep']==dict(changed=1367,saved=229,lost=269)
        and x['injected']['totals']['deep']==4397 and x['injected']['totals']['without24']==3543
        and x['history']['mean4']['review']['hits']==181 and sum(k['deep'][0] for k in x['ablations'])==2383
        and sum(k['without8'][0] for k in x['ablations'])==2452,'temporal')
    x=json.loads(check('diverse34.json'))
    must(x['suffix'] and x['renamed'] and x['probe_unique_total']==1200 and [t['probe_new'] for t in x['trace']]==[480,240,240,240]
        and [x['history'][a]['hits'] for a in x['arms']]==[190,180,176,168,182,183] and x['contrasts']['fixed']['all']==dict(changed=300,won=72,lost=57,net=15)
        and x['history']['archive']['rescued432']==132 and x['controls']['in_weak']['archive']==1117
        and x['retention']['in_weak']['pool_correct_final']==5,'generation')
    print(len(names)+1,'files including manifest, 351 commits, 27 items, 463 keys, 291 submetrics, 32 directions, 104 probe cases. Plan only.')
if __name__=='__main__':verify()
