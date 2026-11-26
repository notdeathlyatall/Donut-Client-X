# Donut Client — Network & Telemetry Audit

**Audited commit (baseline):** `9b6af733bca235a179a0eb6ad0f4d10bd2df32e1`
**Published artifact:** `donut-client-4.0.jar` (SHA-256 `e17b4611fdb4f067b60ea4bd7344aff8dae34c57cabdfecc9f64c984a4418bfa`)
**Revision 2 — 2026-11-26:** §1–§6 record the pre-change state found by the original audit. §7 records the
privacy-hardening changes, the post-change re-audit and the current inventory. Read §7 for the state of
the code as it stands now.

> **Scope note:** this document never claims zero network traffic. Minecraft authentication and
> multiplayer are network features. The property being verified is *zero unnecessary
> client-originated external communication*.

---

## 1. Scope and method

Every Java source file (`src/`, 228 files) and every reachable Git commit were searched for:

`HttpClient`, `HttpURLConnection`, `URLConnection`, `new URL(`, `URI.create`, `InetAddress`, `Socket`, `ServerSocket`, `WebSocket`, `DatagramSocket`, `openConnection`, `HttpRequest`, OkHttp, Retrofit, `http://`, `https://`, webhooks, Discord SDKs, analytics/telemetry/crash-reporting/update-check keywords, and remote-configuration patterns.

The published JAR was independently scanned: all 364 entries enumerated, strings extracted, manifest and mixin configuration inspected.

**Result: the mod contains no HTTP client, no WebSocket client, no socket client, no DNS lookup, no URL construction, and no third-party analytics/crash/update SDK.** No telemetry, update check, remote configuration, or webhook exists anywhere in the project.

---

## 2. Complete inventory of outbound communication

Only one entry is *additional* to ordinary Minecraft gameplay traffic.

| # | Path | Destination | Initiating code | Trigger | Automatic? | Data transmitted | Personal data? | Purpose |
|---|---|---|---|---|---|---|---|---|
| N-1 | `ServerboundCommandSuggestionPacket("/msg ")` (Minecraft game connection) | The server the player is currently connected to | `src/client/java/dev/donut/client/staff/StaffDetectorController.java:242` in `query()` (`:225-243`) | Staff Detector enabled **and** "Check /msg completions" enabled; after 8 s warmup, max once per 10 s, one outstanding request, 3 s timeout, requires `/msg` to exist | Opt-in only; default `completionChecks` is false | Literal command prefix `/msg ` and a request ID | No | Tab-completion probe to detect hidden staff presence |
| N-2 | `ServerboundPlayerActionPacket.SWAP_ITEM_WITH_OFFHAND` | Connected game server | `combat/AutoTotemController.java:190` | Auto Totem enabled, offhand lacks a totem, a hotbar totem exists | Only while module enabled; module never persists across sessions | Vanilla action (block pos zero, direction down) | No | Swap a totem into the offhand |
| N-3 | `ClickType.SWAP` inventory clicks | Connected game server | `combat/AutoTotemController.java:146`, `autobuild/AutoBuilderController.java:255`, `spectrebuilder/CreativeBuilder.java:96` | Automation enabled | Only while the relevant module/builder is active | Vanilla container click | No | Move selected items |
| N-4 | `useItemOn` / `useItem` / `attack` / `swing` | Connected game server | `combat/CrystalAuraManual.java:105-107`, `combat/AnchorMacroController.java:297`, `combat/TriggerbotController.java:96-97`, `spectrebuilder/CreativeBuilder.java:156,180-182`, `autobuild/AutoBuilderController.java:321-331` | User enables the module and supplies input/target | Only while active | Vanilla interaction packets | No | Gameplay actions |
| N-5 | Ordinary Minecraft connection/auth | Mojang/Microsoft + selected server | Vanilla launcher/client (not mod code) | Game launch / server join | Yes (vanilla) | Vanilla session/auth traffic | Account session handled by vanilla launcher | Not part of the mod; explicitly out of scope |
| N-6 | Local integrated server (no socket) | None — in-process only | `blockesp/VanillaOreGenerator.java:185-219` | BlockESP enabled and scanning | Yes while enabled | None | No | Vanilla chunk generation for ore prediction |

### N-6 detail (important false-positive boundary)

`VanillaOreGenerator` constructs a `MinecraftServer` subclass. It overrides `initServer()` to return `false` (`:204`), `useNativeTransport()` to `false` (`:218`), and `isPublished()` to `false` (`:219`), and passes `Proxy.NO_PROXY` (`:185`). It never calls `startServer()`, never binds a port, and never accepts connections. It uses `Services.create(new YggdrasilAuthenticationService(Proxy.NO_PROXY), scratch.toFile())` because the `MinecraftServer` constructor requires a `Services` instance; no authentication request is made on this path. Scratch data is confined to `.cache/donut-blockesp` and deleted on close (`:175`).

---

## 3. Negative results (explicitly checked, nothing found)

| Check | Result |
|---|---|
| Hard-coded hostnames/IP addresses in client code | None (the only domain-like strings in JAR strings are license/font/asset-metadata URLs) |
| HTTP/HTTPS client usage | None |
| WebSocket / raw socket / UDP client | None |
| DNS resolution calls | None (`InetAddress` appears only in the loopback test harness) |
| Webhooks (Discord/Slack/etc.) | None |
| Analytics / telemetry / crash reporting | None |
| Update checker / version endpoint | None |
| Remote configuration or feature flags | None |
| Discord Rich Presence SDK | None ("Discord Presence" is a mascot animation name at `SpectreMascotCatalog.java:126`) |
| Image/asset download at runtime | None; all textures, fonts and shaders are packaged in the JAR |
| Dynamically loaded remote content | None |
| Reflection-driven network calls | None |
| Base64/encrypted payloads that could hide endpoints | None in client code |
| Network code in Git history | Only the loopback `ServerSocket` in a test harness, present in every commit |

### Strings found inside the published JAR

The only URLs in the artifact are non-executable metadata:

- License text: `https://fsf.org/`, `https://www.gnu.org/licenses/…`, `https://openfontlicense.org`, `https://scripts.sil.org/OFL`
- Font attribution: `https://github.com/vercel/geist-font`, `https://github.com/rsms/inter`
- PNG XMP metadata inside the progress-bar textures: `https://mcicons.ccleaf.com/`, `https://lode.gg/`, `https://github.com/kuronekony4n` ("Made by …")

No class references these strings as a request target. They are text embedded in license/resource files.

---

## 4. Build-time network activity

Building is the only place the project makes network requests, and it is standard Gradle/Loom behavior:

| Destination | Initiator | Data | Notes |
|---|---|---|---|
| `https://services.gradle.org/distributions/gradle-9.2.1-bin.zip` | `gradlew` wrapper | None (download) | HTTPS, `validateDistributionUrl=true`; wrapper JAR hashes equal to the official Gradle v9.2.1 wrapper |
| `https://maven.fabricmc.net/` | `settings.gradle:3` | None | Fabric Loom plugin + Fabric Loader/API |
| Maven Central (`https://repo.maven.apache.org/maven2/`) | `build.gradle:10`, `settings.gradle:4` | None | JUnit; Loom/Minecraft transitive artifacts |
| Gradle Plugin Portal | `settings.gradle:5` | None | Plugin resolution |
| Mojang/Fabric artifact hosts used by Loom | Loom plugin | None | Minecraft jars, mappings, libraries |

No environment variables, credentials, or local files are transmitted by the build scripts. The only custom `doLast` block (`build.gradle:51-160`) rewrites `fabric.mod.json` inside the build directory to select game-test entrypoints; it performs no I/O outside `build/` and no network access.

---

## 5. Documentation links (not runtime behavior)

`README.md`, `AUTOBUILDER.md`, `TESTING.md`, and `docs/*.md` contain links to GitHub (Fabric/Litematica/SuperVanish projects), `aka.ms/MinecraftEULA`, and the upstream release page. These are documentation references only; the mod does not fetch them.

---

## 6. Assessment

- **Hidden or undocumented communication: none found.**
- **Background network activity: none.** The mod's background threads (`SessionWorker`, BlockESP worker, schematic indexer, auto-builder futures) perform computation and local file I/O only.
- **Automatic personal-data transmission: none.** The only optional server-visible probe (N-1) carries no user data.
- **Normal Minecraft multiplayer and Microsoft authentication traffic was not classified as malicious** and is handled entirely by vanilla/launcher code outside this mod.

**Network verdict (baseline): clean within the audited scope.**

---

# 7. Privacy hardening pass — before and after (2026-11-26)

## 7.1 What changed

| Change | File | Effect on network behaviour |
| --- | --- | --- |
| `/msg` completion consent is now session-only (`transient`) | `src/client/java/dev/donut/client/config/StaffDetectorSettings.java:22` | The only self-initiated request can no longer resume on a later launch without a fresh opt-in. Payload unchanged. |
| Exact disclosure of what is sent, to whom and how often | `src/client/java/dev/donut/client/gui/DonutScreen.java:1326` | None (text only) |
| Same disclosure in documentation | `docs/staff-detector.md:10-12` | None |
| Guard test against reintroducing external communication | `src/test/java/dev/donut/client/privacy/ExternalCommunicationGuardTest.java` | None (test only) |

No endpoint, host, SDK, permission, background task or dependency was added. No dependency was removed.

## 7.2 Post-change search results

The original sweep from §1 was repeated over the shipped sources after the changes:

```
rg -n 'https?://|java\.net\.http|HttpClient|HttpURLConnection|URLConnection|openConnection|HttpRequest|
       new URL\(|URI\.create|InetAddress|new Socket|ServerSocket|WebSocket|DatagramSocket|okhttp3|retrofit2|
       DiscordRPC|discord-rpc|webhook|telemetry|analytics|sentry|mixpanel|posthog|bugsnag|firebase|crashlytics'
   src/main src/client
```

**Result: no matches.** There is still no HTTP client, socket client, WebSocket, DNS lookup, URL
literal, analytics/crash/update/remote-config SDK, Discord integration or webhook anywhere in the
shipped mod. The only remaining socket API in the repository is the loopback `ServerSocket` in
`src/gametest/java/dev/donut/client/gametest/FlyMultiplayerGameTest.java:254`, which is test-only and
not packaged.

Outbound packet call sites in shipped code, in full:

| File:line | Packet | Gate |
| --- | --- | --- |
| `staff/StaffDetectorController.java:242` | `ServerboundCommandSuggestionPacket(id, "/msg ")` | Module enabled **and** completion consent enabled in this session **and** `/msg` exists **and** a staff UUID is known |
| `combat/AutoTotemController.java:190` | `ServerboundPlayerActionPacket.SWAP_ITEM_WITH_OFFHAND` | Auto Totem enabled and a hotbar totem exists |

All other interactions (`useItemOn`, `useItem`, `attack`, `swing`, `ClickType.SWAP` container clicks)
go through vanilla APIs and send ordinary gameplay packets to the same server (N-3, N-4 in §2).

## 7.3 Current inventory

| # | Path | Destination | Automatic? | Personal data? | Status after hardening |
| --- | --- | --- | --- | --- | --- |
| N-1 | `/msg ` completion probe | Connected game server | No — opt-in **per session**, off by default, not persisted | No | Retained, consent made session-only and explicitly disclosed |
| N-2 | Offhand swap | Connected game server | Only while Auto Totem is enabled | No | Unchanged |
| N-3 | Inventory `ClickType.SWAP` | Connected game server | Only while the relevant module is active | No | Unchanged |
| N-4 | `useItemOn` / `useItem` / `attack` / `swing` | Connected game server | Only while the relevant module is active and you act | No | Unchanged |
| N-5 | Microsoft/Mojang auth + session + multiplayer | Mojang/Microsoft + chosen server | Yes (vanilla) | Vanilla session traffic | Unchanged — handled entirely by Minecraft/launcher, never touched by the mod |
| N-6 | BlockESP in-process generator | None | While BlockESP scans | No | Unchanged (`Proxy.NO_PROXY`, no listener, never published) |

## 7.4 Removed external communication

**None existed, so none was removed.** No telemetry, analytics, usage tracking, crash reporting,
millisecond-level diagnostics upload, background reporting, Discord RPC/webhook, update checker,
remote configuration, external API call, asset download or third-party reporting SDK was found in the
baseline or afterwards. This section deliberately does not invent removals.

What was removed is an *automatic repetition*: the `/msg` probe previously persisted its consent and
therefore kept sending in every later session. Consent is now session-scoped.

## 7.5 Required versus optional communication

- **Required by Minecraft, not by this mod:** Microsoft login, session join/validation, multiplayer
  packets, resource packs, Realms/LAN. The mod does not intercept, disable or extend any of them.
- **Optional, user-triggered, server-facing:** the `/msg` completion probe (N-1) and the gameplay
  actions of the automation modules (N-2…N-4).
- **Client-originated third-party communication:** none.

## 7.6 Unverified after the changes

- No runtime packet capture or in-game session was performed; the environment has no Minecraft
  client, GPU or account. Conclusions are static analysis plus built-artifact inspection.
- Fabric client game tests (`runClientGameTest`) were not executed; the updated GUI assertion in
  `StaffDetectorGuiGameTest.java:40-42` compiles but is unverified at runtime.
- Minecraft/Fabric/Log4j/Netty/LWJGL transitive code was not audited and was not modified.

**Verdict after hardening: no unnecessary client-originated external communication exists in the
shipped mod.** The single optional server-facing probe is off by default, consent is per session,
and it transmits only `/msg ` plus a request ID. The property is enforced by
`ExternalCommunicationGuardTest`, which fails the build if an `http(s)://` endpoint, network client or
reporting SDK is added to the shipped sources.
