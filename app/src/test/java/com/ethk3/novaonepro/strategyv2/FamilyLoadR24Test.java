package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.util.concurrent.CancellationException;
import org.junit.Test;
import static org.junit.Assert.*;

public class FamilyLoadR24Test {
    @Test public void cancellationAtEveryBoundaryStillAllowsTheFullRoster(){
        for(int stop=1;stop<=17;stop++){
            final int cut=stop;
            int[] count={0};
            try{
                FamilyLoadR24.build(()->{if(++count[0]==cut)throw new CancellationException();});
                fail("missed boundary "+stop);
            }catch(CancellationException expected){assertEquals(stop,count[0]);}
        }
        IdeaFamilyR27[] direct=FamilyLoadR24.build(()->{}),published=FamilyLoadR24.obtain(true);
        assertSame(published,EvolutionLoopR27.FAMILIES);assertEquals(21,direct.length);
        Set<String> ids=new HashSet<>();
        for(int i=0;i<direct.length;i++){
            assertSame(direct[i].getClass(),published[i].getClass());
            assertTrue(ids.add(direct[i].id()));
            if(i<14)assertEquals(String.format(Locale.ROOT,"I%02d",i),direct[i].id());
            if(i>=15)assertSame(StructureGeneratorRegistryR30.ALL[i-15],direct[i]);
        }
        assertSame(SetIntersectionPolicyR30.class,published[14].getClass());
    }
}
