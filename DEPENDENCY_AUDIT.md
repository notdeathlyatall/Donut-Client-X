# Donut Client — Dependency & Supply-Chain Audit

**Audited commit:** `9b6af733bca235a179a0eb6ad0f4d10bd2df32e1`
**Build verified with:** Temurin JDK 21.0.13, Gradle 9.2.1 (wrapper), Fabric Loom 1.14.10

---

## 1. Declared dependencies

All declarations live in `build.gradle` and `gradle.properties`. There are no other dependency blocks, catalogs, or included builds.

| Dependency | Version | Scope | Declared at | Source repository |
|---|---|---|---|---|
| `com.mojang:minecraft` | 1.21.11 | compile/runtime (provided by game) | `build.gradle:23` | Mojang (via Loom) |
| `net.fabricmc:fabric-loader` | 0.18.4 | mod implementation (provided by launcher) | `build.gradle:25` | `maven.fabricmc.net` |
| `net.fabricmc.fabric-api:fabric-api` | 0.141.4+1.21.11 | mod implementation (provided by user's mods folder) | `build.gradle:26` | `maven.fabricmc.net` |
| `org.junit.jupiter:junit-jupiter` | 5.11.4 | test only | `build.gradle:27` | Maven Central |
| `org.junit.platform:junit-platform-launcher` | 1.11.4 | test runtime only | `build.gradle:28` | Maven Central |
| `net.fabricmc.fabric-loom-remap` (Gradle plugin) | 1.14.10 | build only | `build.gradle:2`, `gradle.properties` | `maven.fabricmc.net` |
| `maven-publish` (built-in Gradle plugin) | bundled with Gradle | build only | `build.gradle:3` | Gradle distribution |

**Mappings:** `loom.officialMojangMappings()` (`build.gradle:24`).

No `implementation`/`shade`/`shadowJar` of third-party libraries exists, so **no dependency code is bundled into the mod JAR** beyond the mod's own classes and assets. The published JAR contains no embedded JARs, no native libraries, and no scripts (verified: 364 entries, 300 classes, 0 `.jar`/`.so`/`.dll`/`.dylib`/`.exe`/`.sh`/`.ps1` entries).

---

## 2. Repositories

| Repository | Where | Trust assessment |
|---|---|---|
| Maven Central | `build.gradle:10`, `settings.gradle:4` | Canonical, HTTPS |
| FabricMC Maven (`https://maven.fabricmc.net/`) | `settings.gradle:3` | Official Fabric repository, HTTPS |
| Gradle Plugin Portal | `settings.gradle:5` | Official Gradle plugin repository, HTTPS |
| Mojang / Loom-managed hosts | added by the Loom plugin | Official Minecraft distribution chain |
| Gradle distribution | `gradle/wrapper/gradle-wrapper.properties` | `https://services.gradle.org/distributions/gradle-9.2.1-bin.zip`, HTTPS, `validateDistributionUrl=true` |

No custom, personal, mirror, HTTP-only, or IP-address repositories are configured. No dependency confusion-prone internal group names are used.

---

## 3. Gradle wrapper integrity

| Item | Value |
|---|---|
| Wrapper JAR SHA-256 | `423cb469ccc0ecc31f0e4e1c309976198ccb734cdcbb7029d4bda0f18f57e8d9` |
| Official Gradle v9.2.1 wrapper SHA-256 | `423cb469ccc0ecc31f0e4e1c309976198ccb734cdcbb7029d4bda0f18f57e8d9` |
| Result | **Byte-identical to the official wrapper** |

The wrapper JAR contains only the expected `org/gradle/wrapper` and `org/gradle/cli` classes. `gradlew`/`gradlew.bat` match stock Gradle scripts; the only network-related code is the standard distribution downloader. No `curl`/`wget`/PowerShell download, `eval` of remote content, or extra bootstrap step was added.

---

## 4. Build-script review

| Check | Result |
|---|---|
| Custom tasks that execute shell commands | None |
| Custom tasks that download files | None |
| Environment-variable or credential collection | None |
| Writes outside `build/` | None (the `doLast` hook rewrites only the build-directory `fabric.mod.json`) |
| Jar manifest tampering | None; Loom generates the manifest (verified contents: Loom/mapping/Mixin versions and client-only entry list) |
| Hidden resource processing | `processResources` only expands `${version}` (`build.gradle:169`) |
| Artifact replacement | None observed; local build reproduces the release classes exactly |
| CI/CD workflows | No `.github/`, no CI configuration in the repository |

The `doLast` block (`build.gradle:51-160`) selects game-test entrypoints by parsing and pretty-printing a JSON file in `build/resources/gametest`. It is test plumbing and has no external effect.

---

## 5. Known-vulnerability review

Searched public advisories for the declared build tooling. **Fabric Loader 0.18.4 and Fabric API 0.141.4+1.21.11 have no advisories surfaced in the sources checked**; that is not proof of safety, only absence of a published advisory at audit time.

### Gradle 9.2.1 (wrapper) — advisories exist

| Advisory | Severity | Affected | Fixed | Applicability here |
|---|---|---|---|---|
| [GHSA-mqwm-5m85-gmcv](https://github.com/gradle/gradle/security/advisories/GHSA-mqwm-5m85-gmcv) — repository not disabled after retries, may resolve from another repository | High (build-time) | < 8.14.4; 9.0.0–9.2.1 | 8.14.4 / 9.3.0 | Theoretically relevant: this build uses multiple repositories. Requires an attacker able to disrupt a repository and publish a same-coordinate artifact. |
| [GHSA-w78c-w6vf-rw82](https://github.com/gradle/gradle/security/advisories/GHSA-w78c-w6vf-rw82) — repository not disabled on unknown host | High (build-time) | < 8.14.4; 9.0.0–9.2.1 | 8.14.4 / 9.3.0 | Same as above. |
| [GHSA-xwqc-3h47-hg64](https://github.com/gradle/gradle/security/advisories/GHSA-xwqc-3h47-hg64) — daemon deserialization before auth | High | < 8.14.6; 9.0.0–9.8.0 | 8.14.6 / 9.8.1 | Local co-located attacker only; not remote. |
| [GHSA-gqrr-4j89-5267](https://github.com/gradle/gradle/security/advisories/GHSA-gqrr-4j89-5267) — daemon registry trust | High | ≤ 8.14.6; 9.0.0–9.9.0 | 8.14.7 / 9.9.1 | Local attacker only. |
| [GHSA-3cfg-jpcr-gfp3](https://github.com/gradle/gradle/security/advisories/GHSA-3cfg-jpcr-gfp3) — version catalogs run as code | Critical | 7.0–8.14.6; 9.0.0–9.9.0 | 8.14.7 / 9.9.1 | **Not applicable:** the project uses no version catalog (`gradle/libs.versions.toml` absent). |

Net effect for users: these are **build-machine** concerns, not runtime concerns. They do not let the mod compromise a player's machine. They do mean that building from an untrusted network is less trustworthy than it could be.

### Other declared components

| Component | Assessment |
|---|---|
| JUnit 5.11.4 / Platform 1.11.4 | Test scope only; never shipped; not in the JAR |
| Fabric Loom 1.14.10 | Official Fabric build plugin; no advisories surfaced |
| Minecraft 1.21.11 official mappings | Mojang-distributed, accepted by Loom; mapping redistribution terms are Microsoft's, not a security issue |

---

## 6. Transitive dependencies (not independently audited)

The build necessarily pulls a large transitive closure, including (via Minecraft/Fabric):

- Log4j2 (logging), Netty (networking), LWJGL (native windowing/GL), authlib, DataFixerUpper, Brigadier, Guava, Gson, ASM/Mixin, and Mojang libraries.

These were **not enumerated version-by-version or scanned with a CVE database** in this audit. They are the standard Minecraft/Fabric runtime and are supplied by the official launcher/Fabric installer. Any vulnerability in them affects the whole Minecraft ecosystem, not specifically Donut Client. Gson is used by the mod for config/profile parsing; it is provided by Minecraft, not bundled.

**Unresolved supply-chain concern:** transitive closure unverified (see Limitations).

---

## 7. Supply-chain findings

### D-01 — LOW — No dependency verification or locking

- **Evidence:** no `gradle/verification-metadata.xml`; no `dependencyLocking` block in `build.gradle`.
- **Impact:** artifacts are not pinned by checksum, so a compromised repository/CDN or a malicious same-coordinate publication would not be detected at build time. Severity is reduced by HTTPS, well-known repositories, and the small number of direct dependencies.
- **Recommendation:** add Gradle dependency verification metadata and lock file resolution; upgrade the wrapper to ≥ 9.9.1.

### D-02 — LOW — Release artifacts are unsigned and built from a fork

- **Evidence:** no signature entries in `donut-client-4.0.jar`; README points to `Raindots/donut-client` releases while the audited repo is `notdeathlyatall/Donut-Client-X` (see SECURITY_AUDIT.md F-01).
- **Impact:** users must trust the download host. For v4.0, this audit closes the gap by reproducing the artifact: 300/300 class files byte-identical to the local build; JAR SHA-256 `e17b4611fdb4f067b60ea4bd7344aff8dae34c57cabdfecc9f64c984a4418bfa`.
- **Recommendation:** publish checksums with releases and build from the audited commit.

### D-03 — INFORMATIONAL — No shaded or embedded third-party code

- **Evidence:** `build.gradle` has no shadow/shade plugin; JAR entries contain only `dev/donut/client/**`, assets, licenses, and the mod manifest/mixin config.
- **Assessment:** a smaller supply-chain surface, and the artifact matches source exactly.

---

## 8. Dependency verdict

**No malicious, typosquatted, unexpected, or unnecessary dependency was found.** Dependency declarations are minimal and conventional. The only supply-chain concerns are hardening gaps (no verification/locking) and the fact that the build tool itself (Gradle 9.2.1) has published build-time advisories. These do not make the shipped mod unsafe to run.

| Metric | Result |
|---|---|
| Direct dependencies inspected | 5 (+2 Gradle plugins) |
| Repositories inspected | 4 (all official, all HTTPS) |
| Embedded/shaded dependencies | 0 |
| Native libraries | 0 |
| Known malicious dependencies | 0 |
| Known advisories affecting build tooling | 4 applicable Gradle advisories (build-time), 1 non-applicable critical (no version catalog) |
| Unresolved supply-chain concerns | 1 (transitive closure unverified) |
