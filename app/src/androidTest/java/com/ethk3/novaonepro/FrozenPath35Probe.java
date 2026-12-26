package com.ethk3.novaonepro;

import com.ethk3.novaonepro.r952.*;
import static org.junit.Assert.*;

/** Exercise the actual audited R958 scorer in isolated fixtures. */
public final class FrozenPath35Probe {
    public final String prediction,features;
    public final AtomPathR35.Scored use;
    public FrozenPath35Probe(FrozenCandidateAdapterR958.Frozen f,PITSnapshotContractR952 pit,FrozenGraphContextCP4 ctx){
        FrozenCandidateAdapterR958.Scored scored;
        try{scored=FrozenCandidateAdapterR958.score(f.ast,f.model,pit,ctx,true);}
        catch(CandidateSandboxR952.OverBudget expensive){
            throw new AssertionError("R952_SANDBOX_COST ns="+expensive.measuredNs,expensive);
        }
        assertEquals(1200,scored.scores.length);
        features=scored.features;
        use=new AtomPathR35.Scored(f.model.modern(),features,ctx);
        String input=V51ChecksumEngine.sha256("SYNTHETIC|"+pit.snapshotHash+'|'+ctx.contextHash);
        prediction=V51ChecksumEngine.sha256("R958_FROZEN_PREDRAW|"+f.id+'|'+pit.targetIssue+'|'+input+'|'+scored.proof.scoreHash+'|'+scored.ordinal);
    }
}
