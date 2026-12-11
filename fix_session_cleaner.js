const fs = require('fs');
const file = 'android/app/src/main/java/com/example/clamhustel/core/session/SessionCleaner.kt';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  'import javax.inject.Singleton',
  'import com.example.clamhustel.feature.focus.data.ActiveFocusSessionStore\nimport com.example.clamhustel.feature.study.notifications.StudyReminderScheduler\nimport javax.inject.Singleton'
);

code = code.replace(
  'private val userPreferencesManager: UserPreferencesManager',
  'private val userPreferencesManager: UserPreferencesManager,\n    private val activeFocusSessionStore: ActiveFocusSessionStore,\n    private val studyReminderScheduler: StudyReminderScheduler'
);

code = code.replace(
  'WorkManager.getInstance(context).cancelAllWork()',
  'val wm = WorkManager.getInstance(context)\n            wm.cancelUniqueWork("offline_sync_work")\n            studyReminderScheduler.cancelAll()'
);

code = code.replace(
  'userPreferencesManager.clearFocusState()',
  'activeFocusSessionStore.clear()'
);

fs.writeFileSync(file, code);
