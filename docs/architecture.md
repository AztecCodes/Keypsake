# Architecture

This document describes how Keypsake is structured and how the main flows work. The diagrams
are written in [Mermaid](https://mermaid.js.org/) and render directly on GitHub. They show the
important classes and calls, not every method.

- [Layers and packages](#layers-and-packages)
- [Class diagram: crypto core and data](#class-diagram-crypto-core-and-data)
- [Class diagram: UI (MVVM)](#class-diagram-ui-mvvm)
- [Sequence: encrypt and sign text](#sequence-encrypt-and-sign-text)
- [Sequence: decrypt text with passphrase or fingerprint](#sequence-decrypt-text-with-passphrase-or-fingerprint)
- [State: unlocking a secret key](#state-unlocking-a-secret-key)
- [Activity: decrypting a file](#activity-decrypting-a-file)
- [Sequence: key exchange via animated QR codes](#sequence-key-exchange-via-animated-qr-codes)
- [Sequence: content shared from other apps](#sequence-content-shared-from-other-apps)

## Layers and packages

The app follows Google's [guide to app architecture](https://developer.android.com/topic/architecture):
UI (fragments + ViewModels), a data layer (repositories) and a domain layer with the OpenPGP
logic. Dependencies point inwards only. `domain` is plain Java without Android classes and is
covered by JVM unit tests. `AppContainer` creates every long-lived object once (manual
dependency injection, no framework).

```mermaid
flowchart TB
    subgraph ui["ui (Android)"]
        direction LR
        frag["Fragments<br/>render state, forward actions"]
        vm["ViewModels<br/>state + background work"]
        frag --> vm
    end
    subgraph data["data (Android)"]
        direction LR
        keyrepo["KeyRepository<br/>pubring.pgp / secring.pgp"]
        docs["DocumentRepository<br/>Storage Access Framework"]
        vault["PassphraseVault<br/>Android Keystore"]
        settings["SettingsRepository"]
        clip["ClipboardRepository"]
    end
    subgraph domain["domain (pure Java)"]
        direction LR
        crypto["crypto<br/>PgpService, KeyGenerator, KeyEditor"]
        lookup["keyring<br/>KeyLookup"]
        model["model<br/>KeyInfo, PgpError, ..."]
        donation["donation<br/>Coin, PaymentRequest"]
    end
    qr["qr<br/>KeyQrCodec, Base45"]
    di["di<br/>AppContainer, AppExecutors"]
    bc[("Bouncy Castle")]

    vm --> crypto
    vm --> data
    vm --> qr
    vm --> donation
    keyrepo -. implements .-> lookup
    crypto --> lookup
    crypto --> model
    crypto --> bc
    di -. creates .-> data
    di -. creates .-> crypto
```

## Class diagram: crypto core and data

`PgpService` is the facade the UI talks to. It delegates to one class per operation. The crypto
classes only know the `KeyLookup` interface; `KeyRepository` implements it on top of the keyring
files. That keeps the domain layer free of Android and file handling and lets tests pass an
in-memory keyring.

```mermaid
classDiagram
    direction LR

    class AppContainer {
        +KeyRepository keys
        +PgpService pgp
        +KeyGenerator keyGenerator
        +KeyEditor keyEditor
        +DocumentRepository documents
        +SettingsRepository settings
        +PassphraseVault vault
        +ClipboardRepository clipboard
        +AppExecutors executors
    }

    class KeyLookup {
        <<interface>>
        +publicRing(fingerprint) PGPPublicKeyRing
        +secretRing(fingerprint) PGPSecretKeyRing
        +publicRingForKeyId(keyId) PGPPublicKeyRing
        +secretRingForKeyId(keyId) PGPSecretKeyRing
    }

    class KeyRepository {
        +listKeys() List~KeyInfo~
        +info(fingerprint) KeyInfo
        +addKeyPair(secretRing) String
        +updateKeyPair(secretRing) String
        +importKeys(InputStream) ImportResult
        +exportPublicArmored(fingerprint) String
        +exportPublicMinimal(fingerprint) byte[]
        +delete(fingerprint)
    }

    class PgpService {
        +unlockSigner(fingerprint, passphrase) UnlockedSigningKey
        +encryptText(text, recipients, signer) String
        +encrypt(in, out, recipients, signer, ...)
        +findDecryptionKey(armored) String
        +decryptText(armored, passphrase) TextResult
        +decrypt(in, out, passphrase) DecryptionResult
        +clearSign(text, key) String
        +signDetached(data, sigOut, key, armor)
        +verifyText(text) TextResult
        +verifyDetached(data, signature) SignatureResult
    }

    class MessageEncryptor {
        AES-256 + integrity packet, ZLIB
    }
    class MessageDecryptor
    class SignatureCreator {
        SHA-512
    }
    class SignatureVerifier
    class MessageReader {
        <<package-private>>
        parses packets, finds key
    }

    class KeyGenerator {
        +generate(userId, passphrase, KeyType, validity)
    }
    class KeyEditor {
        +verifyPassphrase(...)
        +changePassphrase(...)
        +setExpiration(...)
        +revoke(...)
    }

    class PassphraseVault {
        +has(fingerprint) boolean
        +encryptCipher() Cipher
        +store(fingerprint, cipher, passphrase)
        +decryptCipher(fingerprint) Cipher
        +decrypt(fingerprint, cipher) char[]
        +remove(fingerprint)
    }
    class VaultKeySource {
        <<interface>>
    }
    class KeystoreKeySource

    class KeyInfo {
        +fingerprint
        +userId
        +algorithm
        +expires
        +revoked
        +hasSecret
        +canEncrypt
        +canSign
    }
    class PgpUserException {
        +PgpError error
    }

    KeyRepository ..|> KeyLookup
    PgpService --> KeyLookup
    PgpService *-- MessageEncryptor
    PgpService *-- MessageDecryptor
    PgpService *-- SignatureCreator
    PgpService *-- SignatureVerifier
    MessageEncryptor --> SignatureCreator
    MessageDecryptor --> MessageReader
    SignatureVerifier --> MessageReader
    MessageEncryptor --> KeyLookup
    MessageDecryptor --> KeyLookup
    SignatureVerifier --> KeyLookup
    KeystoreKeySource ..|> VaultKeySource
    PassphraseVault --> VaultKeySource
    KeyRepository ..> KeyInfo : creates
    PgpService ..> PgpUserException : throws

    AppContainer *-- KeyRepository
    AppContainer *-- PgpService
    AppContainer *-- KeyGenerator
    AppContainer *-- KeyEditor
    AppContainer *-- PassphraseVault
```

Static helpers that are left out above: `KeyAnalyzer` (turns a key ring into `KeyInfo`),
`KeyRings`, `Armor`, `PgpDataType` (detects what a text or file contains) and `KeyProtection`.
`KeyGenerator` and `KeyEditor` work on key rings only; the calling ViewModel stores the result
with `KeyRepository.addKeyPair()` / `updateKeyPair()`.

## Class diagram: UI (MVVM)

Every screen is a fragment plus a ViewModel. ViewModels that do blocking work extend
`TaskViewModel`: `launch()` runs a `Callable` on the background executor, delivers the result
on the main thread, keeps a `busy` flag for the progress indicator, and turns exceptions into
translated messages via `ErrorTexts`. One-shot events (snackbars, navigation, "ask for a
passphrase") are wrapped in `Event` so they are consumed only once, also after rotation.

```mermaid
classDiagram
    direction LR

    class ViewModel {
        <<AndroidX>>
    }
    class TaskViewModel {
        <<abstract>>
        #launch(Callable work, Consumer onSuccess)
        #message(UiText text)
        +busy() LiveData~Boolean~
        +messages() LiveData~Event~
    }
    class Event~T~ {
        +consume() T
        +peek() T
    }
    class KeyUnlock {
        +ask(fragment, requestKey, fingerprint, label)$
        +enable(fragment, fingerprint, label, passphrase, onDone)$
    }

    ViewModel <|-- TaskViewModel
    ViewModel <|-- ScanViewModel
    ViewModel <|-- DonateViewModel
    TaskViewModel <|-- KeyringViewModel
    TaskViewModel <|-- TextViewModel
    TaskViewModel <|-- FileViewModel
    TaskViewModel <|-- SignViewModel
    TaskViewModel <|-- CreateKeyViewModel
    TaskViewModel <|-- KeyDetailsViewModel
    TaskViewModel <|-- KeyQrViewModel
    TaskViewModel <|-- IncomingViewModel
    TaskViewModel ..> Event : emits
    KeyUnlock ..> PassphraseVault
    KeyUnlock ..> PassphraseDialogFragment
```

| Screen (fragment) | ViewModel | Also uses |
| --- | --- | --- |
| `KeysFragment` | `KeyringViewModel` (activity-scoped) | `ScanFragment` result |
| `CreateKeyFragment` | `CreateKeyViewModel` | `KeyringViewModel` |
| `KeyDetailsFragment` | `KeyDetailsViewModel` | `KeyringViewModel`, `KeyUnlock` |
| `KeyQrFragment` | `KeyQrViewModel` | |
| `ScanFragment` | `ScanViewModel` (QR frame assembler) | `QrAnalyzer` |
| `TextFragment` | `TextViewModel` | `KeyringViewModel`, `KeyUnlock` |
| `FileFragment` | `FileViewModel` | `KeyringViewModel`, `KeyUnlock` |
| `SignFragment` | `SignViewModel` | `KeyringViewModel`, `KeyUnlock` |
| `DonateFragment` | `DonateViewModel` | |
| `MainActivity` | `IncomingViewModel` (activity-scoped) | |

ViewModels are created by `ViewModels.of()` / `ViewModels.shared()`, which take their
constructor dependencies from `AppContainer`.

## Sequence: encrypt and sign text

The passphrase of the signing key is held as `char[]` and wiped right after the key is unlocked.
Encryption always uses AES-256 with an integrity packet (MDC), signatures use SHA-512.

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant F as TextFragment
    participant VM as TextViewModel
    participant BG as Background executor
    participant P as PgpService
    participant E as MessageEncryptor
    participant K as KeyRepository (KeyLookup)

    User->>F: enters text, picks recipients and signer
    F->>F: KeyUnlock.ask(signer) (see unlock diagram)
    F->>VM: encrypt(text, passphrase)
    VM->>BG: launch(work)
    activate BG
    BG->>P: unlockSigner(fingerprint, passphrase)
    P->>K: secretRing(fingerprint)
    K-->>P: PGPSecretKeyRing
    P-->>BG: UnlockedSigningKey
    BG->>BG: Arrays.fill(passphrase, 0)
    BG->>P: encryptText(text, recipients, signer)
    P->>E: encryptText(...)
    E->>K: publicRing(recipient) for each recipient
    E-->>P: ASCII-armored message
    P-->>BG: armored
    deactivate BG
    BG-->>VM: result on main thread
    VM-->>F: output LiveData
    F-->>User: shows result, copy / share
```

## Sequence: decrypt text with passphrase or fingerprint

Decrypting takes two steps: first the ViewModel finds out which secret key the message is
encrypted to, then the fragment asks for that key's passphrase. If fingerprint unlock is
turned on for the key, the passphrase is decrypted with a Keystore key that can only be used
after a successful biometric check.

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

## State: unlocking a secret key

What `KeyUnlock.ask()` does, including the error paths. The Keystore key is invalidated by
Android when biometrics change (for example a new fingerprint is enrolled). The vault then
deletes all stored passphrases and the user has to type them again.

```mermaid
stateDiagram-v2
    [*] --> CheckVault
    CheckVault --> PassphraseDialog: no stored passphrase or no biometrics
    CheckVault --> CreateCipher: stored passphrase exists
    CreateCipher --> Biometric: cipher ready
    CreateCipher --> Invalidated: Keystore key invalidated
    CreateCipher --> RemoveEntry: other Keystore error
    Invalidated --> PassphraseDialog: all stored passphrases deleted
    RemoveEntry --> PassphraseDialog: entry of this key deleted
    Biometric --> DecryptPassphrase: success
    Biometric --> PassphraseDialog: "Use passphrase" / error
    Biometric --> [*]: cancelled
    DecryptPassphrase --> Unlocked
    DecryptPassphrase --> RemoveEntry: decryption failed
    PassphraseDialog --> Unlocked: passphrase entered
    PassphraseDialog --> [*]: cancelled
    Unlocked --> [*]: fragment result with passphrase
```

## Activity: decrypting a file

Decrypted data is written to a private temporary file first. It is only offered for saving
after the whole message was processed and the integrity check passed, so a manipulated or
truncated file never ends up as plaintext in the user's storage.

```mermaid
flowchart TD
    A([User picks encrypted file]) --> B[DocumentRepository.describe]
    B --> C{findDecryptionKey}
    C -- no matching secret key --> X1[/Error: no key/]
    C -- key found --> D[KeyUnlock.ask]
    D -- cancelled --> Z([End])
    D -- passphrase --> E[pgp.decrypt into temp file<br/>in app cache]
    E -- wrong passphrase / integrity error --> F[delete temp file] --> X2[/Translated error/]
    E -- ok --> G[show signature status]
    G --> H[SAF dialog: choose target]
    H -- cancelled --> I[delete temp file] --> Z
    H -- target chosen --> J[copy temp file to target] --> K[delete temp file] --> Z
```

## Sequence: key exchange via animated QR codes

A public key is compressed (deflate), encoded with Base45 (the QR alphanumeric alphabet) and
split into frames of the form `P4A:<index>/<total>:<checksum>:<data>`. Small keys (ECC) fit
into one code; RSA keys are shown as an animation that loops every 400 ms. The scanner
collects frames in any order and finishes when all of them were received.

```mermaid
sequenceDiagram
    autonumber
    actor Alice
    participant QF as KeyQrFragment (Alice)
    participant QVM as KeyQrViewModel
    participant C as KeyQrCodec
    actor Bob
    participant SF as ScanFragment (Bob)
    participant A as QrAnalyzer (CameraX + ZXing)
    participant SVM as ScanViewModel / Assembler
    participant KF as KeysFragment
    participant KVM as KeyringViewModel

    Alice->>QF: Show key as QR
    QF->>QVM: load(fingerprint)
    QVM->>C: encode(keys.exportPublicMinimal(fingerprint))
    C-->>QVM: frames "P4A:i/n:id:..."
    QVM-->>QF: Bitmaps (rendered in background)
    loop every 400 ms
        QF->>QF: show next frame
    end

    Bob->>SF: Scan QR code
    SF->>A: bind camera analyzer
    loop until all frames received
        A-->>SF: decoded text
        SF->>SVM: assembler.accept(text)
        alt new frame
            SVM-->>SF: PROGRESS (received / total)
        else duplicate frame
            SVM-->>SF: IGNORED
        end
    end
    SVM-->>SF: COMPLETE
    SF->>SVM: payload() (Base45 decode + inflate, checksum verified)
    SF-->>KF: fragment result RESULT_DATA, back navigation
    KF->>KVM: importBytes(payload)
    KVM-->>Bob: "Key imported"
```

## Sequence: content shared from other apps

Other apps can send text or files to Keypsake (share sheet, "Open with"). `IncomingRequest`
parses the intent, `PgpDataType` detects what the content is, and the activity opens the
matching screen with the content prefilled.

```mermaid
sequenceDiagram
    autonumber
    participant O as Other app
    participant M as MainActivity
    participant R as IncomingRequest
    participant IVM as IncomingViewModel
    participant T as PgpDataType
    participant N as NavController

    O->>M: Intent ACTION_SEND / ACTION_VIEW
    M->>R: parse(intent)
    R-->>M: request (text or URIs)
    M->>IVM: handle(request)
    alt text
        IVM->>T: detect(text)
    else file
        IVM->>IVM: read file head (background)
        IVM->>T: detect(head)
    end
    T-->>IVM: public key / encrypted / signed / plain
    IVM-->>M: navigation(IncomingRoute)
    Note over IVM,M: IMPORT_KEY → Keys, ENCRYPT_TEXT / DECRYPT_TEXT → Text,<br/>VERIFY_TEXT → Sign, ENCRYPT_FILE / DECRYPT_FILE → Files
    M->>N: navigate(destination)
    N-->>IVM: target screen reads content()
```
