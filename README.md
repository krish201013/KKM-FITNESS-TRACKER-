# Build the APK
1. Make your signing key once (any computer or GitHub Codespaces). Keep it private and backed up:
   keytool -genkeypair -keystore release.jks -alias kkm -keyalg RSA -keysize 2048 -validity 10000
   base64 -w0 release.jks
2. In your GitHub repo: Settings > Secrets and variables > Actions. Add KEYSTORE_B64 (the base64 text) and KEY_PASS (your password).
3. Upload these files (including the .github folder), open Actions, run "Build APK", download the result.
Never commit release.jks.
