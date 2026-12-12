package com.ethk3.novaonepro;
import org.junit.Test;
import static org.junit.Assert.*;
public final class FeedbackSealR24Test {
    @Test public void normalizedSqlRetainsExactHistoricalRulesAcrossEviction(){
        assertEquals("",SchemaDomainCoordinatorR926.normalizedTriggerR31(null));
        for(int pass=0;pass<2;pass++)for(int i=0;i<320;i++){
            String s="  CREATE TRIGGER IF NOT EXISTS t"+i+"\n BEFORE INSERT\tON s\n"
                    +" BEGIN SELECT '"+("f\t ".repeat(i))+"';\n END; \n\t";
            String old=s.replace(" IF NOT EXISTS "," ").trim().replaceAll(";\\s*$","").replaceAll("\\s+"," ");
            assertEquals(old,SchemaDomainCoordinatorR926.normalizedTriggerR31(s));
            assertEquals(old,SchemaDomainCoordinatorR926.normalizedTriggerR31(new String(s)));
            assertNotEquals(old,SchemaDomainCoordinatorR926.normalizedTriggerR31(s.replace("INSERT","UPDATE")));
        }
    }
}
