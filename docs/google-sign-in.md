# Google Sign-In setup

The backend accepts a Google ID token, validates it with Google's public keys,
finds the user by Google's stable `sub` identifier, and returns the application's
own JWT. It does not accept a Google access token and does not need an OAuth
client secret.

## Implemented backend flow

- `POST /api/auth/google` verifies an ID token and signs in or creates a dealer.
- `POST /api/auth/google/link` links Google to an authenticated password account.
- Google's Java verifier checks signature, issuer, audience, and expiry.
- A verified email is required, but Google users are stored by `google_sub`.
- Password login safely rejects Google-only accounts.
- Flyway migration `V8__google_auth.sql` adds the provider fields and allows
  Google accounts to complete phone and city during onboarding.

## Google Cloud steps

### 1. Create the project

1. Open Google Cloud Console.
2. Create or select a development project for Souq Sayarat.
3. Use a separate Google Cloud project for production.

### 2. Configure Google Auth Platform

1. Open Google Auth Platform > Branding.
2. Set the app name, support email, and developer contact email.
3. Open Audience and choose External unless every user belongs to one Google
   Workspace organization.
4. While the app is in testing, add every permitted Google account as a test user.
5. Request only the basic openid, email, and profile scopes.

### 3. Create the Web OAuth client

1. Open Google Auth Platform > Clients.
2. Create an OAuth client ID with application type Web application.
3. Name it `Souq Sayarat backend - development`.
4. Copy the generated client ID ending in `.apps.googleusercontent.com`.
5. Do not put the client secret in the mobile app. The backend does not use it
   for ID-token verification.

The Web client ID is used in both places:

- Backend environment variable: `GOOGLE_OAUTH_CLIENT_ID`
- Flutter Google Sign-In configuration: `serverClientId`

### 4. Create the Android OAuth client

1. Create an OAuth client with application type Android.
2. Use package name `com.souqsayarat.souq_sayarat`.
3. Get the debug signing SHA-1 from the repository:

       cd mobile/android
       .\gradlew.bat signingReport

   The current development debug keystore SHA-1 is:

       FF:CC:57:2C:50:09:AA:9D:DA:62:14:97:B8:D6:C0:F2:6A:E9:11:31

4. Copy that SHA-1 into the Android OAuth client. If the debug keystore is
   replaced, run the report again and update the OAuth client.
5. Before publishing, register the release or Google Play App Signing SHA-1.

### 5. Create the iOS OAuth client if needed

1. Create an OAuth client with application type iOS.
2. Use bundle ID `com.souqsayarat.souqSayarat`.
3. Add the generated reversed client ID URL scheme to
   `mobile/ios/Runner/Info.plist` as described by Google Sign-In for iOS.

## Backend configuration

Copy `.env.example` to `.env` and set the Web OAuth client ID:

    GOOGLE_OAUTH_CLIENT_ID=123456789-example.apps.googleusercontent.com

Docker Compose passes this value to the backend container. For a direct Spring
Boot run, set it in the terminal first:

    $env:GOOGLE_OAUTH_CLIENT_ID = "123456789-example.apps.googleusercontent.com"
    .\mvnw.cmd spring-boot:run

If the value is blank, `POST /api/auth/google` returns HTTP 503. Flyway applies
`V8__google_auth.sql` automatically on startup.

## API contract

The mobile app must send an ID token for the Web client ID:

    POST /api/auth/google
    Content-Type: application/json

    {
      "idToken": "eyJhbGciOiJSUzI1NiIs..."
    }

A successful response contains a dealer and the application's JWT:

    {
      "dealer": {
        "id": 42,
        "name": "Example User",
        "email": "user@example.com",
        "phone": null,
        "city": null,
        "subscriptionTier": "FREE",
        "createdAt": "2026-07-14T18:00:00Z"
      },
      "token": "application-jwt"
    }

Store `token` in Flutter secure storage and use it as a Bearer token for API
requests. Never use the Google ID token as the application's long-lived session.
New Google accounts must complete phone and city before creating a listing.

## Flutter implementation

The mobile app now:

- Shows **Continue with Google** on the login screen.
- Requests a Google ID token for the Web OAuth client.
- Sends that ID token to `POST /api/auth/google`.
- Stores only the returned application JWT in `flutter_secure_storage`.
- Prompts new Google dealers for phone and city through `PUT /api/dealers/me`.
- Blocks listing creation until those profile fields are complete.
- Clears both the application JWT and Google session on logout.

The project uses `google_sign_in 6.2.2`, the newest compatible 6.x release for
the repository's Flutter 3.24 and Dart 3.5 SDK. The Web client ID is configured
as the Android `serverClientId` and can be overridden at build time:

    cd mobile
    flutter pub get
    flutter run --dart-define=GOOGLE_WEB_CLIENT_ID=YOUR_WEB_CLIENT_ID.apps.googleusercontent.com

The checked-in default is the development Web client ID. Use a different
`GOOGLE_WEB_CLIENT_ID` for production builds.

### Android run

After creating the Android OAuth client with the package name and debug SHA-1
from step 4, start the backend and run:

    cd mobile
    $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
    flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080

For a physical Android phone connected over USB:

    adb reverse tcp:8080 tcp:8080
    adb reverse tcp:9000 tcp:9000
    flutter run --dart-define=API_BASE_URL=http://localhost:8080

### Web run

Use a fixed web port so the Google OAuth origin does not change between runs.
Open the Web OAuth client in Google Auth Platform and add this Authorized
JavaScript origin:

    http://localhost
    http://localhost:5000

Then run:

    cd mobile
    flutter run -d chrome --web-port=5000 --dart-define=API_BASE_URL=http://localhost:8080

The web build renders Google's official button. The plugin's custom
`GoogleSignIn.signIn()` flow is not used on web because it does not reliably
return the ID token required by the backend.

### iOS run

Create the iOS OAuth client first. Add its reversed client ID to
`mobile/ios/Runner/Info.plist`:

    <key>CFBundleURLTypes</key>
    <array>
      <dict>
        <key>CFBundleTypeRole</key>
        <string>Editor</string>
        <key>CFBundleURLSchemes</key>
        <array>
          <string>YOUR_REVERSED_IOS_CLIENT_ID</string>
        </array>
      </dict>
    </array>

Then pass both the iOS client ID and the backend URL:

    flutter run `
      --dart-define=GOOGLE_IOS_CLIENT_ID=YOUR_IOS_CLIENT_ID.apps.googleusercontent.com `
      --dart-define=API_BASE_URL=http://localhost:8080

The Android project uses Gradle 8.6, which does not run with the machine's Java
26 installation. Keep `JAVA_HOME` set to Android Studio's bundled Java 21
runtime when running Android Gradle or Flutter build commands.

## Existing password accounts

The login endpoint does not automatically merge accounts by email. To link:

1. Sign in with `POST /api/auth/login`.
2. Obtain a Google ID token for the same email.
3. Call `POST /api/auth/google/link` with the application JWT as the Bearer token
   and the Google ID token in the same JSON body shown above.

After linking, both password login and Google login reach the same dealer.

## Manual test checklist

1. Start the backend with `GOOGLE_OAUTH_CLIENT_ID` configured.
2. Run the Flutter app on an Android emulator or configured iOS simulator.
3. Open Account, tap Log in, then tap Continue with Google.
4. Select a Google test user that is not already registered locally.
5. Confirm the phone/city screen appears for that new Google dealer.
6. Save phone and city and confirm the Account screen shows both values.
7. Open Sell and confirm Post a new listing opens normally.
8. Log out, sign in with Google again, and confirm no completion prompt appears.
9. Try a Google email already registered with a password and confirm the app
   displays the account-conflict message.
10. Cancel Google's account picker and confirm the app remains logged out.
11. Send a changed or expired token directly and confirm HTTP 401.

## Production checklist

- Serve the backend only over HTTPS.
- Use separate Google projects and OAuth clients for development and production.
- Add a production support email, home page, privacy policy, and verified domains.
- Register release Android/iOS signing identities, not only debug identities.
- Keep ID-token verification on the backend.
- Keep OAuth scopes limited to identity unless a feature needs more.
