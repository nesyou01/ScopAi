# Implementation ledger — model-downloads-with-downloadmanager.md

Latest user amendment: update live in-app download progress cleanly. Added a separate DownloadProgressObserver domain contract and injected implementation. The cold Flow batch-queries DownloadManager once per second only while collected and while active persisted request IDs exist. DefaultModelRepository combines snapshots with catalog metadata; ChatPresenter collects only getModels() using collectAsStateWithLifecycle. The user's remember block and command coordinator remain. Byte counts stay in memory; only completion/failure is saved through guarded DAO updates. No migration, schema version change, startup refresh, or completion receiver was added.

Regression evidence: observer tests started RED then passed. Added unavailable-storage, terminal-write/cancel, replacement-attempt, query-retry, large/unknown-length and concurrent-finalization coverage. The real DownloadManager fixture now throttles a local public HTTP payload, verifies intermediate progress without progress writes to Room, and validates completion and activity recreation. Two concurrent finalizers returned null before the final-file recheck; unavailable storage failed before the IO boundary fix. Lifecycle stopping required advancing the Compose test scheduler with waitUntil, rather than waiting solely on wall-clock coroutines.

Final verification via managed workflow 4f361b8c88a0f4d557d05da51947a064:
Question: "Does live in-app progress pass unit tests, Android tests, debug assembly, and lint?"
Command: rtk proxy python3 .agents/skills/gradle-run/scripts/gradle_run.py run --workflow 4f361b8c88a0f4d557d05da51947a064 --scope targeted --question <above> -- ./gradlew :data:models:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug :app:lintDebug :app:connectedDebugAndroidTest
Answer: exit 0; all tasks pass, including 25 Android tests on API 37. The new six observer unit tests and concurrent-finalizer test pass. git diff --check passes. Existing Gradle protobuf Unsafe warnings remain. Independent review findings addressed; no deferred code findings. Progress/finalization resumes on the next collection when the screen returns; no background observer is started. Full-size model transfers and API 24 were not tested.

Repository ownership amendment: moved catalog/progress combine into DefaultModelRepository and injected DownloadProgressObserver there. Removed the observer dependency and merging logic from ChatPresenter. Repository tests cover progress plus catalog changes and preservation of terminal/canceling states; presenter tests retain lifecycle stop/resume coverage.

Managed workflow 578c63cc1682584811df133b896c5e6f, question "Does repository-owned progress merging preserve model updates and lifecycle cancellation?" — exit 0 for :data:models:testDebugUnitTest, :app:assembleDebug, and the focused ChatPresenterTest / ModelDownloadIntegrationTest Android suite. Existing JVM/protobuf warnings remain.

Previous user amendment: remove refresh() for now. Removed it from the implementation/domain API, presenter polling, application bootstrap and completion receiver registration/handling. Notification clicks and download/cancel/retry remain. Automatic catalog progress, completion/finalization and restart reconciliation are intentionally disabled. Reworked the tests around remaining commands and real staged transfers; obsolete reconciliation tests removed. Failed cancellation now offers a manual Retry instead of relying on the removed polling loop. Preserved the user's recent DefaultModelDownloads formatting and other edits.

Validation of removal: managed workflow 9abf1c623b4ae3252347789007f2d1fc, question "Does refresh removal with manual cancellation retry pass all affected checks?" — exit 0 for model-data/app JVM tests, debug assembly, lint and 24 Android tests on API 37. Manual cleanup Retry regression failed before its UI fix, then passed. Source search finds no refresh calls; git diff --check passes. The completion notes below describe the previous version and are superseded by this amendment.

Completed in the current feature checkout against de4c65b070262f88a3e859a569a4bf5f715d8fb8. No commits, remote writes, or user-data resets.

User amendment: edit existing entity/DAOs and schema 1. No database migration or version bump.

T1: complete — domain snapshot and existing entity/DAO updated; guarded token/state writes preserve catalog columns. Mapping RED → GREEN; six database instrumentation tests pass, including stale-token rejection and reopen persistence.
T2: complete — 14 coordinator tests pass, including enqueue/ID gap, late callbacks, cleanup failures, restored IDs, pending null URIs, large/unknown lengths, invalid payloads, provider cleanup and interrupted promotion.
T3: complete — application startup, manifest completion/notification receiver, app-specific storage and backup exclusions. Three real local HTTP DownloadManager tests pass: byte verification/recreated coordinator, completion without presenter polling, and recreation during an active request without duplicate enqueue.
T4: complete — Circuit event routing, lifecycle-aware progress polling, model-card download/cancel/retry/status UI and error feedback. Presenter polling stop/resume and public-link UI fixtures pass.

Rulings and practical effects:
- Work in the existing feature checkout to keep Android Studio buffers/current changes aligned; no extra worktree or branch.
- Keep schema version 1, regenerate its existing export, and do not create a migration, per user. Existing installations with the old schema require a development data reset/reinstall; none performed.
- Add per-attempt .owner markers inside the backup-excluded models directory. They permit cancellation before Android exposes a destination URI while avoiding trust in restored request IDs. Marker creation/cleanup failure leaves a retryable state.
- Treat duplicate records for one destination as interrupted; never remove one during reconciliation and inadvertently delete their shared file.
- Atomically promote validated transfers to a separate final .ready.litertlm filename. DownloadManager may delete its non-visible managed files after idle retention; final payloads must outlive that record. Same-volume rename avoids a second large copy. A crash between rename and Room commit recovers from the final file.
- Show the system's running notification only, avoiding a completed notification opening a moved staging path. Downloaded status remains visible in the app.
- Correct existing Android test assertions: the current welcome action is Choose AI model (Everyday no longer appears in production source), and the fixed composer has no scroll parent. Preserve visibility and draft behavior assertions.

Independent final review: reviewer found recognizable plain-text/XML HTTP error bodies could become DOWNLOADED. Regression recognizableTextAndXmlErrorsNeverBecomeDownloaded failed with Access denied / DOWNLOADED before the fix; narrow prefix rejection now passes. Missing lifecycle/recreation evidence was added and passes. No deferred code findings.

Final managed verification:
Question: "Are review fixes and lifecycle/recreation coverage green across the integrated feature?"
Wrapper: rtk proxy python3 .agents/skills/gradle-run/scripts/gradle_run.py run --workflow 4cb61648c09e3e059a4b165e8f96a96a --scope targeted --question <above> -- ./gradlew :data:models:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug :app:lintDebug :app:connectedDebugAndroidTest
Result: exit 0, no failed tasks; 33 JVM tests and 26 Android tests, all pass. Debug assembly, lint and git diff --check pass. Tested Android 17/API 37 emulator. Existing JVM class-sharing/Gradle protobuf Unsafe warnings remain; no lint errors.
Workflow finish succeeded and removed only wrapper-owned logs.
API 24, physical-device reboot/network-loss smoke checks and full model-sized transfers were not run. Basic payload validation does not claim model-runtime compatibility or cryptographic integrity.

Platform retention reference: https://developer.android.com/reference/android/app/DownloadManager.Request
