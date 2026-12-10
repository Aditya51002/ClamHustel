const fs = require('fs');
const file = 'android/app/src/main/java/com/example/clamhustel/feature/auth/data/AuthRepositoryImpl.kt';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  'import javax.inject.Singleton',
  'import com.example.clamhustel.core.session.SessionCleaner\nimport javax.inject.Singleton'
);

code = code.replace(
  'private val tokenManager: TokenManager',
  'private val tokenManager: TokenManager,\n    private val sessionCleaner: SessionCleaner'
);

code = code.replace(
  'tokenManager.saveTokens(response.accessToken, response.refreshToken)',
  'sessionCleaner.clearSession(response.user._id)\n            tokenManager.saveTokens(response.accessToken, response.refreshToken, response.user._id)'
);

code = code.replace(
  'tokenManager.clearTokens()',
  'sessionCleaner.clearSession()\n        tokenManager.clearTokens()'
);

fs.writeFileSync(file, code);
