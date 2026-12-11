import com.ethk3.novaonepro.DeepFeatureEngine;
import com.ethk3.novaonepro.DeepFeatureEngine.DrawRecord;
import java.util.*;

public class LegacyFeatureProbe {
    public static void main(String[] args) {
        DeepFeatureEngine engine=new DeepFeatureEngine();
        String base="202612060400";
        DrawRecord a=new DrawRecord(base,"1,2,3,4,5,6,7,8,9,10",1L);
        DrawRecord future=new DrawRecord("202612060401","2,1,3,4,5,6,7,8,9,10",2L);
        var first=engine.buildFeatureSet(List.of(a),base);
        var late=engine.buildFeatureSet(List.of(a,future),base);
        var duplicate=engine.buildFeatureSet(List.of(a,a),base);
        boolean nonPermutation=engine.parseOpenCode("1,1,1,1,1,1,1,1,1,1")!=null;
        System.out.printf(Locale.ROOT,"base=%s cleanN=%d cleanP=%.2f futureN=%d futureP=%.2f duplicateN=%d invalidPermutationAccepted=%s%n",
                late.baseIssue,first.drawCount,first.numberFeatures[0][0].freq16,late.drawCount,late.numberFeatures[0][0].freq16,duplicate.drawCount,nonPermutation);
        if (!late.baseIssue.equals(base)||first.drawCount!=1||late.drawCount!=2||duplicate.drawCount!=2||
                first.numberFeatures[0][0].freq16!=1||late.numberFeatures[0][0].freq16!=.5||!nonPermutation) throw new AssertionError();
    }
}
