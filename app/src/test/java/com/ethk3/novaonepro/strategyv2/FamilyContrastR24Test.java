package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.FamilyContrastR24.*;
import static com.ethk3.novaonepro.strategyv2.OnlineModelsSU2.Model;

public final class FamilyContrastR24Test {
    static int[] permutation(int i){
        Random r=new Random(702633L+31337L*(i%11));
        int[] d={1,2,3,4,5,6,7,8,9,10};
        for(int n=9;n>0;n--){int j=r.nextInt(n+1),tmp=d[j];d[j]=d[n];d[n]=tmp;}
        return d;
    }
    static Model build(String f){return FamilyRegistryR26.build(f);}
    static void advance(Model m,int i){
        m.predict(new float[10][10],new float[m.stateWidth()]);
        m.update(permutation(i));
    }
    @Test public void memberControlsReopenOnSamePrefixAndHaveNoLearningSideEffects()throws Exception{
        int families=0,arms=0;
        for(String id:FamilyRegistryR26.ALL_FAMILIES_R31){
            if(id.equals("F23"))continue;
            Model model=build(id);int n=id.equals("F22")?134:20;
            for(int i=0;i<n;i++)advance(model,i);
            byte[] frozen=bytes(model);assertTrue(id,frozen.length>0);
            String[] cuts=controls(id,model);
            assertTrue(id,cuts.length>0);
            Model copy=restore(build(id),frozen);
            Prediction original=read(id,model,"FULL");
            for(String arm:cuts){
                Pair p=new Pair(copy,id,arm,frozen);
                assertEquals(id,original.input,p.full.input);
                assertEquals(id,original.marginals,p.full.marginals);
                assertEquals(id,p.full.ordinal,original.ordinal);
                assertEquals(id,p.control.marginals,read(id,model,arm).marginals);
                assertTrue(Double.isFinite(p.control.loss(permutation(n))));
                assertEquals(400,Base64.getDecoder().decode(p.control.raw).length);
                assertArrayEquals(frozen,bytes(model));assertArrayEquals(frozen,bytes(copy));arms++;
                if(id.equals("F15"))assertEquals(p.full.marginals,p.control.marginals);
                System.out.println("R24_CUT "+id+" "+arm+" "+p.state+" "+p.full.marginals+" "+p.control.marginals
                        +" "+p.full.ordinal+" "+p.control.ordinal+" TEST_ONLY");
            }
            // Same continuation if the control run is omitted altogether.
            Model untouched=restore(build(id),frozen);
            advance(copy,n);advance(untouched,n);
            assertArrayEquals(id,bytes(copy),bytes(untouched));
            assertFalse(id,Arrays.equals(frozen,bytes(untouched)));
            families++;
        }
        assertEquals(23,families);assertEquals(40,arms);
    }
    @Test public void rejectsWrongVersionMissingArmAndCorruptState()throws Exception{
        Model t=new FamilyF19TensorR26(.02,true,true);for(int i=0;i<9;i++)advance(t,i);
        byte[] frozen=bytes(t);
        assertArrayEquals(new String[]{"WITHOUT_POSITION","WITHOUT_STATE"},controls("F19",t));
        Pair cut=new Pair(restore(new FamilyF19TensorR26(.02,true,true),frozen),"F19","WITHOUT_STATE",frozen);
        assertNotEquals(cut.full.input,cut.control.input);
        assertThrows(IOException.class,()->restore(build("F19"),frozen));
        assertThrows(IOException.class,()->restore(new FamilyF19KernelR26(.02),frozen));
        assertThrows(IOException.class,()->restore(new FamilyF19TensorR26(.02,true,true),Arrays.copyOf(frozen,frozen.length+1)));
        assertThrows(IllegalArgumentException.class,()->read("F19",build("F19"),"WITHOUT_STATE"));
        assertEquals(0,controls("F22",build("F22")).length);
        assertThrows(IllegalArgumentException.class,()->read("F22",build("F22"),"PARENT_ONLY"));
        assertEquals(0,controls("F23",null).length);
        assertThrows(IllegalArgumentException.class,()->cut.full.loss(new int[10]));
    }
    @Test public void fullMemberAgreesWithOriginalDecisionIncludingTies()throws Exception{
        for(String family:FamilyRegistryR26.ALL_FAMILIES_R31){
            if(family.equals("F23"))continue;
            ModelGenomeSU2 g=FamilyRegistryR26.genome(family).bindBirth(StatsR27.sha256("only"),111);
            ModelLiveSU2.Hub hub=new ModelLiveSU2.Hub();
            ModelLiveSU2 live=new ModelLiveSU2(g,hub,ModelLiveLoopSU2.START_META,ModelLiveLoopSU2.WINDOW,ModelLiveLoopSU2.REFIT);
            for(int i=0;i<12;i++){
                ModelLiveSU2.Decision d=live.decide();
                Prediction p=read(family,hub.model(g.members.get(0)),"FULL");
                SetReadoutR26.Action a=p.action;
                assertEquals(family,d.position,a.position+1);
                assertEquals(family,d.mask,(1<<a.a)|(1<<a.b)|(1<<a.c));
                assertEquals(family,d.phat,a.probability,0);
                int[] target=permutation(i);
                live.settle(target);hub.update(target);
            }
        }
    }
}
