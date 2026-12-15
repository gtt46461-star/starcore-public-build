package com.ethk3.novaonepro;

import java.util.LinkedHashMap;

/**
 * Bounded memo of the deterministic R958 argmax. No request, permission,
 * certificate, eligibility or outcome is cached. A cold read re-executes the
 * sealed model and all 1200 scores outside the canonical transaction.
 */
final class OriginalRankR24 {
    private OriginalRankR24(){}
    private static final LinkedHashMap<String,Winner> recent=new LinkedHashMap<>(32,.75f,true);
    static final class Winner {
        final int index;
        final double raw;
        Winner(double[] scores){
            if(scores.length!=1200)throw new IllegalArgumentException("R958_RANK_WIDTH");
            int best=0;
            for(int i=0;i<scores.length;i++){
                if(!Double.isFinite(scores[i]))throw new IllegalArgumentException("R958_NONFINITE_RANK");
                if(Double.compare(scores[i],scores[best])>0)best=i;
            }
            index=best;raw=V51Math.clamp(scores[best],0,1);
        }
        boolean matches(int pos,int n1,int n2,int n3,double p){
            return K3ActionSpaceEngine.globalOrdinal(pos,n1,n2,n3)==index&&Double.compare(raw,p)==0;
        }
    }
    static synchronized void remember(String source,String digest,Winner winner){
        recent.put(source+"|"+digest,winner);
        if(recent.size()>24)recent.remove(recent.keySet().iterator().next());
    }
    static synchronized Winner lookup(String source,String digest){
        return recent.get(source+"|"+digest);
    }
    static boolean matches(CertifiedPredictionR974.Proof proof,V51Models.PositionAction a,boolean mayCompute){
        if(a==null||a.rank!=1||proof==null||proof.recipe==null||proof.recipe.length()>1048576)return false;
        String source=SourceManifestR815.SOURCE_TREE_SHA256;
        Winner winner=lookup(source,V51ChecksumEngine.sha256(proof.recipe));
        if(winner==null&&mayCompute){
            try{winner=FrozenConsumerRecipeR932.winnerR24(proof.recipe,source);}
            catch(ResearchWorkBudgetR927.Yield yield){throw yield;}
            catch(Exception unavailable){return false;}
        }
        return winner!=null&&winner.matches(a.position,a.n1,a.n2,a.n3,a.rawActionP);
    }
}
