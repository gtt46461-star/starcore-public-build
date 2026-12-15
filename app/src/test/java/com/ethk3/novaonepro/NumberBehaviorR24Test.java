package com.ethk3.novaonepro;

import java.util.*;
import java.lang.reflect.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class NumberBehaviorR24Test {
    private static NumberBehaviorEngine.DrawRecord row(int i){
        StringBuilder code=new StringBuilder();
        for(int j=0;j<10;j++){
            if(j>0)code.append(j%2==0?",":" | ");
            int n=1+(i+j)%10;
            if(n<10)code.append('0');
            code.append(n);
        }
        return new NumberBehaviorEngine.DrawRecord(String.valueOf(100000+i),code.toString(),i+1);
    }

    @Test public void everySignalMatchesUncachedCallsAndCallerEditsAreVisible()throws Exception{
        NumberBehaviorEngine engine=new NumberBehaviorEngine();
        List<NumberBehaviorEngine.DrawRecord> rows=new ArrayList<>();
        for(int i=0;i<240;i++)rows.add(row(i));
        var result=engine.analyze(rows,"");
        assertEquals(240,result.drawCount);
        for(int p=1;p<=10;p++)for(int n=1;n<=10;n++){
            var direct=engine.analyzeNumber(rows,p,n);
            var measured=result.numberSignals[p-1][n-1];
            for(Field f:NumberBehaviorEngine.NumberSignal.class.getFields())
                if(!Modifier.isStatic(f.getModifiers()))
                    assertEquals(p+"/"+n+"/"+f.getName(),f.get(direct),f.get(measured));
        }
        var last=rows.get(239);
        String previous=last.openCode;
        last.openCode="1,2,3";
        assertEquals(239,engine.analyze(rows,"").drawCount);
        last.openCode=row(0).openCode;
        assertNotEquals(result.b06Evidence.fingerprint,engine.analyze(rows,"").b06Evidence.fingerprint);
        last.openCode=previous;
        int[] exposed=engine.parseOpenCode(previous);
        exposed[0]=0;
        assertEquals(10,engine.parseOpenCode(previous)[0]);
        assertEquals(result.b06Evidence.fingerprint,engine.analyze(rows,"").b06Evidence.fingerprint);
    }

    @Test public void gapsNullsSortAndMalformedRowsDoNotLeakDigits(){
        NumberBehaviorEngine engine=new NumberBehaviorEngine();
        var x=row(1);var y=row(30);var z=row(42);
        var first=engine.analyze(Arrays.asList(x,y,z),"");
        var again=engine.analyze(Arrays.asList(z,null,x,new NumberBehaviorEngine.DrawRecord("x","999,2",99),y),"");
        assertEquals(3,again.drawCount);
        assertEquals(first.b06Evidence.fingerprint,again.b06Evidence.fingerprint);
        assertEquals(z.issue,again.baseIssue);
        assertEquals(0,engine.analyze(null,"").drawCount);
    }
}
