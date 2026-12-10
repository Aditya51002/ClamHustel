const fs = require('fs');
const file = 'android/app/src/main/java/com/example/clamhustel/core/network/TokenManager.kt';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  `    private val sharedPreferences = EncryptedSharedPreferences.create(
        context,
        "auth_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )`,
  `    private val sharedPreferences = try {
        EncryptedSharedPreferences.create(
            context,
            "auth_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (e: Exception) {
        // Recover from unreadable encrypted prefs by forcing login
        context.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val file = java.io.File(context.filesDir.parent + "/shared_prefs/auth_prefs.xml")
        if (file.exists()) file.delete()
        EncryptedSharedPreferences.create(
            context,
            "auth_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }`
);

fs.writeFileSync(file, code);
