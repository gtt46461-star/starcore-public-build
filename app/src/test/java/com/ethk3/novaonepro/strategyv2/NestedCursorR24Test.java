package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class NestedCursorR24Test {
    @Test public void controlPopulationCursorRoundTripsWithTheExactExistingWireFormat(){
        StringBuilder b=new StringBuilder("符号交互𝜀·\u2028");
        for(char i=0;i<128;i++)b.append(i);
        b.append("   ").append('\uD800').append('Z').append('\uDC00');
        for(int count:new int[]{511,512,513,1023,1024,1025,76000}){
            StringBuilder test=new StringBuilder();
            while(test.length()<count)test.append(b);
            String value=test.substring(0,count);
            List<Object> xs=Arrays.asList(value,Arrays.asList(15,1.25,true,null),Collections.singletonMap("control",value));
            String raw=JsonR27.write(xs);
            Map<String,Object> nested=Collections.singletonMap("loopSnapshot",raw);
            String cursor=JsonR27.writeCursorR24(nested);
            assertEquals(JsonR27.write(nested),cursor);
            assertEquals(JsonR27.parse(cursor),JsonR27.parseCursorR24(cursor));
            assertEquals(raw,((Map<?,?>)JsonR27.parseCursorR24(cursor)).get("loopSnapshot"));
            assertEquals(StatsR27.sha256(cursor),StatsR27.sha256(JsonR27.write(nested)));
        }
    }
}
