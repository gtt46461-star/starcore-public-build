package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;

/** Focused run of the original four Java H15 checks, including their mutation controls. */
public final class OriginalRedLines35 {
    @Test public void history() throws Exception {
        new R27QualityTest().h15R342HistoryReviewRejectsUnregisteredChanges();
    }
    @Test public void priorReview() throws Exception {
        new R27QualityTest().h15R32ExactReviewRejectsUnregisteredChanges();
    }
    @Test public void settlement() throws Exception {
        new R27QualityTest().r335SettlementClockAndOwnerMutationsRemainRejected();
    }
    @Test public void authorization() throws Exception {
        new R27QualityTest().h15MainlineRedLines();
    }
}
