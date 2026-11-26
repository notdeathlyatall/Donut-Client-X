# Donut Client — Privacy Policy

**Applies to:** `notdeathlyatall/Donut-Client-X`, mod version 4.0, Minecraft Java 1.21.11
**Last updated:** 2026-11-26 (privacy hardening pass)
**Nature of the software:** a client-side Fabric mod. It runs inside your own Minecraft client, on your own computer.

This policy describes what the code actually does. It was written from a line-by-line review of the
source and verified against a clean build of the mod; it is not a promise about future versions.
Where something could not be verified, it is listed in [§9](#9-what-could-not-be-verified).

---

## 1. Summary

Donut Client is **local-first**. It has no telemetry, no analytics, no usage tracking, no crash
reporting, no automatic diagnostics upload, no Discord integration, no webhook, no update checker,
no remote configuration, and no external API client of any kind.

The only network connections that exist while you play are the ones Minecraft itself makes: the
Microsoft/Mojang login your launcher performs, and the connection to the multiplayer server you
joined. The mod adds no connection of its own and contacts no third party.

There is exactly **one** request the mod can originate that is not an ordinary gameplay action: the
Staff Detector's optional `/msg` tab-completion probe. It is off by default, it is only active in the
session where you switch it on, and it carries no personal data ([§5](#5-remaining-optional-communication)).

---

## 2. What stays on your computer

All of the following is written to local files or kept in memory. None of it is uploaded, reported,
or shared by the client.

| Data | Where it lives | Notes |
| --- | --- | --- |
| Module settings, keybinds, colours, HUD layout | `config/donut-client/donut-client.json` (Fabric config directory) | Plain JSON, readable and editable by you |
| Named configuration profiles | `config/donut-client/donut-configs.json` | Created only when you save a profile |
| Staff Detector staff lists | inside the config file, grouped per server address | Usernames/UUIDs you typed in yourself; never sent anywhere |
| Sound Detector rules and saved server preferences | inside the config file | Local only |
| Sound Detector exports, block coverage | `<game dir>/sound-detector/*.json` | Written only when you press an export button |
| BlockESP scratch world data | `<game dir>/.cache/donut-blockesp` | Local, deleted when the generator closes |
| AutoBuilder build jobs and logs | `<game dir>/autobuilder/…` | Local |
| Screenshots / crash reports | Standard Minecraft locations | Produced by Minecraft, not by the mod |

Nothing in the mod reads your Microsoft account, launcher profiles, `accounts.json`, access tokens,
session tokens, cookies, browser data or clipboard history. Clipboard access happens only when you
click a **Copy** or **Paste** button that you can see.

---

## 3. What Minecraft itself transmits

This part is not controlled by Donut Client and is required for the game to work at all. It is listed
here so the policy is not misleadingly narrow.

1. **Microsoft authentication.** When you log in, the Minecraft launcher exchanges your Microsoft
   account credentials for a Minecraft session token with Microsoft/Mojang services. This happens in
   the launcher, before any mod loads. Donut Client never touches this exchange.
2. **Session validation.** The client presents its session token to the authentication servers when
   joining an online-mode server, and to Mojang's session service for skin/profile data. Again, this
   is vanilla behaviour.
3. **Multiplayer.** While connected, your client continuously exchanges normal gameplay packets with
   the server you chose: movement, chat you type, inventory actions, chunk requests, and so on. The
   server operator can see everything the game normally reveals, including your IP address,
   username, UUID, and gameplay actions.
4. **Realms / LAN / resource packs.** If you use Realms, LAN discovery, or server resource packs,
   Minecraft's own networking handles it.

Disabling these would break Minecraft. The mod does not, and must not, interfere with them.

---

## 4. What the mod never does

Verified by scanning all 228 source files and the built JAR:

- No HTTP or HTTPS client, no `URL`/`URLConnection` usage, no WebSocket, no raw socket, no UDP, no
  DNS lookup, no hard-coded endpoint. There is not a single URL literal in the mod's Java sources.
- No analytics, telemetry, event tracking, session recording, A/B testing, or feature-flag service.
- No crash reporting or diagnostic upload (Sentry, Bugsnag, Crashlytics, Firebase or similar).
- No Discord Rich Presence, no Discord/Slack/Matrix webhooks.
- No update checker, version endpoint, announcement feed, or remote configuration.
- No background downloader, asset fetcher, or dynamically loaded remote content.
- No reading of account files, tokens, cookies, keystrokes, screenshots, or clipboard history.
- No process execution, no dynamic class loading, no reflection-driven network access.
- No hidden activation based on your username, UUID, server, or date.

These absences are now enforced by an automated test
(`src/test/java/dev/donut/client/privacy/ExternalCommunicationGuardTest.java`) that fails the build if
a future change adds a network client, a known reporting SDK, a webhook, or an `http(s)://` endpoint to
the shipped sources.

---

## 5. Remaining optional communication

### Staff Detector — "Check /msg completions"

- **What it contacts:** the Minecraft server you are already connected to. Nothing else.
- **Why it exists:** the feature tries to detect staff members who are hidden from the tab list by
  comparing `/msg` tab-completion results with the visible player list.
- **What is transmitted:** a vanilla `ServerboundCommandSuggestionPacket` containing the literal
  prefix `/msg ` and a request ID. No staff names, no UUIDs, no chat text, no account data, no
  server address.
- **When it happens:** only while Staff Detector is enabled **and** you enabled "Check /msg
  completions" in the current session, and only after an 8-second warm-up. At most one request every
  6–120 seconds (default 10 s), one outstanding request at a time, 3-second timeout. If the server
  does not offer `/msg`, nothing is sent.
- **Can it be disabled?** Yes — it is off by default. Turning the toggle off stops requests
  immediately and discards pending/inferred evidence.
- **Is consent remembered?** No. The setting is deliberately session-only (`transient`), so the probe
  can never start sending again on a later launch without you switching it on again.
- **Can the server tell?** Yes. Server software can observe tab-completion requests. Some servers may
  treat repeated completion queries as automation.

### Everything else

All other outbound packets the mod can produce are ordinary vanilla actions performed on your behalf
after you enable a module: attacking, using items, moving items in your own inventory, swapping to the
offhand, and placing blocks. They go to the same server you are playing on and contain nothing beyond
what vanilla would send for the same action. See `NETWORK_AUDIT.md` for the full inventory.

---

## 6. Features removed or changed during privacy hardening

No telemetry, analytics, crash reporting, update checking, webhook, or Discord integration was found
to remove — the mod never contained any. Rather than inventing removals, the hardening pass:

1. Made the one consent-based network feature (the `/msg` completion probe) **session-only**, so it
   cannot transmit on a later launch without a fresh opt-in.
2. Rewrote its in-GUI explanation to state exactly what is sent, to whom, how often, and that server
   operators can see it.
3. Made the absence of external communication **enforceable** with the guard test described above.

Details, file by file, are in `PRIVACY_CHANGELOG.md`.

---

## 7. Configuration and transparency

- Every setting is a plain JSON field you can open, read, edit, back up, or delete. There is no
  hidden or encrypted configuration.
- No privacy-relevant option was removed, because there were no telemetry/reporting options to
  remove. The only network-related option is the Staff Detector completion toggle described above.
- Export/import is always a button you press, and files stay where you save them.
- The client does not present itself as "fully offline": Minecraft login and multiplayer need the
  network, and this mod runs inside Minecraft.

---

## 8. Sharing data yourself

Some features produce files you may choose to share: Sound Detector history exports, block coverage
reports, AutoBuilder logs, screenshots. Those files can contain player names, coordinates, or server
details. The client redacts names/coordinates in Sound Detector exports when the corresponding
privacy options are enabled, and Name Hider redacts staff names in on-screen output — but once you
send a file to someone, that is your decision, not the client's.

---

## 9. What could not be verified

- **Runtime network capture was not performed.** The findings come from static analysis of all
  sources plus inspection of the built JAR, not from packet capture during gameplay (no Minecraft
  client, GPU or account was available in the audit environment).
- **Minecraft, Fabric, Log4j, Netty, LWJGL and their transitive dependencies were not audited.** They
  are trusted as part of the vanilla/Fabric platform; the mod adds no networking library of its own.
- **The multiplayer server is outside this policy.** Whatever a server does with the data the game
  sends it is governed by that server's rules.
- **Future versions may differ.** This policy covers the commit described above. Re-check
  `PRIVACY_CHANGELOG.md` and the guard test when updating.

---

## 10. Verifying these claims yourself

```bash
# No network client, no endpoints in shipped sources:
rg -n 'https?://|HttpClient|HttpURLConnection|WebSocket|ServerSocket|DatagramSocket|InetAddress' \
   src/main src/client

# No telemetry/reporting SDKs in the built mod:
unzip -p build/libs/donut-client-4.0.jar '*.class' | strings | rg -i 'sentry|mixpanel|posthog|firebase|webhook'

# The privacy guard test:
./gradlew test --tests '*ExternalCommunicationGuardTest*'
```

See also: [NETWORK_AUDIT.md](NETWORK_AUDIT.md) · [SECURITY_SUMMARY.md](SECURITY_SUMMARY.md) ·
[PRIVACY_CHANGELOG.md](PRIVACY_CHANGELOG.md)
