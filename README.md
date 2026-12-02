# LINE Login sample

A two-page Spring Boot app that signs you in with [LINE Login v2.1](https://developers.line.biz/en/docs/line-login/integrate-line-login/). The login page sends you to LINE. The welcome page shows the display name, photo, status message, and user ID that LINE returns. The profile lives in the HTTP session only. There is no database.

## Run locally

Java 21 is required.

```bash
./mvnw spring-boot:run
```

Open http://localhost:3847

Until a channel is configured, the login page explains what is missing and the LINE button stays disabled. The app still starts.

```bash
./mvnw test
```

## Create a LINE Login channel

1. Open the [LINE Developers Console](https://developers.line.biz/console/) and create a provider if you do not already have one.
2. Create a channel of type **LINE Login**. Enable the web app.
3. On the LINE Login tab, add this callback URL exactly:

   `http://localhost:3847/auth/line/callback`

4. Copy the **Channel ID** and **Channel secret** from Basic settings.

While the channel stays in **Developing**, only the channel admin and users listed as testers can sign in. Publish the channel when you want other LINE accounts to use it.

Email is not requested. LINE requires a separate permission application before an app may ask for the `email` scope.

## Configure the app

Either export the variables before starting:

```bash
export LINE_CHANNEL_ID=your-channel-id
export LINE_CHANNEL_SECRET=your-channel-secret
export LINE_REDIRECT_URI=http://localhost:3847/auth/line/callback
./mvnw spring-boot:run
```

Or copy `src/main/resources/application-local.properties.example` to `src/main/resources/application-local.properties` and fill in the same values. The local file is gitignored.

`LINE_REDIRECT_URI` must match a callback URL registered on the channel, including `http` and the path. The default is `http://localhost:3847/auth/line/callback`.

Restart after changing either source. Then use **Log in with LINE** and approve access. Log out on the welcome page to clear the session.

## What the app does

- `GET /` shows the login page, including setup guidance and any sign-in error.
- `GET /auth/line` stores a random `state` and `nonce` in the session and redirects to LINE.
- `GET /auth/line/callback` checks `state`, exchanges the authorization code, verifies the ID token, and loads the profile.
- `GET /welcome` shows that profile. A visitor without a session is sent back to the login page.
- `POST /logout` invalidates the session.

The channel secret stays on the server. The access token is used once to read the profile and is not stored.
