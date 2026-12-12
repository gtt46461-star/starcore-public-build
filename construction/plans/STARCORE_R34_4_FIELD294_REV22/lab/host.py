"""Compile the original pure Java and a small set of extracted methods with host data adapters."""
from pathlib import Path as P
import subprocess as sp, shutil, sys, json, tempfile
from field import need,sha,serialize,audit,raw
D=P(__file__).resolve().parent; J=P('app/src/main/java/com/ethk3/novaonepro'); V=J/'strategyv2'
PKG='com.ethk3.novaonepro'
def part(src,key):
    a=src.index(key); b=src.index('{',a); level=1
    for i in range(b+1,len(src)):
        level+=int(src[i]=='{')-int(src[i]=='}')
        if not level:return src[a:i+1]
    raise ValueError(key)
def compile_java(tmp):
    sp.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-d',str(tmp),*map(str,sorted(tmp.glob('*.java')))],check=True)
def build(src,tmp,number=False):
    def read(name):return (src/J/(name+'.java')).read_text()
    for name in 'V51ChecksumEngine GenesisSchemaRegistryR915 GenesisAtomicWorldR920'.split():shutil.copy(src/J/(name+'.java'),tmp)
    for name in 'StatsR27 AtomNetR27 BrierSkillR27 AtomNetTrainerR27 ResearchContractR30R1 PitGuardR30 NumberRankerAdapterR30 FtrlR27 HashingSU1 LogisticRidgeSU2'.split():
        shutil.copy(src/V/(name+'.java'),tmp)
    for name in ['ModelArtifactR29','AtomNetSessionR30']:
        code=(src/V/(name+'.java')).read_text()
        if number and name=='AtomNetSessionR30':
            # Isolated host contrast only. This is never an Android checkpoint format.
            key='loss.add(-Math.log(Math.max(1e-12,s.y==1?p:1-p)));'
            need(code.count(key)==1,'evaluation logic moved')
            code=code.replace(key,'if(phase.equals("EVAL_SELECT"))loss.add(-Math.log(Math.max(1e-12,trainer.net.forward(s.x,null).pClass[s.cls])));else '+key)
        method=next(l for l in code.splitlines() if 'decode(android.database.sqlite.SQLiteDatabase' in l)
        need('resolveSerializedR31' in method and method.endswith('}}'),'adapter')
        (tmp/(name+'.java')).write_text(code.replace(method,''))
    s=(src/V/'SplitR27.java').read_text()
    (tmp/'HostSupport.java').write_text('package '+PKG+'.strategyv2;\nclass SplitR27{'+next(l for l in s.splitlines() if 'String TRAIN =' in l)+'}\nclass ExecutionBudgetR26{static void poll(){throw new AssertionError("not part of this test");}}\n')
    h=read('HistoricalStrategyInventionR908')
    profile=h[h.index('private static final String[] ATOMS'):h.index('private HistoricalStrategyInventionR908()')]+part(h,'public static final class Profile')
    for key in ['private static double[] freq(','private static int gap(','private static int findPosition(','private static double permutationSimilarity(','private static double clamp01(']:profile+='\n'+part(h,key)
    atom=read('AtomReplayR27')
    methods=['public static final int HISTORY','public static final class Frame','public static int[] eligible()','public static Frame build(ReplayDatasetR27','private static Frame build(','static Models.Draw draw(','static int[] top3(','public static double[] features(']
    atomCode=next(x for x in atom.splitlines() if methods[0] in x)+'\n'+'\n'.join(part(atom,k) for k in methods[1:])
    rawvalues=read('AtomCaptureR932')
    vals=rawvalues[rawvalues.index('public static final class Values'):rawvalues.index('public String payload(')]+'}'
    tools=read('AtomicToolWorldR943'); group=part(tools,'static double[] groupFeatures(')+part(tools,'private static int toolGroup(')
    position=part(read('V51Models'),'public static final class PositionAction')
    position=position.replace(part(position,"PositionAction(PreparedCanonicalCodecR335.Decoded"),"")
    draw=read('Models')
    m='package '+PKG+''';
import java.util.*;
import java.nio.file.*;
import com.ethk3.novaonepro.strategyv2.StatsR27;
class HistoricalStrategyInventionR908 {'''+profile+'''}
class V51Models {static String s(String s){return s;}'''+position+'''}
class V51Math {
 static double clamp(double d,double lo,double hi){return Math.max(lo,Math.min(hi,d));}
 static double finite(double d){if(!Double.isFinite(d))throw new AssertionError();return d;}
 static double[] copy(double[] a){return a.clone();}
}
class Models {
 static class Draw {
  String issue,sourceLine;
  int[] numbers;
  long openTime,fetchTime;
  int dirty;
  boolean isValid(){return numbers!=null&&numbers.length==10&&issue!=null;}
  int getNumberAtPosition(int p){return numbers[p-1];}
  Draw copy(){return this;}
  '''+part(draw,'public String numbersText()')+'''
 }
}
class AppConfig{static final int NUMBER_COUNT=10,MIN_NUMBER=1,MAX_NUMBER=10;}
class UiFormatter{'''+part(read('UiFormatter'),'public static String number(int number)')+'''}
class AtomCaptureR932 {'''+vals+'''}
class AtomicToolWorldR943 {'''+group+'''}
class ReplayDatasetR27 {
 String[] issues;long[] ordinals;int[][] draws;
 int size(){return issues.length;}
}
public class AtomReplayR27 {
'''+atomCode+'''
 public static Frame sample(String[] issue,long[] order,int[][] numbers,int target){
   int start=target-128;
   ReplayDatasetR27 d=new ReplayDatasetR27();
   d.issues=Arrays.copyOfRange(issue,start,target+1);
   d.ordinals=Arrays.copyOfRange(order,start,target+1);
   d.draws=Arrays.copyOfRange(numbers,start,target+1);
   return build(d,128,129);
 }
}
'''
    (tmp/'AtomReplayR27.java').write_text(m)
    (tmp/'TargetIssueResolver.java').write_text('package '+PKG+''';
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
public class TargetIssueResolver{
 static class Resolution{boolean valid=true;String targetIssue;}
 public static long sequenceOrdinalSU1(String s){return (LocalDate.parse(s.substring(0,8),DateTimeFormatter.BASIC_ISO_DATE).toEpochDay()-LocalDate.of(2020,1,1).toEpochDay())*1440+Integer.parseInt(s.substring(8));}
 static Resolution next(String s){
  Resolution r=new Resolution();int i=Integer.parseInt(s.substring(8));
  if(i==1440)r.targetIssue=LocalDate.parse(s.substring(0,8),DateTimeFormatter.BASIC_ISO_DATE).plusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE)+"0001";
  else r.targetIssue=Long.toString(Long.parseLong(s)+1);return r;
 }
}''')
    shutil.copy(D/'Study.java',tmp)
    compile_java(tmp)
def run(src,rows,number=False):
    with tempfile.TemporaryDirectory() as d:
        tmp=P(d)
        build(src,tmp,number)
        clock=tmp/'calendar'
        clock.write_text(serialize(rows))
        return json.loads(sp.check_output(['java','-Xmx640m','-cp',d,PKG+'.strategyv2.Study',str(clock)]))
if __name__=='__main__':
    f,y=audit(raw(P(sys.argv[2])))
    print(json.dumps(run(P(sys.argv[1]),y,"--number" in sys.argv),indent=2,sort_keys=True))
