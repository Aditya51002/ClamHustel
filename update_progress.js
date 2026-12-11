const fs = require('fs');
const file = 'PROGRESS.md';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  'Waiting for `continue` before proceeding to Phase 2.',
  `### 1.8 Code Review Fixes
- **AuthAuthenticator decoding**: \`AuthAuthenticator\` now explicitly decodes a \`RefreshResponseDto\` which only expects \`accessToken\` and \`refreshToken\`, and reuses \`tokenManager.getUserId()\` rather than trying to read \`user._id\` off the \`/auth/refresh\` endpoint. Also added \`AuthAuthenticatorTest\` testing the 10 simultaneous 401s concurrency block lock behavior.
- **SessionCleaner scope**: \`AuthRepositoryImpl.register()\` now calls \`sessionCleaner.clearSession()\` matching the \`login()\` behavior. \`SessionCleaner\` now calls \`wm.cancelUniqueWork("offline_sync_work")\` and \`studyReminderScheduler.cancelAllSessions()\` instead of completely dropping all WorkManager tasks across the application.
- **Outbox Retries & Database**: \`OfflineSyncCoordinator\` now checks \`if (op.retryCount >= 10)\` and permanently skips failed items to prevent infinite retry loops.
- **API Fixes & Tooling**: Deleted overlapping dummy \`api/overlapRes.json\` resources. Configured \`.github/workflows/ci.yml\` to run CI pipelines directly mimicking the local testing routines (\`npm test\` / \`gradlew testDebugUnitTest\`).

Waiting for \`continue\` before proceeding to Phase 2.`
);

fs.writeFileSync(file, code);
