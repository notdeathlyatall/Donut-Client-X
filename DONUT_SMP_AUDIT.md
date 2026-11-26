# Donut Client — Donut SMP Functionality Audit

**Audited commit:** `9b6af733bca235a179a0eb6ad0f4d10bd2df32e1`
**Question:** does Donut Client contain hidden economy automation, payments, item transfers, auction/shop automation, hidden command execution, remote configuration, or server-specific credential collection targeting Donut SMP?

---

## 1. Answer in one paragraph

**No economy automation, payment commands, auction/shop logic, trades, purchases, balance queries, or hidden command execution were found.** The client is a generic Fabric utility mod. It contains **zero** references to `/pay`, `/ah`, `/auction`, `/shop`, `/baltop`, `/sell`, `/buy`, `/trade`, `/order`, `/bazaar`, or any economy keyword. The only Donut SMP-specific elements are (a) a **staff roster for `donutsmp.net` inside the published sample `config.json`** (not in the JAR, not auto-loaded) and (b) a **performance branch in Base Finder when the server reports the brand `DonutFolia`**. Neither touches money, items, or commands.

---

## 2. What the client can send to a server

| Capability | Implementation | User gate | Economy impact |
|---|---|---|---|
| Ordinary movement/rotation | Vanilla input | Player | None |
| Block place/break | `gameMode.useItemOn` / `useItem` (`CrystalAuraManual.java:105`, `AnchorMacroController.java:297`, `CreativeBuilder.java:156-182`, `AutoBuilderController.java:321`) | Module enabled + aim/input | None directly; changes world state |
| Attack entities | `gameMode.attack` (`TriggerbotController.java:96`) | Module enabled + crosshair target + weapon cooldown | None |
| Inventory clicks | `handleInventoryMouseClick` with `ClickType.SWAP` (`AutoTotemController.java:146`, `AutoBuilderController.java:255`, `CreativeBuilder.java:96`) | Module enabled | Moves items **within the player's own inventory**; no container/shop interaction |
| Offhand swap | `ServerboundPlayerActionPacket.SWAP_ITEM_WITH_OFFHAND` (`AutoTotemController.java:190`) | Auto Totem enabled | Moves one totem to offhand |
| Chat/command | **None.** The only command-related packet is a tab-completion request for the literal prefix `/msg ` (`StaffDetectorController.java:242`) | Staff Detector + completion checks (default off) | None; sends no chat message and no command |

There is **no code path that sends chat messages, executes server commands, clicks slots in a server-provided shop/auction GUI, or interprets GUI titles as prices**. Inventory automation is restricted to the player's own `inventoryMenu`; the creative builder additionally requires `instabuild` (creative) and a singleplayer server (`CreativeBuilder.java:55-56`).

---

## 3. Server-specific behavior

### 3.1 `donutsmp.net` staff roster in the published sample config

- **Where:** release asset `config.json` for `v4.0` (not inside `donut-client-4.0.jar`).
- **Content:** profile "Raindot's Config" with `staffDetector.rosters["donutsmp.net"]` containing **8 Minecraft usernames and UUIDs**. Names/UUIDs are intentionally not reproduced in this report.
- **Effect if imported:** the Staff Detector roster for `donutsmp.net` is pre-populated. Staff Detector remains **disabled**, `completionChecks` is **false**, `showHud` is true, and `chatAlerts`/`vanishAlerts` are true but only act while the module is enabled.
- **Risk:** third-party personal data was published; a user importing the file inherits a staff watchlist. No automation or data transmission results.
- **Also enabled in that profile:** `playerEsp`, `timeChanger`, `fullbright`, `nameHider`. No combat/economy module is enabled; combat modules use `transient` flags and cannot be enabled by config at all.

### 3.2 `DonutFolia` server-brand branch

- **Where:** `chunkfinder/ChunkFinderScanner.java:336`, `:346`, `:379`, `:400-407`.
- **Behavior:** if `connection.serverBrand()` contains `"DonutFolia"`, Base Finder switches to a palette-only scan for amethyst/activity detection instead of iterating every section. This is a CPU optimization matched to that server's chunk/palette behavior.
- **Network effect:** none. No extra packets, no chunk requests, no server queries. It only changes how already-received client data is scanned.
- **Why it is listed:** it is an undocumented server-specific branch, so users should know it exists.

### 3.3 Per-server settings

- Sound Detector supports saved per-server profiles keyed by the server address (`SoundDetectorController.java:182-188`), and Staff Detector keeps separate rosters per server address. Both are local settings files. No server is contacted to resolve them.

---

## 4. Module-by-module assessment (economy and automation relevance)

| Module | Behavior | Enabled by default | Automatic actions | Could spend currency / transfer items? |
|---|---|---|---|---|
| Crystal Aura | Repeats crystal place/break while Use is held, with delays | No (`transient`) | Yes, while enabled and aiming | No. Places/blows up crystals the player owns; no economy calls |
| Anchor Macro | One/two respawn-anchor cycles; optional cover block | No (`transient`) | Yes, after a Use press on a valid anchor | No. Consumes anchors/glowstone from inventory, no trades |
| Auto Totem | Moves a totem to offhand; can auto-open inventory | No (`transient`) | Yes, while enabled | No currency; moves totems within own inventory |
| Triggerbot | Auto-attacks valid target under crosshair | No (`transient`) | Yes, while enabled | No |
| Aim Assist | Smoothly turns view toward players | No (`transient`) | Yes, while enabled and holding a weapon | No |
| Fly | Local/hosted flight | No (`transient`) | No (movement only) | No |
| AutoBuilder | Builds a selected schematic with vanilla placements | No (Start required) | Yes, after explicit Start | No purchases; uses player's own materials; creative "Get Materials" needs creative mode |
| Base Finder / BlockESP / Amethyst / Light Debug / ESP | Read received world data and render markers | No / visual defaults off | Background scanning | No |
| Sound Detector | Observes received sound/block/entity events, alerts, optional local export | No | Passive observation | No |
| Staff Detector | Observes player info, spectator reports, invisible entities; optional `/msg ` completion probes | No | Passive; optional 10 s completion probe | No |
| Name Hider / Hotbar / Progress Bar / Fullbright / Freecam / Time Changer | Visual/privacy/camera | No or visual-only | Visual only | No |

**None of the modules reads a shop, auction, balance, or trade menu, and none constructs a chat command.**

---

## 5. Hidden or remote activation checks

| Check | Result |
|---|---|
| Modules enabled by default | No. Combat/automation flags are `transient` (never persisted) and default `false`. `SoundDetectorSettings.Rule.enabled` defaults true, but that is a per-rule filter flag, not a module |
| Config file can enable automation | No for combat/movement modules (transient). Visual modules can be enabled via profile import |
| Remote configuration | None; no network channel exists |
| Hidden module activation from another module | No cross-module enabling; controllers coordinate only to *yield* (e.g. Auto Totem pauses Crystal Aura during transfers) |
| Username/server/date-conditional behavior | No code branches on the player's username or real-world date. Server address is used only as a settings key; server brand only for the `DonutFolia` scan optimization |
| Scheduled background commands | None. Only tick handlers and local computation workers |
| Auto-payment / auction bidding / shop buying | None present |

---

## 6. Risks specific to Donut SMP (and similar servers)

1. **Anti-cheat / rule enforcement (Low–Medium in practice, not a client vulnerability).** Fly, combat automation, Auto Totem, schematic building, and ESP-style overlays are commonly prohibited. Enabling them can get an account banned. They are opt-in and documented, but the client is cheat-adjacent by design.
2. **Staff Detector probes are server-visible (Low).** Repeated `/msg ` completion requests can be observed by the server and may look like automation. They are off by default and never send a message.
3. **Published staff roster (Low, privacy).** The sample config exposes 8 staff identities for `donutsmp.net`; import it only if you want that roster.
4. **No server-side exploit is claimed.** Nothing in this audit demonstrates a Donut SMP vulnerability, economy exploit, or server compromise. All behavior is client-side and uses ordinary vanilla packets.

---

## 7. Donut SMP verdict

**No hidden economy automation, automatic payments, unauthorized item transfers, hidden command execution, background auction activity, hidden chat triggers, remote configuration, or server credential collection was found.** The Donut SMP-specific footprint is limited to a locally stored staff roster in a sample profile and a client-side scan optimization keyed on the `DonutFolia` brand string.

| Metric | Result |
|---|---|
| Economy/command strings found | 0 |
| Chat-sending code paths | 0 |
| Economy-related modules | 0 |
| Item-moving code paths | Own-inventory swaps and offhand swap only |
| DonutSMP-specific code branches | 2 (config roster; `DonutFolia` scan mode) |
| Remote configuration | None |
| Risk rating for Donut SMP use | **Low security risk; high rule/policy risk if automation modules are used** |
