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
 static class Pen {void setColor(int i){} int breakText(String s,boolean before,float width,Object o){return (int)(width/5);} void setTextSize(float s){}float measureText(String s){return 5*s.length();}}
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
 static class SystemClock {static long now;static long elapsedRealtime(){return now;}}
 static class Handler {public boolean accept=true;public boolean postDelayed(Runnable r,long n){return accept;}public void removeCallbacks(Runnable r){}}
 static class Cursor implements AutoCloseable {public void close(){} boolean moveToFirst(){return false;}boolean moveToNext(){return false;}
 int getInt(int k){return 1;}String getString(int k){return "";}}
 static int independent;static String SHADOW="shadows",PAGE="charts";
 static class DbHelper{static String TABLE_R35_SHADOW_OBSERVATION="shadows";}
 static class SQLiteDatabase{static int calls;static int positions;boolean fail=true;Cursor rawQuery(String s,String[] args,CancellationSignal c){
   if(s.contains("FROM draws")){calls++;if(fail){c.cancel();c.throwIfCanceled();}}
   if(s.contains("SELECT position")) positions++;
return new Cursor();}}
 static void timeout(Map<String,Object> out) {
    int count=0;CancellationSignal page=new CancellationSignal();Page p=new Page(new SQLiteDatabase());
    for(String id:ChartRegistryR31.R83_VISIBLE){
        Panel timeout=new Panel("c",id,"STATUS","d","","","READ_TIMEOUT",null,null);
        Panel got=ChartPageReadR34.panel(page,new Handler(),15000,item->p.read(id,item),timeout);
        if(got.status.equals("READ_TIMEOUT"))count++;
    }
    out.put("UI03",Map.of("drawAttempts",SQLiteDatabase.calls,"timeouts",count,"actualDrawDependencies",ChartRegistryR31.R83_DRAW_INPUT.size(),"independent",independent,"positions",SQLiteDatabase.positions));
    Handler refused=new Handler();refused.accept=false;
    Panel sentinel=new Panel("c","title","STATUS","src","","","READ_TIMEOUT",null,null);
    Panel ok=new Panel("c","title","STATUS","src","","","READY",null,null);
    out.put("timer",ChartPageReadR34.panel(page,refused,100,c->ok,sentinel).status);
    out.put("late",ChartPageReadR34.panel(page,new Handler(),100,c->{SystemClock.now+=121;return ok;},sentinel).status);
    try {ChartPageReadR34.panel(page,new Handler(),100,c->{page.cancel();return ok;},sentinel);out.put("cancel",false);}
    catch(OperationCanceledException stop){out.put("cancel",true);}

 }
 static void sql(Map<String,Object> out){
    Map<String,Object> rows=new LinkedHashMap<>();
    String payload=JsonR27.write(Map.of("viewId","R16","frame",Map.of("actualTaskCpu",List.of(Map.of("task","task","actualContinuationCpuNs",12500000L)),"series",List.of("本会话计算CPU毫秒"),"points",List.of(Map.of("label","task","n",3,"value",12.5)))));
    var obj=ResearchMeasureProjectionR31.projectObjects("RESEARCH_BUDGET",payload).get(0);
    for(String id:ResearchTableAdaptersR30R1.ids())rows.put(id,ResearchTableAdaptersR30R1.page(id,Collections.emptyMap(),0,20).sql);
    out.put("tables",rows);
    boolean refused=false;
    try {ResearchMeasureProjectionR31.projectObjects("RESEARCH_BUDGET",payload.replace("12500000","12500001"));}catch(IllegalArgumentException expected){refused=true;}
    out.put("rejectWrongMs",refused);
    Map<String,Object> row=new LinkedHashMap<>(Map.of("kind","RESEARCH_BUDGET","measure_key","R16","payload_json",payload,"unit","UNKNOWN_BUDGET_UNIT"));
    ResearchTableAdaptersR30R1.projectMeasure(row);
    out.put("UI04",Map.of("declaredUnit",obj.unit,"value",obj.value,"n",obj.n,"pageUnit",row.get("unit"),"pending",obj.json().getOrDefault("pendingWork",-1)));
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
        m.remove("verified"); var unknown=ReportChartsR30.evolution(input);
        tests.add(List.of(unknown.get("plottedGenerations"),unknown.get("sourceConflicts")));
        m.put("verified",0L);var wrong=ReportChartsR30.evolution(input);
        tests.add(List.of(wrong.get("plottedGenerations"),wrong.get("sourceConflicts")));
        m.put("verified",1L);input.data.put("evolution",List.of(m,m));var twice=ReportChartsR30.evolution(input);
        tests.add(List.of(twice.get("plottedGenerations"),twice.get("reusedEvidenceNotCounted")));
    }out.put("UI05",tests);
    System.out.println(JsonR27.write(out));
 }
'''

def probe(src):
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
    with tempfile.TemporaryDirectory() as d:
        def put(n,s):
            (Path(d)/(n+'.java')).write_text(s)
        for n in ['ChartRegistryR31','ResearchVisualDataR82','ReportSourceStateR341','V51ChecksumEngine','JsonR27','StatsR27','ReportChartsR30','ResearchFrameBoundR30R1','ResearchGraphSpecsR30R1','ResearchMeasureKindR31','ResearchMeasureProjectionR31']:
            put(n,read(n))
        pkg='package '+PKG+'.strategyv2;\n'
        projection=read('ResearchTableAdaptersR30R1').split('private static void projectMeasure(')[1].split('private static Long sourceVersion')[0]
        put('ResearchTableAdaptersR30R1',lines('ResearchTableAdaptersR30R1',1,40)+' public static void projectMeasure('+projection+' public static Set<String> ids(){return SQL.keySet();}'+'}')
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
        s=PROBE
        s+='    static Panel missing('+read('ResearchWorkbenchRepositoryR30R1').split('    static Panel missing(',1)[1].rsplit('}',1)[0]
        s+=lines('strategyv2/StructureStudyR30R1',6,8).split('{}',1)[1]
        view=read('r952/ResearchChartViewR82')
        s+="private String brief("+view.split("private String brief(")[1].split("\n")[0]
        s+='private static final int[] PALETTE='+view.split('private static final int[] PALETTE=')[1].split(';')[0]+';'
        s+='private void legend('+view.split('private void legend(')[1].split('private void heat(')[0]
        s+='String details(){'+view.split('private void details(){if(panel.points.isEmpty())return;')[1].split('android.widget.TextView')[0]+'return b.toString();}'
        s+='static '+'final class'+read('ChartPageReadR34').split('final class',1)[1].replace("android.os.SystemClock","SystemClock")
        ctx=read('ChartsRepositoryR83')
        s+='static class ChartsRepositoryR83 {'+ctx[ctx.index('static final class ReadContext'):ctx.index('/** The 12')]
        s+=ctx[ctx.index('private static int latestPosition'):ctx.index('private static final class ShadowSettlements')]
        s+=ctx[ctx.index('static Panel loadPanel'):ctx.index('switch (id)')]
        s+='''if(!ChartRegistryR31.R83_DRAW_INPUT.contains(id))independent++;
        return new Panel("c",id,"STATUS","src","","","READY",null,null);}}
        static class Page{final SQLiteDatabase db; ChartsRepositoryR83.ReadContext history;
        Page(SQLiteDatabase d){db=d;}Panel read(String id,CancellationSignal cancel){
        '''+read('ChartsRepositoryR27').split('case LEGACY_R83:')[1].split('if (!id.equals("r83_brier20"))')[0]+'return chart;}}}'
        put('Proof',s.replace('android.os.OperationCanceledException','OperationCanceledException'))
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-d',d,*map(str,sorted(Path(d).glob('*.java')))],check=True)
        x=json.loads(subprocess.check_output(['java','-cp',d,PKG+'.Proof',*cols]))
    sql=x.pop("tables")["T09"]
    db=sqlite3.connect(":memory:")
    db.execute("CREATE TABLE r30r1_research_measure(run_id,measure_key,kind,mean_gain,payload_json)")
    db.execute("CREATE TABLE r30r1_analysis_run(run_id,role,policy_hash,recorded_at)")
    db.execute("INSERT INTO r30r1_research_measure VALUES(1,'R16','RESEARCH_BUDGET',NULL,'{}')")
    db.execute("INSERT INTO r30r1_analysis_run VALUES(1,'SELECT','h',4)")
    x['rawUnit']=db.execute(sql,(20,0)).fetchone()[5]
    db.close()
    ids={q['id'] for q in x.pop('registry')}
    header=base/'ChartHeadingR17.java'
    x['mappedHeaders']=0
    if header.exists():
        covered=set(re.findall(r'case "([^"]+)": return new Header',header.read_text()))
        if 'ResearchGraphSpecsR30R1.ALL' in header.read_text():covered.update(re.findall(r's\("(R\d+)"',read('ResearchGraphSpecsR30R1')))
        if all('ChartHeadingR17.attach(' in read(activity) for activity in ('ChartsActivityR83','ResearchWorkbenchActivityR30R1')):x['mappedHeaders']=len(ids & covered)
    print(json.dumps(x,ensure_ascii=False,sort_keys=True),flush=True)
    checks={
     "UI01":x["UI01"]["legendCalls"]==12 and x["UI01"]["lastValueInDialog"] and x["UI01"]["colors"]==12,
     "UI02":all(x["UI02"][k] for k in ('supportProjected','lossProjected','expectedInDetails','zeroDraw')) and x["UI02"]["missingState"]!='HAS_DATA',
     "UI03":x["UI03"]==dict(actualDrawDependencies=4,drawAttempts=1,independent=8,positions=0,timeouts=4) and x['timer']==x['late']=='READ_TIMEOUT' and x['cancel'],
     "UI04":x["UI04"]["declaredUnit"]==x["UI04"]["pageUnit"]=="SESSION_TASK_CPU_MS" and x["UI04"]["pending"]==3 and x['rejectWrongMs'] and x['rawUnit']=="UNKNOWN_BUDGET_UNIT",
     "UI05":x["UI05"]==[['READY',1,0],[0,0],[0,1],[1,1]]*2,
     "headers":x["mappedHeaders"]==47}
    ck(all(checks.values()),'failed: '+','.join(k for k,v in checks.items() if not v))
if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument('--source',type=Path,required=True)
    probe(p.parse_args().source)
