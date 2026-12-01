# Publishing a DroidPad release

The Android package ID is `com.dps.droidpadmacos`. Increase the version name and version code in `app/build.gradle.kts`. Update the changelog and the user guide for any pairing or input changes. Retain the same Android release signing key for subsequent APK updates.

DroidPad 1.2.0 established the public Android signing certificate. For an update, the `Signer #1 certificate SHA-256 digest` from `apksigner verify --print-certs` must match `cb1271879f5ac1ebddc52615083e5fb4e0616487b514f8f24ac2a1f78bc890bb`. The APK file checksum changes with each build.

1. Run the JVM unit tests and Android instrumentation tests. Verify the new build on a physical phone and test input on a paired Mac.
2. Create a private properties file outside the checkout with the fields `storeFile` (absolute path), `storePassword`, `keyAlias` and `keyPassword`. Restrict the file to the release maintainer. Never publish it.
3. Run `./gradlew :app:assembleRelease -PdroidpadSigningFile=/absolute/path/to/signing.properties`. Gradle aligns and signs the release APK. Verify it with Android SDK Build Tools `zipalign -c -P 16 4` and `apksigner verify --verbose --print-certs`. Compare the certificate fingerprint with the preceding signed release. Without a signing file Gradle emits an unsigned APK for inspection.
4. Build the optional Mac companion with `./macos/build.sh`. The script targets the current Mac architecture and produces an ad-hoc signed local build. Document the architecture and signing status when distributing a build.
5. Commit the tested source and create a version tag on that commit. Publish the signed APK as `DroidPad.apk`, alongside `DroidPad.apk.sha256` and the release notes. The website and README use GitHub’s stable `releases/latest/download/DroidPad.apk` URL. Mark the production release as latest, verify the downloaded asset against the checksum and install the exact release APK on the test phone.
