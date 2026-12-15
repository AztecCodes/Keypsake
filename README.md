# Keypsake

[![Pipeline status](https://gitlab.com/AztecCodes/keypsake/badges/master/pipeline.svg)](https://gitlab.com/AztecCodes/keypsake/-/pipelines)
[![Latest release](https://gitlab.com/AztecCodes/keypsake/-/badges/release.svg)](https://gitlab.com/AztecCodes/keypsake/-/releases)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE)

An OpenPGP app for Android: manage keys, encrypt/decrypt text and files, sign and verify, and
exchange public keys via QR code. Interoperable with GnuPG and other OpenPGP software.

Completely Open-Source, Ad-Free and free to download! Feel free to fork the code, however please don't forget to credit me. Also you can buy me a coffee or just donate via Bitcoin or Monero. If you want to donate with another payment method, contact me please. The donation money will mainly be used for further projects and maintaining this one.

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_keys.png" width="160" alt="Key list">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_key_details.png" width="160" alt="Key details">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_text.png" width="160" alt="Decrypted message with valid signature">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_files.png" width="160" alt="File encryption for two recipients">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5_qr_animated.png" width="160" alt="Animated QR code">
</p>

## Download

Download `Keypsake-<version>.apk` from the [latest release](https://gitlab.com/AztecCodes/keypsake/-/releases/permalink/latest)
and install it (Android 8.0 or newer; allow installing from your browser or file manager when
asked). Updates are installed the same way and keep your keys.

**Check that the APK is genuine.** Every release is signed with the same key. Its certificate
SHA-256 fingerprint is:

```
0D:E0:BD:69:0B:20:0E:19:AF:3B:2A:B0:FC:41:B6:32:1C:5D:E6:1D:BF:60:50:CC:7B:98:AC:1F:99:80:41:9D
```

Compare it with an app such as [AppVerifier](https://github.com/soupslurpr/AppVerifier) on the
phone, or on a computer with the Android SDK:

```bash
apksigner verify --print-certs Keypsake-2.4.apk | grep SHA-256
sha256sum -c Keypsake-2.4.apk.sha256
```

If the fingerprint differs, do not install the APK and please [report it](SECURITY.md).

## Features

- **Keys**: generate **Ed25519/Cv25519** keys (the GnuPG default) or RSA 2048/3072/4096; import
  from file, clipboard or QR code (armored or binary, public and private keys); export, share,
  back up and delete keys; change the expiration date or passphrase and revoke a key
  (GnuPG-compatible); optionally unlock a key with the fingerprint instead of the passphrase.
- **Text**: encrypt for one or more recipients (optionally signed), decrypt received messages,
  with signature verification.
- **Files**: encrypt/decrypt files of any size (streamed) for one or more recipients, binary
  `.pgp` or armored `.asc`.
- **Sign**: cleartext signatures for text, detached signatures (`.asc`) for files; verification
  of cleartext, inline-signed and detached signatures.
- **Works with other apps**:
  - *Share* text or any file to the app: it detects whether it is a key (imported), an
    encrypted message or file (decrypted), signed text or a signature (verified), or something
    to encrypt.
  - *Open with* for `.pgp`, `.gpg`, `.asc` and `.sig` files.
  - Select text in any app → *Keypsake* in the selection menu; in editable fields the
    encrypted/decrypted result can replace the selection.
- **QR codes**: share a public key by showing a QR code; large keys are shown as an animated
  sequence that the built-in scanner collects (see below).
- **Languages**: English, Deutsch, Français, Italiano, Español, switchable in Settings (on
  Android 13+ also in the system's per-app language settings).
- Material 3 design with light/dark theme (selectable in Settings), bottom navigation, edge-to-edge.

## Sharing large keys via QR code

No common 2D code can hold an ASCII-armored RSA-4096 key (~3.1 KB): QR is already the
highest-capacity symbology phone cameras read reliably (max. 2953 bytes); Data Matrix (1556),
Aztec (1914) and PDF417 (~1100) hold *less*, and a maximum-size QR (177×177 modules) is hard to
scan. So instead the app

1. exports the key in compact binary form without third-party signatures
   (RSA-4096 ≈ 2.2 KB, Ed25519 ≈ 370 bytes),
2. compresses it when that helps,
3. encodes it as Base45, which uses the dense QR alphanumeric mode,
4. splits it into moderate-density frames (≤ 89×89 modules) shown as an animated sequence.

Ed25519 keys fit into a single static code; an RSA-4096 key needs about 6 frames. The scanner
accepts frames in any order, detects duplicates, checks a CRC32 over the whole key and also
accepts plain armored keys from other apps. Frame format:
`P4A:<index>/<count>:<CRC32>:<Base45 data>` (see `qr/KeyQrCodec.java`).

## Security notes

To report a vulnerability, please see [SECURITY.md](SECURITY.md) (no public issues).

The app has **no network permission**; see the [privacy policy](PRIVACY.md).

- Crypto: [Bouncy Castle](https://www.bouncycastle.org/) 1.87 (lightweight API). Messages are
  encrypted with AES-256 and an integrity check (MDC); messages without integrity protection
  are rejected. Signatures use SHA-512. All self-signatures of imported keys are verified.
- Private keys are stored in app-private storage, encrypted with the passphrase
  (AES-256, iterated+salted SHA-256 S2K), and are excluded from cloud backups.
- Passphrases are never logged or stored and are wiped from memory after use.
- Fingerprint unlock (optional, per key): the passphrase is checked, then stored encrypted
  (AES-256-GCM) with an Android Keystore key that is kept in secure hardware where available,
  can only be used right after a strong biometric check (fingerprint or class 3 face unlock)
  and becomes unusable when biometrics are added to the device; fingerprint unlock is then
  turned off and the passphrase must be typed again. Changing the passphrase or deleting the
  key removes the stored copy. Anyone whose fingerprint is enrolled on the phone can use the
  key, so only turn it on for devices only you can unlock.
- Copied decrypted text is hidden in clipboard previews and removed from the clipboard after
  1 minute (configurable in Settings: 30 s, 1 min, 5 min or never). The timer runs in the app
  process, so if Android kills the app earlier the text stays until Android clears it (after one
  hour on Android 13+). When the app is in the background Android doesn't let it check what's
  in the clipboard, so it then clears the clipboard even if something else was copied meanwhile.
- Decrypted files are first written to a private temp file and only saved to the chosen
  location after the integrity check passed.

## Building

Requirements: JDK 17+ and the Android SDK (platform 37).

```bash
./gradlew assembleDebug        # debug APK
./gradlew assembleRelease      # minified release APK (unsigned)
./gradlew testDebugUnitTest    # unit + Robolectric UI tests
./gradlew lintDebug
```

GitLab CI (`.gitlab-ci.yml`) runs the SAST and secret-detection scans on every push. Run the
build and tests locally with the commands above before you push.

The tests include interoperability checks against GnuPG (`GpgInteropTest`); they are skipped
automatically if `gpg` is not installed.

## Releasing

Release builds are signed with a key that never goes into the repository.

1. Create the release key once and keep it safe (losing it means you can't update the app on
   Google Play under the same signing key unless you use Play App Signing):

   ```bash
   keytool -genkeypair -v -keystore keypsake-release.jks -alias keypsake -keyalg RSA -keysize 4096 -validity 10000
   ```

2. Local signed builds: create `keystore.properties` in the project root (git-ignored):

   ```properties
   storeFile=/absolute/path/to/keypsake-release.jks
   storePassword=...
   keyAlias=keypsake
   keyPassword=...
   ```

   Then `./gradlew assembleRelease` (APK) or `./gradlew bundleRelease` (app bundle for Google
   Play). Without `keystore.properties` the release APK is unsigned, which is what F-Droid
   expects.

3. Releases from GitLab CI: add the CI/CD variables `SIGNING_KEYSTORE_BASE64`
   (`base64 -w0 keypsake-release.jks`), `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and
   `SIGNING_KEY_PASSWORD` under *Settings → CI/CD → Variables* (mark them as masked). Raise
   `versionCode`/`versionName` in `app/build.gradle.kts`, add
   `fastlane/metadata/android/*/changelogs/<versionCode>.txt`, then push a tag matching the
   version, e.g. `git tag v2.3 && git push origin v2.3`. The release pipeline tests, builds and
   signs, publishes a GitLab release with the APK and its SHA-256, and keeps the app bundle as a
   job artifact for uploading to Google Play.

Store texts, screenshots and the icon are in `fastlane/metadata/android/` (the layout used by
F-Droid and by fastlane for Google Play).

## Architecture

MVVM with repositories and manual dependency injection, following Google's
[guide to app architecture](https://developer.android.com/topic/architecture):

```
app/src/main/java/com/aztec/keypsake/
├── PgpApp, MainActivity
├── di/          AppContainer (creates all dependencies once), AppExecutors
├── domain/      pure Java, no Android dependencies, unit-tested
│   ├── model/   KeyInfo, SignatureResult, PgpError (translatable error codes), ...
│   ├── keyring/ KeyLookup (interface the crypto layer needs)
│   ├── donation/ Coin, PaymentRequest (bitcoin:/monero: payment links)
│   └── crypto/  PgpService (facade) → MessageEncryptor, MessageDecryptor,
│                SignatureCreator, SignatureVerifier, KeyGenerator, KeyAnalyzer
├── data/        KeyRepository (keyring files), DocumentRepository (Storage Access
│                Framework), SettingsRepository (language, theme, clipboard),
│                ClipboardRepository (copy with auto-clear), PassphraseVault
│                (passphrases for fingerprint unlock, Keystore protected)
├── qr/          QR transport codec (Base45, multi-frame)
└── ui/          Fragments (views) + ViewModels (state, background work)
    └── common/  shared UI building blocks, ViewModels factory, UiText/ErrorTexts
```

- Fragments only render state and forward user actions; ViewModels get their dependencies via
  the constructor (`ui/common/ViewModels`) and run blocking work on a background thread.
- The domain layer reports errors as `PgpError` codes; the UI maps them to translated strings.
- Every class and method has Javadoc. `javac -Xdoclint` runs on every build and warns about
  malformed Javadoc anywhere and missing comments on public/protected members.

**Example: decrypting a message.** The ViewModel first finds out which secret key is needed,
then the passphrase is requested, either typed or unlocked with the fingerprint (Android
Keystore key that is usable only after biometric authentication):

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant F as TextFragment
    participant VM as TextViewModel
    participant P as PgpService
    participant U as KeyUnlock
    participant V as PassphraseVault
    participant B as BiometricPrompt
    participant D as PassphraseDialogFragment

    User->>F: pastes message, taps Decrypt
    F->>VM: prepareDecrypt(text)
    VM->>P: findDecryptionKey(text) (background)
    P-->>VM: fingerprint of matching secret key
    VM-->>F: passphraseNeeded(KeyInfo)
    F->>U: ask(fragment, REQ_DECRYPT, fingerprint, label)

    alt fingerprint unlock enabled and available
        U->>V: decryptCipher(fingerprint)
        V-->>U: Cipher (Keystore, auth required)
        U->>B: authenticate(CryptoObject(cipher))
        User->>B: touches sensor
        B-->>U: onAuthenticationSucceeded(cipher)
        U->>V: decrypt(fingerprint, cipher)
        V-->>U: passphrase (char[])
    else no vault entry, no biometrics, or user taps "Use passphrase"
        U->>D: show()
        User->>D: types passphrase
        D-->>U: passphrase
    end

    U-->>F: fragment result (REQ_DECRYPT, passphrase)
    F->>VM: decrypt(text, passphrase)
    VM->>P: decryptText(text, passphrase) (background)
    P-->>VM: TextResult (plaintext + signature status)
    VM->>VM: wipe passphrase
    VM-->>F: output
    F-->>User: plaintext and signature check
```

More diagrams (layers, class diagrams, encryption, key unlock states, file decryption, QR key
exchange, share intents) are in [docs/architecture.md](docs/architecture.md).

## Translations

Corrections by native speakers are welcome, see [CONTRIBUTING.md](CONTRIBUTING.md).
Strings live in `app/src/main/res/values*/strings.xml`. To add a language, add a
`values-<lang>/strings.xml` with all strings and the language tag to
`SettingsRepository.LANGUAGES`; lint reports missing translations.

## Upgrading from version 1.x

Version 1.x stored keys with the proprietary DidiSoft library, which has been removed. Keys from
version 1.x are **not migrated** automatically.

## Donate

Keypsake is free and has no ads or tracking. If it is useful to you, you can support its
development:

**Bitcoin**

```
bc1qurc5c3a6f4z4qx022dt973kanvlsuhm0tdnl6g
```

**Monero**

```
899oJQvhcugNFogWdBfTbfP8ZRXsiAMQACwbxc4E4drfXVemGU95SazJEyKumEJVfiMr42m2hfFbHEAdUaRQpi5D9UsFk5U
```

In the app: menu › *Donate* (or *Settings › Donate*). Choose the currency and an amount, and
your wallet app opens with the payment filled in; you confirm it there. Keypsake itself has no
internet access and sends nothing. The Google Play version has no donate screen, because Google
Play only allows donations outside its billing system for tax-exempt organizations.

## License

Keypsake © 2020–2026 AztecCodes

This program is free software: you can redistribute it and/or modify it under the terms of the
[GNU General Public License](LICENSE) as published by the Free Software Foundation, either
version 3 of the License, or (at your option) any later version. It is distributed in the hope
that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.

Modified versions must keep the copyright and license notice shown in *Settings › About*
(GPL-3.0 section 5(d)) and state that they were changed.

Third-party libraries keep their own licenses: Bouncy Castle (MIT), ZXing, AndroidX and
Material Components (Apache 2.0).
