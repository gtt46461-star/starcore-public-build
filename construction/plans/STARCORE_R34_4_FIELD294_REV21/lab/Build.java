package com.ethk3.novaonepro;
import java.nio.file.*;
import java.util.*;
public class Build {
 static int serial=0; static List<String> rows=new ArrayList<>(),meta=new ArrayList<>();
 static void put(AlgorithmGenomeR908 g,String type,int left,int right){
  if(!g.canonical().equals(AlgorithmGenomeR908.parse(g.canonical()).canonical())) throw new AssertionError("program");
  rows.add(g.canonical()+"\tcold\ttrain");
  meta.add(type+"\t"+left+"\t"+right+"\t"+g.structuralHash+"\t"+g.algorithmGrade()+"\t"+g.mechanismCell());
 }
 public static void main(String[] args)throws Exception{
  List<AlgorithmGenomeR908> parents=new ArrayList<>();
  for(String s:Files.readAllLines(Paths.get(args[0])))parents.add(AlgorithmGenomeR908.parse(s.split("\t")[0]));
  if(parents.size()!=5)throw new AssertionError("old");
  for(int i=0;i<5;i++)put(parents.get(i),"OLD",i,-1);
  for(int i=0;i<5;i++){
   AlgorithmGenomeR908 a=parents.get(i);
   for(AlgorithmGenomeR908.MutationIntent m:AlgorithmGenomeR908.MutationIntent.values())
    put(a.mutateForIntent(90821000L+serial++,a.generation+1,m),m.name(),i,-1);
   for(int j=i+1;j<5;j++){
    AlgorithmGenomeR908 b=parents.get(j);
    put(a.crossover(b,90821000L+serial++,1+Math.max(a.generation,b.generation)),"CROSS",i,j);
   }
   put(AlgorithmGenomeR908.seed(90821000L+serial++,1,""),"SEED",-1,-1);
  }
  Files.write(Paths.get(args[1]),rows);Files.write(Paths.get(args[2]),meta);
 }
}
