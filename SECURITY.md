# Security Policy

## Supported Versions

Keypsake is maintained by one person, so security fixes are only made for the latest release.
Please update to it before reporting a problem.

| Version | Supported          |
| ------- | ------------------ |
| 2.3.x   | :white_check_mark: |
| < 2.3   | :x:                |

Releases are published on the [Releases](https://github.com/AztecCodes/Keypsake/releases) page.

## Reporting a Vulnerability

**Please do not report security problems in public issues, discussions or pull requests.**

Report them privately via GitHub's private vulnerability reporting: open the
[Security tab](https://github.com/AztecCodes/Keypsake/security), choose
**Report a vulnerability** and fill in the form. Only the maintainer can see the report.

Please include:

- the Keypsake version, Android version and device
- what an attacker can do (impact) and what they need for it (e.g. another app installed, physical
  access, a crafted key, message, file or QR code)
- steps to reproduce, ideally with a proof of concept or sample file
- whether you want to be credited, and under which name

### What to expect

- **Acknowledgement** within 7 days.
- **First assessment** (accepted or declined, with a severity estimate) within 14 days.
- **Updates** at least every 14 days while the report is open.
- **Accepted reports:** a fix is released as soon as possible, at the latest within 90 days for
  serious problems. The vulnerability is then disclosed in a GitHub security advisory (with a CVE
  where appropriate) and in the release notes, crediting you if you wish. Please keep the details
  private until the fix is released; if no fix is possible within 90 days, we agree on a disclosure
  date together.
- **Declined reports:** you get an explanation why the behaviour is not considered a
  vulnerability or is out of scope. You are then free to discuss it publicly.

There is no bug bounty.

### Scope

In scope is the Keypsake app itself, for example:

- encryption, decryption, signing and signature verification (wrong results, accepting forged or
  tampered data, leaking plaintext or private keys)
- storage and export of keys, the passphrase handling and fingerprint unlock
- data reachable by other apps: shared or opened files, the text selection action, the clipboard
- parsing of keys, messages, files and QR codes (crashes with security impact, memory exhaustion)

Out of scope:

- problems in Bouncy Castle, ZXing, AndroidX or Android itself; please report them to those
  projects (but tell us too if Keypsake is affected and can work around it)
- attacks that need a rooted or otherwise compromised device, or an unlocked phone in the
  attacker's hands
- weak passphrases chosen by the user, social engineering and phishing
- missing hardening without a demonstrated impact

Keypsake has no servers and no internet permission, so there is no online service to test.
