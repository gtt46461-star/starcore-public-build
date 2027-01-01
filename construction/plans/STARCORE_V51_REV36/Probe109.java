import java.nio.file.*;
import java.net.*;
import javax.tools.*;
import java.lang.reflect.*;
import java.util.*;
public class Probe109 {
 static int n;
 static void check(boolean b){if(!b) throw new AssertionError("check "+(n+1));n++;}
 static Class<?> cls(String path)throws Exception{return loader.loadClass("com.ethk3.novaonepro."+path);}
 static ClassLoader loader;
 static void reject(Method m,Object...args)throws Exception{
  try{m.invoke(null,args);throw new AssertionError("accepted bad input");}
  catch(InvocationTargetException e){check(e.getCause() instanceof IllegalArgumentException);}
 }
 public static void main(String[]args)throws Exception{
  Path src=Path.of(args[0],"app/src/main/java/com/ethk3/novaonepro");
  Path tmp=Files.createTempDirectory("probe109-");
  try{
   var options=new ArrayList<String>(List.of("-proc:none","-d",tmp.toString()));
   for(String file:List.of("r952/ActionRankContractR952","r952/CalibrationContractR952","r952/PredictabilityContractR952","strategyv2/EraManagerSU1","strategyv2/LegacyAuditSU2","strategyv2/VariableRefSU1","RealtimeContractR33","ResearchFeatureSchemaR3611"))options.add(src.resolve(file+".java").toString());
   if(ToolProvider.getSystemJavaCompiler().run(null,null,null,options.toArray(new String[0]))!=0)throw new AssertionError("compile");
   try(var local=new URLClassLoader(new URL[]{tmp.toUri().toURL()},ClassLoader.getPlatformClassLoader())){
    loader=local;
    var rank=cls("r952.ActionRankContractR952").getMethod("rank",double[].class);
    double[] a=new double[1200];a[899]=1;int[] r=(int[])rank.invoke(null,a);
    check(r[0]==899&&r[1]==0&&r[1199]==1199);
    reject(rank,new double[1199]);a[10]=Double.NaN;reject(rank,a);
    var cal=cls("r952.CalibrationContractR952").getMethod("evaluate",double[].class,int[].class);
    Object b=cal.invoke(null,new double[]{0,1},new int[]{0,1});
    check(b.getClass().getField("ece").getDouble(b)==0&&b.getClass().getField("brier").getDouble(b)==0);
    reject(cal,new double[]{1},new int[]{2});
    var pred=cls("r952.PredictabilityContractR952").getMethod("evaluate",int.class,double.class,double.class,double.class,int.class);
    reject(pred,-1,0.2,0.2,0.2,1);
    var plan=cls("strategyv2.EraManagerSU1").getMethod("plan",long.class,long.class);
    reject(plan,10L,0L); Object z=plan.invoke(null,10000L,8561L);
    check(!(boolean)z.getClass().getMethod("hasSealed").invoke(z));
    var chance=cls("strategyv2.LegacyAuditSU2").getMethod("bestOfChance",int.class,int.class,int.class);
    check(Math.abs((double)chance.invoke(null,2,1,1)-.51)<1e-12);
    var v=cls("strategyv2.VariableRefSU1");Object[] d=cls("strategyv2.VariableRefSU1$Domain").getEnumConstants();
    Object ref=v.getConstructors()[0].newInstance(d[1],cls("strategyv2.VariableRefSU1$Binding").getEnumConstants()[0],cls("strategyv2.VariableRefSU1$Identity").getEnumConstants()[0],"x",1,0);
    try{v.getMethod("require",d[0].getClass()).invoke(ref,d[0]);throw new AssertionError("axis");}catch(InvocationTargetException e){check(e.getCause()instanceof IllegalArgumentException);}
    var span=cls("RealtimeContractR33").getMethod("monotonicSpan",String.class,String.class,long.class,long.class);
    check((long)span.invoke(null,"boot1","boot2",1L,99L)==-1);
    check((long)span.invoke(null,"boot1","boot1",1L,99L)==98);
    var s=cls("ResearchFeatureSchemaR3611");
    var names=(String[])s.getField("NAMES").get(null);Collections.swap(Arrays.asList(names),0,1);check((boolean)s.getMethod("valid").invoke(null));
    System.out.println("HOST_ONLY sources=8 checks="+n+" SWAPPED_SCHEMA_ACCEPTED=true");
   }
  }finally{try(var all=Files.walk(tmp)){for(Path p:all.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
