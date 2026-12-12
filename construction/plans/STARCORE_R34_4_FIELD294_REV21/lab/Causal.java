package com.ethk3.novaonepro;
import java.util.*;
import java.nio.file.*;
import static com.ethk3.novaonepro.AlgorithmGenomeR908.Op.*;
import com.ethk3.novaonepro.AlgorithmGenomeR908.Insn;
import com.ethk3.novaonepro.AlgorithmGenomeR908.Op;
/** Controlled readout paths. No entitlement, no mobile DB writes. */
public class Causal {
 static Insn op(Op o,int to,int a,int b){return new Insn(o,to,a,b,0);}
 static AlgorithmGenomeR908 arm(int i,int j,boolean nonlinear){
  List<Insn> x=new ArrayList<>(),u=new ArrayList<>();
  x.add(op(LOAD_X,0,i,0));x.add(op(LOAD_X,1,j,0));
  x.add(op(LOAD_S,2,0,0));x.add(op(LOAD_PEER,3,0,0));
  x.add(op(SUB,4,2,3));x.add(op(LOAD_G,5,0,0));
  x.add(op(ADD,6,4,5));x.add(op(TANH,7,6,0));
  if(nonlinear){
   x.add(op(MUL,8,0,1));x.add(op(SUB,9,0,1));x.add(op(ABS,10,9,0));
   x.add(op(MUL,11,7,10));x.add(op(ADD,12,8,11));
  }else{
   x.add(op(SUB,8,0,1));x.add(op(ADD,9,0,1));x.add(op(MUL,10,9,7));x.add(op(ADD,12,8,10));
  }
  u.add(op(LOAD_X,0,9,0));u.add(new Insn(CONST,1,0,0,0.30));u.add(op(SUB,2,0,1));
  u.add(op(LOAD_S,3,0,0));u.add(new Insn(MIX,4,3,2,.125));u.add(op(WRITE_S,4,0,0));
  u.add(op(LOAD_G,5,0,0));u.add(new Insn(MIX,6,5,2,.03125));u.add(op(WRITE_G,6,0,0));
  return new AlgorithmGenomeR908(1,"",x,u,12);
 }
 public static void main(String[] args)throws Exception{
  List<String> inputs=new ArrayList<>(),keys=new ArrayList<>();
  for(int i=0;i<6;i++)for(int j=i+1;j<6;j++)for(boolean flag:new boolean[]{false,true}){
   AlgorithmGenomeR908 g=arm(i,j,flag);
   if(!g.algorithmGrade()||!g.structuralHash.equals(AlgorithmGenomeR908.parse(g.canonical()).structuralHash))throw new AssertionError("invalid");
   for(String phase:new String[]{"train","fixed"})inputs.add(g.canonical()+"\tcold\t"+phase);
   keys.add((flag?"INTERACTION":"CONTRAST")+"\t"+i+"\t"+j+"\t"+g.structuralHash);
  }
  Files.write(Paths.get(args[0]),inputs);Files.write(Paths.get(args[1]),keys);
 }
}
