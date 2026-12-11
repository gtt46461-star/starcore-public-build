"""Reopen 296 sources, run two original Java components/methods, exercise report SQL and fallbacks.
Usage: python3 star_charts_probe.py --source /path/to/git/checkout
"""
import argparse, hashlib, json, re, sqlite3, subprocess, tempfile
from pathlib import Path

HEAD = "3d1743718be7905fd700856f6a336e26afe9f7c9"
ROOT = "app/src/main/java/com/ethk3/novaonepro/"
p = argparse.ArgumentParser()
p.add_argument("--source", required=True)
args = p.parse_args()

def src(name):
    return subprocess.check_output(["git", "-C", args.source, "show", HEAD + ":" + ROOT + name + ".java"], text=True)

def method(text, signature):
    start = text.index(signature)
    level = 0
    for i in range(text.index("{", start), len(text)):
        if text[i] == "{":
            level += 1
        elif text[i] == "}":
            level -= 1
            if level == 0:
                return text[start:i+1]
    raise ValueError(signature)

def field(text, fragment):
    assert fragment in text, fragment

def ordered(text, *markers):
    pos = -1
    for marker in markers:
        pos = text.index(marker, pos + 1)

graph = src("strategyv2/ResearchProvenanceGraphR30R1")
geometry = src("r952/ChartGeometryR82")
writer = src("strategyv2/ModelSurfaceStoreR30")
ordered(writer, '"MATCHED:"+policy+":"+target+":"+pos')
field(graph, 'String key=shortId(q.getString(0))+":"+q.getLong(3)+":P"+q.getInt(4)')
field(graph, 'a=key+" 梯度",b=key+" 模型",c=key+" 概率面",d=key+" AST调用",e=key+" 冻结",z=key+" 结算"')
field(src("r952/ResearchChartViewR82"),"ChartGeometryR82.researchGraph(names,getWidth(),getHeight())")
observatory = src("strategyv2/ResearchObservatoryR30R1")
r03 = observatory.split('if(view.equals("R03")){',1)[1].split('if(view.equals("R04")){',1)[0]
field(r03, 'for(int pos=1;pos<=10;pos++)for(int src=1;src<=10;src++)')
assert 'point("P"+src+"@1→P"+pos' in r03 and '"edges"' not in r03 and 'edge(' not in r03
field(observatory, 'f.put("edges",new ArrayList<Object>())')
field(src("strategyv2/ResearchGraphSpecsR30R1"),'s("R03","号码位置兼容与跨位结构","GRAPH"')
field(src("r952/ResearchChartViewR82"),"for(Edge e:panel.edges)")
field(src("ResearchVisualDataR82"), 'if("GRAPH".equals(this.kind)) nodes.add(point.label);')
directory = src("DirectoryCursorR31")
queue = src("ReportRequestQueueCP12")
service = src("ReportExportServiceCP4")
prune = src("ReportPublicationCP12")
field(queue, 'File[] files=DirectoryCursorR31.children(directory,4096)')
field(prune, 'File[] files=DirectoryCursorR31.children(requests,4096)')
ordered(service, 'ReportRequestQueueCP12.reconcileRequestsR31(journal.root())','ReportPublicationCP12.pruneRequestMetadata(journal.root()', 'ReportRequestQueueCP12.nextId(journal.root())')
report = src("strategyv2/ReportR27")
ordered(service,'ReportDataR27.previousSummary=r27Summary.isFile()', 'writeAtomic(r27Summary,', 'journal.transition(job,ReportJobJournalCP12.Stage.VERIFYING,System.currentTimeMillis());publish(job')
field(src("strategyv2/ReportDataR27"), 'if (in.previous == null) in.previous = previousSummary')
ordered(service, 'active.validatedDeliveryR31=true;journal.transition(job,ReportJobJournalCP12.Stage.READY_TO_SHARE', 'recordSuccessfulSummaryR30(job,directory)')
with tempfile.TemporaryDirectory() as tmp:
    path=Path(tmp)
    (path/"ChartGeometryR82.java").write_text(geometry.replace('package com.ethk3.novaonepro.r952;', ''))
    (path/"DirectoryCursorR31.java").write_text(re.sub(r'@androidx\.annotation\.\w+\([^\n]*\)\s*','', directory.replace('package com.ethk3.novaonepro;', '')))
    java='''import java.io.*; import java.util.*; import java.nio.file.*;
public class Probe {
''' + method(graph, 'static String shortId(') + method(report,'static Map<String, Object> compare(') + method(report, 'static long num(') + '''
public static void main(String[] a)throws Exception{
  var nodes=new ArrayList<String>(); var keys=new HashSet<String>(); for(String h:List.of("af"+"1".repeat(62),"af"+"2".repeat(62))){
    String call="MATCHED:"+h+":100:3";keys.add(call); String k=shortId(call)+":100:P3";
    for(String stage:List.of(" 梯度"," 模型"," 概率面"," AST调用"," 冻结"," 结算"))nodes.add(k+stage);
  } System.out.println(keys.size()+":"+nodes.size()+":"+ChartGeometryR82.researchGraph(nodes,600,400).size());
  var r03=new ArrayList<String>();for(int pos=1;pos<=10;pos++)for(int src=1;src<=10;src++)r03.add("P"+src+"@1→P"+pos);
  System.out.println(ChartGeometryR82.researchGraph(r03,600,400).size()+":0");
  Path dir=Path.of(a[0]); Files.createDirectory(dir); for(int i=0;i<4096;i++)Files.createFile(dir.resolve(String.valueOf(i)));
  System.out.println(DirectoryCursorR31.children(dir.toFile(),4096).length);Files.createFile(dir.resolve("4096"));
  try { DirectoryCursorR31.children(dir.toFile(),4096);throw new AssertionError(); }catch(IOException expected){System.out.println(expected.getMessage());}
  Map<String,Object> first=Map.of("maxFuturePeriods",10,"qualified",0),failed=Map.of("maxFuturePeriods",17,"qualified",0);
  System.out.println(compare(first,20,.3,0).get("maxFuturePeriodsDelta")+":"+compare(failed,20,.3,0).get("maxFuturePeriodsDelta"));
}}
'''
    (path/"Probe.java").write_text(java)
    subprocess.run(["java", "-m","jdk.compiler/com.sun.tools.javac.Main","-d",tmp, "ChartGeometryR82.java","DirectoryCursorR31.java","Probe.java"], cwd=tmp, check=True)
    lines=subprocess.check_output(["java","-cp",tmp,"Probe",str(path/"requests")],text=True).splitlines()
    assert lines==["2:12:6","100:0","4096","DIRECTORY_ENTRY_LIMIT:4096","10:3"], lines

snapshot=src("strategyv2/ReportSnapshotR30")
schema=src("strategyv2/ResearchActionSchemaR33")
idx=src("strategyv2/ReportObjectIndexR30")
field(idx,'exact.put("latestDependencyHead",head)')
field(idx,'row.put("notProducedReason",reason)')
field(snapshot,'"view_id",38,"view_id GLOB')
ddl=re.search(r'"(CREATE TABLE IF NOT EXISTS r33_research_input_head .*?)"',schema).group(1).replace('\\n','\n')
head_cols=re.search(r'"researchCurrentHeadsR342","r33_research_input_head",\s*new String\[\]\{(.*?)\}',snapshot,re.S).group(1)
cols=re.findall(r'"(\w+)"',head_cols)
db=sqlite3.connect(":memory:")
db.execute(ddl)
db.execute("create table r30r1_analysis_run(run_id primary key,source_commit, status)")
db.execute("insert into r30r1_analysis_run values('old-run','old','COMMITTED')")
db.execute("insert into r33_research_input_head values(?,?,?,?,?,?,?,?,?)",('R05','a'*64,'WAITING_STUDENT','OLD_PARENT_MISSING','old-run','ResearchObservatoryR30R1.step',None,None,1))
head_sql="SELECT "+",".join(cols)+" FROM r33_research_input_head WHERE view_id GLOB 'R[0-9][0-9]' OR view_id LIKE 'MATRIX:%' ORDER BY view_id LIMIT 38"
reported=db.execute(head_sql).fetchall()
bound=db.execute("select h.reason from r33_research_input_head h join r30r1_analysis_run r on r.run_id=h.source_run where h.view_id=? and r.source_commit=?",('R05','new')).fetchall()
assert len(reported)==1 and reported[0][2]=='OLD_PARENT_MISSING' and bound==[]
print(json.dumps({"source":HEAD,"r14":[2,12,6],"r03NodeLabelsAndEdges":lines[1],"directory4096":lines[2],"directory4097":lines[3],
  "legacyR27ExpectedDeltaVsFailedBaseline":lines[4],"oldHeadForwarded":reported[0][2],"verifiedCurrentReasons":len(bound),
  "scope":"original Java geometry/directory and report arithmetic, SQLite head fixture and publication source ordering; no device or new field observations"},ensure_ascii=False))
