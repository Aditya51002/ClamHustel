const fs = require('fs');
const file = 'android/app/src/main/java/com/example/clamhustel/core/offline/OfflineSyncCoordinator.kt';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  'val res = executeOutboxOp(op)\n                if (res.completed) {',
  'if (op.retryCount >= 10) {\n                    logWarn("Outbox op ${op.opType} exceeded retry cap, marked as failed permanent.")\n                    continue\n                }\n                val res = executeOutboxOp(op)\n                if (res.completed) {'
);

code = code.replace(
  'val res = executeOutboxOp(op)\n                if (res.completed) {', // this will now match the second loop
  'if (op.retryCount >= 10) {\n                    logWarn("Outbox op ${op.opType} exceeded retry cap, marked as failed permanent.")\n                    continue\n                }\n                val res = executeOutboxOp(op)\n                if (res.completed) {'
);

fs.writeFileSync(file, code);
