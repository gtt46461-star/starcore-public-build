#!/usr/bin/env python3
"""Recheck the exact 294 archive and 296 sources, with separate off-device counterexamples."""
import argparse, hashlib, io, itertools, json, re, sqlite3, subprocess, tempfile, zipfile
from pathlib import Path

SOURCE_SHA = {'ChartRegistryR31.java': '14df191c9245a7377dab034e1159ee64e85a161055f501bfbdbcef759a2b2704',
 'ChartsActivityR83.java': 'b807fc8ba16d99f514ebe2ffbe1bc4e08e3a98d6b0c10289d1204ece1f1c92f8',
 'ChartsRepositoryR27.java': 'e1977bb4f91c92bb4296d7fa94a62087ff1fc0d4d32bf2ccab842b412a0f0c70',
 'ChartsRepositoryR83.java': '74450ceb0b746b0ba73e174f3e046086d87a8bd9c5f757ba045b2489f6bbbc4e',
 'DbHelper.java': 'b198b0c464656bb9b06e037bf0e75f821da67fe6a64d5c39fe274b4b7ae68054',
 'ReportSourceStateR341.java': '258637b8bd719809788e88f8c302a5ba87752429fc0e25a623f7c455f63cdb0c',
 'ResearchVisualDataR82.java': '5d794fc9a83292b91d21749bf8662693ceee23bf98e6f4ad92c1775dbf05f61c',
 'ResearchWorkbenchActivityR30R1.java': '3864d0a0bbf947ec978155bf85ab3104e7e6867e56bbbbc10fecc5bc53b29104',
 'ResearchWorkbenchRepositoryR30R1.java': '177e87510c21eb328cfbf60c270cfb9d2007b36f273077a9f7dba81ca3198117',
 'V51ChecksumEngine.java': '7eab28db8d9f9b2cb7ecd8c8e4c33e05da76ad619e769e1894b0c2af6123284d',
 'r952/ResearchChartViewR82.java': 'e175e981204697f35b51003ec042e476f9292b35c3797f46ca1fa4833612cc8d',
 'strategyv2/BrierSkillR27.java': '13e341151b05eb7105a48172c55b0612030cbdc5ac395c13c5f02c6e7e914abf',
 'strategyv2/ChartCacheR27.java': 'b4150152f45c9346ad2b07c0c1df8f1cb3c40ed4b5c655093f5dde9fe15698cb',
 'strategyv2/JsonR27.java': '35fce88a64f2f5bc1a88f863d0d3cf632179943873b3500b9a54e3fd1101159a',
 'strategyv2/ReportChartsR30.java': '19990904c68229ff190cb4d925ee2478d682cfab63974076675afc02b9f0871f',
 'strategyv2/ReportObjectIndexR30.java': 'ad8d2847a3e28fc8666a10adb0819f10517e61493b1d70591596c3290c037a79',
 'strategyv2/ReportSnapshotR30.java': '7619de53525da6508890383d785feab5c1638fab15f3183272da34f577640751',
 'strategyv2/ResearchContextR30R1.java': '1cf4bd9da2fecc72e955774dfb39ec8f57c817bea1e8f3b882572fbd4030bc12',
 'strategyv2/ResearchFrameBoundR30R1.java': '474240701350b67212e12b41f36f8678b206d6ed359b5203cea5a814e5d6ece2',
 'strategyv2/ResearchGraphSpecsR30R1.java': 'f9bd370079e2db2257e92f06eaeb218d31a642747b412ff99a64c9946ab6e828',
 'strategyv2/ResearchInputContextR33.java': '961f4b626784ac7b5ca03377e4b13c244239f97e5e6af1790c852cf12bc88c53',
 'strategyv2/ResearchObservatoryR30R1.java': '25a98a6ea92e3bc248ac035039540f53fdbb11e1473ecf65dcafd0caaf2a7ff5',
 'strategyv2/ResearchPoolR27.java': '693d89b066d03b743555ffe60d13d9b88ea78c81bbb21a753b5ee288f10252ff',
 'strategyv2/ResearchSchemaR30R1.java': 'cd76115e79a012c650ae2fae5f1e1364e279c6822e7c5e7c304cf50a4f73ebd7',
 'strategyv2/RuntimeR27.java': '7c801017f745029b219fe9864da625f381e5cc684448285000182ef8ff313c26',
 'strategyv2/StatsR27.java': 'a7b4645a2247af79c2db75389f7c1c044bf31d20cb0b100fe4b2fa09bdfd9daa'}
REPORT_SHA = '48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264'
def check(b, reason):
    if not b:
        raise ValueError(reason)

def report(path):
    check(hashlib.sha256(path.read_bytes()).hexdigest()==REPORT_SHA, 'Use original outer 294 zip')
    with zipfile.ZipFile(path) as outer:
        entries=[n for n in outer.namelist() if n.endswith('/STARCORE_FULL_REPORT.zip')]
        check(len(entries)==1,'Expected one inner report')
        with zipfile.ZipFile(io.BytesIO(outer.read(entries[0]))) as inner:
            def read(name):
                hits=[n for n in inner.namelist() if n.split('/')[-1]==name]
                check(len(hits)==1,name)
                return json.loads(inner.read(hits[0]))
            obj=read('R30_REPORT.json')['objectIndex']
            rows=read('UPGRADE_DIAGNOSIS.json')['capabilityRepairR32']['rows']
    panels=obj['legacyCharts']['objects']
    r=[i for i in rows if i['group']=='researchCharts']
    t=[i for i in rows if i['group']=='logicalTables']
    check(len(panels)==29 and len(t)==16 and len(r)==18,'Chart/table cardinality')
    check([i['id'] for i in r]==[f'R{k:02}' for k in range(1,19)],'Research IDs')
    check(all(i['currentSourceProducedFrames']==i['actualSourceConsumptionReceipts']==0 and
              i['shown'] is None and i['ran']=='UNKNOWN' for i in r),'Research facts')
    check(all(i['shown'] is None for i in rows if i['group']=='legacyCharts'),'UI proof')
    cached=[i for i in panels if i['produced'] is True]
    check(len(cached)==14 and all(i['lifecycleR31']['produced']=='UNKNOWN' for i in cached),'Legacy facts')
    lag={obj['sourceSnapshot']-i['runtimeReference']['updated_at'] for i in cached}
    check(lag=={343028855},'Legacy timestamps')
    check([i['shown'] for i in t]==[8,0,0,3,0,1,0,8,4,1,0,0,0,8,0,8],'Logical page rows')
    return dict(metadataTrue=len(cached),ageMs=next(iter(lag)),screenUnknown=len(panels)+len(r),
                researchCurrentZero=len(r),nonemptyTablePages=sum(i['shown']>0 for i in t))

def fixture(src):
    # The two SQLite examples deliberately isolate just the input fields relevant to each predicate.
    db=sqlite3.connect(':memory:')
    db.execute('CREATE TABLE sh(target_issue TEXT PRIMARY KEY,settled INT,selected_hit_p REAL,hit_label INT,abi TEXT)')
    db.executemany('INSERT INTO sh VALUES (?,1,?,?,?)',[
                   ('1',0.55,1,'A'),('2',0.55,0,'B'),('3',0.55,2,'B')])
    where=' WHERE settled=1 AND hit_label>=0 AND selected_hit_p>0 AND selected_hit_p<=1 ORDER BY target_issue DESC LIMIT 2000'
    if src:
        check(where in src['ChartsRepositoryR83'],'R83 predicate changed')
    old=db.execute('SELECT selected_hit_p,hit_label FROM sh'+where).fetchall()
    fixed=db.execute('SELECT abi,count(*),sum(hit_label) FROM sh WHERE settled=1 AND selected_hit_p>0 AND selected_hit_p<=1 AND hit_label IN(0,1) GROUP BY abi ORDER BY abi').fetchall()
    check(len(old)==3 and sum(h==1 for p,h in old)==1 and fixed==[('A',1,1),('B',1,0)],'CH03 population')
    # 296 table definitions, with the run already selected and verified by the caller.
    if src:
        schema=src['ResearchSchemaR30R1']
        db.execute('PRAGMA foreign_keys=ON')
        for table in ['r30r1_analysis_run','r30r1_research_measure']:
            db.execute(re.search('"(CREATE TABLE IF NOT EXISTS '+table+r'\(.*?)"',schema).group(1))
        db.execute("INSERT INTO r30r1_analysis_run VALUES('run','d','p','SELECT','c',1,1,2,'h','COMMITTED','{}',1)")
        check('"QUANTUM_APPLIED:"+session+":"+task+":"+actualQuantum' in src['ResearchPoolR27'],'R16 key changed')
    else:
        db.execute('CREATE TABLE r30r1_research_measure(run_id,measure_key,kind,parent_hash,block_id,lo,hi,n,g,l,u,payload,PRIMARY KEY(run_id,measure_key))')
    def save(k):
        db.execute("INSERT OR IGNORE INTO r30r1_research_measure VALUES('run',?,'RESOURCE_QUANTUM_APPLICATION','p','CURRENT_ORIGINAL_POOL_SESSION',1,2,0,NULL,NULL,NULL,'{}')",(k,))
    for i in [1,2,3,3]:
        save('QUANTUM_APPLIED:s:t:100')
        save(f'V2:s:t:owner:fence:{i}')
    n=db.execute("SELECT count(*) FROM r30r1_research_measure WHERE measure_key LIKE 'QUANTUM%'").fetchone()[0]
    new=db.execute("SELECT count(*) FROM r30r1_research_measure WHERE measure_key LIKE 'V2:%'").fetchone()[0]
    check((n,new)==(1,3),'CH04 identity')
    db.close()
    # Recreate the P05 60-edge, no-shared-node case, including ten-character labels.
    if src:
        check('if (pts.size() >= 118) break;' in src['ChartCacheR27'],'P05 producer changed')
    edges=[(f'{i:010x}',f'{i+1:010x}') for i in range(0,120,2)]
    points=[k for edge in edges for k in edge]
    def visible(names):
        return sum(a in names and b in names for a,b in edges)
    check(visible(points[:118])==59 and visible(points)==60,'CH05 missing edge')
    parents=[f'{k:064x}' for k in range(1,9)]
    pairs=[a+'/'+b for a,b in itertools.combinations(parents,2)]
    check(len({p[:64] for p in pairs})==7 and len(set(pairs))==28,'CH05 collision')
    def select(x,y):
        left,top,size,gap=110,44,26,1
        if not(left<=x<left+2*size and top<=y<top+size): return None
        if (x-left)%size>=size-gap or (y-top)%size>=size-gap: return None
        return pairs[int((x-left)//size)]
    check([select(x,53) for x in [109,110,134,135,136,162]]==[None,pairs[0],pairs[0],None,pairs[1],None],'CH05 hit test')
    bad=[]
    for m in range(0,20001-199):
        stride=max(1,m//110)
        old_points=(m+stride-1)//stride
        stride2=max(1,m//100)
        if m==121: check(old_points==(m+stride2-1)//stride2==121,'CH02 boundary')
        if m and old_points>120 and (m+stride2-1)//stride2>120: bad.append(m+199)
        k=min(120,m)
        keep=[j*(m-1)//(k-1) for j in range(k)] if k>1 else list(range(k))
        check(len(set(keep))==k and (not m or (keep[0],keep[-1])==(0,m-1)),'CH02 decimation')
    check(bad[0]==320,'CH02')
    return dict(firstDualOverflow=bad[0],testedWindowCounts=19802,calibration=[len(old),fixed],
                receiptRows=[n,new],visibleEdges=[59,60],pairKeys=[len(pairs),len({p[:64] for p in pairs})])

PROBE=r"""
import java.util.*;
import com.ethk3.novaonepro.ResearchVisualDataR82.*;
import com.ethk3.novaonepro.strategyv2.*;
public class Probe {
 public static void main(String[] args){
  for(int n:new int[]{199,200,319,320,398,399,419}){
   double[] p=new double[n]; Arrays.fill(p,.30);
   int[] y=new int[n]; for(int i=0;i<n;i++) y[i]=i%10<3?1:0;
   var c=BrierSkillR27.cumulative(p,y);
   int stride=Math.max(1,c.size()/110);
   int a=0;for(int i=0;i<c.size();i+=stride)a++;
   int b=BrierSkillR27.rolling(p,y,Math.max(1,(n-199)/100),27).size();
   for(int count:new int[]{a,b}){
    try{
     Panel panel=new Panel("test","test","LINE","db","","","READY",
       Collections.nCopies(count,new Point("v",0,0,1,200,"")),null);
     if(count>120 || panel.canDraw()!=(count>0))throw new AssertionError("wrong draw");
    }catch(IllegalArgumentException e){
     if(count<=120 || !e.getMessage().equals("chart transport exceeds 120"))throw e;
    }
   }
   System.out.println(n+" "+a+" "+b);
  }
  String a="a".repeat(64),b="b".repeat(64),c="c".repeat(64);
  var frame=ResearchFrameBoundR30R1.project(Map.of("matrixColumns",List.of(a+"/"+b,a+"/"+c),
      "points",List.of(Map.of("label",a+"/"+b),Map.of("label",a+"/"+c))));
  var columns=(List<?>)frame.get("matrixColumns");
  if(!columns.get(0).equals(columns.get(1)))throw new AssertionError("clip changed");
  System.out.println("column_collision=true");
 }
}
"""

def sources(base):
    root=base/'app/src/main/java/com/ethk3/novaonepro'
    data={}
    for name,digest in SOURCE_SHA.items():
        raw=(root/name).read_bytes()
        check(hashlib.sha256(raw).hexdigest()==digest,'Source mismatch '+name)
        data[Path(name).stem]=raw.decode()
    check('c.size() / 110' in data['ChartCacheR27'] and '(f[0].length - 199) / 100' in data['ChartCacheR27'],'P08/P09 strides')
    check('stored==null?null:Boolean.TRUE' in data['ReportObjectIndexR30'],'Legacy flag')
    check('key=\'panel\'' in data['ReportSnapshotR30'],'Legacy query')
    check('panel.canDraw()) drawablePanels++' in data['ChartsActivityR83'],'Draw count')
    check('if (panel.canDraw()) card.addView(' in data['ResearchWorkbenchActivityR30R1'],'View mount')
    with tempfile.TemporaryDirectory() as d:
        p=Path(d); (p/'Probe.java').write_text(PROBE,encoding='utf8')
        files=['V51ChecksumEngine','ReportSourceStateR341','ResearchVisualDataR82','StatsR27','JsonR27','BrierSkillR27','ResearchFrameBoundR30R1']
        for n in files: (p/(n+'.java')).write_text(data[n],encoding='utf8')
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-proc:none','-sourcepath','','-d',d,*sorted(p.glob('*.java'))],check=True,cwd=d)
        out=subprocess.check_output(['java','-cp',d,'Probe'],text=True,cwd=d).strip().splitlines()
        check(out==['199 0 0','200 1 1','319 120 120','320 121 121','398 199 199','399 200 100','419 110 110','column_collision=true'],out)
    return data,out

def main():
    p=argparse.ArgumentParser()
    p.add_argument('--source',type=Path)
    p.add_argument('--report',type=Path)
    a=p.parse_args()
    src,java=sources(a.source) if a.source else (None,None)
    print(json.dumps({'field294':report(a.report) if a.report else None,'java296':java,
                      'checkedSources':len(src) if src else 0,'hostOnly':fixture(src)},sort_keys=True))
if __name__=='__main__': main()
