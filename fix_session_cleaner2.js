const fs = require('fs');
const file = 'android/app/src/main/java/com/example/clamhustel/core/session/SessionCleaner.kt';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  'studyReminderScheduler.cancelAll()',
  'studyReminderScheduler.cancelAllSessions()'
);

fs.writeFileSync(file, code);

const file2 = 'android/app/src/main/java/com/example/clamhustel/feature/study/notifications/StudyReminderScheduler.kt';
let code2 = fs.readFileSync(file2, 'utf8');

code2 = code2.replace(
  'fun cancelForSession(session: StudySessionEntity) {',
  'fun cancelAllSessions() {\n        // Just cancel all work by tag prefix\n        runCatching { WorkManager.getInstance(context).cancelAllWorkByTag("study_reminder_work") }\n        // The more robust approach would be to fetch all sessions from DB and cancel each, but simple WM clear is ok for logout.\n    }\n\n    fun cancelForSession(session: StudySessionEntity) {'
);

fs.writeFileSync(file2, code2);
