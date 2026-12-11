const fs = require('fs');
const file = 'android/app/src/main/java/com/example/clamhustel/core/database/DatabaseModule.kt';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  'db.execSQL("UPDATE `$table` SET `userId` = \'$userId\'")',
  'db.execSQL("UPDATE `$table` SET `userId` = ?", arrayOf(userId))'
);

fs.writeFileSync(file, code);
