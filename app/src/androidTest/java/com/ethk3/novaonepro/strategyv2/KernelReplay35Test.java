package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import java.util.*;
import java.io.*;
import org.junit.Test;

/** The factory, prediction and update path are the real ones. This stream carries no evidence. */
public final class KernelReplay35Test {
    static ModelGenomeSU2 single(String kind,Map<String,String> p,boolean sink){
        return new ModelGenomeSU2(Collections.singletonList(new ModelGenomeSU2.Member(kind,p,1)),"STATIC",sink,"MASS",.15,.2,false);
    }
    static ModelGenomeSU2 alias(String kind){
        return single(kind,kind.equals("MATCHING")?Collections.singletonMap("lr","0.02"):ModelEvolutionSU2.centralParams(kind),false);
    }
    static String replay(ModelGenomeSU2 g)throws Exception{
        ModelGenomeSU2.Member member=g.members.get(0);
        OnlineModelsSU2.Model model=ModelReplaySU2.build(member.kind,member.params);
        try{
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            DataOutputStream out=new DataOutputStream(bytes);
            for(int t=0;t<17;t++){
                int[] draw=new int[10];float[][] p=new float[10][10];
                model.predict(p,new float[model.stateWidth()]);
                for(int j=0;j<10;j++){
                    draw[j]=1+(j*7+t*t)%10;
                    for(float n:p[j])out.writeFloat(n);
                }
                model.update(draw);
            }
            return StatsR27.sha256(bytes.toByteArray());
        }finally{FamilyRegistryR26.closeR31(model);}
    }
    @Test public void sameImplementationIgnoresOuterSinkForKernelButKeepsPolicy()throws Exception{
        for(String[] pair:new String[][]{{"F17","MATCHING"},{"F10","BOCPD"},{"F08","HMM"},{"F21","RELBAYES"}}){
            ModelGenomeSU2 a=FamilyRegistryR26.genome(pair[0]),b=alias(pair[1]);
            assertNotEquals(a.key(),b.key());assertNotEquals(StructuralProposalR26.structure(a),StructuralProposalR26.structure(b));
            String aValues=replay(a),bValues=replay(b);
            System.out.println("SYNTHETIC_ALIAS "+Arrays.toString(pair)+" "+aValues+"/"+bValues);
            assertEquals(aValues,bValues);
        }
        assertNotEquals(replay(FamilyRegistryR26.genome("F20")),replay(single("R26F20",Collections.singletonMap("abi","1"),false)));
        assertNotEquals(replay(FamilyRegistryR26.genome("F19")),replay(single("R26F19",Collections.singletonMap("abi","1"),false)));
    }
    @Test public void oldFirstChoiceWouldCoverOnlyFiveOfTen()throws Exception{
        Set<String> chosen=new HashSet<>(),ready=new HashSet<>();
        for(int n=3;n<=7;n++){
            List<StructuralProposalR26.Proposal> children=StructuralProposalR26.mechanismChildren(FamilyRegistryR26.genome("F0"+n));
            for(StructuralProposalR26.Proposal child:children)ready.add(replay(child.genome));
            chosen.add(replay(children.get(0).genome));
        }
        System.out.println("SYNTHETIC_ORIGINAL_FIRST_CHOICE "+chosen.size()+"/"+ready.size());
        assertEquals(5,chosen.size());assertEquals(10,ready.size());
    }
}
