package com.ethk3.novaonepro.r952;
import java.util.*;
import java.nio.file.*;
import java.io.*;
import java.lang.reflect.*;
import static com.ethk3.novaonepro.r952.MutationOperatorsCP12Test.*;
import com.ethk3.novaonepro.r952.CandidateAstR952.Family;
import com.ethk3.novaonepro.V51ChecksumEngine;

/** Host-only. Runs the actual compiler and constructors with real asset specifications. */
public final class Proof20 {
 static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
 @SuppressWarnings("unchecked")
 public static void main(String[] args)throws Exception {
  boolean changed=args[1].equals("patched");
  List<AtomSpecCP4> registry=new ArrayList<>();
  AtomSpecCP4 source=null;
  try(BufferedReader f=Files.newBufferedReader(Path.of(args[0]))){
   for(String l;(l=f.readLine())!=null;){
    if(!l.contains("\"position\":1,"))continue;
    AtomSpecCP4 s=AtomSpecCP4.fromAssetLine(l);
    if(s.position!=1||s.requiresBinding)continue;
    registry.add(s);
    if(s.family.equals("FREQUENCY")&&s.mathSpec.w==50&&s.mathSpec.digit==0)source=s;
   }
  }
  check(source!=null&&registry.size()==2522,"asset input");
  CandidateAstR952 parent=ast(root(source,registry,false));
  CandidateAstR952 matrix=ast(root(source,registry,true));
  CandidateCompilerR952.compile(matrix,matrix.graphSpec.manifest,MutationGraphCP12.usedSpecs(matrix,registry));
  CandidateAstR952 child=ModernFamilyFactoryCP12.newFamilyFromParentCP12(matrix,Family.HYBRID,registry,Collections.emptyList(),0);
  CandidateCompilerR952.compile(child,child.graphSpec.manifest,MutationGraphCP12.usedSpecs(child,registry));
  check(MatrixBindingsCP12.nodeIds(child,child.graphSpec.manifest).equals(Collections.singleton("CP4:n0")),"matrix changed");
  List<Map<String,Object>> nodes=(List<Map<String,Object>>)child.graphSpec.canonicalObject().get("nodes");
  Map<String,Object> interaction=nodes.get(nodes.size()-1);
  List<String> inputs=(List<String>)interaction.get("parents");
  check(interaction.get("operator").equals("MULTIPLY")&&inputs.get(0).equals("n0"),"expected interaction");
  check(inputs.get(1).equals("n0")!=changed,"matrix substituted");
  check(nodes.get(Integer.parseInt(inputs.get(1).substring(1))).get("atomId").equals(source.atomId),"different source");
  check(child.graphSpec.featureOutputIds.contains(interaction.get("id")),"interaction unused");
  StringBuilder transcript=new StringBuilder();
  Map<Family,String> sample=new TreeMap<>(); int tests=0,peak=0; Set<String> graphs=new TreeSet<>(),shapes=new TreeSet<>();
  for(Family family:Family.values()){
   if(Arrays.asList(Family.EXPERT,Family.ENSEMBLE,Family.BANDIT).contains(family))continue;
   List<AtomSpecCP4> pool=registry;
   if(changed){
    Set<String> ids=(Set<String>)ModernFamilyFactoryCP12.class.getDeclaredMethod("familyAtomIdsR20",int.class,Family.class).invoke(null,1,family);
    peak=Math.max(peak,ids.size());ids.add(source.atomId);pool=new ArrayList<>();
    for(AtomSpecCP4 s:registry)if(ids.contains(s.atomId))pool.add(s);
    check(pool.size()==ids.size(),"incomplete keys "+family);
   }
   for(int v=0;v<40;v++){
    CandidateAstR952 built=ModernFamilyFactoryCP12.newFamilyFromParentCP12(parent,family,pool,Collections.emptyList(),v);
    transcript.append(built.structuralHash);tests++;
    graphs.add(built.structuralHash);
    String receipt=CreationChangeKindR343.receipt(parent,built,null,"trial","NEW_FAMILY","test",pool);
    String shape=(String)StrictCanonicalJson.readContextObject(receipt).get("child_shape_hash");
    check(!shape.isEmpty(),"unclassified");shapes.add(shape);
    if(v==0&&(family==Family.FREQUENCY||family==Family.TRANSITION)){
      sample.put(family,shape);boolean trans=family==Family.TRANSITION;
      check(built.graphSpec.manifest.matrixSpecRefs.size()==(trans?10:0),"matrix count");
      check(built.graphSpec.manifest.requiredHistory==(trans?51:50),"history");
    }
   }
   MutationGraphCP12.Proposal p=MutationGraphCP12.propose(parent,null,"test20-"+family,"NEW_FAMILY",pool,Collections.emptySet(),Collections.emptyList(),family,Long.MAX_VALUE);
   check(p.ast!=null,"proposal "+family);transcript.append(p.ast.structuralHash);
  }
  check(sample.size()==2&&new HashSet<>(sample.values()).size()==1,"R343 matrix collision");
  check(tests==480&&(!changed||peak==120),"constructor count");
  System.out.println(V51ChecksumEngine.sha256(transcript.toString())+" "+tests+" "+peak+" "+new HashSet<>(inputs).size()+" "+graphs.size()+" "+shapes.size());
 }
}
