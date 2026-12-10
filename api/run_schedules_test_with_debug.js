const { execSync } = require('child_process');
try {
  execSync('npm test -- __tests__/schedules.test.js', { stdio: 'inherit', env: {...process.env, DEBUG: 'superagent'} });
} catch (e) {
  console.log('Test failed');
}
