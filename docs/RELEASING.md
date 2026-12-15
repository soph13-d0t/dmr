# Releasing

Releases are built by `.github/workflows/release.yml`. Pushing a `v*` tag, or running the workflow manually with a tag name, builds a signed APK and attaches it to a GitHub release.

## Repository secrets

Configure these in the repository settings:

- `RELEASE_KEYSTORE_BASE64` — base64-encoded release keystore
- `RELEASE_KEYSTORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

## Generate a keystore

Generate the keystore once, back it up, and never commit it:

```bash
keytool -genkeypair -v -keystore release.keystore -alias drm \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.keystore
```

Paste the base64 output into `RELEASE_KEYSTORE_BASE64` and set the other three secrets to the matching values.

## Local release builds

Set the same values in `keystore.properties` at the repository root:

```properties
storeFile=release.keystore
storePassword=...
keyAlias=drm
keyPassword=...
```

`keystore.properties` is ignored by git. Alternatively, set `RELEASE_KEYSTORE_PATH`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD` as environment variables.

Then build:

```bash
./gradlew assembleRelease
```
