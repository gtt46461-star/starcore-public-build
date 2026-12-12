"""Read the 294 report; exercise original 296 and REV17 projections. No device or business writes."""
from pathlib import Path
from hashlib import sha256
from collections import Counter
import argparse,json,re,sqlite3,subprocess,tempfile
def ck(flag,name):
    if not flag:raise ValueError(name)
def binary_hash(s):return sha256(s.encode('utf8')).hexdigest()
def load(p):return json.loads(p.read_bytes())
def field(folder):
    r=load(folder/'R30_REPORT.json');u=load(folder/'UPGRADE_DIAGNOSIS.json')
    ix=r['objectIndex']; q=r['chapters'][11]['completeSnapshotEvidenceR31']['sources']
    version=r['snapshotWatermark']['sourceCommit']
    ck(version=='8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78','source not 294')
    scope=load(folder/'DIAGNOSTIC_SCOPE.json')
    dbrows={x['table']:x['rows'] for x in scope['tables']}
    dbrecent={x['table'] for x in scope['recentEvidence']}
    volume={}
    for name in ('researchRuns','researchMeasures','researchFrames','researchCurrentActionsR342','researchCurrentHeadsR342','researchProposals','researchConsumption'):
        part=ix['boundedPayloads'][name];table=part['sourceTable']
        ck(part['shown']==len(q[name]) and part['total']==dbrows[table] and table not in dbrecent,'volume '+name)
        volume[name]=[part['total'],part['shown'],part['omitted']]
    rows={x['id']:x for x in ix['researchCharts']['objects']}
    ck(len(rows)==18,'graph ids')
    reg={v['view_id']:v for v in q['repairFrameIndex']}
    ck(len(reg)==len(q['repairFrameIndex'])==17 and set(rows)-set(reg)=={'R06'},'latest indexes')
    detail={x['objectId']:x for x in u['capabilityRepairR32']['rows'] if x.get('objectKind')=='RESEARCH_CHART'}
    if not detail:detail={x.get('id',x.get('objectId')):x for x in u['capabilityRepairR32']['rows'][102:120]}
    ck(set(detail)==set(rows),'repair row ids')
    tabs=r['researchTables']
    ck(len(tabs)==16 and all(x==y or all(x[k]==y[k] for k in ('id','returnedRows','currentSourceRows','rows','hasMore')) for x,y in zip(tabs,ix['logicalTables']['objects'])),'logical tables')
    src={}
    for row in q['researchMeasures']+[entry for t in tabs for entry in t['rows'] if 'payload_json' in entry]:
        payload=json.loads(row['payload_json']);key=row['measure_key']
        ck(payload['viewId']==payload['frame']['viewId']==key,'ID cross-check')
        if row.get('payload_json_inline_sha256'):
            ck(binary_hash(row['payload_json'])==row['payload_json_inline_sha256'],'inline SHA256')
        if row['run_id']==reg[key]['run_id']:
            ck(payload['sourceContract']['source']!=version and key not in src,'wrong old run')
            src[key]=payload
    ck(set(src)=={'R02','R05','R07','R10','R11','R12','R16','R18'},'exact run samples')
    projections={}
    for x in q['researchFrames']:
        v=x['view_id']; f=json.loads(x['payload_json']); ref=reg[v]
        ck(binary_hash(x['payload_json'])==x['payload_hash']==ref['payload_hash']==ref['frame_id'],'cache hash')
        ck(f['viewId']==v and x['run_id']==f['runId']==ref['run_id'],'cache identity')
        projections[v]=f
    ck(set(projections)=={'R17','R18'},'attached cache IDs')
    oldcost=src['R18']['computationNs'];cost=projections['R18']['computationNs']
    ck(projections['R18']['fullMachineFrameSha256']==src['R18']['inputHash'] and oldcost!=cost,'R18 cost')
    listing={}
    for name,y in sorted(rows.items()):
        c=y['consumptionEvidenceR343']; l=y['lifecycleR31']; row=detail[name]
        ck(y['currentSourceProducedFrames']==row['currentSourceProducedFrames']==0 and y['actualSourceConsumptionReceipts']==row['actualSourceConsumptionReceipts']==0 and y['actualSourceNonBornActionReceipts']==0 and y['currentSourceNonBornActionRows']==0,'receipts '+name)
        ck(c['bornComplete'] and c['nonBornComplete'] and c['bornExact']==c['nonBornExact']==0,'completeness')
        ck(l['ran']=='UNKNOWN' and l['produced']=='NO' and l['consumed']==('NOT_APPLICABLE' if name in ('R11','R14','R18') else 'NO'),'read versus action')
        ck(y['runtimeReference']==reg.get(name) and (not y['notProducedReason'])==(name in reg),'reference')
        frame=src[name]['frame'] if name in src else projections.get(name)
        state=('NO_INDEX' if name not in reg else 'INDEX_ONLY' if frame is None else 'POINT_ROWS' if frame['points'] else frame['reason'])
        listing[name]=dict(oldEvidence=state,currentCommitted=0,ran=l['ran'],consumer=l['consumed'],producerReasonAttached=bool(y['notProducedReason']),oldPointRows=len(frame['points']) if frame else None)
    legacy=ix['legacyCharts']['objects']
    ck(len(legacy)==29 and all(o['lifecycleR31']['produced']=='UNKNOWN' for o in legacy),'legacy rows')
    inventory={t['id']:[t['returnedRows'],t['totalMatchingRows'],t['currentSourceRows']] for t in tabs}
    blocks=src['R02']['frame']['points']
    topology=src['R05']['frame']
    budget=src['R16']['frame']
    costs={rec['task']:rec['actualContinuationCpuNs'] for rec in budget['actualTaskCpu']}
    details=dict(R02finiteColumnsByBlock=[sum(isinstance(v,(float,int)) for v in b['stack']) for b in blocks],
        R02nominalCounts=[b['n'] for b in blocks], R05edges=len(topology['edges']),
        R05nonSamples=sum(p['n']==-1 for p in topology['points']),R16cpuRecords=len(costs),
        R16positiveCpu=sum(v>0 for v in costs.values()), R16pending=[p['n'] for p in budget['points']],
        R16positivePendingMatchingCpu=sum(p['n']>0 and costs[p['label']]==p['value']*1e6 for p in budget['points']))
    ck(details['R02finiteColumnsByBlock']==[12]*9+[0] and details['R16positivePendingMatchingCpu']==2,'block gaps and task overlap')
    return dict(groupCounts=dict(Counter(z['oldEvidence'] for z in listing.values())),byView=listing,snapshotTotalsDisplayedOmitted=volume,
                historicalPayloadFacts=details,
                legacyStored=[o['id'] for o in legacy if o['produced'] is True],legacyLifecycleUnknown=len(legacy),
                tableReturnedMatchingCurrent=inventory,tableCurrentSourceNull=sum(t['currentSourceRows'] is None for t in tabs),
                R18=dict(sameRunAndFrameHash=True,displayNs=cost,measurementNs=oldcost)),src,projections['R18']
PREFIX='app/src/main/java/com/ethk3/novaonepro'
JAVA=r'''
package com.ethk3.novaonepro;
import java.util.*;
import java.nio.file.*;
import com.ethk3.novaonepro.strategyv2.*;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
@SuppressWarnings({"rawtypes","unchecked"}) public class Check18 {
 static Map<String,Object> read(String file)throws Exception{return (Map<String,Object>)JsonR27.parse(Files.readString(Path.of(file)));}
 static Map<String,Object> measure(Map<String,Object> f) {
   classifyFrameR335(f);Map<String,Object> info=new LinkedHashMap<>();
   info.put("candidateClassifiedPoints", f.get("validPointCount"));info.put("usable",f.get("usableResearchProduct"));
   info.put("newStatus",f.get("status"));return info;
 }
 public static void main(String[] args)throws Exception{
   Map<String,Object> result=new TreeMap<>();
   Map<String,Object> data=read(args[0]);
   for(String view:data.keySet()){
     Map<String,Object> s=(Map<String,Object>)data.get(view), f=(Map<String,Object>)s.get("frame");
     String digest=StatsR27.sha256(JsonR27.write(f));if(!digest.equals(s.get("inputHash")))throw new AssertionError("original "+view);
     Map<String,Object> bounded=ResearchFrameBoundR30R1.project(f);
     Panel p=panel(ResearchGraphSpecsR30R1.ALL.get(Integer.parseInt(view.substring(1))-1),bounded,"old","SELECT",100,"test");
     Map<String,Object> m=measure(f);
     m.put("oldPayloadProjectedCanDraw",p.canDraw());m.put("displaySamples",p.finitePointCount);m.put("displayNodes",p.drawableNodes);
     result.put(view,m);
   }
   Map<String,Object> ex=read(args[1]); String orig=String.valueOf(((Map)data.get("R18")).get("inputHash"));
   boolean raw=matchesOriginalFrame(orig,ex);
   ex.put("computationNs",1L);ex.put("role","SELECT");ex.put("points",List.of(Map.of("label","changed","value",1,"n",9)));
   String cacheBytes=JsonR27.write(ex);String newCacheHash=StatsR27.sha256(cacheBytes);
   boolean changed=matchesOriginalFrame(orig,ex)&&newCacheHash.equals(StatsR27.sha256(cacheBytes));
   ex.put("fullMachineFrameSha256","ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff");
   result.put("referenceOnlyTest",List.of(raw,changed,matchesOriginalFrame(orig,ex)));
   Map<String,Object> r13=new LinkedHashMap<>();
   r13.put("viewId","R13"); r13.put("status","MEASURED_RESEARCH_ONLY");
   r13.put("points",List.of(Map.of("n",4,"value",.25,"expected",.40,"supported",false)));
   result.put("smallCalibration",measure(r13));
   Map<String,Object> r16=new LinkedHashMap<>();
   r16.put("viewId","R16");r16.put("status","MEASURED_RESEARCH_ONLY");
   r16.put("points",List.of(Map.of("n",12,"value",7.0)));r16.put("actualTaskCpu",List.of(Map.of("actualContinuationCpuNs",7000000L)));
   result.put("singleBudgetPoint",measure(r16));
   System.out.println(JsonR27.write(result));
 }
'''
def execute(root,records,projection):
    src=root/PREFIX
    def get(n):
        p=src/(n+'.java')
        return (p if p.exists() else src/'strategyv2'/(n+'.java')).read_text()
    obs=get('ResearchObservatoryR30R1')
    work=get('ResearchWorkbenchRepositoryR30R1')
    code=JAVA+' static void classifyFrameR335('+obs.split(' static void classifyFrameR335(',1)[1].split(' static void appendHeadR335(',1)[0]+' static boolean matchesOriginalFrame('+work.split(' static boolean matchesOriginalFrame(',1)[1]
    with tempfile.TemporaryDirectory() as tmp:
        d=Path(tmp)
        for n in ['V51ChecksumEngine','ResearchVisualDataR82','ReportSourceStateR341','StatsR27','JsonR27','ResearchFrameBoundR30R1','ResearchGraphSpecsR30R1','ResearchMeasureKindR31']:
            (d/(n+'.java')).write_text(get(n))
        (d/'ResearchResultContractR31.java').write_text('\n'.join(get('ResearchResultContractR31').splitlines()[:37])+'\n}')
        (d/'MatrixRegistryR30.java').write_text('package com.ethk3.novaonepro.strategyv2; import java.util.*; class MatrixRegistryR30{static class Definition{String namespace,kind;} static List<Definition> all(){throw new AssertionError();}}')
        (d/'Check18.java').write_text(code)
        (d/'measure.json').write_text(json.dumps(records,ensure_ascii=False))
        (d/'display.json').write_text(json.dumps(projection,ensure_ascii=False))
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-proc:none','-d',tmp,*map(str,sorted(d.glob('*.java')))],check=True)
        result=json.loads(subprocess.check_output(['java','-cp',tmp,'com.ethk3.novaonepro.Check18',str(d/'measure.json'),str(d/'display.json')]))
    snap=get('ReportSnapshotR30')
    sql=snap.split('q.add("researchProduced:"+graph.id,committedFrames',1)[1].split(':"NULL"',1)[0]
    pred=re.search(r'String current="([^"]+)"\+BuildConfig.SOURCE_COMMIT_R26\+"([^"]*)"',snap).groups()
    base,join,rule,end=re.findall('"([^"]*)"',sql)
    sql='SELECT '+base+join+"'R13'"+rule+pred[0]+'this'+pred[1]+end
    ck('length(f.payload_hash)=64' in snap and "AND r.status='COMMITTED' AND r.source_commit='" in snap,'report count')
    with sqlite3.connect(':memory:') as db:
        db.executescript("CREATE TABLE r30r1_chart_cache(view_id,frame_id,run_id,payload_hash,payload_json);CREATE TABLE r30r1_analysis_run(run_id,source_commit,status,summary_json);INSERT INTO r30r1_analysis_run VALUES('a','this','COMMITTED','{}');INSERT INTO r30r1_chart_cache VALUES('R13','key','a',NULL,'{}');")
        counts=[]
        for cell in ['x'*63,'q'*64,binary_hash('{}')]:
            db.execute('UPDATE r30r1_chart_cache SET payload_hash=?',(cell,))
            counts.append(db.execute(sql).fetchone()[0])
        for key in ('source_commit','status'):
            with db:
                db.execute('UPDATE r30r1_analysis_run SET '+key+"='other'")
                ck(db.execute(sql).fetchone()[0]==0,'filter '+key)
                db.execute("UPDATE r30r1_analysis_run SET source_commit='this',status='COMMITTED'")
    result['weakCountByLength']=counts
    stamps=dict(re.findall(r'case "(R\d+)":sql="([^"]+)";break;',obs.split('static String sourceWatermarkR335',1)[1]))
    ck(',"R15").contains(view)?"DATASET_AND_POLICIES"' in obs and 'frame.put("modelReplayPerformance",ModelReplayStudyR30R1.summary(w.ro))' in obs,'R15 key')
    ck('if(decided)' in obs and 'WAITING_NEW_RESEARCH_SOURCE_PAGE' in obs,'reuse')
    with sqlite3.connect(':memory:') as db:
        db.executescript("""CREATE TABLE r34_atomnet_optimizer_step(publication_id,state_hash,recorded_at);
            CREATE TABLE r31_atomnet_publication(publication_id,state_hash,status);
            CREATE TABLE r30_model_surface(dummy);CREATE TABLE r30_model_call(dummy);
            INSERT INTO r34_atomnet_optimizer_step VALUES('p','s',42);
            INSERT INTO r31_atomnet_publication VALUES('p','s','PUBLISHED');""")
        def r14():
            return [db.execute(stamps['R14']).fetchone()[0],db.execute('SELECT count(*) FROM r30_model_call').fetchone()[0]]
        before=r14()
        db.execute('INSERT INTO r30_model_call VALUES(1)')
        after=r14()
        ck(before[0]==after[0] and before[1]+1==after[1] and '"r30_model_call"' in obs,'missing consumption watermark')
        result['R14same64IssueBucket']={'stampUnchanged':True,'callCounts':[before[1],after[1]]}
    ck(counts==[0,1,1] and result['referenceOnlyTest']==[True,True,False],'controls')
    ck(result['smallCalibration']['usable'] and result['singleBudgetPoint']['candidateClassifiedPoints']==2,'typing')
    ck([result[k]['displaySamples'] for k in ('R02','R05','R16')]==[9,0,6] and result['R05']['displayNodes']==28 and result['R16']['candidateClassifiedPoints']==15,'original projections')
    return result
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for key in ['field','source','candidate']:p.add_argument('--'+key,type=Path,required=True)
    a=p.parse_args()
    facts,records,projection=field(a.field)
    out=dict(original=facts,source=execute(a.source,records,projection),candidate=execute(a.candidate,records,projection),scope='REPORT_AND_HOST_PROJECTIONS_ONLY')
    print(json.dumps(out,ensure_ascii=False,sort_keys=True,indent=2))
