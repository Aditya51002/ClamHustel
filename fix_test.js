const fs = require('fs');
const file = 'api/__tests__/schedules.test.js';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
    'if (regenRes.statusCode !== 201) require(\'fs\').writeFileSync(\'regenRes.json\', JSON.stringify(regenRes.body)); expect(regenRes.statusCode).toBe(201);',
    'expect(regenRes.statusCode).toBe(201);'
);

code = code.replace(
    'if (overlapRes.statusCode !== 409) require(\'fs\').writeFileSync(\'overlapRes.json\', JSON.stringify(overlapRes.body)); expect(overlapRes.statusCode).toBe(409);',
    'expect(overlapRes.statusCode).toBe(409);'
);

fs.writeFileSync(file, code);
