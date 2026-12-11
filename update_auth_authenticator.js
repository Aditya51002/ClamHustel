const fs = require('fs');
const file = 'android/app/src/main/java/com/example/clamhustel/core/network/AuthAuthenticator.kt';
let code = fs.readFileSync(file, 'utf8');

const authResponseReplacement = `
@kotlinx.serialization.Serializable
data class RefreshResponseDto(
    val accessToken: String,
    val refreshToken: String
)
`;

code = code.replace(
  'import javax.inject.Singleton',
  'import javax.inject.Singleton\n' + authResponseReplacement
);

code = code.replace(
  'val body = json.decodeFromString<AuthResponse>(bodyStr)',
  'val body = json.decodeFromString<RefreshResponseDto>(bodyStr)'
);

code = code.replace(
  'tokenManager.saveTokens(body.accessToken, body.refreshToken, body.user._id)',
  'tokenManager.saveTokens(body.accessToken, body.refreshToken, tokenManager.getUserId())'
);

fs.writeFileSync(file, code);
