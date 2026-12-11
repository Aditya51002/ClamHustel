const fs = require('fs');
const file = 'android/app/src/main/java/com/example/clamhustel/feature/study/data/StudyRepository.kt';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  '        if (anyPullFailed) {\n            throw RuntimeException("One or more pull operations failed")\n        }\n    }\n    }',
  '        if (anyPullFailed) {\n            throw RuntimeException("One or more pull operations failed")\n        }\n    }'
);

fs.writeFileSync(file, code);
