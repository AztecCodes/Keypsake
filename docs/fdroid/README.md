# F-Droid submission

Keypsake is built by F-Droid from its public source code. Submission happens in the
`fdroiddata` repository, not in this repository.

## Requirements checked

- License: GPL-3.0-or-later (see `LICENSE` and the file headers). Free software.
- Dependencies: only AndroidX, Material, ZXing and Bouncy Castle (all open source). No Google
  Play Services, Firebase or other proprietary SDKs.
- No proprietary binaries in the repository. The only binary is `gradle/wrapper/gradle-wrapper.jar`,
  which the Gradle wrapper needs.
- Build from tag `v3.0` with `./gradlew`. The app has no network permission and no
  internet access (see the Donate note in the changelog).
- Store listing: `fastlane/metadata/android/en-US` (title, short and full description,
  icon, screenshots, changelog).

## Steps

1. **Make the repository public.** F-Droid builds anonymously and cannot read a private
   repository. GitHub: Settings → General → Danger Zone → Change repository visibility → Make public.
   Before that, make sure no secrets are in the Git history.
2. **Check the store listing.** `fastlane/metadata/android/en-US/changelogs/12.txt` must describe
   version 3.0 properly. The current text is a placeholder: replace it with the real changes.
3. **Fork `fdroiddata`** at https://gitlab.com/fdroid/fdroiddata (log in with GitLab).
4. **Add the metadata file.** Copy `docs/fdroid/com.aztec.pgpforandroid.yml` to
   `metadata/com.aztec.pgpforandroid.yml` in your fork.
5. **Test the build (optional, recommended).** Install `fdroidserver` and run
   `fdroid build -v -l com.aztec.pgpforandroid` in the fdroiddata checkout.
6. **Open a merge request** to `fdroid/fdroiddata` with the new file. The F-Droid team reviews
   it and may ask for changes. Answer their comments in the same MR.
7. **After merge** F-Droid builds the app, signs it with its own key and publishes it. The
   checks run automatically; new versions come from new `v*` tags.

## Things to know

- **Different signature.** F-Droid signs APKs with its own key. The APK from GitHub Releases
  is signed with your key. Users cannot update between the two sources, so tell users which
  one to use. Keep the GitHub APK as a separate download.
- **Updates.** `AutoUpdateMode` and `UpdateCheckMode` pick up new tags matching `v%v`. Each
  release needs a new `versionName`, `versionCode` and changelog file.
- **Reviewers may flag** anything in the Donate screen (Bitcoin/Monero addresses). That is
  allowed in F-Droid, but mention it in the MR description.
