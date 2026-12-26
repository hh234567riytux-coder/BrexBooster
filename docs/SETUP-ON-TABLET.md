# Set up Brex Booster from an Android tablet

This guide uses the Galaxy Tab A8 as the coding/controller device and GitHub Actions as the build machine. A Termux Ubuntu/proot environment on an ARM tablet is useful for editing and Git, but a complete Android SDK/NDK build is more reliable on an x86-64 CI runner. The workflow builds the Rust engine for Android ABIs and then creates a debug APK.

## 1. Download and extract

1. Download `BrexBooster-0.4.0-setup.zip` to the tablet's Downloads folder.
2. In Termux, run `termux-setup-storage` once and grant storage access.
3. Install unzip and git in Termux:

```sh
pkg update
pkg install unzip git
```

4. Extract the ZIP (adjust the path if Android renamed the file):

```sh
mkdir -p ~/BrexWork
unzip -q ~/storage/downloads/BrexBooster-0.4.0-setup.zip -d ~/BrexWork
```

The project folder will be `~/BrexWork/BrexBooster-0.4.0`.

## 2. Create a GitHub repository

1. Sign in to GitHub in your browser.
2. Create a new empty repository named `BrexBooster` (do not initialize it with a README or license).
3. In Termux, enter the extracted project:

```sh
cd ~/BrexWork/BrexBooster-0.4.0
```

4. Configure Git and push the project. Replace the example values with your GitHub username and the email attached to your account:

```sh
git init
git add .
git commit -m "Brex Booster 0.4.0 source"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/BrexBooster.git
git push -u origin main
```

GitHub may ask you to authenticate in a browser or with a personal access token. Never paste a token into chat or commit it to the repository.

## 3. Build the APK

The repository includes `.github/workflows/android-build.yml`.

1. Open your repository on GitHub.
2. Select **Actions**.
3. Select **Brex Booster Android Build**.
4. Select **Run workflow** and confirm.
5. Wait for the workflow to finish.
6. Open the completed workflow run.
7. Under **Artifacts**, download `brex-booster-debug-apk`.
8. Extract the downloaded artifact ZIP. It contains `app-debug.apk`.

The workflow installs JDK 21, Gradle 9.6.0, Android SDK 36, Android NDK 28.2, Rust stable and cargo-ndk. It runs Android unit tests, compiles the Rust engine for Android ABIs, and builds the debug APK.

## 4. Install and test

1. Copy `app-debug.apk` to the Galaxy Tab A8.
2. Open it from Downloads and approve Android's prompt to install from that source if asked.
3. Install Shizuku separately from its official distribution and start it using a supported method for the tablet's Android version.
4. Open Brex Booster and grant its Shizuku permission when requested.
5. First test the dashboard and device information.
6. Test game discovery and launching.
7. Test the Game Mode request only with a game that Android reports as supported.
8. Test Freeze & Launch only with nonessential third-party apps. Do not freeze messaging, phone, SMS, launcher, accessibility, security, or system apps.
9. Use **Unfreeze all** to restore suspended apps before uninstalling Brex Booster or Shizuku.

Repeat installation and testing on the Honor X6c.

## Important limitations

- A successful GitHub build proves compilation and unit tests on the CI runner, not physical-device compatibility.
- Android/OEM policy may reject suspension or Game Mode requests. The app must report those failures.
- Stable Ping observes Android network connectivity; it does not measure game-server RTT or improve routing.
- Thermal Guard controls Brex Booster's own monitor only. It never disables Android/OEM thermal safeguards.
- Do not grant root access. Shizuku permission is sufficient for the operations implemented by this project.
