## Local regression for rolling first use

Use a synthetic test fixture only. Run TrainingOwnerR24AndroidTest through
resumeLinearRegistrationAndReadFrozenArtifact in the isolated inspection app,
stop the process and take a consistent copy of that test scope's databases
(including sidecars) and files. It must have 1050 controlled rows, one
development consumption and no real trades. Never supply a user export.

On Linux with JDK 17 and the Android SDK, build both APKs in a clean checkout.

    ./gradlew -Pr24Inspection=true -Pr30Instrumentation=true :app:assembleInspection :app:assembleInspectionAndroidTest
    bash tools/r344/testing/shadow/run.sh /absolute/fixture app/build/outputs/apk/inspection/*.apk

Append --offline if Robolectric 4.12.2, SDK 34 and dependencies are cached.
The host loads the compiled inspection classes and assets. Its three adapters
supply measured file allocation via GNU stat, directory fsync via FileChannel
and elapsed time via System.nanoTime with real sleep. The production clock
budgets, owners, gates and scoring code are unchanged. The test works on a
private copy, closes the store and verifies the next prediction after reopen.
This supplies host evidence only. It cannot establish Android timing, official
authorization, independent future validation or a real settlement.

### W07 production owners on the host

The following cases create their own synthetic database, use the packaged
registry and do not read any device data. The dash occupies the unused first
argument. Each invocation uses the current compiled inspection APK.

    for caseName in minimum foundry duty qualification pin refusal cold
    do
        R24_STUDY="$caseName" bash tools/r344/testing/shadow/run.sh - app/build/outputs/apk/inspection/*.apk --offline
    done

* `minimum` starts with no draw, candidate, teacher or cursor override. It
  imports the registry and 541 synthetic rows, reopens between registrations,
  checks the two 300-row fits and reads back both 1,200-action proofs.
* `duty` runs a 500-row controlled F01 shift and a new source through
  the original checkpoint and publication workers. It checks the lineage
  and pending SELECT obligation, with zero prospective score at birth.
* `qualification` uses one controlled 69,120-row look and the R27 worker on
  a pinned 2,224-row dataset. The disabled parent stays retired. The result
  is an exposed comparison with insufficient support.
* `foundry` runs the ordinary campaign step with 24 executable families on
  one 224-row synthetic cohort. F23 requires the full archived teacher,
  committed binding and a second checkpoint with restored inference.
  All 23 other families retain their own pre-pooling controls.
  Only committed checkpoints can supply a held-out pre-update member.
  A control is measured before calibration and pooling. A different action
  is a sensitivity observation and confers no rank.
* `pin`, `refusal` and `cold` reuse the Android case bodies. Only Android
  instrumentation can issue the original Field173 readback.
* `search` requires the 1050-row synthetic copy from the first section in
  place of the dash. It sets the 15 legacy family cursors at their former
  boundary. The subsequent registrations, fits and uses must be genuine.

For paired archival controls, use the class path from the JDBC harness and
the privately verified three source archives. Pass the same four path flags
as for the rule study. Never place the generated trace inside an APK or a
public report.

    bash tools/r344/testing/jdbc/study.sh --factors --archives "$ARCHIVES" \
        --manifest "$ARCHIVE_MANIFEST" --cases "$REV10/audit/train_cases.json" \
        --out "$PRIVATE_OUTPUT/paired.json"

The adjacent private JSONL holds all Xi decisions and abstentions, including
the original float tables in big-endian row order whenever a decision exists.
An unavailable prefix never counts as a loss. The short prefix groups are
541-row suffixes. Duplicate content is verified, retained for provenance and
marked by `firstByContent`. Overlapping calendars are never independent.
