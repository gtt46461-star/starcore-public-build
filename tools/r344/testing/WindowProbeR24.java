package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** Compile unchanged on both sides of W07. Uses the production AST, crossover, legality and hash. */
public final class WindowProbeR24 {
    static final int[] SIZES={8,32,128,512};
    static PolicyAstR27.Node pair(int pos,int lo,int hi) {
        return PolicyAstR27.op("sub",z(pos,lo),z(pos,hi));
    }
    static PolicyAstR27.Node z(int pos,int w){return PolicyAstR27.op("zscore",PolicyAstR27.leaf("freq",pos,w));}
    static PolicySpecR27 spec(PolicyAstR27.Node n){
        return new PolicySpecR27(n,1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
            new PolicySpecR27.Meta("I15","GENERATE",Collections.emptyList(),0,7,"host"));
    }
    static int direction(PolicyAstR27.Node n){
        return Integer.compare(n.kids[1].kids[0].ints[1],n.kids[0].kids[0].ints[1]);
    }
    public static void main(String[] args) {
        int forward=0,nested=0,reverse=0,self=0,collapsed=0,changed=0,total=0;
        Set<String> start=new TreeSet<>(),different=new TreeSet<>();
        for(int pos=1;pos<=10;pos++)for(int lo:SIZES)for(int hi:SIZES)if(lo<hi){
            PolicyAstR27.Node ast=pair(pos,lo,hi);
            PolicySpecR27 original=spec(ast);
            start.add(original.policyHash());
            if(CrossoverOpsR27.input(original,original,new StatsR27.SplitMix(7),1)!=null)self++;
            for(int h:SIZES){
                total++;
                PolicyAstR27.Node mix=PolicyAstR27.op("mix",.7,ast,PolicyAstR27.op("zscore",PolicyAstR27.leaf("gap",1)));
                if(direction(StructureGeneratorRegistryR30.researchWindow(ast,h))==1)forward++;
                if(direction(StructureGeneratorRegistryR30.researchWindow(mix,h).kids[0])==1)nested++;
                if(direction(StructureGeneratorRegistryR30.researchWindow(pair(pos,hi,lo),h))==-1)reverse++;
                PolicySpecR27 donor=spec(PolicyAstR27.leaf("freq",pos,h));
                PolicySpecR27 child=CrossoverOpsR27.input(original,donor,new StatsR27.SplitMix(7),1);
                if(child==null)continue;
                if(!PolicyContractR30.violations(child).isEmpty())throw new AssertionError("illegal child");
                if(direction(child.ast)!=1)collapsed++;
                else if(!child.policyHash().equals(original.policyHash())&&!child.policyHash().equals(donor.policyHash())){
                    changed++;
                    different.add(child.policyHash());
                }
            }
        }
        int unique=different.size();
        different.removeAll(start);
        System.out.printf(Locale.ROOT,"cases=%d forward=%d nested=%d reverse=%d inputBroken=%d selfAccepted=%d changes=%d unique=%d library=%d outside=%d%n",
                total,forward,nested,reverse,collapsed,self,changed,unique,start.size(),different.size());
        if(args.length==1 && "verify".equals(args[0]) && (total!=240||forward!=total||nested!=total||reverse!=total
                ||collapsed!=0||self!=0||changed!=120||unique!=50||start.size()!=60||!different.isEmpty()))throw new AssertionError();
    }
}
