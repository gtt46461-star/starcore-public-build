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
