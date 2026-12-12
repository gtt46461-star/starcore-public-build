package com.ethk3.novaonepro.r952;
import java.util.*;
import java.nio.file.*;
import java.io.*;
import static com.ethk3.novaonepro.r952.MutationOperatorsCP12Test.*;
public final class Proof19 {
 static void check(boolean b){if(!b)throw new AssertionError();}
 @SuppressWarnings("unchecked")
 public static void main(String[] args)throws Exception {
  List<AtomSpecCP4> registry=new ArrayList<>();
  try (BufferedReader f=Files.newBufferedReader(Path.of(args[0]))) {
   for(String l;(l=f.readLine())!=null;){
    AtomSpecCP4 s=AtomSpecCP4.fromAssetLine(l);
    if(s.position==1&&s.mathSpec.w==50&&s.family.equals("FREQUENCY")&&s.mathSpec.digit<2){
     registry.add(AtomSpecCP4.fromRegistry(s.atomId,s.specHash,s.canonicalSpec,s.outputType,s.minimumHistory,s.missingPolicy,"VALIDATED"));
    }
    if(registry.size()==2)break;
   }
  }
  AtomSpecCP4 a=registry.get(0),b=registry.get(1);
  CandidateAstR952 parent=ast(root(a,registry,false));
  Map<String,Object> mr=root(b,registry,true);
  ((List<Object>)mr.get("nodes")).remove(1);
  ((List<Object>)mr.get("featureOutputIds")).remove(1);
  mr.put("inputDimension",2); MutationGraphCP12.rebuildManifest(mr,registry);
  CandidateAstR952 peer=ast(mr);
  MutationGraphCP12.Proposal q=MutationGraphCP12.propose(parent,peer,"r19-matrix","CROSSOVER_SAME_TYPE",registry,Collections.emptySet(),Collections.emptyList(),null,Long.MAX_VALUE);
  if(q.ast==null)throw new AssertionError(q.reason);
  CandidateAstR952 child=q.ast;
  for(CandidateAstR952 ast:Arrays.asList(parent,peer,child))CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,MutationGraphCP12.usedSpecs(ast,registry));
  check(child.graphSpec.featureOutputIds.contains("n2"));
  boolean fixed=args[1].equals("fixed");
  check(peer.graphSpec.manifest.requiredHistory==150 && parent.graphSpec.manifest.requiredHistory==50);
  check(child.graphSpec.manifest.requiredHistory==(fixed?150:50));
  check(child.graphSpec.manifest.matrixSpecRefs.size()==(fixed?1:0));
  if(fixed){
   MatrixBindingsCP12.Ref m=new MatrixBindingsCP12.Ref(child.graphSpec.manifest.matrixSpecRefs.get(0));
   check(m.nodeId.equals("n2")&&m.manifest.equals(peer.graphSpec.manifest.matrixSpecRefs.get(0).manifest));
   MutationGraphCP12.Proposal lost=MutationGraphCP12.propose(peer,parent,"r19-primary","CROSSOVER_SAME_TYPE",registry,Collections.emptySet(),Collections.emptyList(),null,Long.MAX_VALUE);
   check(lost.ast==null && lost.attempt==32 && lost.reason.endsWith("CROSSOVER_MATRIX_PRIMARY_UNREACHABLE"));
  }
  CandidateAstR952 plain=ast(root(b,registry,false));
  MutationGraphCP12.Proposal base=MutationGraphCP12.propose(parent,plain,"r19-plain","CROSSOVER_SAME_TYPE",registry,Collections.emptySet(),Collections.emptyList(),null,Long.MAX_VALUE);
  check(base.ast!=null && base.ast.graphSpec.manifest.matrixSpecRefs.isEmpty());
  System.out.print(base.ast.structuralHash+" ");
  System.out.println(parent.graphSpec.manifest.requiredHistory+" "+peer.graphSpec.manifest.requiredHistory+" "+child.graphSpec.manifest.requiredHistory+" "+child.graphSpec.manifest.matrixSpecRefs.size());
 }
}
