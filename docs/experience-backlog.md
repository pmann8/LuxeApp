# Luxe Companion App — Experience Fix & UX Backlog

> Status note (2026-11-19, confirmed by owner):
> - **Working in daily use:** 3D-printed dock shell A, microphone auto-timer (`PumpDetector`), grind drift chart (`Andamento`), double-tap-to-wake (`dt2w.sh`), 80% charge cap (`charge-cap.sh`), and phone DB cleanup.
> - **Verified on owner's ES601EU unit:** Frother milk jug markings are **MIN 65 ml / MAX 235 ml** (not 200 ml).
> - **Focus of this backlog:** Experience, visual polish, navigation, data accuracy, and core dial-in usefulness. **Do not implement items until prioritized.**

---

## 0. Design System & Inspiration (Cross-Cutting)

- [ ] **Gather visual & interaction references before redesigning screens:**
  - Pull UI/UX patterns from Mobbin (e.g. via Claude's Mobbin MCP) and specialty coffee / roaster apps.
  - Explore https://libraries.dev/metal for brushed-metal / machined-hardware touches that echo the ES601EU stainless-steel chassis (currently only `steelDisc` / `steel()` in `app/src/main/java/com/luxe/companion/ui/components/Components.kt`).
  - Use Claude's `/design` skill when reworking cards, Beans library, Coach, and Recipes.
  - Keep Mi A2 Lite (Snapdragon 625, Android 10 / API 29) performance constraints in mind: prefer `graphicsLayer`, lightweight `Canvas` draws, and pre-rendered assets over real-time blur or heavy runtime 3D rendering.

---

## 1. Wake-Up Experience & Sensors

Files: `app/src/main/java/com/luxe/companion/ui/screens/ShelfScreen.kt`, `MainActivity.kt`, `kiosk/DockLight.kt`

- [ ] **Signature wake-up animation (Shelf -> Home):**
  - *Current:* `MainActivity.kt` simply crossfades `ShelfScreen` away in `250 ms`.
  - *TODO:* Design a sophisticated, appliance-grade wake animation on tap-to-wake / DT2W (metallic sheen, crema bloom, staged entrance choreography).
- [ ] **Explore Proximity Sensor wake-up (`Sensor.TYPE_PROXIMITY`):**
  - *Current:* `DockLight.kt` only registers `Sensor.TYPE_LIGHT` (LTR579).
  - *TODO:* Test the Mi A2 Lite proximity sensor range/responsiveness and explore a touchless hand-wave-near-notch wake gesture from Shelf mode (with debounce so steam or shadows do not false-trigger).

---

## 2. Home — Drink Cards

Files: `app/src/main/java/com/luxe/companion/ui/screens/MainScreen.kt`

- [ ] **Redesign `DrinkTile` layout so title & cup icon breathe:**
  - *Current:* `DrinkTile` places `Txt(name)` and `CupGlyph` in the same `Row` with zero spacing, squeezing longer titles (e.g., `Americano singolo`) right against the cup and wasting card area.
  - *TODO:* Rework card layout, visual depth (metallic/glass details), and spacing so cards feel crafted instead of basic.
- [ ] **Differentiate vessel icons across every drink & size:**
  - *Current:* `cupLayers(d)` returns the exact same icon for all 3 Americanos (`.80f`), all 4 Froth styles (`.50f Milk + .22f Foam`, even though `recipeLayers` differentiated them), and both Cold-Pressed sizes.
  - *TODO:* Give every size (Single / Double / Quad) and style (Americano water-to-espresso ratio, Froth foam depth, Iced/Cold Brew glass) a distinct, immediately readable vessel silhouette and fill.

---

## 3. Brew Guide & Machine Intelligence

Files: `app/src/main/java/com/luxe/companion/ui/screens/BrewScreen.kt`, `audio/PumpDetector.kt`, `audio/PumpProbe.kt`, `data/BrewPrefs.kt`

- [ ] **Auto-advance Step 2 (`Macina`) -> Step 3 (`Pressa`) via microphone grinder detection:**
  - *Current:* `GrindDial` works well, and `PumpProbe` / `PumpDetector` listens for the 50 Hz brew pump on `TimerScreen` only. `BrewScreen` steps advance only by tapping.
  - *TODO:* Capture 2-3 real grind cycles on the ES601EU, build a `GrindDetector` tuned to burr/motor acoustics (distinct from the 50 Hz pump), and automatically advance Step 2 -> Step 3 when grinding starts and cleanly stops (keeping manual tap as fallback).
- [ ] **Animated / 3D-style step guides on idle or `?` help button:**
  - *Current:* Steps on `BrewScreen.kt` and `RecipeScreen.kt` are text-only.
  - *TODO:* Add a `?` help trigger (and optional idle reveal) showing a lightweight animated visual / 3D-style schematic of the ES601EU highlighting which side/button to touch and the exact motion (side grind dial, orange-dot portafilter lock twist, tamper-to-funnel press, steam wand down). Prefer pre-rendered Lottie / WebP / Canvas animations for 60 fps on Snapdragon 625.
- [ ] **Research Espresso <-> Americano grind relationship ("golden rule"):**
  - *Current:* `BrewPrefs.kt` stores `mine.<scope>.<drinkId>` completely independently per drink (e.g., Espresso can sit at 17 while Americano stays at 13).
  - *TODO:* Investigate official Ninja behavior and `r/NinjaLuxeCafe` consensus on whether Americano tracks Espresso's grind (with or without a step offset) given ES601EU Americano pulls an espresso puck + hot-water bypass, and surface a smart sync/suggestion if a reliable rule holds.

---

## 4. Shot Log, Andamento & Full Beverage History

Files: `app/src/main/java/com/luxe/companion/ui/screens/LogScreen.kt`, `CoachScreen.kt`, `MainActivity.kt`, `data/db/LuxeDatabase.kt`

- [ ] **Increase shot list row size and touch targets:**
  - *Current:* `ShotRow` is `44.dp` tall with `13.sp` text across 6 cramped columns, making it hard to tap the intended shot.
  - *TODO:* Move to taller, easy-to-tap rows/cards (`>= 58-64.dp`) with clear visual hierarchy.
- [ ] **Display which coffee bag/bean was used in BOTH log rows and shot detail:**
  - *Current:* `ShotEntity.beanId` is stored in Room, yet neither `ShotRow` (`LogScreen.kt`) nor `CoachScreen.kt` header/chips show the coffee name when inspecting a shot.
  - *TODO:* Show the bean name (and roast age at brew time if known) prominently on every log entry and on the shot detail screen.
- [ ] **Add explicit Back navigation from shot detail (`CoachScreen`) to the Log:**
  - *Current:* Opening a shot navigates to `coach/{shotId}` with no Back button; the user must tap `"Salva nel registro"` or re-tap the left `NavRail`.
  - *TODO:* Add clear back navigation and separate inspecting a historical shot from rating a fresh one.
- [ ] **Fix `Andamento` (`DriftChart`) text size & legibility:**
  - *Current:* Axis bounds, date labels, legend (`11.sp`), and footer (`12.sp`) in `DriftChart` are too small to read comfortably on the dock.
  - *TODO:* Enlarge chart typography, clarify axis/point values, and make the chart readable from normal kitchen distance.
- [ ] **Track history of ALL beverages & recipes (not just timed espresso shots):**
  - *Current:* Only `TimerScreen.stopShot()` inserts into `shot`. Recipes like Cappuccino only appear under `"Con latte"` if `"Guida e timer"` was used and timed; completing a recipe with `"Fatto"` or making Filter / Cold Brew / Froth / Hot Water / Matcha / Hot Cocoa logs nothing.
  - *TODO:* Add a Room migration (v5) for full beverage/recipe history so every drink prepared on the machine is logged, with clear filters separating Espresso dial-in logs from general drink/recipe history.

---

## 5. Dial-In Coach & Core Tasting Flow

Files: `app/src/main/java/com/luxe/companion/data/Coach.kt`, `ui/screens/CoachScreen.kt`, `ui/screens/TimerScreen.kt`, `docs/espresso-americano-community-analytics-spec.md`

- [x] **Fix the misleading yield/crema warning and support grams (`g`) natively:** *(done 2026-12-07: yield in grams everywhere; judged against the median of the last weighed shots of the same drink + strength once there are 3; before that only a yield well under the preset is flagged)*
  - *Current:* `Coach.kt` flags `OVER_YIELD` whenever `yieldMl > target * 1.15` (`> 25.9 ml` for a `22.5 ml` Single) and prints `coach_note_over` (*"Nel bicchiere la crema gonfia il volume: pesare in grammi e piu preciso"*). Because the owner already weighs in grams (scale `ml = g`) and single extractions on this unit consistently yield `>= 27 g`, this warning fires falsely on every shot.
  - *TODO:*
    - Support weighing in grams (`g`) directly on `YieldCard` (`TimerScreen.kt`) and drop the crema-in-glass nag when weighing by mass.
    - Re-calibrate Single-basket yield expectations against real ES601EU behavior (reconciling `docs/espresso-americano-community-analytics-spec.md` with observed `27+ g` single pulls, e.g., machine-calibrated baseline or realistic tolerance rather than flagging every shot as wrong).
- [ ] **Design a genuinely useful Coach strategy (lightweight AI + local analytics):**
  - *Current:* `Coach.kt` is a rigid rule tree with a single `25-30 s` window; recommendations often feel awkward or unhelpful for the core dial-in loop.
  - *TODO:* Design a **hybrid Coach**:
    - Compute deterministic local stats (per-basket time windows, flow rate, rolling bean stats, grind sensitivity slope).
    - Feed full structured context into a **lightweight Gemini Flash-Lite call** (reusing `BuildConfig.GEMINI_KEY` and the ~2 s pattern proven in `PuckCheck.kt`): active bag metadata, bag's recent shot history, current shot timings (pre-infusion, main run, first drip), weighed yield (`g`), grind used vs `RECOMMENDED`, strength, `_h06`, puck check verdict (if taken), and taste rating.
    - Return clear, specific, non-repetitive next-step guidance with a sensible offline rule-based fallback.
- [ ] **Redesign `CoachScreen` UI (pre-taste state + distinct taste icons):**
  - *Current:*
    1. Right panel sits empty with a single muted placeholder line until a taste is tapped.
    2. All 3 `TasteButton`s (`Acido`, `Equilibrato`, `Amaro`) render the **exact same circular icon**.
  - *TODO:*
    - Create 3 distinct, immediately expressive icons for `Acido`, `Equilibrato`, and `Amaro` (preserving the tactile selection animation).
    - Show useful pre-taste telemetry in the right panel right away (bean used, timing vs window, flow rate, delta vs previous/best shot on this bag), then transition into taste-driven coaching once rated.

---

## 6. Care & Maintenance

Files: `app/src/main/java/com/luxe/companion/ui/screens/CareScreen.kt`, `docs/es601eu-manual-facts.md`

- [ ] **Add Day-0 baseline (install/start date) & elapsed-day tracking:**
  - *Current:* Filter, Clean, and Descale show `"Non registrato"` / `"Non ancora registrata"` until logged — no elapsed days since Day 0 or countdowns.
  - *TODO:* Store an editable Day-0 date on first install, count days elapsed since Day 0 / last service, and show clear progress/cadence rules for Water Filter (60 days), Clean cycle, Descale (factoring in water hardness `hd 0-5`), and periodic care (burr brushing, shower screen), clearly distinguishing manual indicator-driven rules from day-based reminders.
- [ ] **Add interactive step-by-step maintenance guides:**
  - *Current:* Only `11.sp` one-line summaries on `CareScreen.kt`.
  - *TODO:* Build dedicated walkthrough guides (steps, checklists, optional timers) for:
    1. **Ciclo di pulizia (`CLEAN`)** (~6 min)
    2. **Decalcificazione (`DESCALE`)** (~90 min, including M+ Classic flush & `PURGE`)
    3. **Sostituzione filtro dell'acqua** (soak, 2-month dial, install, reset counter)
    4. *(Optional)* Burr brushing & shower-screen cleaning.

---

## 7. Recipes, Frothing & Community

Files: `app/src/main/java/com/luxe/companion/ui/screens/RecipeScreen.kt`, `data/machine/MachineFacts.kt`, `data/machine/CommunityAdvice.kt`, `MainActivity.kt`, `res/values/strings.xml`

- [x] **BUG FIX — Correct Milk Jug MIN/MAX values & audit all ES601EU specs:** *(jug part done 2026-12-07: fixed 65/235 ml in `MachineFacts`, tap-to-cycle chip removed, MAX handled for the 240 ml latte; VERIFY audit still open)*
  - *Root cause of `MIN lattiera 200 ml` on Cappuccino (`150 ml`):* `JUG_MIN_OPTIONS` in `RecipeScreen.kt` cycled up to `200` and persisted `jug.min=200` in Room.
  - *Owner-verified hardware fact on ES601EU:* Frother jug markings are **MIN 65 ml / MAX 235 ml**.
  - *TODO:* Update default/built-in jug limits to **65 ml MIN / 235 ml MAX** (check EU vs US regional differences, clear/migrate stale `200` setting), verify single-variant milk math (e.g. Cappuccino single = 75 ml >= 65 ml MIN), and audit all other `VERIFY` items in `MachineFacts.kt` and `docs/es601eu-manual-facts.md` so no wrong machine facts remain.
- [ ] **Make `Doppio` / `Singolo` recipe toggle prominent:**
  - *Current:* Two small standard pills tucked at the top-right of the steps column in `RecipeScreen.kt`.
  - *TODO:* Redesign into a high-visibility segmented switch directly tied to recipe quantities and glass preview.
- [ ] **Show actual ES601EU Froth dial icons & foam-level visuals:**
  - *Current:* Froth steps only show text (`"Monta: schiuma densa"`), without showing which of the 4 physical icons on the machine dial matches.
  - *TODO:* Draw vector replicas of the **4 physical Ninja Luxe froth icons** (`Latte caldo`, `Schiuma sottile`, `Schiuma densa`, `Schiuma fredda`) and display the matching icon + foam level visual on every froth step and Milk tile.
- [ ] **Fix Recipe <-> Espresso (`Guida e timer`) round-trip navigation:**
  - *Current:* Launching `"Guida e timer"` from Cappuccino step 2 navigates to `BrewScreen` -> `TimerScreen` with no way back to Cappuccino; when the shot finishes, only `"Controlla il puck"` and `"Valuta il gusto"` appear, and saving taste dumps the user onto `LogScreen`.
  - *TODO:* Treat `vm.recipeFor != null` as a proper sub-flow of the parent recipe:
    - Show a persistent `"<- Torna a <Ricetta>"` back affordance on `BrewScreen` and `TimerScreen`.
    - When `TimerPhase.DONE` and `vm.recipeFor != null`, promote **`"Torna a <Ricetta> · passo successivo"`** as the primary CTA (auto-advancing to step 3, the milk step), keeping Puck / Taste as optional secondary actions that return to the recipe instead of `LogScreen`.
- [ ] **Expand Community Recipes & overhaul recipe UI:**
  - *Current:* Only 6 community recipes in `CommunityAdvice.kt` with a minimal UI.
  - *TODO:* Curate a broader catalog of real Ninja Luxe community drinks (Espresso Tonic, Shakerato, Cortado, Affogato, Dirty Chai, Pistachio/Caramel/seasonal drinks, more Cold Foam & Matcha drinks) and completely redesign recipe cards & detail layouts.
- [ ] **Add `"Apri sul telefono"` (Send recipe to Pixel over local Wi-Fi):**
  - *Current:* `PuckServer.kt` only serves puck photo uploads.
  - *TODO:* Reuse the local LAN HTTP server + QR flow so tapping `"Apri sul telefono"` on a recipe lets the Pixel scan a QR to open a styled mobile recipe view (or redirect directly to the source recipe URL).

---

## 8. Coffees / Beans — "Coffee Library" Redesign

Files: `app/src/main/java/com/luxe/companion/ui/screens/BeansScreen.kt`, `data/db/LuxeDatabase.kt`

- [ ] **Turn `BeansScreen` into a visual Coffee Library showcase:**
  - *Current:* Utilitarian 3-column layout with a narrow `200.dp` text-only list and `8.dp` indicator dots.
  - *TODO:* Put coffee bags center stage with rich, visually distinct bag cards (roaster, origin, roast level, tasting notes, custom color/artwork or optional bag photo uploaded via the Pixel QR server, freshness status) inspired by specialty coffee libraries, making browsing and switching beans feel tangible and curated.

---

## 9. Embedded Companion Web App (Pixel Browser UI)

Files: `app/src/main/java/com/luxe/companion/puck/PuckServer.kt`

- [ ] **Align the LAN web app design with the main Luxe app:**
  - *Current:* `PuckServer.kt` serves minimal inline HTML (`system-ui`, flat `#15181b` page, plain button, unstyled `/` check page) that does not match the dock app's visual language.
  - *TODO:* Restyle all served pages (puck upload flow, `/` status page, and future `"Apri sul telefono"` recipe views) to match Luxe's real design system — synced Dark Steel / Nordic Light theme, frosted-glass surfaces, brushed-steel accents, Plus Jakarta Sans / DM Sans typography (served locally over LAN if needed), crisp camera preview, upload progress, and clean confirmation/verdict feedback.

---

## 10. Ninja Luxe Café Mini (`ES301` / `ES351` / `ES352`) Follow-ups

Files: `docs/luxe-mini-facts.md`, `data/machine/MachineProfile.kt`, `data/machine/MachineFacts.kt`, `guide/GuidePhotos.kt`

- [ ] **Verify printed Mini / Mini Plus PDF manuals (`docs/luxe-mini-facts.md`):**
  - Confirm `1–60` grind range, regional Single/Luxe basket box contents, hidden menu `_h01`–`_h08`, jug MIN/MAX ml lines, and filter levelling rules; clear `VERIFY` markers.
- [ ] **Add confirmed regional Mini drinks (currently deferred):**
  - If confirmed in the official manual, add **Café Crema** (EU `ES352`, ~18 g → ~150 ml) and **Triple Espresso** (~27 g Luxe basket) to `MachineFacts.kt` and `WebDataExport`.
- [ ] **Mini visual assets (`GuidePhotos` & clips):**
  - Discover official SharkNinja CDN image IDs (`ES301_*`, `ES351_*`) and canonical Getting Started video URLs; capture/bundle optional step clips.
- [ ] **Mini audio calibration (`PumpDetector` & `GrindDetector`):**
  - Record real shots and grinds on a Mini unit to verify pre-infusion timing (hand-timed `"total − 10 s"` estimate) and tune the 60-step burr grinder acoustic threshold.
