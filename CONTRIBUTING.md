# Contributing to Keypsake

Thanks for helping! Bug reports, translations and pull requests are welcome.

- **Security problems:** do not open an issue, see [SECURITY.md](SECURITY.md).
- **Bugs and ideas:** open an [issue](https://github.com/AztecCodes/Keypsake/issues/new/choose)
  first for anything larger than a small fix, so we can agree on the approach before you spend
  time on it.

## Translations

The app is available in English, German, French, Italian and Spanish. The French, Italian and
Spanish texts have not been checked by native speakers yet; corrections are very welcome.

- Strings: `app/src/main/res/values-<lang>/strings.xml`
- Store texts: `fastlane/metadata/android/<lang>/`

To add a language, see [Translations](README.md#translations) in the README.

## Pull requests

1. Fork the repository and create a branch from `master`.
2. Build and test (JDK 17+ and the Android SDK, see [Building](README.md#building)):

   ```bash
   ./gradlew testDebugUnitTest lintDebug
   ```

   Install GnuPG (`gpg`) locally to run the interoperability tests too; CI runs them.
3. Keep changes focused: one topic per pull request, with tests for new behaviour.
4. Follow the existing code style: Java, MVVM (see [Architecture](README.md#architecture)),
   Javadoc on every class and method, user-visible text only in `strings.xml` (all languages;
   if you can't translate, copy the English text and say so in the PR).
5. Write commit messages that say what changed and why, e.g. "Show the key expiry date in the
   key list", not "fix" or "update".

Cryptographic changes (algorithms, key storage, passphrase handling) need a clear explanation
and tests, including interoperability with GnuPG where it applies.

## License

Keypsake is licensed under the [GPL-3.0-or-later](LICENSE). By submitting a contribution you
agree that it is licensed under the same terms. New source files need the license header used
in the existing `.java` files.
