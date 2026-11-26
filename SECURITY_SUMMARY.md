# Donut Client — Security & Privacy Summary (plain language)

**Bottom line: no malware was found, and the client has no telemetry, analytics, crash reporting or
outside reporting of any kind. It is a cheat-style Minecraft mod, not spyware. It was reviewed,
privacy-hardened, rebuilt and re-tested; it remains "mostly safe," with a few things you should know
before installing it.**

_Last updated: 2026-11-26, after the privacy-hardening pass._

## What was checked

- All 228 Java source files, the build scripts, the Gradle wrapper, the Git history, and the published `donut-client-4.0.jar`.
- Every way the mod could talk to the internet, read your files, run commands, hide code, or steal accounts.
- A clean rebuild of the mod, compared against the published file.
- A second, post-change network audit, plus a new automated test that fails the build if anyone adds an outside connection later.

## What is safe

- **No spying.** The mod does not read your Microsoft/Minecraft account, passwords, tokens, cookies, browser data, or clipboard (except when you click "Paste"). It has no keylogger and no screenshots.
- **No telemetry of any kind — and it is now enforced.** There is no analytics, usage tracking, crash reporting, diagnostic upload, update checker, remote config, webhook or Discord code. A new unit test (`ExternalCommunicationGuardTest`) scans the shipped sources and fails the build if an HTTP client, socket, reporting SDK or `http(s)://` endpoint is ever added.
- **No hidden internet traffic.** Apart from the one optional probe below, the mod only sends the ordinary Minecraft packets that your own actions would send anyway, to the server you are playing on. It contacts no third party, and there is not a single URL in its Java code.
- **No hidden code.** No obfuscation, no base64 payloads, no downloads, no native files, no dynamic class loading, no process execution, and no code that activates based on your username, server, or date.
- **The download matches the source.** A rebuild from the source produced 300 compiled classes byte-for-byte identical to the published v4.0 JAR. The Gradle wrapper matches the official Gradle release exactly.
- **Your settings never leave your computer.** Configs, staff lists, sound rules and exports are plain local files. Nothing is uploaded.

## What changed in the privacy pass

1. **The Staff Detector `/msg` probe is now session-only.** Before, once you enabled it, the setting was saved and the client would keep sending `/msg ` tab-completion requests every 10 seconds in every future session. Now the consent is not written to disk at all: the probe is off every time Minecraft starts, and it only runs in the session where you switch it on.
2. **The GUI and docs now say exactly what it sends** — only the literal prefix `/msg ` and a request ID, to the server you are already on, never names, chat, account data or server addresses — and warn that server operators can see the requests.
3. **A permanent guard test** makes the "no telemetry" property a build requirement rather than a promise.

Nothing else was removed or disabled, because there was no telemetry, analytics or external reporting to remove. No module, keybind, setting or gameplay behaviour was taken away, and no dependency was added or dropped.

## What to be careful about

1. **Download source.** The README links to a different GitHub account (`Raindots/donut-client`) than the repository audited here (`notdeathlyatall/Donut-Client-X`, a fork of it). At audit time they were the same code, but that can change. Verify the file hash if you can.
2. **The sample `config.json` on the release page contains a real DonutSMP staff list** (8 usernames and UUIDs). Don't import it unless you want that list; it also switches on a few visual modules.
3. **This is a cheat client, and cheating has consequences.** Fly, triggerbot/kill aura, aim assist, auto totem, ESP and auto-building can get your Minecraft account banned on servers that forbid them. These modules are off by default and don't activate themselves, but once enabled they really do act for you.
4. **Staff Detector can be noticed.** Its optional `/msg ` completion checks send requests to the server every 10 seconds while enabled. It never sends messages, but servers may see the requests and may treat them as automation.
5. **Building the mod needs network access** to Gradle and Fabric/Maven. The build tool version has some published security advisories; they affect the build computer, not people playing with the finished mod.

## What could not be checked

- The mod was not run inside Minecraft, no server was joined, and no network traffic was captured. Findings come from reading all the code, inspecting the built file, and running the automated tests.
- The Fabric client game tests (which need a real Minecraft window and GPU) were not executed; the one updated GUI assertion compiles but was not run here.
- The libraries Minecraft itself uses (Fabric, Log4j, Netty, LWJGL) were not audited one by one.

## Build and test results (this pass)

| Check | Result |
| --- | --- |
| `bash gradlew clean build --no-daemon` (JDK 21, Gradle 9.2.1) | **BUILD SUCCESSFUL** |
| Unit tests | **171 passed, 0 failed, 0 errors, 0 skipped** (34 test classes; baseline was 169/33) |
| Privacy guard test | Passed; verified with a deliberate violation, which failed the build as intended |
| Post-change network sweep | No network API, no URL literal, no reporting SDK in shipped sources |
| JAR inspection | 364 entries, 300 class files, 0 nested JARs, 0 natives, 0 signatures; only licence/font text mentions URLs |

## Verdict

**MOSTLY SAFE, and now privacy-hardened.** No credential theft, backdoor, hidden networking,
telemetry or malicious behaviour was found. The remaining concerns are about where you download it
from, a leaked staff list in a sample config, and the ban risk that comes with using automation on
game servers.

If you want maximum safety: build it yourself from the audited commit, keep automation modules off,
and don't import the sample config.

Full details: [PRIVACY_POLICY.md](PRIVACY_POLICY.md) · [PRIVACY_CHANGELOG.md](PRIVACY_CHANGELOG.md) · [SECURITY_AUDIT.md](SECURITY_AUDIT.md) · [NETWORK_AUDIT.md](NETWORK_AUDIT.md) · [DEPENDENCY_AUDIT.md](DEPENDENCY_AUDIT.md) · [DONUT_SMP_AUDIT.md](DONUT_SMP_AUDIT.md)
