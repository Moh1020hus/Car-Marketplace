# Souq Sayarat

Souq Sayarat is a car marketplace with a Spring Boot API and a Flutter client.
This guide explains how to run the complete application in Chrome, an Android
emulator, a physical Android phone, an iOS Simulator, and a phone's browser.

## Project layout and local ports

| Component | Location | Local address |
| --- | --- | --- |
| Spring Boot API | repository root | `http://localhost:8080` |
| PostgreSQL | Docker Compose | `localhost:5432` |
| MinIO image API | Docker Compose | `http://localhost:9000` |
| MinIO console | Docker Compose | `http://localhost:9001` |
| Flutter client | `mobile/` | depends on the selected device |

The Flutter app receives its backend address through the `API_BASE_URL` Dart
define. The correct value is different for each device; use the table in
[Choose the correct backend URL](#choose-the-correct-backend-url).

## Prerequisites

Install the following before starting:

- [Git](https://git-scm.com/)
- [Docker Desktop](https://www.docker.com/products/docker-desktop/) with Docker
  Compose
- [Flutter](https://docs.flutter.dev/get-started/install) 3.24 or another
  version that provides Dart 3.5 or newer
- Chrome for the web version
- Android Studio, the Android SDK, and an Android emulator for Android
- Xcode on macOS for the iOS Simulator or a physical iPhone

For Android builds, use Android Studio's bundled Java runtime. On Windows:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
```

Confirm the development tools and accept any Android SDK licences:

```powershell
flutter doctor -v
flutter doctor --android-licenses
```

## 1. Start the backend

### Recommended: run the complete backend with Docker

From the repository root:

```powershell
docker compose up --build -d
docker compose ps
```

Docker starts PostgreSQL, MinIO, and the Spring Boot API. The first build can
take several minutes. Wait until this health check returns `UP`:

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
```

On macOS or Linux, use:

```bash
curl http://localhost:8080/actuator/health
```

If startup fails, inspect the backend logs:

```powershell
docker compose logs -f app
```

### Alternative: run Spring Boot from source

Start only the database and image storage:

```powershell
docker compose up -d postgres minio
```

Then start Spring Boot from the repository root:

```powershell
.\mvnw.cmd spring-boot:run
```

On macOS or Linux:

```bash
./mvnw spring-boot:run
```

The Maven option requires JDK 17 or newer. The checked-in development defaults
connect to the Docker services without extra environment variables.

## 2. Prepare Flutter

Run these commands once, and again whenever `pubspec.yaml` changes:

```powershell
cd mobile
flutter pub get
flutter devices
```

Run all Flutter commands below from the `mobile` directory. If more than one
device is connected, add `-d <device-id>` using an ID printed by
`flutter devices`.

## 3. Run in desktop Chrome

Make sure the backend is running, then use a fixed port:

```powershell
flutter run -d chrome --web-port=5000 --dart-define=API_BASE_URL=http://localhost:8080
```

The browser opens at `http://localhost:5000`. The backend's default CORS
configuration already allows local Chrome ports.

## 4. Run on an Android emulator

1. Open Android Studio.
2. Open **Device Manager** and start an Android Virtual Device.
3. Confirm that it appears in `flutter devices`.
4. Run:

```powershell
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080
```

`10.0.2.2` is the Android Emulator's special address for the development
computer. Do not use `localhost`: inside the emulator it means the emulator
itself. The app's checked-in default is already `http://10.0.2.2:8080`, so
plain `flutter run` also works for the standard Android Emulator.

If using Genymotion instead of the Android Emulator, its usual host address is
`10.0.3.2`:

```powershell
flutter run --dart-define=API_BASE_URL=http://10.0.3.2:8080
```

## 5. Run on a physical Android phone

The USB method is the simplest because it does not require a firewall or LAN
configuration.

### Option A: USB with `adb reverse` (recommended)

1. On the phone, enable **Developer options** and **USB debugging**.
2. Connect the phone by USB and approve its debugging prompt.
3. Confirm that `adb devices` shows the phone as `device`, not `unauthorized`.
4. Forward both the backend and image-storage ports and run the app:

```powershell
adb reverse tcp:8080 tcp:8080
adb reverse tcp:9000 tcp:9000
flutter devices
flutter run -d <device-id> --dart-define=API_BASE_URL=http://localhost:8080
```

The port mappings remain until the phone disconnects or ADB restarts. Re-run
both `adb reverse` commands after reconnecting.

### Option B: phone and computer on the same Wi-Fi network

Find the computer's Wi-Fi IPv4 address. On Windows:

```powershell
ipconfig
```

Look for an address such as `192.168.1.50`; do not use a Docker, VPN, or virtual
adapter address. On macOS, the Wi-Fi address can normally be found with:

```bash
ipconfig getifaddr en0
```

Then run Flutter with that address:

```powershell
flutter run -d <device-id> --dart-define=API_BASE_URL=http://192.168.1.50:8080
```

Replace `192.168.1.50` with the real address. The phone and computer must be on
the same network, client isolation must be disabled, and the computer firewall
must allow inbound TCP connections to ports `8080` and `9000` on the private
network. Test connectivity from the phone by opening this URL in its browser:

```text
http://192.168.1.50:8080/actuator/health
```

Android clear-text HTTP is enabled in this project's development manifest. Use
HTTPS rather than clear-text HTTP for production.

## 6. Open the Flutter web app in Chrome on a physical phone

This runs the web version on the computer and makes it available to another
device on the same Wi-Fi network.

1. Find the computer's LAN IP as described above.
2. In the root `.env`, allow the LAN web origin. Keep the existing origins and
   add the computer's address, for example:

```dotenv
CORS_ALLOWED_ORIGIN_PATTERNS=http://localhost:*,http://127.0.0.1:*,http://192.168.1.50:*
```

3. Recreate the backend so it reads the changed environment value:

```powershell
docker compose up --build -d --force-recreate app
```

4. From `mobile/`, serve Flutter on all network interfaces:

```powershell
flutter run -d web-server --web-hostname=0.0.0.0 --web-port=5000 --dart-define=API_BASE_URL=http://192.168.1.50:8080
```

5. In Chrome on the phone, open:

```text
http://192.168.1.50:5000
```

Allow inbound TCP port `5000` in the computer firewall if the page does not
open. Camera, secure-storage, and Google OAuth behavior can differ on a plain
HTTP LAN origin; for full browser testing on a phone, use an HTTPS development
hostname or a deployed HTTPS environment.

## 7. Run on iOS

iOS builds require macOS and Xcode.

### iOS Simulator

Start a simulator from Xcode, confirm it appears in `flutter devices`, and run:

```bash
flutter run -d <simulator-id> --dart-define=API_BASE_URL=http://localhost:8080
```

### Physical iPhone

1. Connect and trust the iPhone.
2. Enable Developer Mode on the iPhone.
3. Open `mobile/ios/Runner.xcworkspace` in Xcode.
4. In **Signing & Capabilities**, select a development team and a unique bundle
   identifier.
5. Put the Mac and iPhone on the same Wi-Fi network.
6. Run with the Mac's LAN IP:

```bash
flutter run -d <iphone-id> --dart-define=API_BASE_URL=http://192.168.1.50:8080
```

For iOS, prefer an HTTPS backend. Apple's App Transport Security may reject a
plain HTTP LAN address; if local HTTP is required, add a development-only ATS
exception in `mobile/ios/Runner/Info.plist` and never ship that broad exception
in a production build.

## Choose the correct backend URL

| Target | `API_BASE_URL` |
| --- | --- |
| Chrome on the development computer | `http://localhost:8080` |
| Standard Android Emulator | `http://10.0.2.2:8080` |
| Genymotion | `http://10.0.3.2:8080` |
| Physical Android using `adb reverse` | `http://localhost:8080` |
| Physical Android over Wi-Fi | `http://<computer-LAN-IP>:8080` |
| iOS Simulator on the backend Mac | `http://localhost:8080` |
| Physical iPhone over Wi-Fi | preferably `https://<development-host>` |
| Chrome on a phone over Wi-Fi | `http://<computer-LAN-IP>:8080` |

Do not include a trailing slash in `API_BASE_URL`.

## Email verification for password accounts

Local email/password registration does not sign the user in immediately. The
backend sends a six-digit code, the Flutter app opens the verification screen,
and the first application token is issued only after the code is confirmed.
Google accounts do not receive this code because the backend accepts them only
when Google's signed token says the email is verified.

For local development, the default `NOTIFICATION_CHANNEL=log` writes the code
to the backend log instead of contacting a mail server. Watch it with:

```powershell
docker compose logs -f app
```

When running Spring Boot from source, read the code from the same terminal that
runs `.\mvnw.cmd spring-boot:run`.

To send real verification emails, copy `.env.example` to `.env` and configure
your SMTP provider:

```dotenv
NOTIFICATION_CHANNEL=smtp
NOTIFICATION_FROM=no-reply@example.com
SPRING_MAIL_HOST=smtp.example.com
SPRING_MAIL_PORT=587
SPRING_MAIL_USERNAME=your-smtp-username
SPRING_MAIL_PASSWORD=your-smtp-app-password
SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH=true
SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE=true
MANAGEMENT_HEALTH_MAIL_ENABLED=true
```

Then recreate the backend container:

```powershell
docker compose up --build -d --force-recreate app
```

Use an SMTP-specific credential or app password, never commit it, and verify
the provider's sender-domain requirements. See
[verification-code notifications](docs/notifications.md) for the complete
delivery configuration.

## Optional Google Sign-In

Password registration and login work without Google configuration. Google
Sign-In requires matching OAuth clients in Google Cloud and configuration in
both the backend and Flutter app. Follow the complete
[Google Sign-In setup guide](docs/google-sign-in.md).

The common Flutter option is:

```powershell
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080 --dart-define=GOOGLE_WEB_CLIENT_ID=YOUR_WEB_CLIENT_ID.apps.googleusercontent.com
```

For Chrome, keep `--web-port=5000` and register
`http://localhost:5000` as an authorized JavaScript origin. Physical Android
also requires an Android OAuth client matching this package name and the SHA-1
of the signing key.

## Useful development commands

While `flutter run` is active:

- Press `r` for hot reload.
- Press `R` for hot restart.
- Press `q` to stop Flutter.

Run checks:

```powershell
# From mobile/
flutter analyze
flutter test

# From the repository root on Windows
.\mvnw.cmd test
```

Stop the Docker services without deleting local data:

```powershell
docker compose down
```

## Troubleshooting

### `Connection refused`, timeout, or an empty home screen

- Check `http://localhost:8080/actuator/health` on the development computer.
- Confirm that the target uses the correct `API_BASE_URL` from the table above.
- With a USB phone, re-run both `adb reverse` commands.
- With Wi-Fi, test the health URL from the phone and check ports `8080` and
  `9000` in the firewall.
- Run `docker compose ps` and `docker compose logs -f app`.

### Listings load but images do not

MinIO uses port `9000`. Forward or allow that port as well as `8080`. The client
automatically replaces `localhost` in returned image URLs with the host from
`API_BASE_URL`.

### Android device is missing or unauthorized

```powershell
adb kill-server
adb start-server
adb devices
flutter devices
```

Unlock the phone, accept its debugging prompt, and try another data-capable USB
cable if necessary.

### Port already in use

Stop the program using ports `8080`, `9000`, or `5000`, or stop a previous
Compose stack with `docker compose down`. Keep backend port `8080` unless you
also change every `API_BASE_URL` command.

### Chrome reports a CORS error

Use `localhost` for desktop Chrome. For a LAN-hosted web build, add that exact
LAN origin to `CORS_ALLOWED_ORIGIN_PATTERNS` in `.env` and recreate the backend
container.

## Additional documentation

- [Google Sign-In backend and Google Cloud setup](docs/google-sign-in.md)
- [Backend architecture](docs/backend-architecture.md)
- [Backend test strategy](docs/backend-testing.md)
- [Production hardening and deployment requirements](docs/PRODUCTION.md)
