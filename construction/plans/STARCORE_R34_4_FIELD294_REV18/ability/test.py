"""Replay the Android report's lifecycle projection on 294 observations and controlled inputs."""
import argparse, collections, hashlib, json, subprocess, tempfile
from pathlib import Path
P = Path('app/src/main/java/com/ethk3/novaonepro/strategyv2')
BLOBS = {
    'ReportObjectIndexR30':'709905dd51c5d2aeae8c976de980daf116adc7ed',
    'RepairDiagnosisR32':'2e6e25118ae9ac7e7e4c4e12646be66f7b9a52dd',
    'ReportRepairCaseIndexR335':'007a126b33ee3817cc9501b19e5f418e3b07e817',
    'CapabilityNeedDiagnosticsR335':'31dafe3a43cd5d2a52fe95b7e260a63b97e7f793',
    'ResearchResultContractR31':'d3a92fdc7091cf2fd4d8ff1cf92229a2f8790fbc',
}
def check(ok,msg):
    if not ok: raise ValueError(msg)
def sha(b):return hashlib.sha256(b).hexdigest()
def key(*xs):
    pieces=[str(x).encode() for x in xs]
    return sha(b''.join(str(len(b)).encode()+b':'+b for b in pieces))
def canonical(x):return json.dumps(x,ensure_ascii=False,separators=(',',':'),sort_keys=True).encode()
def load(file,expect):
    raw=file.read_bytes()
    check(sha(raw)==expect,'unexpected 294 original '+file.name)
    return json.loads(raw)
def sources(root):
    contents={}
    for k,h in BLOBS.items():
        b=(root/P/(k+'.java')).read_bytes()
        blob=hashlib.sha1(b'blob '+str(len(b)).encode()+bytes([0])+b).hexdigest()
        check(blob==h,'rerun after remapping source: '+k)
        contents[k]=b.decode()
    return contents
def compiled(src,x):
    def lines(k,a,b):return '\n'.join(src[k].splitlines()[a-1:b])
    index='ReportObjectIndexR30'
    # Only the known, registered R01-R18 views are used here. Matrix consumer lookup is not emulated.
    code="""import java.util.*;
class ResearchMeasureKindR31 {static void fromViewId(String s){if(!s.matches("R(0[1-9]|1[0-8])")) throw new AssertionError();}}
class ResearchResultContractR31 {
"""+lines('ResearchResultContractR31',20,20)+lines('ResearchResultContractR31',24,24)+lines('ResearchResultContractR31',31,35)+"""
}
class Probe {
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object x){return x instanceof Map?(Map<String,Object>)x:Collections.emptyMap();}
    static Number number(Object x){return x instanceof Number && Double.isFinite(((Number)x).doubleValue())?(Number)x:null;}
"""+lines(index,162,179)+"""
    static Map<String,Object> wired(String id,String kind,Map<String,Object> row){
"""+lines(index,92,105)+"""
        return layers;
    }
    static String describe(Map<String,Object> row){
        StringJoiner s=new StringJoiner("/");
        for(String k:new String[]{"implemented","ran","produced","consumed","effective","status"})s.add((String)row.get(k));
        return s.toString();
    }
    static String gap(String group,Map<?,?> x){
        String stage;
        if(false)throw new AssertionError();
"""+lines('RepairDiagnosisR32',266,270)+"""
        return stage;
    }
"""+lines('RepairDiagnosisR32',120,120)+"""
    public static void main(String[] args) throws Exception{
        Scanner in=new Scanner(System.in);
        while(in.hasNextLine()){
            String[] a=in.nextLine().split(" ");
            Map<String,Object> row=new HashMap<>();
            if(!"null".equals(a[2]))row.put("currentSourceProducedFrames",Long.parseLong(a[2]));
            if(!"null".equals(a[3]))row.put("implemented",Boolean.valueOf(a[3]));
            if(!"null".equals(a[4]))row.put("consumed",Boolean.valueOf(a[4]));
            System.out.println(describe(wired(a[0],a[1],row)));
        }
        Map<String,Object> row=new HashMap<>();
        row.put("currentSourceProducedFrames",1L);row.put("implemented",true);row.put("consumed",true);
        row.put("frameHasValues",true);row.put("advantage",true);row.put("effective",true);
        System.out.println(describe(wired("R05","RESEARCH_CHART",row)));
        System.out.println(describe(layersR31(new ObjectFactsR31("R05","RESEARCH_CHART","example",true,true,true,true,true,true,true))));
        row.put("consumed",false);row.put("produced",true);
        System.out.println(describe(wired("R11","RESEARCH_CHART",row)));
        System.out.println(gap("researchCharts",row));
        row.remove("consumed");
        System.out.println(gap("legacyCharts",row));
    }
}"""
    rows=[o for g in ('capabilities','matrices','researchCharts','legacyCharts') for o in x[g]['objects']]
    inputs=''.join(' '.join([o['objectId'],o['objectKind']]+[json.dumps(o.get(k)) for k in ['currentSourceProducedFrames','implemented','consumed']])+'\n' for o in rows)
    with tempfile.TemporaryDirectory() as tmp:
        f=Path(tmp)/'Probe.java';f.write_text(code,encoding='utf-8')
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-proc:none','-encoding','UTF-8','-d',tmp,str(f)],check=True)
        obs=subprocess.check_output(['java','-cp',tmp,'Probe'],text=True,input=inputs).splitlines()
    values=['implemented','ran','produced','consumed','effective','status']
    check(len(rows)==149 and len(obs)==154,'lifecycle count')
    for o,line in zip(rows,obs):
        check('/'.join(o['lifecycleR31'][k] for k in values)==line,'original projection mismatch')
    probes=obs[-5:]
    check(probes==['YES/COMMITTED/UNKNOWN/YES/UNKNOWN/NOT_PASS','YES/COMMITTED/VALUES/YES/YES/PASS',
                   'YES/COMMITTED/UNKNOWN/NOT_APPLICABLE/NOT_APPLICABLE/NOT_PASS',
                   'NO_RECORDED_CONSUMPTION','CONSUMPTION_UNKNOWN'],'counterexample drift')
    return dict(fields=values,sameInputRows=149,actionProjection=probes[0],layerPositiveControl=probes[1],
                readOnlyProjection=probes[2],readOnlyProducedBranch=probes[3],legacyProducedBranch=probes[4])
def run(a):
    r=load(a.field/'R30_REPORT.json','ce3b606c6fa7c5d42f419c1d2f1d84532d1c28ec65d2b7dbe96095ada3d9e47e')
    u=load(a.field/'UPGRADE_DIAGNOSIS.json','7c219fabc413647106b609aa0460a244a399aa8ba88e219981efcb8acbe6ff89')
    src=sources(a.source);check(src==sources(a.candidate),'baseline differs')
    ch=r['chapters'][11];d=ch['capabilityRepairR32'];x=r['objectIndex'];ref=ch['objectIndex']
    check(ref['reference']=='R30_REPORT.json#/objectIndex' and ref['sha256']==sha(canonical(x)),'root reference')
    check(d==u['capabilityRepairR32'],'upgrade differs')
    groups=['capabilities','matrices','researchCharts','legacyCharts','logicalTables']
    records={(g,e['id']):e for g in groups for e in x[g]['objects']}
    cases={(e['group'],e['objectId']):e for e in d['improvementCasesR335']['cases']}
    check(len(records)==len(cases)==len(d['rows'])==165 and set(records)==set(cases)=={(e['group'],e['id']) for e in d['rows']},'object keys')
    for item in d['rows']:
        k=(item['group'],item['id']);orig=records[k];entry=cases[k]
        digest=sha(canonical(orig));case=key('R335_CASE_V1',*k)
        check(digest==entry['sourceObjectSha256']==item['evidenceContract']['sourceObjectSha256'],'source identity')
        check(entry['caseKey']==case and entry['firstObservedGap']==item['firstKnownGap'],'case identity')
        check(entry['occurrenceId']==key('R335_OCCURRENCE_V1',case,x['sourceCommit'],x['sourceSnapshot'],digest,item['firstKnownGap']),'occurrence')
    needs=d['capabilityNeedDiagnosticsR335']['needResults']
    check(needs==x['capabilityNeedDiagnosticsR335']['needResults'] and len(needs)==8,'registry')
    needInfo=[dict(need=n['needKey'],state=n['classification'],objectRefs=[v['objectKey'] for v in n['relatedObjectObservations']],declarations=sum(v['status']=='PRESENT_DECLARATION_ONLY' for v in n['requiredOwnerInspections'])) for n in needs]
    links=[t for n in needInfo for t in n['objectRefs']]
    life=x['lifecycleEntriesR31']
    check(len(life)==149 and all(o['lifecycleR31'] in life for (g,i),o in records.items() if g!='logicalTables'),'duplicated lifecycle index')
    conflicted=[o for (g,i),o in records.items() if g=='legacyCharts' and o['lifecycleR31']['consumed']=='NOT_APPLICABLE' and cases[(g,i)]['firstObservedGap']=='CONSUMPTION_UNKNOWN']
    ages={x['sourceSnapshot']-o['runtimeReference']['updated_at'] for o in conflicted}
    check(len(conflicted)==14 and ages=={343028855} and all(o['produced'] is True and o['lifecycleR31']['produced']=='UNKNOWN' for o in conflicted),'cache conflict')
    readonly=[i for (g,i),o in records.items() if g=='researchCharts' and o['lifecycleR31']['consumed']=='NOT_APPLICABLE']
    check(sorted(readonly)==['R11','R14','R18'] and all(cases['researchCharts',i]['firstObservedGap']=='NO_RECORDED_OUTPUT' for i in readonly),'read-only gap')
    return dict(scope='294_ORIGINAL_AND_HOST_PROJECTION_ONLY',filesPinned=len(src),sameChapterAndUpgrade=True,
                verifiedObjectAndOccurrenceChains=len(records),needs=needInfo,needRefs=len(links),distinctNeedRefs=len(set(links)),
                lifecycle={k:dict(collections.Counter(o[k] for o in life)) for k in ('implemented','ran','produced','consumed','effective','status')},
                legacyReadOnlyConsumptionUnknown=len(conflicted),metadataAgeMs=ages.pop(),readOnlyWithNoOutput=readonly,
                projection=compiled(src,x))
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for k in ('field','source','candidate'):p.add_argument('--'+k,type=Path,required=True)
    print(json.dumps(run(p.parse_args()),ensure_ascii=False,sort_keys=True,indent=2))
