# Donut Client — Privacy Hardening Changelog

**Date:** 2026-11-26
**Baseline:** `9b6af733bca235a179a0eb6ad0f4d10bd2df32e1` (mod version 4.0, Minecraft 1.21.11, Fabric Loader 0.18.4)
**Scope:** remove unnecessary telemetry, analytics, external reporting and background data
transmission; keep Microsoft authentication, vanilla multiplayer, native chat and all legitimate
modules working.

---

## 1. Starting point

The pre-existing audit (`SECURITY_AUDIT.md`, `NETWORK_AUDIT.md`) established that the mod contained
**no** telemetry, analytics, crash reporting, update checker, remote configuration, webhook, Discord
integration, external API client, HTTP client, socket client or DNS lookup. That was re-verified from
scratch before any edit, with the same searches, against the live tree:

```
rg 'https?://|HttpClient|HttpURLConnection|URLConnection|openConnection|HttpRequest|new URL\(|
    URI\.create|InetAddress|new Socket|ServerSocket|WebSocket|DatagramSocket|okhttp3|retrofit2|
    DiscordRPC|discord-rpc|webhook|telemetry|analytics|Sentry|Mixpanel|posthog|bugsnag|firebase|
    crashlytics|update.?check|remote.?config' src/
```

Result: **only** three hits, all previously reviewed and benign.

| Hit | File | Why it is not external communication |
| --- | --- | --- |
| `ServerSocket` bound to `127.0.0.1` | `src/gametest/java/.../FlyMultiplayerGameTest.java:254` | Test harness only; not in the shipped mod |
| `java.net.Proxy` (`Proxy.NO_PROXY`) | `src/client/java/.../blockesp/VanillaOreGenerator.java:6,185` | In-process world generator; no listener, no connection |
| `"https://…"` strings | none in Java sources (only license/font text files inside the JAR) | Documentation/licence text, never fetched |

Because there was nothing to delete, the hardening pass focused on the single path that *can* send a
request the player did not just perform as gameplay, and on making the "no telemetry" property
enforceable rather than merely documented.

---

## 2. What changed

| # | Change | Type | User-visible? |
| --- | --- | --- | --- |
| 1 | Staff Detector `/msg` completion consent is now session-only (`transient`), so the probe can never resume sending on a later launch without a fresh opt-in | Behaviour | Yes: the toggle starts off each session |
| 2 | In-GUI explanation rewritten to state exactly what is transmitted, to whom, how often, and that server operators can see it | Text | Yes |
| 3 | Staff Detector documentation rewritten for the same disclosure | Documentation | No |
| 4 | New automated privacy guard test that fails the build if a network client, reporting SDK, webhook or `http(s)://` endpoint is added to shipped sources | Test | No |
| 5 | Unit test updated/added to assert the consent flag is never written to disk | Test | No |
| 6 | Game test assertion updated to expect the session-only behaviour | Test | No |

**Removed features: none.** No module, GUI element, setting, packet handler or gameplay behaviour was
removed. Nothing was rebranded; the GUI design is untouched apart from one help paragraph.

**Removed external communication: none existed.** No telemetry, analytics, crash reporting, update
checking, remote configuration, Discord RPC, webhook or external asset download was present to remove.
This is stated explicitly so the changelog does not imply removals that never happened.

---

## 3. File-by-file detail

### 3.1 `src/client/java/dev/donut/client/config/StaffDetectorSettings.java` (modified)

- **Line 22:** `public boolean completionChecks, rosterAlerts;` → `public transient boolean completionChecks;` plus a separate `public boolean rosterAlerts;` and an explanatory Javadoc block (lines 17–21).
- **Why:** `completionChecks` is the consent flag for the only packet the client originates on its own (`ServerboundCommandSuggestionPacket("/msg ")`, sent at `StaffDetectorController.java:242`). Previously it was persisted, so a user who enabled it once would keep sending completion probes in every future session — automatic, recurring, client-originated server communication. Marking it `transient` makes consent explicitly per-session: Gson skips the field in both directions, nothing is written to `config/donut-client/donut-client.json`, and the probe cannot start without the user enabling it again.
- **Network effect:** the probe now only ever runs in a session where the user turned it on.
- **Risk:** users who relied on the setting surviving a restart must re-enable it. There is no data-loss risk; staff rosters and all other preferences still persist.

### 3.2 `src/client/java/dev/donut/client/gui/DonutScreen.java` (modified)

- **Line 1326:** the help text under **Check /msg completions** now reads: sends one `"/msg "` tab-completion request to this server every *N* seconds; only that command prefix and a request ID are sent — never names, chat or account data; server operators can see the requests; session only, re-enable after each restart.
- **Why:** informed consent. The old text ("Sends completion requests only…") did not say who receives the request or that it is visible to the server. No widget, layout, colour, id or keybind changed; the row id stays `m14.completionChecks` so existing shortcuts and game tests still resolve it.

### 3.3 `src/client/java/dev/donut/client/staff/StaffDetectorController.java` (unchanged — reviewed)

Confirmed the probe is bounded and carries no personal data, and kept as-is:

- Fires only when `settings.completionChecks` is true (line 226) **and** the module is enabled and a connection exists (`sync`, lines 64–78).
- 8-second warm-up, minimum 6 s / default 10 s between requests, one outstanding request, 3 s deadline (lines 230–241).
- Skips entirely when the server does not expose `/msg` (line 235) or before any staff UUID is known (line 233).
- Sends `new ServerboundCommandSuggestionPacket(pendingRequest, "/msg ")` (line 242): literal prefix + negative request ID only. No names, UUIDs, chat, tokens or server address.
- Replies are matched by request ID; unrelated or expired replies are ignored (lines 174–183).
- Disabling the option clears pending state and completion evidence (lines 226–228); disconnecting clears everything (lines 288–293).

No logging of usernames, UUIDs, tokens or server addresses was added at any point.

### 3.4 `docs/staff-detector.md` (modified)

- **Lines 10–12:** step 4 now states the option is opt-in and session-only, names the exact packet and payload, names the recipient (the server you are already connected to), and warns that server software can observe the requests and may treat them as automation.

### 3.5 `src/test/java/dev/donut/client/config/StaffDetectorSettingsTest.java` (modified)

- **Line 39:** the persistence test now asserts `loaded.completionChecks` is **false** after a save/load round trip, with a comment explaining that consent is session-only.
- **Lines 69–77:** new test `completionProbeConsentIsNeverWrittenToDisk` asserts the serialized JSON contains no `completionChecks` key at all, and that a reload leaves the flag false.
- **Why:** the previous assertion encoded the old persisted behaviour; changing it is required by the new behaviour, not a way to make a failing build pass. All other assertions are untouched.

### 3.6 `src/gametest/java/dev/donut/client/gametest/StaffDetectorGuiGameTest.java` (modified)

- **Lines 40–42:** the GUI test now checks that clicking the toggle turns it on in memory **and** that the saved config does not contain it, replacing the old "did persist" expectation.

### 3.7 `src/test/java/dev/donut/client/privacy/ExternalCommunicationGuardTest.java` (new)

- Scans every `.java` file under `src/main` and `src/client` and fails if it finds: `http://`,
  `https://`, `java.net.http`, `HttpClient`, `HttpURLConnection`, `openConnection(`, `new URL(`,
  `ServerSocket`, `new Socket(`, `WebSocket`, `DatagramSocket`, `InetAddress`, `okhttp3`, `retrofit2`,
  `io.sentry`, `sentry.io`, `DiscordRPC`, `discord-rpc`, `discord.com/api/webhooks`, `mixpanel`,
  `posthog`, `bugsnag`, `firebase`, `crashlytics`.
- Also asserts that more than 100 files were scanned, so the test cannot pass vacuously on an empty or
  moved source tree.
- Deliberately scans only shipped mod sources: vanilla Minecraft authentication/multiplayer code is not
  touched, so the guard cannot be satisfied by breaking the game.
- **Negative control performed:** a temporary class containing `https://example.invalid/collect` was
  added to `src/client`, the test failed with `BUILD FAILED` naming the file and line; the file was
  deleted and the test passed again. The probe file was not committed and no longer exists.

### 3.8 Documentation (created/updated)

- `PRIVACY_POLICY.md` (new): local-first handling, local data locations, Minecraft-required traffic, the one optional communication path, and what could not be verified.
- `PRIVACY_CHANGELOG.md` (new, this file).
- `NETWORK_AUDIT.md` (updated): §7 added with the before/after inventory and the post-change re-audit result.
- `SECURITY_SUMMARY.md` (updated): reflects the final state, including session-only consent and the new guard test.
- `SECURITY_AUDIT.md` (status note added): marks the original findings as describing the pre-hardening baseline.

---

## 4. Dependency changes

**None.** No dependency was added, removed or upgraded.

| Declaration | Location | Needed for | Action |
| --- | --- | --- | --- |
| `net.fabricmc:fabric-loader:0.18.4` | `build.gradle:25` | Loading the mod into Minecraft (mandatory) | kept |
| `net.fabricmc.fabric-api:0.141.4+1.21.11` | `build.gradle:26` | Client tick/lifecycle/connection/HUD events used throughout the mod | kept |
| `org.junit.jupiter:junit-jupiter:5.11.4` | `build.gradle:27` | Tests only (`testImplementation`, not shipped) | kept |
| Minecraft 1.21.11 + mappings | Loom (`build.gradle:22-28`) | The game itself; contains the authentication and multiplayer stack | kept |
| Fabric Loom `1.14.10` | `settings.gradle` | Build plugin only, not shipped | kept |

Nothing in the dependency set exists to support telemetry or external services, so removing anything
would have broken required functionality (loading, events, tests) without improving privacy. Verifying
practicality: the mod's JAR contains no nested JARs, and the only library calls into third parties are
vanilla Minecraft/Fabric classes plus Gson (bundled with Minecraft) for local JSON.

---

## 5. Network changes, before and after

| Path | Before | After |
| --- | --- | --- |
| External HTTP/HTTPS, WebSocket, socket, DNS from mod code | Absent | Absent (guard test enforces) |
| Analytics / telemetry / crash reporting / update check / remote config | Absent | Absent (guard test enforces) |
| Discord RPC / webhooks | Absent | Absent (guard test enforces) |
| `/msg ` completion probe (`StaffDetectorController.java:242`) | Opt-in, **persisted** → resumed every session once enabled | Opt-in, **session-only**, disclosed in GUI and docs; payload unchanged (prefix + request ID) |
| Auto Totem offhand swap (`AutoTotemController.java:190`) | Vanilla action while module enabled | Unchanged |
| Inventory/item/attack/place actions | Vanilla actions while module enabled | Unchanged |
| Microsoft auth / session / multiplayer | Vanilla | Unchanged, untouched |
| BlockESP in-process generator (`VanillaOreGenerator`) | No socket, `Proxy.NO_PROXY` | Unchanged |

No new endpoint, host, SDK, permission or background task was introduced.

---

## 6. Verification performed

| Check | Command | Result |
| --- | --- | --- |
| Full clean build + all unit tests | `JAVA_HOME=/tmp/jdk21x bash gradlew clean build --no-daemon` (Gradle 9.2.1, Temurin 21.0.13.1) | **BUILD SUCCESSFUL** in 39 s |
| Unit tests | parsed from `build/test-results/test/*.xml` | **171 tests, 0 failures, 0 errors, 0 skipped, 34 classes** (baseline was 169 tests / 33 classes; +2 tests, one of them the new guard) |
| Privacy guard, positive | `bash gradlew test --tests '*ExternalCommunicationGuardTest*'` | passed |
| Privacy guard, negative control | temporary class with `https://example.invalid/collect` added to `src/client` | **failed as intended**, naming the offending file/line; probe then deleted and test passed again |
| Post-change network sweep | same `rg` set as §1 over `src/main` + `src/client` | `NONE` for every network API; no URL literal |
| Outbound packet inventory | `rg 'connection\.send\('` | exactly two call sites: `StaffDetectorController.java:242` (consent-gated probe) and `AutoTotemController.java:190` (vanilla offhand swap while module enabled) |
| JAR inspection | `jar tf build/libs/donut-client-4.0.jar` | 364 entries, **300 class files** (unchanged from baseline), 0 nested JARs, 0 signatures, 0 natives/scripts |
| JAR string scan | extracted entries scanned for `http(s)://`, `sentry`, `mixpanel`, `posthog`, `bugsnag`, `crashlytics`, `telemetry`, `analytics`, Discord webhook | only licence/font text files (`licenses/*.txt`, `assets/donut/font/ofl.txt`) |
| Build output size | `ls -l` | `donut-client-4.0.jar` 1,590,903 bytes (baseline 1,590,815 bytes; delta is the changed settings/GUI classes) |

Not verified (see §7): Fabric client game tests, actual gameplay, runtime packet capture.

---

## 7. Not verified / limitations

- **Fabric client game tests were not run.** They require a Minecraft client with a display/GPU, which
  this environment does not have. `StaffDetectorGuiGameTest` was updated to match the new behaviour and
  compiles, but its runtime execution is unverified here.
- **No runtime network capture** was performed; conclusions are static plus artifact inspection.
- **Minecraft/Fabric/Log4j/Netty/LWJGL transitive code** was not audited; it is the vanilla platform and
  was deliberately left untouched.
- **Server-side visibility** of the remaining `/msg` probe is a property of the server, not something
  the client can hide; the UI and docs now say so explicitly.

## 8. Constraints honoured

No files were deleted, no modules removed, no combat/inventory/automation features touched, no
packet handling altered, no GUI redesign, no rebrand, no configuration format change other than the
consent field no longer being serialized. Only privacy-related code, tests and documentation changed.
