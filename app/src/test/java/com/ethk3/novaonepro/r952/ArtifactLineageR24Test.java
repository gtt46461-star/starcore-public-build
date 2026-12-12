package com.ethk3.novaonepro.r952;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;
import org.junit.Test;
public class ArtifactLineageR24Test {
    @Test public void lineageDistinctAndNonTransferable(){
        String id="one",issue="202601010001",payload=CandidateCompilerR952.Model.initial().update(new double[]{.1,.1,.1,.1,.1,.1,.1,.1,.1,.1},3).payload(),hash=sha256(payload);
        String delivery=RuntimeEventContractR952.deliveryHash(issue,id,"s","label");
        String artifact=ArtifactLineageR24.artifact(id,"",issue,delivery,hash);
        ArtifactLineageR24.Chain chain=new ArtifactLineageR24.Chain();
        chain.accept(id,issue,"s","label",delivery,"COMPLETED","","",payload,hash,artifact,1,"LEGACY_ONLINE","");
        assertEquals("INCOMPLETE_LINEAGE",chain.report(1,true).get("status"));
        chain.cursor(id,artifact,delivery,issue);
        assertEquals(1,chain.report(1,true).get("distinctLearners"));
        assertEquals("RETAINED_LINEAGE_VERIFIED",chain.report(1,true).get("status"));
        assertThrows(IllegalStateException.class,()->chain.cursor(id,artifact,delivery,issue));
        assertThrows(IllegalStateException.class,()->new ArtifactLineageR24.Chain().accept(id,issue,"s","label",delivery,
            "DEPENDENCY_RETIRED","R969_PRIOR_NUMERIC_RULE_RETIRED","",payload,hash,artifact,1,"LEGACY_ONLINE",""));
        assertThrows(IllegalStateException.class,()->new ArtifactLineageR24.Chain().accept(id,issue,"s","label",delivery,
            "COMPLETED","","",payload,hash,artifact,1,"LEGACY_ONLINE","foreign development"));
        assertThrows(IllegalStateException.class,()->new ArtifactLineageR24.Chain().accept(id,issue,"s","label",delivery,
            "COMPLETED","","",payload,hash,artifact,2,"LEGACY_ONLINE",""));
    }
}
