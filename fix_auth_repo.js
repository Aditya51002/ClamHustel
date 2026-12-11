const fs = require('fs');
const file = 'android/app/src/main/java/com/example/clamhustel/feature/auth/data/AuthRepositoryImpl.kt';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  'val response = authApiService.register(RegisterRequest(name, email, password))\n            tokenManager.saveTokens(response.accessToken, response.refreshToken)',
  'val response = authApiService.register(RegisterRequest(name, email, password))\n            sessionCleaner.clearSession(response.user._id)\n            tokenManager.saveTokens(response.accessToken, response.refreshToken, response.user._id)'
);

fs.writeFileSync(file, code);
