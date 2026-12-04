package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.CertificateGateR27;
import com.ethk3.novaonepro.strategyv2.SequentialQualificationR27;
import org.junit.Test;
import static org.junit.Assert.*;

public final class R344B09QualificationContractTest {
    @Test public void storedCertificateBoundsAreInclusive() {
        String first="202611251144", last="202611251263";
        assertTrue(ResearchPlatformStoreR929.outsideCertificateIssueRange("202611251143",first,last));
        assertFalse(ResearchPlatformStoreR929.outsideCertificateIssueRange(first,first,last));
        assertFalse(ResearchPlatformStoreR929.outsideCertificateIssueRange(last,first,last));
        assertTrue(ResearchPlatformStoreR929.outsideCertificateIssueRange("202611251264",first,last));
        assertFalse(ResearchPlatformStoreR929.outsideCertificateIssueRange("202611251264",first,""));
    }

    @Test public void formalWindowReaderAcceptsTheExactCurrentProducerCodecOnlyInCp4() {
        String legacy="R932_CANDIDATE_CAL_LOGISTIC_V1";
        String compared=CandidateCalibrationR932.COMPARED_MODEL_REVISION_CP12;
        String comparison=ResearchLogisticCalibrationR932.COMPARED;

        assertTrue(ResearchGatePlanR967.acceptsCalibrationCodec(true,compared,comparison));
        assertFalse(ResearchGatePlanR967.acceptsCalibrationCodec(true,compared,""));
        assertFalse(ResearchGatePlanR967.acceptsCalibrationCodec(true,"UNKNOWN_CALIBRATION",comparison));
        assertFalse(ResearchGatePlanR967.acceptsCalibrationCodec(false,compared,comparison));
        assertTrue(ResearchGatePlanR967.acceptsCalibrationCodec(false,legacy,""));
        assertTrue(ResearchGatePlanR967.acceptsCalibrationCodec(true,legacy,""));
    }

    @Test public void r27RequiresItsOwn250FutureActionsAndCalibration() {
        CertificateGateR27.Evidence evidence=new CertificateGateR27.Evidence();
        evidence.policyHash="engineering-r27-boundary";
        evidence.sequentialState=SequentialQualificationR27.QUALIFIED;
        evidence.acts=250;
        evidence.hits=95;
        evidence.ece=.04;
        evidence.worstBlock=.28;
        evidence.maxLosingStreak=6;
        evidence.abiEquivalent=true;
        evidence.pairedLcbVsI00=.02;
        evidence.pairedLcbVsNull=.01;

        assertTrue(CertificateGateR27.evaluate(evidence).active);
        evidence.acts=249;
        assertEquals(java.util.List.of("futureActs>=250"),CertificateGateR27.evaluate(evidence).failing);

        evidence.acts=250;
        evidence.ece=Math.nextUp(.04);
        assertEquals(java.util.List.of("ece<=0.04"),CertificateGateR27.evaluate(evidence).failing);

        evidence.ece=.04;
        evidence.gateVersion="CP4_CERTIFICATE_METRICS_V1";
        assertEquals(java.util.List.of("gateVersion"),CertificateGateR27.evaluate(evidence).failing);
    }
}
