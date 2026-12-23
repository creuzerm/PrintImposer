# Print Imposer — Agent & Contributor Rules

Rules for anyone changing this repository, people and AI agents alike. Product requirements are in [PRD.md](PRD.md), the backlog in [TODO.md](TODO.md), and build steps in [docs/DEVELOPER_SETUP.md](docs/DEVELOPER_SETUP.md).

## Product invariants
- Package `com.creuzerm.printimposer`; debug builds add `.debug` so they install beside releases.
- Fully offline: never add the `INTERNET` permission or any analytics, telemetry or network library.
- Keep the imposition math (`imposition/`, `PlacementTransformMath`) pure Kotlin and covered by JVM unit tests in `app/src/test/`. PDF output imports each source page once as a form XObject so vectors stay sharp.

## Files from other apps are untrusted
- `MainActivity` and `ShareReceiverActivity` are exported, so any app can start them with any URI or extra.
- Check every URI from Open with or Share with `IncomingFilePolicy.isAllowedExternalUri` (only `content://` from other apps' providers; no `file://`, no own `FileProvider`). Do not add `file` back to the manifest's intent filters.
- `MainActivity` opens staged paths only through `IncomingFilePolicy.filterStagedPaths` (files inside `cacheDir/shared`).
- Build cache file names from a random UUID plus `IncomingFilePolicy.safeExtension`, never from a provider's display name.
- Covered by `IncomingFilePolicyTest`; add a test there for any new entry point.

## Workflows & releases
- Workflows default to `permissions: contents: read`, grant write scopes per job, and check out with `persist-credentials: false`.
- Pass `${{ }}` values into `run:` scripts through `env:`, never inline; give signing secrets only to the step that builds.
- Never commit keystores, passwords or `local.properties`. Releases must fail without the signing secrets so every APK updates in place.
- Never reuse or lower a version; keep minor and patch at 99 or below.

## Verification
- Run `testDebugUnitTest lintDebug assembleDebug` before pushing. If the Android SDK is unavailable, say so and rely on CI rather than claiming a local pass.
- Say plainly what was not tried on a real device.
