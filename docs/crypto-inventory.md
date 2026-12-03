# Crypto inventory

One row per place this repository or the app it builds uses cryptography: signing keys, TLS endpoints, token
(JWT/HMAC) handling and at-rest encryption. Key material is named by secret or variable name only, never by value.
Owner "maintainer" means the repository owner. Refresh this file when a key, endpoint or algorithm changes.

## Signing keys

| System / file | Purpose | Algorithm(s) today | Key location (secret NAME only) | Lifetime / rotation | PQ-ready? / swap plan | Owner |
|---|---|---|---|---|---|---|
| Android release keystore (`.github/workflows/release.yml`, `scripts/release-keystore.sh`, `scripts/release-cut.sh`) | Signs the release APK and AAB | RSA-4096 key, SHA256withRSA, APK signature schemes per AGP defaults | Secrets `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`, read only by the `release` environment jobs (tag push or workflow_dispatch) | Generated with a 10000-day validity. Cannot be rotated without breaking in-place updates for every install (the updater pins the signer) | Blocked on Android platform PQ signature support; record only | maintainer |
| Release signer pin (`app/build.gradle.kts` `BuildConfig.RELEASE_CERT_SHA256`, `update/AndroidUpdatePlatform.kt`) | The in-app updater accepts a new APK only from this certificate | SHA-256 certificate digest | Derived from the keystore at build time; optional variable/secret `RELEASE_CERT_SHA256` cross-checks it in release.yml | Follows the keystore | Digest-only; no change needed | maintainer |
| Debug keystore | Local and CI verification builds (`-Papp.allowUnsignedRelease=true`) | Android SDK default debug key | Generated per machine/runner, never committed (`*.jks`, `*.keystore`, `*.p12` are git-ignored) | Throwaway | n/a | maintainer |

## TLS endpoints (client side; the app terminates no TLS itself)

All traffic uses the platform TLS stack through OkHttp with default settings: no custom `CertificatePinner`, no
pinned TLS version or curve, and no cleartext traffic. Key exchange follows what the Android runtime and the server
negotiate.

| Endpoint | Purpose | Algorithm(s) today | Credential (NAME only) | PQ-ready? / swap plan | Owner |
|---|---|---|---|---|---|
| `api2.cursor.sh`, `api.cursor.com`, `cursor.com`, `origin.cursor.com` | Cursor account, agents, runs, login | TLS 1.2/1.3 via platform defaults | User's Cursor session (see JWT row) | Platform default; picks up hybrid key exchange when Android/OkHttp ship it | maintainer |
| `wss://api.x.ai` | Realtime voice call | TLS 1.2/1.3 WebSocket | Short-lived voice credential minted per call by Cursor (`MintRealtimeVoiceSecret`); never stored | As above | maintainer |
| `api.github.com`, `github.com`, `media.githubusercontent.com` | Update checks and release downloads, repo metadata | TLS 1.2/1.3 | None for public release checks | As above | maintainer |
| MCP server hosts the user adds (e.g. `mcp.linear.app`, `mcp.notion.com`, `mcp.figma.com`, `mcp.slack.com`, `mcp.sentry.dev`, `api.githubcopilot.com`) | User-configured MCP connectors | TLS 1.2/1.3 | Per-user tokens kept on the device in encrypted prefs (see at-rest row) | As above | user |
| Sentry ingest (only when `SENTRY_DSN` is set at build time) | Opt-in crash reports; R8 mapping upload in release.yml | TLS 1.2/1.3 | Secrets `SENTRY_DSN`, `SENTRY_AUTH_TOKEN`; variables `SENTRY_ORG`, `SENTRY_PROJECT` | As above | maintainer |

## Tokens, hashes and at-rest encryption

| System / file | Purpose | Algorithm(s) today | Key location (NAME only) | Lifetime / rotation | PQ-ready? / swap plan | Owner |
|---|---|---|---|---|---|---|
| Cursor session JWT (`data/auth/SessionTokenProvider.kt`, `UserSessionProvider.kt`) | Bearer auth to Cursor APIs | JWT issued and verified by the server; the app only reads the `exp` claim and never verifies or signs | In memory; refreshed near expiry | Server-defined | Server-side choice | Cursor (server), maintainer (client) |
| Login handshake (`data/auth/CursorLogin.kt`) | PKCE for browser sign-in | SHA-256 (S256 challenge), base64url | Verifier generated per login, in memory | Per login | Hash-based; no change needed | maintainer |
| On-device secrets (`data/local/SecureKeyStore.kt`, `McpServerStore.kt`) | API key, MCP tokens and other credentials at rest | `EncryptedSharedPreferences`: AES256-SIV (keys), AES256-GCM (values), master key AES256-GCM in Android Keystore | Android Keystore alias `MasterKey.DEFAULT_MASTER_KEY_ALIAS` (hardware-backed where available) | Device lifetime; reset by clearing app data | Symmetric AES-256 is already PQ-adequate | maintainer |
| Update integrity (`data/update/UpdateManager.kt`, `GitHubReleases.kt`) | Verify downloaded APK and `SHA256SUMS.txt` | SHA-256 digest plus signer-certificate pin | n/a | n/a | Hash-based | maintainer |
| HMAC | Not used anywhere in this repository | n/a | n/a | n/a | n/a | n/a |
| Non-security digests (cache keys, idempotency keys, draft ids) | Content addressing only | SHA-1 / SHA-256 | n/a | n/a | Not a security control; no change needed | maintainer |

## CI credentials

| Credential | Used by | Scope |
|---|---|---|
| `GITHUB_TOKEN` | Every workflow | `contents: read` by default; jobs widen it explicitly (release publish, cache pruning, PR commands, screenshot PRs) |
| `RELEASE_*` signing secrets | `release.yml` gate and release jobs only | `release` environment; never on `pull_request` or `pull_request_target` |
| `SENTRY_DSN`, `SENTRY_AUTH_TOKEN` | `release.yml` release job only | `release` environment |

## Swappability checklist

- [ ] Every algorithm choice (JWT alg, HMAC hash, signing scheme) is a config value read through one module, not a
      literal scattered in code. (The app chooses no JWT or HMAC algorithm; signing is fixed by the Android platform.)
- [x] TLS clients don't pin TLS 1.2 or specific curves (OkHttp defaults, no `CertificatePinner`).
- [ ] SSH deploy keys are ed25519; servers run OpenSSH >= 10. (No SSH deploy keys are used by this repository.)
