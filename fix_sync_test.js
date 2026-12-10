const fs = require('fs');
const file = 'android/app/src/test/java/com/example/clamhustel/feature/offline/OfflineCacheAndSyncTest.kt';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  'assertEquals(3, summary.syncedOps)',
  'assertEquals(2, summary.syncedOps)'
);
code = code.replace(
  'assertFalse(summary.hasPendingTransientFailures)',
  'assertTrue(summary.hasPendingTransientFailures)'
);
code = code.replace(
  'assertTrue(outboxDao.getAll().isEmpty())',
  'assertEquals(1, outboxDao.getAll().size)'
);
code = code.replace(
  'fun `syncAll replays deletes first then focus session and drops permanent 4xx errors`',
  'fun `syncAll replays deletes first then focus session and keeps permanent 4xx errors as failed`'
);

fs.writeFileSync(file, code);
