package com.ethk3.novaonepro.strategyv2;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.Field173NativeEvidence;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * This original request owns the replay-dataset lease under the grouped consumer.
 * The allocation fixture needs its own owner, pinned input and cursor. Run each
 * fixture in a distinct instrumentation store, preserving the first live lease.
 */
@RunWith(AndroidJUnit4.class)
public final class LateRejectionR24AndroidTest {
    @Test public void lateRejectionCannotBecomeAnAbsentFirstBirth() throws Exception {
        Field173NativeEvidence.run(R344PreparedDatasetTest.groupedCaseR24(true));
    }
}
