# halka-borolox-android-rpc

Native Android Discord Rich Presence application using Discord Social SDK 1.11.

## Discord OAuth login

The app uses application ID `1582520786910974155` and the SDK's Android authorization
activity with redirect URI `discord-1582520786910974155:/authorize/callback`. In the
Discord Developer Portal, make sure this exact application is enabled for the Social SDK:
open **Discord Social SDK > Getting Started**, complete the setup form, and submit it.
Under **OAuth2**, enable **Public Client** and register the exact redirect URI above. The
app requests the SDK's `GetDefaultPresenceScopes()` set
(`openid sdk.social_layer_presence`) for authentication and presence features. The SDK
scope includes the user information needed for the profile card; the separate OAuth
`identify` scope is not part of this Social SDK flow. No client secret is used or stored
in the Android app.

The authorization code flow uses the SDK's PKCE verifier and exchanges the code through
`Client::GetToken`. Access tokens are kept in memory only, so users authorize again after
the app process is restarted. On successful SDK connection, the profile card displays the
authenticated Discord username and avatar. See the [Discord Social SDK getting-started
guide](https://docs.discord.com/developers/discord-social-sdk/getting-started) and
[OAuth2 documentation](https://discord.com/developers/docs/topics/oauth2).

## Sharing crash diagnostics

After reopening the app following a crash, open **Settings > Crash Diagnostics > Share
diagnostic report** and choose a messaging or email app. The report is stored privately
on-device and is shared only after you select a destination. Text diagnostics redact
OAuth tokens and authorization codes. On Android 11 and newer, Android may provide the
previous process exit reason; Android 12 and newer may also provide a native tombstone.
Native tombstones are system-owned and may be unavailable, and an included tombstone is
binary diagnostic data that is not redacted.
