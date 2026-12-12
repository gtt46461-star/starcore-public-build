"""Reproduce UI boundary logic against production fragments. No Android hardware or real transactions."""
import argparse, json, re, sqlite3, tempfile, hashlib, subprocess
from pathlib import Path
def ck(ok,why):
    if not ok:raise RuntimeError(why)
PKG='com.ethk3.novaonepro'
PROBE=r'''
package com.ethk3.novaonepro;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;
public class Proof {
 static class Color {static int rgb(int a,int b,int c){return a*65536+b*256+c;}}
 static class Canvas {int calls;void drawRect(float a,float b,float c,float d,Pen p){calls++;}}
 static class Pen {void setColor(int i){} void setTextSize(float s){}float measureText(String s){return 5*s.length();}}
 int dp(int n){return n;}int getWidth(){return 320;}int muted=0;Pen pen=new Pen();
 void text(Canvas c,String name,float x,float y,int color,int size){}
 int selected;Panel panel;
 boolean finite(double n){return Double.isFinite(n);}
 static Panel panelFor(int id,Map<String,Object> original){
    return panel(ResearchGraphSpecsR30R1.ALL.get(id-1),ResearchFrameBoundR30R1.project(original),"dataset","SELECT",321,"trace");
 }
 void render(Map<String,Object> out) {
    List<String> series=new ArrayList<>();
    for(int w:WINDOWS)for(String t:TARGETS)series.add("W"+w+":"+t);
    List<Double> numbers=new ArrayList<>();for(int i=0;i<12;i++)numbers.add(i==0?.1234:i==11?.9876:i*.075);
    Map<String,Object> obs=Map.of("series",series,"points",List.of(Map.of("label","ordinal:1","value",numbers.get(0),"stack",numbers,"n",64)));
    panel=panelFor(2,obs);
    Canvas canvas=new Canvas();legend(canvas,panel.series.toArray(new String[0]),PALETTE);
    out.put("UI01",Map.of("series",panel.series.size(),"stack",panel.points.get(0).stack.length,"colors",Arrays.stream(PALETTE).distinct().count(),
       "legendCalls",canvas.calls,"firstValueInDialog",details().contains("0.1234"),"lastValueInDialog",details().contains("0.9876")));
    Map<String,Object> cal=Map.of("points",List.of(Map.of("label","confidence[0.3,0.4)","value",.25,"expected",.3501,"n",4,
        "binaryBrier",.19752001,"supported",false)));
    Map<?,?> bound=(Map<?,?>)((List<?>)ResearchFrameBoundR30R1.project(cal).get("points")).get(0);
    panel=panelFor(13,cal);
    Panel zero=panelFor(16,Map.of("points",List.of(Map.of("label","task","value",0,"stack",List.of(0),"n",2))));
    Panel missing=panelFor(16,Map.of("points",List.of(Map.of("label","task","n",2))));
    out.put("UI02",Map.of("calibrationDrawable",panel.canDraw(),"supportProjected",bound.containsKey("supported"),"lossProjected",bound.containsKey("binaryBrier"),
     "expectedInPanel",panel.points.get(0).expected,"expectedInDetails",details().contains("0.3501"),"zeroState",zero.displayState,"zeroReason",zero.reasonCode,
     "missingState",missing.displayState,"zeroDraw",zero.canDraw()));
 }
 static class OperationCanceledException extends RuntimeException {}
 static class CancellationSignal {boolean stopped; Runnable r;public void throwIfCanceled(){if(stopped)throw new OperationCanceledException();}
    public void cancel(){stopped=true;if(r!=null)r.run();}public void setOnCancelListener(Runnable x){r=x;}}
 static class Handler {public boolean postDelayed(Runnable r,long n){return true;}public void removeCallbacks(Runnable r){}}
 static class Cursor implements AutoCloseable {public void close(){} boolean moveToFirst(){return false;}boolean moveToNext(){return false;}
 int getInt(int k){return 1;}String getString(int k){return "";}}
 static class DbHelper{static String TABLE_R35_SHADOW_OBSERVATION="shadows";}
 static class SQLiteDatabase{static int calls;Cursor rawQuery(String s,String[] args,CancellationSignal c){
   if(s.contains("FROM draws")){calls++;c.cancel();c.throwIfCanceled();}return new Cursor();}}
 static void timeout(Map<String,Object> out) {
    int count=0;CancellationSignal page=new CancellationSignal();Page p=new Page(new SQLiteDatabase());
    for(String id:ChartRegistryR31.R83_VISIBLE){
        Panel timeout=new Panel("c",id,"STATUS","d","","","READ_TIMEOUT",null,null);
        Panel got=ChartPageReadR34.panel(page,new Handler(),15000,item->p.read(id,item),timeout);
        if(got.status.equals("READ_TIMEOUT"))count++;
    }
    out.put("UI03",Map.of("drawAttempts",SQLiteDatabase.calls,"timeouts",count,"actualDrawDependencies",ChartRegistryR31.R83_DRAW_INPUT.size()));
 }
 static void sql(Map<String,Object> out){
    Map<String,Object> rows=new LinkedHashMap<>();
    String payload=JsonR27.write(Map.of("viewId","R16","frame",Map.of("points",List.of(Map.of("label","task","n",3,"value",12.5)))));
    var obj=ResearchMeasureProjectionR31.projectObjects("RESEARCH_BUDGET",payload).get(0);
    for(String id:ResearchTableAdaptersR30R1.ids())rows.put(id,ResearchTableAdaptersR30R1.page(id,Collections.emptyMap(),0,20).sql);
    out.put("tables",rows);
    out.put("UI04",Map.of("declaredUnit",obj.unit,"value",obj.value,"n",obj.n));
 }
 public static void main(String[] args){
    Map<String,Object> out=new TreeMap<>(); new Proof().render(out); timeout(out); sql(out);
    List<Object> panels=new ArrayList<>();for(var e:ChartRegistryR31.all())panels.add(e.json()); out.put("registry",panels);
    List<Object> tests=new ArrayList<>();
    for(String columns:args) {
        Map<String,Object> m=new LinkedHashMap<>(Map.of("loop","MAIN","generation",5L,"dataset_hash","d","paired_lcb",.125,"verified",1L,
         "detail_json",JsonR27.write(Map.of("holdout",Map.of("taskKey","h","sourceGeneration",5L,"pairedLcbVsPrevious",.125,"confirmationOutsideEvolution",true,"datasetHash","d","status","COMPLETED","verified",true)))));
        m.keySet().retainAll(Arrays.asList(columns.split(",")));
        var input=new ReportR27.R30Input();input.data.put("evolution",List.of(m));
        var p=ReportChartsR30.evolution(input); tests.add(List.of(p.get("status"),p.get("plottedGenerations"),p.get("sourceConflicts")));
    }out.put("UI05",tests);
    System.out.println(JsonR27.write(out));
 }
'''

def probe(src,field):
    root=src/'app/src/main'
    base=root/'java/com/ethk3/novaonepro'
    files={}
    def read(n):
        p=base/(n+'.java')
        if not p.exists():p=base/'strategyv2'/(n+'.java')
        files[str(p.relative_to(root))]=hashlib.sha256(p.read_bytes()).hexdigest()
        return p.read_text()
    def lines(n,i,j):return '\n'.join(read(n).splitlines()[i-1:j])+'\n'
    cols=re.findall(r'rows\("evolution","r27_generation",new String\[\]\{([^}]+)\}',read("ReportSnapshotR30"))
    ck(len(cols)==2,'evolution')
    cols=[c.replace('"','') for c in cols]
    ck('"verified"' in lines("ReportChartsR30",21,30),'flag')
    ck('get("actualContinuationCpuNs")' in lines("ResearchObservatoryR30R1",123,123),'time')
    with tempfile.TemporaryDirectory() as d:
        def put(n,s):
            (Path(d)/(n+'.java')).write_text(s)
        for n in ['ChartRegistryR31','ResearchVisualDataR82','ReportSourceStateR341','V51ChecksumEngine','JsonR27','StatsR27','ReportChartsR30','ResearchFrameBoundR30R1','ResearchGraphSpecsR30R1','ResearchMeasureKindR31','ResearchMeasureProjectionR31']:
            put(n,read(n))
        pkg='package '+PKG+'.strategyv2;\n'
        put('ResearchTableAdaptersR30R1',lines('ResearchTableAdaptersR30R1',1,40)+lines('ResearchTableAdaptersR30R1',182,182)+'}')
        put('ResearchResultContractR31',lines('ResearchResultContractR31',1,37)+'}')
        put('ChartCacheR27',pkg+'public class ChartCacheR27{'+' public static final String[] PANELS'+read('ChartCacheR27').split('public static final String[] PANELS')[1].split(';')[0]+';}')
        put('ReportR27',pkg+'''import java.util.*;
        public class ReportR27 {public static class R30Input {public Map<String,Object> watermark=new HashMap<>(),facts=new HashMap<>(),data=new HashMap<>();
        public List<Map<String,Object>>metricResults=List.of();}}
        class ReportEvidenceProjectionR33 {static Object metrics(Object m){return m;}}
        class MetricDefinitionsR29 {static String R31_VERSION="fixture";}
        class MatrixRegistryR30{static class Definition{String namespace,kind;} static List<Definition> all(){throw new AssertionError();}}
        class MutationOpsR27{static String[] OPS;}
        ''')
        s=PROBE+lines('ResearchWorkbenchRepositoryR30R1',137,158)
        s+=lines('strategyv2/StructureStudyR30R1',6,8).split('{}',1)[1]
        n='r952/ResearchChartViewR82'
        s+=lines(n,34,34)+lines(n,51,51)
        s+='String details(){'+lines(n,58,58).split('return;',1)[1].split('android.widget.TextView')[0]+'return b.toString();}'
        s+='static '+'final class'+read('ChartPageReadR34').split('final class',1)[1]
        s+='static class ChartsRepositoryR83 {'+lines('ChartsRepositoryR83',30,37)+lines('ChartsRepositoryR83',123,146)+'''
        static Panel loadPanel(String id, SQLiteDatabase db,CancellationSignal c, ReadContext r){throw new AssertionError("unexpected dispatch");}}
        static class Page{final SQLiteDatabase db; ChartsRepositoryR83.ReadContext history;
        Page(SQLiteDatabase d){db=d;}Panel read(String id,CancellationSignal cancel){
        '''+lines('ChartsRepositoryR27',60,61)+'return chart;}}}'
        put('Proof',s.replace('android.os.OperationCanceledException','OperationCanceledException'))
        subprocess.run(['javac','-encoding','UTF-8','-d',d,*map(str,sorted(Path(d).glob('*.java')))],check=True)
        x=json.loads(subprocess.check_output(['java','-cp',d,PKG+'.Proof',*cols]))
    table=x.pop('tables')
    reg=x.pop('registry')
    db=sqlite3.connect(':memory:')
    db.execute('create table r30r1_analysis_run(run_id,role,policy_hash,dataset_hash,source_commit,source_revision,from_ordinal,through_ordinal,contract_hash,status,summary_json,recorded_at)')
    def ins(i):db.execute('insert into r30r1_analysis_run(run_id,role,recorded_at,source_commit) values(?,?,?,?)',(str(i),'SELECT',i,'previous'))
    for n in range(1,41):ins(n)
    def page(offset):return [row[0] for row in db.execute(table['T01'],(20,offset))]
    first=page(0);ins(41);second=page(20)
    db.execute('create table r30r1_research_measure(run_id,measure_key,kind,mean_gain,payload_json)')
    db.execute("insert into r30r1_research_measure values('2','R16','RESEARCH_BUDGET',NULL,'{}')")
    row=db.execute(table['T09'],(20,0)).fetchone()
    x['UI04'].update(distinctTwoPages=len(set(first+second)),repeated=len(set(first)&set(second)),sqlUnit=row[5],tierForPreviousBuild=row[6])
    db.close()
    return inventory(root,read,field,reg,table,files,x)

def inventory(root,read,field,reg,table,files,x):
    paths=['AndroidManifest.xml','res/layout/activity_main.xml','res/layout-sw600dp/activity_main.xml']
    for p in paths:
        f=root/p;files[p]=hashlib.sha256(f.read_bytes()).hexdigest()
        if p!=paths[0]:ck('@+id/btn_open_charts' in f.read_text(),'layout')
    chain=['MainActivity','ChartsActivityR83','ResearchWorkbenchActivityR30R1','ResearchTablesActivityR31']
    for first,second in zip(chain,chain[1:]):
        ck(second+'.class' in read(first) and '".'+second+'"' in (root/paths[0]).read_text(),second)
    for n in chain[1:3]:
        ck('new ResearchChartViewR82' in read(n) and 'panel.canDraw()' in read(n),n)
    ck('readPageR31' in read(chain[-1]),'table')
    ck('verified=?' in read('FrozenConfirmationStoreR30'),'confirm')
    ck('ChartCacheR27.build' in read('RuntimeR27'),'tasks')
    report=field/'R30_REPORT.json'
    reportIndex=json.loads(report.read_bytes())['objectIndex']
    def group(k):return {v['id']:v for v in reportIndex[k]['objects']}
    stats,rc,tabs=map(group,['legacyCharts','researchCharts','logicalTables'])
    ck((len(stats),len(rc),len(tabs))==(29,18,16),'coverage')
    ck(set(stats)|set(rc)=={e['id'] for e in reg} and set(tabs)==set(table),'crosswalk')
    statsKinds=re.findall(r'panel\("",\s*"([A-Z0-9]+)"',read('ChartCacheR27'))
    statsBuild=re.findall(r'panels.add\(safe\(.*?-> (\w+)\(',read('ChartCacheR27'))
    ck(len(statsKinds)==len(statsBuild)==14,'production')
    kinds={k:(m,n) for k,m,n in zip([q['id'] for q in reg if q['group']=='LEGACY_CACHED'],statsKinds,statsBuild)}
    rs=re.findall(r's\("(R\d+)","([^"]+)","([^"]+)",(\d),"([^"]+)","([^"]+)"',read('ResearchGraphSpecsR30R1'))
    meta={r:(kind,int(g)+1,measure,consumer)for r,title,kind,g,measure,consumer in rs}
    maps={}
    for q in reg:
        k=q['id'];s=stats.get(k) or rc[k]
        record=dict(reportProduced=s['produced'],readOnly=True,screen=chain[1],icon='NO_SEPARATE_ICON_IN_CARD',detail='select / details if drawable',consumer=q['consumerKind'])
        if k in rc:
            kind,g,measure,consumer=meta[k];ck(s['measure']==measure and s['consumer']==consumer,k)
            record.update(kind=kind,screen=chain[2],tab=g,producer='ResearchStudyTaskR30R1' if k=='R06' else 'ResearchObservatoryR30R1',measure=measure,query='ResearchWorkbenchRepositoryR30R1.Page.read',detail='showDetails + selection if drawable',registeredConsumer=consumer,currentFrames=s['currentSourceProducedFrames'],currentReceipts=s['actualSourceConsumptionReceipts'],currentNonBirth=s['actualSourceNonBornActionReceipts'])
        elif k in kinds:
            kind,fn=kinds[k];record.update(kind=kind,producer='ChartCacheR27.'+fn,query='ChartsRepositoryR27.cached')
        elif k=='status':record.update(kind='STATUS',producer='ReportChartsR30 or mainline.choice',query='headlineSnapshotR30 or headline',detail='text only')
        elif k.startswith('p1'):
            record.update(kind='LINE' if k.startswith('p15') else 'STACK',producer='ReportChartsR30.'+('evolution' if k.startswith('p15') else 'capabilities'),query='snapshotPanelR30')
        else:
            r83=read('ChartsRepositoryR83');route=r83.split('case "'+k+'":')[1].split(';',1)[0]
            name=re.search(r'-> (\w+)\(',route)[1]
            body=r83.split('private static Panel '+name+'(')[1].split('\n    }',1)[0]
            kind=re.findall(r'"(LINE|BAR|CANDLE|HEATMAP|RELIABILITY)"',body)[-1]
            record.update(kind=kind,producer='ChartsRepositoryR83.'+name,query='ReadContext then loadPanel')
        maps[k]=record
    for k,sql in table.items():
        t=tabs[k]
        maps[k]=dict(screen=chain[3],kind='JSON_TABLE',readOnly=True,sourceTables=re.findall(r'(?:FROM|JOIN) (\w+)',sql),query='ResearchTableAdaptersR30R1.readPageR31',detail='20 rows per request, role selector' if k in ('T01','T09') else '20 rows per request',returned=t['returnedRows'],total=t['totalRows'],current=t['currentSourceRows'],state=t['status'])
    t=tabs['T09'];values=[]
    for row in t['rows']:
        if row['measure_key']!='R16':continue
        frame=json.loads(row['payload_json'])['frame']
        ck(frame['series']==['本会话计算CPU毫秒'],'CPU')
        ns={item['task']:item['actualContinuationCpuNs'] for item in frame['actualTaskCpu']}
        ck(len(frame['points'])==len(row['objects']),'projection')
        for p,obj in zip(frame['points'],row['objects']):
            ck(ns[p['label']]/1e6==p['value']==obj['value'] and obj['unit']==row['unit']=='SHARE_OF_RESEARCH_BUDGET','wrong unit')
            values.append(obj['value'])
    x['UI04']['phone294']=dict(taskCpuMilliseconds=values,tierCurrent=sum(r['tier']=='CURRENT' for r in t['rows']),currentSourceRows=t['currentSourceRows'])
    x['scope']='HOST_FRAGMENTS_AND_294_ONLY_NOT_SCREEN_PROOF'
    x['sha256']=files;x['original294']=hashlib.sha256(report.read_bytes()).hexdigest()
    x['routes']=maps
    return x
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for k in ('source','field'):p.add_argument('--'+k,type=Path,required=True)
    args=p.parse_args()
    print(json.dumps(probe(args.source,args.field),ensure_ascii=False,sort_keys=True,indent=2))
