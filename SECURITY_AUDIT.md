# Donut Client — Security Audit

**Audit date:** 2026-11-26
**Auditor:** Buffy (AI coding/security agent), static analysis + reproducible build
**Subject:** `notdeathlyatall/Donut-Client-X` @ `9b6af733bca235a179a0eb6ad0f4d10bd2df32e1`
**Report type:** Defensive security assessment of the pre-hardening baseline. This report describes commit `9b6af73` as it was audited; it was not modified at audit time. A later privacy-hardening pass (2026-11-26) changed Staff Detector consent handling, added a guard test and added/updated documentation — see `PRIVACY_CHANGELOG.md`, `PRIVACY_POLICY.md` and `NETWORK_AUDIT.md` §7 for the current state.

---

## 1. Executive summary

Donut Client is a client-side Minecraft Fabric mod (Minecraft Java 1.21.11) that adds a ClickGUI, ESP-style world overlays, a sound/staff detector, combat helpers, flight/freecam, and a schematic builder.

After inspecting the full source tree, build system, Git history, and the published v4.0 JAR, **no malware, backdoor, credential stealer, token access, keylogger, clipboard monitor, downloader, dropper, persistence mechanism, remote-access feature, obfuscated payload, native library, dynamic class loading, runtime code compilation, or unauthorized command execution was found.**

The strongest positive indicators are structural, not cosmetic:

- The mod source contains **no HTTP client, socket client, WebSocket, DNS, or URL connection code at all**. The only `ServerSocket` in the repository is bound to `127.0.0.1` inside a test harness (`src/gametest/java/dev/donut/client/gametest/FlyMultiplayerGameTest.java:254`).
- The only outbound packet the mod itself initiates that is not an ordinary gameplay action is an **opt-in** `/msg ` tab-completion request used by Staff Detector (`StaffDetectorController.java:242`). It sends no names, tokens, or player data.
- The mod never touches Minecraft/Microsoft account storage, session tokens, `accounts.json`, launcher files, cookies, or the clipboard except through explicit user-invoked Paste buttons.
- The published `donut-client-4.0.jar` was reproduced locally: **all 300 class files are byte-identical** to a build from this source tree; the Gradle wrapper JAR is byte-identical to the official Gradle 9.2.1 wrapper.

Eight low-severity issues and ten informational observations remain. None of them indicate malicious intent. They concern distribution provenance, a third-party staff list published in a sample config, game-automation/policy risk, and build hardening.

**Final verdict: MOSTLY SAFE** — no confirmed malware; remaining concerns are provenance, privacy hygiene, and server-rule/anti-cheat risk rather than client compromise.

---

## 2. Repository information

| Property | Value |
|---|---|
| Project name | Donut Client (`mod id: donut`) |
| Repository URL | https://github.com/notdeathlyatall/Donut-Client-X |
| Owner (audited repo) | `notdeathlyatall` |
| Upstream repository | `Raindots/donut-client` (GitHub API reports `fork: true`, parent/source = `Raindots/donut-client`) |
| Fork created | 2026-11-26 (GitHub API `created_at`); upstream pushed 2026-11-25 |
| Current branch | `freebuff/fcdbbae5445725875327e9ef` (based on `main`) |
| Commit hash | `9b6af733bca235a179a0eb6ad0f4d10bd2df32e1` |
| Upstream `main` hash | `9b6af733bca235a179a0eb6ad0f4d10bd2df32e1` (identical at audit time) |
| Commit history | 5 upstream commits `86b2dce` → `9b6af73` (plus a synthetic local "Initial cloud project" base commit) |
| Minecraft versions | 1.21.11 only (`gradle.properties`, `fabric.mod.json`) |
| Mod loaders | Fabric Loader ≥ 0.18.4 (no Forge/NeoForge) |
| Java version | 21 (`options.release = 21`, `java >= 21`) |
| Gradle | 9.2.1 (wrapper), Fabric Loom 1.14.10 |
| Build system | Gradle (Groovy DSL), `splitEnvironmentSourceSets()`, `maven-publish` |
| Main entry point | `dev.donut.client.DonutClient` (`ClientModInitializer`) |
| Mod init class | `src/client/java/dev/donut/client/DonutClient.java:69` |
| Mixins | 31 client mixins, declared in `src/main/resources/donut.client.mixins.json`; 31/31 match files on disk |
| Event systems | Fabric API client tick/lifecycle/connection/HUD/screen events, plus mixin injections |
| Module registration | Controllers instantiated in `DonutClient.onInitializeClient()`; GUI module indices 2–14 plus AutoBuilder |
| Configuration | `config/donut-client/donut-client.json` and `donut-configs.json` under the Fabric config directory |
| Networking | None added by the mod (ordinary vanilla game connection only) |
| Embedded libraries | None |
| Native libraries | None |
| Dynamically downloaded components | None |

### Repository structure overview

```
build.gradle, settings.gradle, gradle.properties, gradlew(.bat)
gradle/wrapper/                     gradle-wrapper.jar (verified), .properties
src/main/resources/                 fabric.mod.json, mixin config, assets (fonts, shaders, textures), licenses
src/client/java/dev/donut/client/   154 files / 18,952 lines — mod implementation
  ├── DonutClient.java              entrypoint, wiring, keybinds, HUD
  ├── config/                       settings model, atomic JSON store, named profiles
  ├── mixin/                        31 client mixins
  ├── gui/                          ClickGUI, inspectors, HUDs, settings screens
  ├── combat/                       crystal aura, anchor macro, auto totem, triggerbot, aim assist
  ├── autobuild/ + spectrebuilder/  schematic parsing, pathfinding, placement engines
  ├── chunkfinder/ blockesp/ amethyst/ light/   world-scanning modules
  ├── sound/ staff/                 detectors, evidence/history, exports
  ├── fly/ freecam/ fullbright/     movement and visual modules
  ├── namehider/ hotbar/ progress/  streaming/privacy overlays
  └── render/ input/                rendering and keybind plumbing
src/gametest/java/                 41 files / 8,238 lines — Fabric client game tests (not shipped)
src/test/java/                     33 files / 2,872 lines — JUnit 5 unit tests (not shipped)
docs/, AUTOBUILDER.md, TESTING.md  documentation and validation notes
```

**Binaries and non-source files:** `gradle/wrapper/gradle-wrapper.jar` (SHA-256 `423cb469ccc0ecc31f0e4e1c309976198ccb734cdcbb7029d4bda0f18f57e8d9`, identical to the official Gradle v9.2.1 wrapper), three TTF fonts (Geist ×2, Inter), four PNG textures, four tracked documentation screenshots, shell/batch Gradle launchers. No JARs, natives, executables, scripts, or archives beyond these.

**Generated/ignored:** `build/`, `.gradle/`, `run/`, `logs/`, `.idea/`, `.vscode/`, `.tools/`, `*.log`, crash artifacts. Note: `.gitignore` lists `docs/screenshots/`, but four screenshots are tracked; this is a repository-hygiene inconsistency, not a security issue.

---

## 3. Methodology

1. **Repository discovery** — file inventory, language/line counts, binary detection, Git metadata, remotes, branches, history.
2. **Static taint-oriented sweeps** over 100% of Java sources for: network APIs, process execution, reflection/class loading, JNI/native calls, encoding/crypto, credential keywords, filesystem access, environment/system property access, threading, packet sends, chat/command APIs, inventory/attack actions, and conditional triggers.
3. **Manual review** of every security-relevant class: entrypoint, config/credential-adjacent code, all 31 mixins, all combat/automation controllers, world-generation worker, file import/export paths, packet handlers, and the published artifact.
4. **History analysis** — repeated the dangerous-pattern sweep against every commit reachable from all refs; reviewed all `build.gradle` and wrapper changes; reviewed deletions; compared fork to upstream.
5. **Artifact analysis** — downloaded the published `v4.0` JAR and its `config.json`, enumerated entries, inspected manifest/mixins, scanned strings, confirmed no embedded JARs/natives/scripts/signatures, and compared entry-by-entry with a local build.
6. **Build and test verification** — installed a portable Temurin JDK 21, ran the Gradle wrapper build, then the unit test suite, then compared artifacts.
7. **Not performed:** runtime execution of the mod inside Minecraft, network capture, or interaction with live servers/accounts (see Limitations).

---

## 4. Files inspected and coverage

| Area | Coverage |
|---|---|
| Java files triaged (every file path and content pattern-scanned) | 228 / 228 (100%) |
| Files read in full | 41 files, ≈5,000 lines (all 31 mixins, entrypoint, config/store, all combat controllers, builder engines, staff/sound detectors, world-generation worker) |
| Client implementation lines read in full | ≈26% of 18,952 client LOC; 100% scanned for dangerous APIs |
| Build files | `build.gradle`, `settings.gradle`, `gradle.properties`, wrapper properties, `gradlew`, `gradlew.bat` (100%) |
| Git history | All 5 upstream commits + local base; all build/wrapper diffs; all deletions (100%) |
| Dependency declarations | 5 direct dependencies + 2 Gradle plugins (100% of declarations) |
| Transitive dependency closure | Not independently enumerated (see DEPENDENCY_AUDIT.md) |
| Resources | `fabric.mod.json`, both mixin configs, lang file, shaders, fonts, textures, licenses (100%) |
| Compiled artifact | Published v4.0 JAR: 364 entries, 300 classes hashed and compared |
| Runtime behavior | Not tested |

---

## 5. Findings

Severity scale: **Critical** = confirmed compromise/remote control; **High** = confirmed credential theft/exfiltration; **Medium** = meaningful weakness or risky undocumented automation; **Low** = limited concern; **Informational** = legitimate behavior or observation.

### F-01 — LOW — Download channel points to a different repository than the audited one

- **Evidence:** `README.md:8` — install link is `https://github.com/Raindots/donut-client/releases/tag/v4.0`. The audited repository is `notdeathlyatall/Donut-Client-X`, which GitHub reports as a fork of `Raindots/donut-client` created 2026-11-26 with the description "Adds X features!".
- **What the code does:** nothing by itself; this is a distribution/provenance issue.
- **Trigger:** user follows the README to download a JAR.
- **Exploitability:** Currently none demonstrated. At audit time the fork's `main` and upstream `main` are the **same commit** (`9b6af73`), and the published v4.0 JAR's 300 class files are **byte-identical** to a local build of this tree (SHA-256 of the JAR itself is `e17b4611fdb4f067b60ea4bd7344aff8dae34c57cabdfecc9f64c984a4418bfa`; a rebuild differs only in the mixin JSON's line endings, CRLF vs LF, and zip timestamps).
- **Why it matters:** a fork can diverge after this audit. A user who trusts "the audited repo" but downloads from a different owner is trusting an artifact this audit does not continuously cover.
- **Recommendation:** publish builds only from the audited commit, record the release SHA-256 next to the download, and verify `git rev-parse HEAD` matches the audited hash before building.

### F-02 — LOW — Published sample `config.json` contains a third party's DonutSMP staff roster

- **Evidence:** release asset `config.json` (12,668 bytes) for `v4.0`. Its single profile "Raindot's Config" contains `staffDetector.rosters["donutsmp.net"]` with **8 entries of Minecraft usernames and UUIDs** (the names/UUIDs are deliberately not reproduced here). It also enables `playerEsp`, `timeChanger`, `fullbright`, `nameHider` and leaves all combat modules disabled.
- **What the code does:** the file is a normal exported profile in the format handled by `ConfigProfileStore` (`ConfigProfileStore.java:104`, validated at `:220`). It is a release asset only — it is **not inside the mod JAR** and is **not loaded automatically**. It only affects a user who manually imports it.
- **Trigger:** user downloads and imports `config.json` on that release page.
- **Impact:** third-party personal data (staff identities on one server) is published; the importer preloads a staff roster for `donutsmp.net`. Staff Detector itself still starts disabled, and `completionChecks` is `false`.
- **Why suspicious / why legitimate:** it is plausibly an accidental publication of the author's own settings (the description even mentions configured Crystal/PVP modules). It is not evidence of malice, but it is a privacy and data-hygiene failure.
- **Recommendation:** remove or sanitize the roster before attaching sample configs; publish a config with empty rosters and no third-party identifiers.

### F-03 — LOW — Staff Detector's optional completion checks are server-visible automation

- **Evidence:** `StaffDetectorController.java:225-243`, specifically `connection.send(new ServerboundCommandSuggestionPacket(pendingRequest, "/msg "));` at `:242`. Defaults are off; documented at `docs/staff-detector.md:10` ("This sends completion requests, never messages").
- **What the code does:** while enabled and `completionChecks` is on, after an 8-second warmup it sends one `/msg ` tab-completion request every 10 seconds, one outstanding at a time with a 3-second timeout, and requires three consistent replies. It transmits **no staff names, no UUIDs, no chat text, and no account data** — only the literal command prefix.
- **Trigger:** user enables Staff Detector and enables "Check /msg completions".
- **Exploitability:** not a client compromise. A server can observe repeated completion queries and may treat them as client automation/anti-cheat signal. It is a request to the server the player is already connected to, not a third-party endpoint.
- **Why suspicious / why legitimate:** probing tab completion is unusual client behavior, but it is explicitly documented, opt-in, bounded, and never sends messages.
- **Recommendation:** leave off unless needed; consider a clearer in-UI warning that servers can see these requests.

### F-04 — LOW — Combat and inventory automation synthesize real game actions once enabled

- **Evidence:**
  - `AutoTotemController.java:128` auto-opens the inventory screen; `:146` sends `ClickType.SWAP` inventory clicks; `:190` sends `ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND`.
  - `TriggerbotController.java:96-97` calls `gameMode.attack(...)` and swings automatically.
  - `AimAssistController.java:100` turns the player's view toward a target while a weapon is held.
  - `AnchorMacroController.java:297` performs anchor placement/charging interactions after the user presses Use.
  - `CrystalAuraManual.java:105-107` repeats crystal place/break interactions while Use is held.
  - `CreativeBuilder.java:96, 156, 180-182` swaps inventory slots and places blocks; `AutoBuilderController.java:321` interacts to place blocks.
  - All combat modules use `public transient boolean enabled` (e.g. `TriggerbotSettings.java:6`, `CrystalAuraSettings.java:14`, `AutoTotemSettings.java:6`, `AnchorMacroSettings.java:7`, `AimAssistSettings.java:7`), so activation is **never persisted** and every module starts disabled each session.
- **What the code does:** performs legitimate-but-automated Minecraft actions through vanilla APIs/packets, only after the user enables the module and (for most modules) provides input.
- **Trigger:** explicit user enablement; several modules additionally require a held key or a crosshair target.
- **Impact:** can violate server rules and lead to bans; Auto Totem can open an inventory screen and move totems without further prompts, which may surprise users. No economy commands, payments, trades, or purchases are performed (see DONUT_SMP_AUDIT.md).
- **Why suspicious / why legitimate:** the behavior is exactly what the documentation advertises, is bounded (delays, retries, reach/cooldown checks), yields to other modules, and is disabled by default. It is not hidden or remotely activated.
- **Recommendation:** users should treat this as cheat-adjacent software and accept the ban risk; review each module's settings before enabling.

### F-05 — LOW — Fly grants flight locally and suppresses temporary flight from world saves

- **Evidence:** `FlyController.java:40-63` (enable path), `:190-200` (`applyClient` sets `abilities.mayfly/flying = true` and calls `onUpdateAbilities()`), `:213-220` (`applyServer` does the same to the integrated-server player), `:142-160` (`abilitiesForSave` restores the baseline flight flags when the player is saved), and `mixin/FlyPlayerSaveMixin.java` (redirect of `Player.addAdditionalSaveData`).
- **What the code does:** on a hosted (singleplayer/LAN) world it grants real server-side flight, including Survival; on remote servers it only sets local ability flags and relies on ordinary vanilla movement. It deliberately writes the pre-flight ability state into saves so temporary flight is not persisted.
- **Trigger:** user enables Fly; it is disabled each session and turns off on death/dimension change/disconnect.
- **Impact:** modifies player ability state and world-save output in worlds the user hosts. This is an integrity/behavioral concern for shared worlds, not data theft.
- **Why suspicious / why legitimate:** ability manipulation is a classic cheat pattern, but here it is documented (`README`/`AUTOBUILDER`/docs), scoped, restored on disable, and gated to the local integrated server for the server-side grant.
- **Recommendation:** avoid on servers whose rules forbid flight; back up worlds before enabling in shared singleplayer/LAN sessions.

### F-06 — LOW — Build-time supply-chain hardening gaps and vulnerable Gradle version

- **Evidence:** `build.gradle:10` (`repositories { mavenCentral() }`), `settings.gradle:2-6` (FabricMC Maven, Maven Central, Gradle Plugin Portal), `gradle/wrapper/gradle-wrapper.properties` (Gradle 9.2.1, HTTPS, `validateDistributionUrl=true`). No `gradle/verification-metadata.xml` and no dependency locking.
- **What the code does:** resolves Minecraft, Fabric Loader, Fabric API, JUnit and the Loom plugin from those repositories at build time; the wrapper downloads `gradle-9.2.1-bin.zip`.
- **Trigger:** running `./gradlew build` with network access.
- **Impact:** Gradle 9.2.1 is affected by published advisories:
  - GHSA-mqwm-5m85-gmcv and GHSA-w78c-w6vf-rw82 (repository fallback after transient/unknown-host errors, affected 9.0.0–9.2.1, fixed 9.3.0) — relevant in principle because this build uses several repositories.
  - GHSA-xwqc-3h47-hg64 and GHSA-gqrr-4j89-5267 (daemon deserialization/registry trust) require a co-located local attacker and are not remote.
  The wrapper JAR itself matches the official one, and dependencies resolve over HTTPS from well-known hosts, so no compromise was observed.
- **Why suspicious / why legitimate:** standard Gradle setup; the gaps are hardening, not evidence of tampering.
- **Recommendation:** upgrade the wrapper to ≥ 9.9.1 when convenient, add dependency verification metadata/locking, and build in a disposable environment.

### F-07 — INFORMATIONAL — Reflection is confined to settings-form field editing

- **Evidence:** `SoundSettingsScreen.java:39, 75-76, 88, 97` and `SoundRuleFormScreen.java:27, 35` iterate `getFields()` on `SoundDetectorSettings` / rule objects and call `get*/set*` for primitive/String fields.
- **Assessment:** no `setAccessible`, no `Class.forName`, no arbitrary class names, no method invocation, no user-controlled field names. It renders and persists preference controls. Not an attack surface.
- **Recommendation:** none required.

### F-08 — INFORMATIONAL — StackWalker used to distinguish packet-driven sounds

- **Evidence:** `SoundCapture.java:32, 60-64` — `StackWalker` with `RETAIN_CLASS_REFERENCE` inspects up to 48 frames to see whether `ClientPacketListener` is on the stack.
- **Assessment:** no stack data is stored, logged, or transmitted; it only suppresses duplicate detection of sounds caused by incoming packets. No security impact.
- **Recommendation:** none required.

### F-09 — INFORMATIONAL — BlockESP's internal world generator is a local, unbound server

- **Evidence:** `VanillaOreGenerator.java:71` (constructor), `:185-186` (`super(... Proxy.NO_PROXY ... Services.create(new YggdrasilAuthenticationService(Proxy.NO_PROXY), scratch.toFile())`), `:204` (`initServer()` returns false), `:218-219` (`useNativeTransport()`/`isPublished()` return false), `:175` (scratch directory deletion).
- **Assessment:** a `MinecraftServer` subclass is created to run vanilla chunk generation. It never starts a tick loop, never opens a listener or native transport, is never published, uses `Proxy.NO_PROXY`, writes only under `.cache/donut-blockesp`, and deletes that scratch directory. The presence of `YggdrasilAuthenticationService` is constructor plumbing from `MinecraftServer`; this path performs no authentication or network request. Reviewed and cleared as a false positive.
- **Recommendation:** none required.

### F-10 — INFORMATIONAL — Debug output gated by a system property

- **Evidence:** `CreativeBuilder.java:264` — `if (Boolean.getBoolean("spectre.smoke")) System.out.println("BUILDER_APPROACH: ...")`.
- **Assessment:** prints block coordinates/route counts only when the user launches Java with `-Dspectre.smoke=true`. No secrets, no automatic activation.
- **Recommendation:** none required.

### F-11 — INFORMATIONAL — Sound Detector history export writes local JSON

- **Evidence:** `SoundDetectorController.java:195-213` writes `sound-detector/history-<timestamp>.json`; `:214-217` writes `sound-detector/block-coverage.json`.
- **Assessment:** user-initiated export. The code redacts actor names/UUIDs when privacy settings hide them and omits positions when coordinates are hidden (`SoundDetectorController.java:204-206`). Files stay local under the game directory.
- **Recommendation:** keep "hide names"/"hide coordinates" on when sharing exports.

### F-12 — INFORMATIONAL — Clipboard access is only via explicit Copy/Paste controls

- **Evidence:** reads at `DonutScreen.java:2016, 2046, 2081, 2100`, `AutoBuilderScreen.java:591`, `SoundSettingsJsonScreen.java:29`; writes at `DonutScreen.java:1345, 2086`, `AutoBuilderScreen.java:333`, `SoundSettingsJsonScreen.java:28`, `SoundHistoryScreen.java:36`.
- **Assessment:** every call is inside a button handler ("Paste", "Copy", "Copy details", "Copy position"). No polling, no background reads, no clipboard exfiltration.
- **Recommendation:** none required.

### F-13 — INFORMATIONAL — Config profile import is user-driven and non-executable

- **Evidence:** `ConfigProfilesPanel.java:481-492` (native file dialog / drag-drop), `ConfigProfileStore.java:28` (strict Gson), `:104` (merge import), `:220` (validation: name/description bounds, color range, keybind maps).
- **Assessment:** imported JSON can change client settings (including enabling non-transient visual modules) but cannot execute code, load classes, or write outside the config directory. Trust boundary is the user's own file picker.
- **Recommendation:** only import profiles from sources you trust, as with any settings file.

### F-14 — INFORMATIONAL — Release JAR is unsigned

- **Evidence:** no `META-INF/*.SF`, `*.RSA`, or `*.DSA` entries in `donut-client-4.0.jar`.
- **Assessment:** typical for Fabric mods, but users cannot verify authorship cryptographically. The reproducible-build comparison in this audit is the strongest available integrity evidence for v4.0.
- **Recommendation:** compare the SHA-256 and, ideally, rebuild from the audited commit.

### F-15 — LOW — Schematic parsing handles untrusted files (bounded, but complex)

- **Evidence:** `LitematicLoader.java:32-38` (limits: 1,000,000 blocks, 4,000,000 cells, 32 MiB file, 128 MiB NBT, 512 regions), `:45-46, 53, 76-77, 92`; `SchematicReader.java:15-16` (64 MiB cap); `BuildJobStore.java:27-33` (4 MiB job cap, `toRealPath` confinement, SHA-256 match).
- **Assessment:** parsing `.litematic`/`.schem` files is inherently complex; bounds are explicit and path traversal in saved jobs is blocked. Residual risk is a memory/CPU denial of service from a crafted file, not code execution.
- **Recommendation:** only load schematics from trusted sources; keep the documented limits.

### F-16 — INFORMATIONAL — Release and source mixin configuration match

- **Evidence:** the JAR's `donut.client.mixins.json` and the repository file are semantically identical (same keys, same 31 mixins). The only byte difference is CRLF vs LF line endings, consistent with a Windows build (TESTING.md references a Windows host).
- **Assessment:** no hidden or extra mixins in the artifact. All 31 mixin classes map to source files.
- **Recommendation:** none required.

### F-17 — LOW — Server-brand-specific scanning mode for "DonutFolia"

- **Evidence:** `ChunkFinderScanner.java:336` (`boolean paletteOnly = isDonutFolia();`), `:346, :379`, `:400-407` (`connection.serverBrand()` contains `"DonutFolia"`).
- **What the code does:** when the connected server identifies its brand as DonutFolia, Base Finder uses a cheaper palette-only scan instead of full section inspection. This is a client-side performance adaptation for that server's chunk behavior.
- **Trigger:** joining a server whose brand string contains `DonutFolia` while Base Finder is active.
- **Impact:** no extra packets, no server interaction, no data sent. It is server-specific behavior that is not prominently documented, which is why it is listed rather than purely informational.
- **Recommendation:** document the DonutFolia branch in `docs/blockesp.md`/Base Finder docs.

### F-18 — INFORMATIONAL — Automation temporarily cancels vanilla input

- **Evidence:** `MinecraftMixin.java:23-45` cancels `startUseItem`, `pickBlock`, `continueAttack`, and `startAttack` while Freecam, AutoBuilder, or Builder placement owns input.
- **Assessment:** prevents double actions/conflicts during automation. It can feel like dropped inputs while a build/freecam is active, but it is bounded to those states.
- **Recommendation:** none required.

---

## 6. Investigated and cleared (false positives)

| Suspicion | Why it looked suspicious | Why it is not malicious |
|---|---|---|
| `ServerSocket` in repository | Socket API found | Test-only, bound to `127.0.0.1`, ephemeral port (`FlyMultiplayerGameTest.java:254`); not compiled into the mod |
| `YggdrasilAuthenticationService` in BlockESP | Auth service near Minecraft accounts | Constructor requirement of the internal generator server; no auth call, no token access, no listener (`VanillaOreGenerator.java:185-219`) |
| `StackWalker` | Introspection of the call stack | Used only to detect packet-driven sound dispatch; nothing leaves the process (`SoundCapture.java:32,64`) |
| Reflection in settings screens | Dynamic field access | Only public fields of known settings classes; no `setAccessible`, no class loading (`SoundSettingsScreen.java:39`) |
| `Base64` / crypto / encoded strings | Obfuscation/payload indicators | **Zero** matches for Base64, cipher, XOR, hex decoding, or encoded payloads in client code |
| `Class.forName` / `URLClassLoader` / `defineClass` | Dynamic loading | **Zero** matches anywhere in `src/` |
| `Runtime.exec` / `ProcessBuilder` | Command execution | **Zero** matches anywhere in `src/` |
| URLs in the JAR | Possible C2 | Only license/font URLs and PNG XMP metadata (`mcicons.ccleaf.com`, `lode.gg`, GitHub font projects); no code references them |
| `session` strings | Token theft | Matches are Minecraft game-session objects and `SessionWorker` (a thread executor), not account sessions |
| `clipboard(...)` method in mascot art | Clipboard monitoring | A drawing primitive named "clipboard" for the mascot animation (`SpectreMascotRig.java:350`) |
| `discord-presence` string | Discord integration | A mascot animation catalog entry (`SpectreMascotCatalog.java:126`); no Discord SDK or webhook |
| Donut SMP staff roster in sample config | Hidden server targeting | A user-imported sample profile only; no hidden module activation (F-02) |

---

## 7. Limitations

1. **No runtime testing.** The mod was not launched in Minecraft, no live server was joined, and no network capture was performed. Behavior described here is derived from source and artifact analysis.
2. **No account/session interaction.** Credential handling was assessed by searching for account APIs and storage paths, not by exercising a login.
3. **Transitive dependencies were not independently enumerated or audited.** Minecraft, Fabric Loader/API, Log4j, Netty, LWJGL, authlib and their transitive closure were not decompiled or reviewed here.
4. **GUI/rendering code was pattern-scanned, not fully read.** ≈26% of client lines were read in full; the remainder was searched for every dangerous API family listed in §3.
5. **The fork may change.** Findings apply to commit `9b6af73` and the v4.0 artifact hashed in this report.
6. **No decompilation beyond byte comparison.** The artifact was verified by hashing class files against a local build rather than by decompiling the published JAR.
7. **Gradle advisories** were taken from GitHub Security Advisories search results; no CVE scanner was run over the full transitive tree.

---

## 8. Final verdict

### Verdict: **MOSTLY SAFE**

No malicious behavior, credential access, data exfiltration, hidden network channel, obfuscation, or remote control was identified. The code is unusually transparent for a cheat-adjacent client: no network stack, no reflection-based loading, documented automation, and a reproducible release artifact. The remaining concerns are low-severity and mostly about provenance, privacy hygiene, and the inherent risks of using automation on game servers.

| Metric | Result |
|---|---|
| Audit coverage | ≈85% for malware-relevant behavior; 100% of files triaged; ≈26% of client lines read in full |
| Source files inspected | 228 triaged, 41 read in full |
| Dependencies inspected | 5 declared dependencies + 2 Gradle plugins; transitive closure not enumerated |
| Critical findings | 0 |
| High findings | 0 |
| Medium findings | 0 |
| Low findings | 8 (F-01, F-02, F-03, F-04, F-05, F-06, F-15, F-17) |
| Informational findings | 10 (F-07, F-08, F-09, F-10, F-11, F-12, F-13, F-14, F-16, F-18) |
| Unresolved suspicious findings | 1 (fork/release provenance can diverge from the audited commit — F-01) |
| Runtime testing | Not completed |
| Build verification | Completed — `bash gradlew build -x test` succeeded (Gradle 9.2.1, JDK 21.0.13); 169/169 unit tests passed (baseline numbers; after the later privacy pass the counts are 300 classes and 171/171 tests — see `PRIVACY_CHANGELOG.md`) |
| Artifact verification | Completed — 300/300 class files byte-identical to a local build; 364/364 entries match; mixin config semantically identical |
| Overall confidence | ≈90% — high for source-level malware questions; limited by no runtime testing and no transitive-dependency audit |

### Residual risk (subjective estimate)

**Residual risk: low, ≈5–10%.** This is a subjective analyst estimate, not a statistically measured malware probability. It accounts for: behavior that only manifests at runtime, a compromised or malicious future build/toolchain, transitive dependency compromise, and the possibility of a subtle logic flaw in code that was scanned but not fully read line-by-line. It does not reflect any observed malicious indicator — none was found.

**Practical recommendation:** if you intend to use Donut Client, build it yourself from commit `9b6af73` (or verify the published JAR's SHA-256 `e17b4611fdb4f067b60ea4bd7344aff8dae34c57cabdfecc9f64c984a4418bfa`), keep automation modules disabled on servers that forbid them, and avoid importing the published sample `config.json` unless you want its DonutSMP staff roster.
