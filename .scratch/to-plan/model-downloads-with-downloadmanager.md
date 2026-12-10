<!-- to-plan:conversation-plan:v1 id=52c27011-792c-428a-8647-aeab7a278db8 -->

# Model downloads with DownloadManager

**Status:** Implemented with the user's no-migration amendment. The implementation ledger in `download-implementation-progress.md` records the final design, corrections and validation; it supersedes the original migration and file-retention steps below.
**Planned against:** `feat/local-model-sheet` at `de4c65b070262f88a3e859a569a4bf5f715d8fb8`
**Local state:** Clean before planning.
**Repository:** /Users/younesslagmah/AndroidStudioProjects/GrainAI

## Source contract and planning defaults

The user requested a plan for model downloads using Android DownloadManager and confirmed that all catalog links are public.

Deliver downloads from the existing model sheet, durable download status and progress, cancel, retry, completion validation, and recovery after activity/process recreation. All catalog models can start a download regardless of the existing requiresAuthentication metadata. No credentials or authentication workflow.

Proposed defaults: permit unmetered networks only, disallow roaming, use DownloadManager's system notifications, and allow different models to download concurrently while enforcing one active attempt per model. Explain waiting for unmetered connectivity in the UI. These are planning choices, not user-confirmed preferences.

Success means that a public model starts from its card, reaches a readable downloaded file, and retains correct state after restart. Repeated taps do not enqueue duplicates; cancel/retry and late completion cannot resurrect an old attempt. Failed transfers expose a retryable error. Unknown total length renders indeterminate progress.

Out of scope: model selection, loading/inference, chat generation, manual pause/resume, authentication, download settings, completed-model deletion, cryptographic integrity guarantees, and a custom HTTP transfer engine.

## Approach

Use a singleton data-layer coordinator with a small injectable DownloadManager adapter. Room owns durable app state; DownloadManager owns the actual transfer and its connectivity retries. The Circuit presenter observes Room and sends commands to the coordinator. Compose renders state and invokes callbacks.

A custom HTTP implementation would require transfer scheduling and notification machinery that DownloadManager already supplies. A WorkManager worker wrapping the entire transfer adds a second transfer lifecycle without a requirement; do not introduce it.

## Guardrails

- Keep Android request IDs, cursors, URIs, and status integers out of the domain/UI contract.
- Use app-specific external files, not the public Downloads directory or cache. Do not request broad storage permissions.
- Add INTERNET in the app manifest. Do not introduce a foreground transfer service.
- All Binder queries, cursor processing, database work, and file checks run off the main thread.
- Only a successful DownloadManager query plus file checks can publish DOWNLOADED/localPath. A broadcast is a reconciliation trigger, never proof of success.
- Use Long for request IDs and byte counts, including totals above 2 GiB.
- Do not trust catalog sizeBytes as an exact expected file length: it is display metadata, with no published digest.
- Continue routine implementation/fixture repairs within the same behavior and architecture; renew affected evidence. A factual plan mismatch allows one diagnosis and at most two repair cycles; preserve work and stop for material contract changes.
- Do not edit generated KSP files; generated build output currently contains stale downloader classes absent from production source.

## Planning decisions

- Keep the existing catalog observation API, ModelRepository.getModels(). Extend the domain AiModel with a download snapshot using backward-compatible defaults, so existing previews and fixtures remain easy to construct.
- Introduce domain ModelDownloads with suspend functions download(modelId: String): Unit, cancel(modelId: String): Unit, retry(modelId: String): Unit, and refresh(): Unit. Commands persist their result before returning. Retry creates a fresh attempt; it is not manual resume.
- Keep a data-only suspend reconcile(requestId: Long? = null): Unit operation for startup and receiver handling. Domain refresh() delegates to full reconciliation. Application startup, receiver handling, and presenter polling are explicit launch sites; managers do not launch from constructors.
- Reuse the existing local states NOT_DOWNLOADED, QUEUED, DOWNLOADING, PAUSED, DOWNLOADED, FAILED. Add CANCELING for durable cancellation cleanup. PAUSED means waiting/retrying under Android's control.
- Proposed network policy uses setAllowedOverMetered(false) and setAllowedOverRoaming(false); label it as waiting for an unmetered network rather than promising Wi-Fi specifically.
- Existing requiresAuthentication=true values must not disable downloads. Remove the misleading authentication warning from the details dialog for this public-download flow; retain the metadata field until a separate catalog cleanup is requested.
- Validate transfer completion with a readable, nonempty regular file at the expected owned destination; match DownloadManager's known positive total when available. Reject known HTML/text error content. This establishes transfer completion, not model compatibility or cryptographic authenticity.
- Use per-attempt destinations derived from a safe model-ID hash and a random attempt token. Never construct directories directly from model IDs or server filenames.
- Keep the successful file at its original destination; removing a DownloadManager record can delete its file. Do not remove successful records as housekeeping.
- Exclude the model payload directory from cloud backup/device transfer. Restored database state is reconciled against destination, source URL, attempt token and actual files before trusting a manager ID.

## Implementation context

Existing owners, relative to the repository root:

- `domain/src/main/kotlin/dev/nesyou/scopai/domain/aimodels/model/AiModel.kt`: immutable catalog model, currently no download fields.
- `domain/src/main/kotlin/dev/nesyou/scopai/domain/aimodels/repository/ModelRepository.kt`: observed local catalog.
- `data/models/src/main/kotlin/dev/nesyou/scopai/data/models/local/entities/AiModelEntity.kt`: existing downloadState, downloadedBytes, localPath.
- `data/models/src/main/kotlin/dev/nesyou/scopai/data/models/local/entities/DownloadState.kt`: six existing download states.
- `data/models/src/main/kotlin/dev/nesyou/scopai/data/models/local/daos/AiModelDao.kt`: get/getAll/upsert/delete; currently no guarded download updates.
- `data/models/src/main/kotlin/dev/nesyou/scopai/data/models/mapper/AiModelEntityMapper.kt`: entity-to-domain projection.
- `data/models/src/main/kotlin/dev/nesyou/scopai/data/models/repository/DefaultModelRepository.kt`: Room Flow mapped to domain on AppDispatchers.io.
- `data/models/src/main/kotlin/dev/nesyou/scopai/data/models/di/DataModelsComponent.kt`: kotlin-inject bindings.
- `app/src/main/kotlin/dev/nesyou/scopai/database/ScopAiDatabase.kt`: version 1 database.
- `app/src/main/kotlin/dev/nesyou/scopai/database/ScopAiDatabaseBuilder.kt`: currently allows destructive fallback; add a real 1-to-2 migration.
- `app/src/main/kotlin/dev/nesyou/scopai/ScopAiApplication.kt` and `di/AndroidApplicationComponent.kt`: explicit application startup and singleton dependency graph.
- `ui/chat/src/main/kotlin/dev/nesyou/scopai/ui/chat/ChatPresenter.kt`: lifecycle-aware catalog collection.
- `ui/chat/src/main/kotlin/dev/nesyou/scopai/ui/chat/ChatState.kt`: existing eventSink and empty ChatEvent.
- `ui/chat/src/main/kotlin/dev/nesyou/scopai/ui/chat/ChatUi.kt`, `components/AiModelsBottomSheet.kt`, `components/AiModelCard.kt`: sheet wiring and currently disabled download button.
- Existing validation seams: DefaultModelRepositoryTest, ScopAiDatabaseTest, ChatPresenterTest, ChatUiTest, and app DI ModelRepositoryTest.

## Validation commands

Working directory for every command: the repository root above. Every Gradle invocation uses the managed workflow, never raw Gradle.

Create once:
`rtk proxy python3 .agents/skills/gradle-run/scripts/gradle_run.py create`

For each task below, substitute the returned workflow ID into this exact invocation shape:
`rtk proxy python3 .agents/skills/gradle-run/scripts/gradle_run.py run --workflow <id> --scope targeted --question "<task-specific question below>" -- ./gradlew <tasks below>`

After consuming the final bounded result:
`rtk proxy python3 .agents/skills/gradle-run/scripts/gradle_run.py finish --workflow <id>`

Inspect test results, not only exit status. Never read complete Gradle logs. Instrumentation requires a connected API 24+ device/emulator; include API 24 and the current target API in the final manual matrix.

## Implementation slices

**Task graph:** T1 → T2 → T3 → T4; acyclic and intentionally sequential. T2 consumes T1's persisted ownership fields; T3 proves the Android boundary; T4 consumes the integrated state and command behavior. DAO/entity/mapper edits belong to T1; coordinator edits to T2; app lifecycle/receiver wiring to T3; presenter and Compose edits to T4. Serialize shared DI and test-fixture edits. No independent worker preparation or separate PRs are required.

### T1 — Persist and expose download attempts

**Task ID:** T1
**Depends on:** none
**Files:** Domain AiModel plus new `domain/.../aimodels/model/ModelDownload.kt` and `repository/ModelDownloads.kt`; existing entity, local DownloadState, DAO, mapper and repository tests; app database, database builder, new migration file, exported schema and ScopAiDatabaseTest.

- [ ] Define a platform-free download snapshot: state, bytes downloaded, nullable total bytes, nullable local path, and nullable semantic failure reason. Preserve defaults for existing AiModel constructors.
- [ ] Add nullable manager request ID, attempt token/destination identity, nullable actual total length, and nullable failure reason to persistence; keep the existing byte/path/state fields. A persisted attempt distinguishes initial enqueue from a known manager request.
- [ ] Add DAO queries to read active attempts and update only matching model ID + attempt token + expected state. Update only download columns; do not upsert a stale catalog row during progress updates.
- [ ] Implement version 1 → 2 migration preserving catalog and existing download values; register it in createScopAiDatabase and export schema 2. Do not rely on destructive migration for this upgrade.
- [ ] Map the new snapshot into getModels() emissions.

**Tests:** Extend DefaultModelRepositoryTest for all states, optional totals, errors and 4,000,000,000-byte counts. Extend ScopAiDatabaseTest with an actual schema-1 fixture upgraded through the production builder, preserved catalog values, correct defaults, guarded update accepting current token and rejecting obsolete token, and reopen persistence.

**Validate:** Managed run question: "Do download snapshots map and the database preserve version-1 data?" Tasks: `:data:models:testDebugUnitTest :app:assembleDebug`; then connected instrumentation filtered to `dev.nesyou.scopai.database.ScopAiDatabaseTest`.
**Complete when:** Domain consumers observe persisted progress; migration and stale-update rejection pass. T2 is gated on this evidence.

### T2 — Implement DownloadManager coordination and recovery

**Task ID:** T2
**Depends on:** T1
**Files:** New `data/models/.../downloads/DownloadManagerClient.kt`, `AndroidDownloadManagerClient.kt`, `DefaultModelDownloads.kt`, and `ModelDownloadFiles.kt`; new JVM fake-adapter coordinator tests; DataModelsComponent bindings.

- [ ] Put enqueue/query/remove and cursor translation behind an injectable adapter. Query only app-owned rows, close cursors, and normalize pending/running/paused/success/failed with reason and Long byte counts.
- [ ] Serialize state-changing commands and reconciliation under one singleton coordinator lock. Persist a new attempt before enqueue; save the returned ID immediately. Use narrow non-cancellable sections only for short ownership handoffs, never for waiting on a network transfer.
- [ ] Recover the crash gap between enqueue and ID persistence by locating an app-owned request with the exact persisted attempt destination and source URL. Adopt exactly one match; resolve duplicates only for the same owned attempt. A pending attempt with no matching row becomes a retryable interrupted-start failure.
- [ ] Prevent duplicate starts while queued/running/paused/canceling or already downloaded. On enqueue rejection, persist an actionable failure.
- [ ] Reconcile manager status into Room. Never overwrite a newer attempt; ignore late events from canceled or retried IDs. Null/failed queries must not manufacture success.
- [ ] Cancel by first persisting CANCELING, then removing only that attempt's manager request and partial owned file, then clearing its state. Recovery must finish interrupted cancellation before accepting a new attempt.
- [ ] Retry only after prior-attempt cleanup is complete, using a new token/path. Surface cleanup failures without starting another transfer.
- [ ] For missing manager rows, inconsistent restored IDs, missing/unreadable files, HTTP/storage failures, and invalid completed files, persist an actionable state. A previously verified completed file can remain downloaded when its manager row is gone if its owned file is still valid.
- [ ] Implement refresh() as a single off-main-thread reconciliation pass. Serialize overlapping calls under the coordinator lock. The presenter owns polling and stops when its lifecycle is inactive or there are no active transfers. DownloadManager continues independently.

**Tests:** Fake manager + fake filesystem + Room seam cover double start, concurrent model requests, unknown/-1 totals, all platform statuses, disk-full/HTTP failure, empty/HTML result, successful known length, failed enqueue, process restart, enqueue/ID crash gap, interrupted cancellation, failed cleanup, stale completion/progress after retry, and restored-ID mismatch. Assert cancellation never deletes a successful file or a different attempt.

**Validate:** Managed run question: "Does the download coordinator preserve attempt ownership through failures and recovery?" Tasks: `:data:models:testDebugUnitTest :app:assembleDebug`.
**Complete when:** Commands and recovery pass their failure fixtures without live network access. T3 consumes this boundary evidence.

### T3 — Wire Android lifecycle and prove a real transfer

**Task ID:** T3
**Depends on:** T2
**Files:** Application and application component; `app/src/main/AndroidManifest.xml`; new completion/notification receiver and Android download integration test; backup rule resources referenced by the manifest; debug-only loopback test configuration if required.

- [ ] Bind one DownloadManager client/coordinator with application context and expose domain ModelDownloads through kotlin-inject.
- [ ] Add INTERNET, completion and notification-click handling. Configure external delivery for the system DownloadProvider; receiver must accept only known actions/owned IDs and re-query status instead of accepting status/path extras.
- [ ] Use goAsync with a bounded receiver-owned coroutine and always finish its pending result; reconcile the specific attempt off the main thread. On timeout, leave durable recovery state for the next startup.
- [ ] Launch one asynchronous reconcile from an explicit Application.onCreate bootstrap; never block startup. Do not add a boot receiver solely to resume a transfer that Android already owns.
- [ ] Exclude the payload directory from cloud backup and device transfer using both backup formats already referenced by the app manifest.
- [ ] Add a small deterministic local HTTP fixture for instrumentation (debug-only loopback cleartext permission if needed); exercise the real Android DownloadManager and verify bytes at the owned destination. No production cleartext policy changes or multi-gigabyte model downloads in CI.
- [ ] Test completion received while UI is absent, process/startup recovery, missing payload reconciliation, and attempts restored with IDs belonging to an unrelated request. Verify unmetered waiting policy and system-notification routing.

**Validate:** Managed run question: "Does real DownloadManager integration persist a valid file and recover safely?" Tasks: `:app:connectedDebugAndroidTest` filtered to the new `dev.nesyou.scopai.downloads.ModelDownloadIntegrationTest` and existing `dev.nesyou.scopai.di.ModelRepositoryTest`; expect a real successful small transfer with matching bytes and singleton DI.
**Complete when:** The real platform boundary, manifest delivery, and restore/recovery behavior are demonstrated. If the selected device/API cannot support the fixture, hold T4 and repair the fixture or revise the plan.

### T4 — Enable model download controls in Circuit and Compose

**Task ID:** T4
**Depends on:** T3
**Files:** ChatState, ChatPresenter, ChatUi, AiModelsBottomSheet, AiModelCard, shared `ui/resources/src/main/res/values/strings.xml`; existing ChatPresenterTest/ChatUiTest and new state-driven card UI tests.

- [ ] Add DownloadModel, CancelDownload, and RetryDownload ChatEvents carrying only model ID. Inject ModelDownloads into the presenter; execute commands from its remembered UI coroutine scope. Transfer lifetime remains system-owned after enqueue.
- [ ] Collect Room-backed models as today. From a lifecycle-aware presenter effect, call refresh() once on entry and roughly every second while active attempts exist; observe Room to restart polling when a command creates an attempt. Cancel this loop when inactive. Do not launch transfers during composition.
- [ ] Pass immutable state and event callbacks through ChatUi → sheet → ModelCard. Keep expansion/dialog state local and preserve the existing sample-state previews.
- [ ] Render Download for initial state; progress and Cancel while active; a waiting explanation for PAUSED; disabled cleanup feedback for CANCELING; a reason and Retry for failure; and Downloaded after validation. Do not add Use model until selection/inference exists.
- [ ] Show determinate progress only for a positive known total; clamp display progress and use Long-safe arithmetic. Expose model-specific accessibility descriptions and localized labels.
- [ ] Enable all public links even when requiresAuthentication metadata is true. Remove the details dialog's misleading authentication message.
- [ ] Update the existing UI test that requires disabled download buttons; retain its catalog/details/live-update coverage and unrelated composer/activity-recreation checks.

**Tests:** Presenter fake commands verify model-ID routing, one user action per event, state updates, and collector cancellation/restart without canceling Android's transfer. Plain card tests exercise each state, indeterminate progress, a >2-GiB total, enabled public model with requiresAuthentication=true, error and cancel labels/callbacks. App tests cover sheet dismissal/reopen and activity recreation during progress without a second enqueue.

**Validate:** Managed run question: "Do Circuit and the model sheet expose correct download actions and durable progress?" Tasks: `:app:connectedDebugAndroidTest` filtered to ChatPresenterTest, ChatUiTest, and the new card test class; then `:app:assembleDebug :app:lintDebug`.
**Complete when:** Public models can be downloaded from the sheet and every visible state/event is covered without enabling inference.

## Acceptance coverage

| Outcome | Task | Verification |
| --- | --- | --- |
| Public links download without authentication gating | T3, T4 | Real small transfer; true-metadata UI fixture |
| One active request per model | T2, T4 | Double-start/concurrent command tests; recreation test |
| Correct progress, waiting and unknown totals | T1, T2, T4 | Long mapper fixtures, status mapping and card tests |
| Cancel/retry cannot resurrect a stale attempt | T1, T2 | Guarded-update, cleanup-failure and stale-event tests |
| Process death and reboot do not require UI to own transfer | T2, T3 | Crash-gap/startup fixtures plus manual reboot smoke |
| Only validated owned payloads become downloaded | T2, T3 | Invalid/missing files, restore mismatch and real-byte comparison |
| Schema upgrade preserves catalog | T1 | Schema-1 migration through production builder |
| Existing chat/catalog behavior remains intact | T4 | Existing app instrumentation, JVM tests, lint and debug assembly |

## Final validation

At the integrated candidate, reuse unchanged passing slice evidence and run missing affected checks through the managed workflow: `:data:models:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` and `:app:connectedDebugAndroidTest` on a connected emulator. Inspect the test counts and reports; filtered runs do not substitute for the final affected suite.

Manual device matrix (API 24 and current target): start one real public catalog URL; background and reopen; interrupt/reconnect network; cancel/retry; kill the app process without force-stop and reopen; reboot during transfer and reopen. Expect one active attempt, eventual correct status, no partial file published, and readable downloaded bytes. Distinguish force-stop from ordinary process death: recovery after force-stop occurs when Android permits the app to run again.

No runtime loading or exact catalog-size/hash claim is part of completion.

## Review focus

- Enqueue/ID persistence and cancel/remove crash gaps.
- Stale request callbacks and database restores pointing at unrelated manager IDs.
- Byte counts above Int range and unknown content length.
- Receiver delivery on old and current Android versions.
- Backup exclusion and file ownership before cleanup.

## Planning validation evidence

Repository production paths and existing tests were inspected against the recorded clean commit. No product code has been changed. Managed workflow fafd016d9cf166bf294b11b338a5c78a asked: "Does the current baseline build and pass model-data and app JVM tests?" The bounded result returned exit_status=0, no failed tasks, for :data:models:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug (9.372 seconds). One JVM class-sharing warning was reported. Android instrumentation, lint and real-device transfer validation have not been run for this plan and remain implementation checks.

API references: [DownloadManager](https://developer.android.com/reference/android/app/DownloadManager) and [Request](https://developer.android.com/reference/android/app/DownloadManager.Request), checked during planning. They document background transfers/retries across reboots, app-specific destinations, unknown totals, metered-network constraints and removal deleting partial or completed files.
