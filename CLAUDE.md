# Luxe companion app

A personal Android app that lives permanently docked next to a Ninja Luxe Café Premier
**ES601EU** (bought on Amazon EU). It helps the owner pick a drink, remember and tune
settings per bean, check the puck before and after brewing, and follow recipes.
Single user, no backend, not for the Play Store.

Status (2026-11-11): first vertical slice built, nothing committed. Git repo initialised.
Kotlin + Jetpack Compose, single activity, min/target SDK 29, Room (AGP 8.13.2,
Kotlin 2.2.0, Gradle 8.13, JDK 17, compileSdk 36). `./gradlew assembleDebug` passes.
Done: theme (both palettes, bundled fonts, glass/steel/pills/rail/notch inset), home drink
picker, brew guide with grind dial, manual shot timer that saves shots to Room, Beans
section (2026-11-11: current bean, freshness ring, per-bean _h06, grind per drink, bean
list, new bag / switch / edit / delete with the manual's switching steps), shelf mode
(2026-11-12: clock overlay after 10 min idle, screen off after 12 h, light-sensor brightness).
Running on the Mi A2 Lite (release build, both themes, full timed shot checked;
`docs/screenshots/device_*.png`). The phone ships at 480 dpi (760 dp wide), so
`MainActivity` scales Compose density to keep the 829 dp design width. Install the
release build (`./gradlew assembleRelease`, R8 on, signed with the debug key): cold start
~1.2 s vs ~3.9 s debug; timer holds 60 fps (gfxinfo "janky" % is inflated by Android 10's
bogus input-latency flag; check "Frame deadline missed" instead). Phone has no screen
lock since the 2026-11-12 wipe (was a PIN).
2026-11-12 (afternoon): shot log + grind drift chart ("Andamento"), dial-in coach, recipes
(official card with double/single variant, community recipes under their own pill),
filter/froth/hot-water guides, Care with hidden-menu reference, puck check with the QR upload
server. All checked on the phone in both themes except the drift chart with real data (needs ≥ 2
shots) and the Gemini verdict (no key yet). Not built: microphone pump detection, recipe-mode
shots for café au lait / cold brew (no filter timer).
2026-11-12 (evening, owner feedback): puck screen shows one photo at a time with a dark floating
pill ("Aggiungi il dopo" / "Vedi il prima"); recipe steps fill the column (open step sized to its
text, others share the rest, bigger type when ≤ 5 steps); coach shows the lever as tiles (strength
ratios / LO-M-HI / grind arrow / kept settings) with shorter copy and taller taste buttons. Gemini
key can be built in: `gemini.key=…` in `local.properties` → `BuildConfig.GEMINI_KEY` (a key typed on
the dock overrides it; the field hides when one is built in). Pump-sound data collection started
(see Pump probe below); detection itself not built.
grind drift chart, filter/froth/hot-water guides, Gemini.
**Nothing below is final unless listed under "Decided".** The owner said explicitly that
everything is still open.

## Code map

- `app/src/main/java/com/luxe/companion/data/machine/MachineFacts.kt`: every machine
  value (drinks, doses, outputs, ratios, grind 1–25, _h06). `CommunityAdvice.kt` holds the
  community 25–30 s window, kept separate on purpose.
- `data/db/LuxeDatabase.kt`: Room tables `bean`, `shot`, `setting` (key/value: theme,
  strength per drink, and the per-coffee keys below).
- `data/BrewPrefs.kt`: grind and _h06 temperature belong to the coffee, not the brew:
  "my grind" and the machine's RECOMMENDED per bean and drink, temperature per bean
  (scope = active bean id, "none" before any bean; first-slice keys read as fallback).
  The first bean added inherits the "none" grind values; `bag.<id>` marks when the
  current bag went in (settling: 3 espresso shots, not set for the first bean).
- `ui/screens/BeansScreen.kt`: overview + editor (New / Bag / Edit / Switch). Roast date
  may be "non indicata" (`roastEpochDay = -1`, supermarket bags). The 2026-11-12 wipe
  emptied the app: Mokador (no roast date, LO, single espresso 15, machine 9) must be
  re-entered.
- Shelf mode (`MainActivity` + `ui/screens/ShelfScreen.kt` + `kiosk/DockLight.kt`):
  `dispatchTouchEvent` stamps every touch; after 10 min the shelf (clock, date, bean,
  last shot, usual drink) fades in over the open screen and the first touch only wakes it
  (whole gesture swallowed). A running shot timer counts as use. Layout drifts ±14×±9 dp
  once a minute (LCD retention). After 12 h `Kiosk.sleep`: `lockNow()` is refused (the
  admin was provisioned with no policies; `force-lock` added to `device_admin.xml` only
  applies after re-provisioning), so it clears keep-screen-on and the system's 60 s
  timeout turns the screen off; power button wakes straight into the app.
  Brightness from the LTR579 light sensor, t = log10(lux+1)/3: in use 0.40→1.0, shelf
  0.03→0.30 (backlight 0–255; at ~1 lux: 137 in use, 23 on the shelf).
  Test: `am start … --ei shelf_s 15 --ei sleep_s 60` (until restart), `--ez shelf true`.
  Double-tap-to-wake: `/proc/tp_wakeup_gesture` exists (0 by default);
  `tools/dock/dt2w.sh` sets it to 1 at boot (installed 2026-11-12 as `/data/adb/service.d/luxe-dt2w.sh`; physical double tap not tested remotely).
- Room is at v7 (migrations: v2 `shot.recipeId`, v3 `puck` table, v4 `shot.mainStartS`, v5 `puck.issue`, v6 `shot.doseG`, v7 `shot.grindMax` for 25- vs 60-step grinders). Keep adding migrations, never
  destructive fallback: the owner's log lives there.
- Ninja Luxe Café Mini (`ES301`) & Mini Plus (`ES351`, `ES352` = EU/UK with hot water) support (2026-12-19; sources and
  VERIFY list in `docs/luxe-mini-facts.md`, checked against Ninja's ES301UK / ES350UK guides and product pages):
  three `MachineModel` entries, `grindMax = 60` (`grindNudgeClicks = 2`, `@60` BrewPrefs keys, Room v7 `shot.grindMax`).
  Baskets: EU/UK ES301 double only, EU/UK Mini Plus single + double, US/CA Minis double + Luxe (`hasLuxeBasket`), no
  quad. Filter: EU/UK 175 / 235 ml in the double basket (tamped), US 6–12 oz (10–12 oz Luxe); sizes shown as volumes.
  No americano on any Mini; hot water only on ES352. Brew temperature = TEMP/STRENGTH button; hidden menu shifts
  (_h06 froth temp, _h07 hardness, _h08 froth volume on Mini Plus): `MachineProfile.codes()` rewrites full-size texts,
  Care shows the Mini rows and how to open the menu (ES301: hold DESCALE; Plus: MENU). ES301 manual-wand steps follow
  IB301 (PRE-HEAT, STEAM/BREW valve, 5–7 / 8–12 s). Minis hide the setup guide and the water filter card (full-size
  procedures). Renders: `-Pscreens=m301eu_care,m352eu_froth_go,m301us_filter,…` (prefix `m<model><eu|us>_`).
- Log + coach (`LogScreen.kt`, `CoachScreen.kt`, rules in `data/Coach.kt`): timer → "Valuta il
  gusto" → coach for that shot; any log row reopens it. Coach order from the manual: match
  recommended grind → strength → _h06, one step at a time (it looks at earlier shots of the same
  bean+drink with the same taste); directions only in the labelled community tip. Grind step (2026-11-12 night): uses the machine's RECOMMENDED as last entered
  (for the newest shot of that bean+drink) and checks direction vs taste (1 fine–25 coarse; sour wants finer,
  bitter coarser): agreeing → "Vai a N, più grosso/fine", conflicting → "Il gusto dice l'opposto". Balanced saves
  `good.<scope>.<drink>` and makes that grind "my grind". Notes: settling, beans > 20 days,
  yield > 20 % off preset, swinging yields.
- Recipe screen "Si riempie" (2026-12-11, owner chose R3/R4 on https://claude.ai/artifact/4MxyAcZqQECTydGU9PdhFR): left a
  372 dp panel with the glass big (`StagedGlass` in Vetrina: per-layer fill, dashed outlines for layers still to pour,
  amber glow on the layer the open step pours, a pour stream while it fills). It opens full ("Ecco il risultato · tra N s
  si svuota", 5 s ring) until 5 s pass, the panel is tapped or a step is done; then it empties and each step pours its
  layers (`pourSteps` in RecipeScreen maps layer → step per recipe; unknown recipes pour at the last step). Tags above the
  glass: the steps still to pour ("2 · caffè, ora", "5 · latte"). Right: the steps as a list (done ticked, open card with
  Indietro + amber action inside, upcoming numbered), scrolls with a bottom fade when it runs over; no dots. Froth guides
  keep the jug. `RecipeScreen(startStep)` for screenshots (`aulait_fill`, `brownsugar_fill`).
- Recipe mode of the brew guide (2026-12-12, owner: "I cannot go back to the cappuccino"): a recipe's "Guida e timer" sets
  `vm.recipeFor`; the guide then lists steps 2–6 only (the recipe's own first step fitted the basket), shows "← <recipe>" in the
  header (pops back), and the timer's main action after the shot is "Torna: <recipe>" (taste moves to a Ghost; the puck check is
  not offered there). Back on the recipe (`vm.recipeBack`) it opens on the step after the espresso, no showcase. Renders
  `brew_recipe`, `timer_recipe`.
- Coach applies its step (2026-12-12, owner: it suggested intensity • and the next guide still showed ••): for the newest shot of a
  coffee+drink, "Salva e imposta" writes the lever to the settings the guide reads (grind → `grind.mine.<scope>.<drink>`, intensity →
  `strength.<drink>`, temperature → `temp.<scope>`) and says so above the button; an older shot reopened from the log only saves the taste.
- Recipes (`RecipeScreen.kt`): official card (double default, "Singolo" scales milk ×0.5); the jug
  lines are fixed at MIN 65 / MAX 235 ml (`MachineFacts.JUG_*`, owner-measured 2026-11-19): below
  MIN froth the minimum and pour only what the recipe needs, above MAX (double latte 240) stop at MAX.
  The old `jug.min` setting is ignored (a stale `200` may still sit in the DB);
  community recipes in `CommunityAdvice.RECIPES` (pill "Community"). Each carries a `CommunityRecipe` (base drink, milk
  for the double, tile tag, source label, URL); `espressoBase`/`baseMilk` read it, the "Singolo" toggle shows only for
  an espresso-double base (the manual has no single cold-pressed). 19 recipes since 2026-12-11: the owner's first batch
  of 13 from the Antigravity catalogue (`community-recipes-catalog.md`, Reddit, unverified): cortado, marocchino, mocha,
  latte miele e cannella, caramel macchiato, affogato, caffè shakerato, freddo cappuccino, spanish latte, espresso tonic,
  dirty chai (cold), London fog (HOT WATER tea, no coffee), plus Ninja's own "Silk iced oatmeal cookie latte" (sharkninja.com
  REC16130, cold-pressed double; labelled "Sito Ninja · non dal manuale"). Rule kept for them: flavourings go in the cup,
  only milk/cream in the jug. Deferred (second batch): cookie butter (spread in the cup), white mocha, pistachio, dirty
  matcha, proffee, espresso martini, maple latte/cappuccino, cheesecake foam, and the three Luxe-filter drinks (Vietnamese,
  salted caramel over ice, pumpkin cream: filter sizes per style still VERIFY). Second batch added 2026-12-21 (17, total 36):
  cookie butter, white mocha, iced pistachio, dirty matcha, proffee, espresso martini, maple sea salt, cheesecake foam,
  Vietnamese iced (Cold Brew base), salted caramel over ice (Over Ice base), pumpkin cream and sweet cream cold brew
  (Cold Brew base), lavender oat, cinnamon dolce, iced mocha, café flat white, Irish cream. Spreads/pudding/pumpkin/caramel
  stay out of the jug (in the cup, or folded into the foam in a cup after frothing). A filter base hides the recipe where
  `MachineProfile.supports` lacks the style; `espressoBase` ignores filter bases. `RecipeScreen.pourMap` and the glass's
  layer count go to machine.json (`pours`, `glassLayers`): the web reads its pours from there and `recipes.test.ts` checks
  its glasses against them; `CommunityRecipesTest` checks pours fit the steps on the phone. Shared custom drinks: a saved
  drink's summary has "Condividi" (QR + link `…/Luxe/#drink=<b64url {"v":1,…stored JSON}>`, `MyDrinks.shareCode` /
  `mine.ts shareCode`, shared vector in `MyDrinkShareTest` / `mine.test.ts`); the web opens the link on a preview
  (`ImportDrink`) with "Aggiungi alle mie bevande"; the phone app cannot open links (no deep link). Glasses in `recipeGlass` (`Layer.label`
  names a layer its colour does not: miele, tonica, chai…), layer → step in `pourSteps`. Home shows Community as a
  sideways row over the whole width (`CommunityRow`, owner chose C1 on the 4MxyAc… canvas): columns of two tiles,
  3.4 columns in view, both edges fade while there is more, a steel knob pages on, progress bar + "N ricette · scorri".
  Renders: `-Pscreens=home_community,rc_cr_cortado,…` (every new recipe at its third step). The same screen runs the
  filter / froth / hot-water guides (manual steps; filter has a "Dose misurata" stepper,
  `filter.dose.<drink>`). "Guida e timer" sets `vm.recipeFor` so the shot logs `recipeId`.
- Care (`CareScreen.kt`): keys `care.filter|clean|descale` (epoch day), `care.hd`, `care.h0N`;
  rows of the hidden menu tap to record what is set on the machine; _h06 follows the bean.
- Puck (`puck/PuckServer.kt`, `puck/PuckCheck.kt`, `PuckScreen.kt`): timer → "Controlla il
  puck". Server on port 8765 only while the screen is open; QR = `http://<wlan ip>:8765/p/<token>`,
  one-time token per stage, 15 min TTL, JPEG only ≤ 8 MB, page shrinks to 1600 px in the
  browser. Photos in `filesDir/pucks`, rows in `puck` (before-photo attached to the shot when the
  timer saves it). On-device checks = photo quality only (exposure, sharpness); Gemini
  (models tried in order with time limits: `gemini-3.1-flash-lite` 25 s, `gemini-3.5-flash` 45 s,
  `gemini-flash-latest` 45 s, two rounds, thinkingLevel low; measured on a real puck photo: lite ~2 s, 3.5 Flash
  12–200 s under load; `gemini-2.5-flash` is closed to new keys). Works end to end (2026-11-12, verdict in a few s) gives the puck verdict. Key built in from `local.properties`
  (present since 2026-11-12) or typed on the dock. A failed call adds a "Verdetto Gemini non disponibile:
  <reason>" line. After photos send the shot's time, first drip, yield and taste as context. Tested from
  the Mac with curl (upload, 410 on reuse). One test puck row from 2026-11-12 remains in the DB.
- Microphone timer (2026-11-12 night, `audio/PumpDetector.kt`): the pump hums at 50 Hz, ~40 dB over the
  room and clear of a podcast. Goertzel at 50 Hz vs 35/65 Hz and vs the room's 50 Hz floor, 100 ms hops,
  3 frames to switch. Tuned and unit-tested on the two recorded shots (`PumpDetectorTest`, reads
  `tools/dock/audio/`, skips if absent): edges within 0.1–0.3 s. Each shot: ~1.3 s pump pulse, ~9 s pause
  (pre-infusion), main run. The timer starts on the first pulse, a run ≥ 5 s that stops ends the shot,
  `shot.mainStartS` (Room v4) stores when the main run began; the coach and the 25–30 s window use the
  main run (hand-timed shots: total − 10 s, marked estimated). "Avvia a mano"/Stop remain. Americano (2026-12-18, owner: the timer stopped right after the water): the same pump pours the hot
  water first, so on an americano a long run before any pulse is the water (`pumpRun` → WATER, once); the next pump
  start restarts the clock ("Americano: prima l'acqua…") and the espresso after it ends the shot. Web mirrors it (`pump.ts`). Not yet tried
  live on the machine.
- Grinder ear (2026-12-09, untuned, backlog item "auto-advance Macina → Pressa"): `audio/GrindDetector.kt`.
  The grinder is loud steady broadband noise, unlike the 50 Hz pump and unlike speech. Every 100 ms: level of the
  sample-to-sample difference (treble; cuts 50 Hz ~34 dB) vs the room's floor (quieter fifth of the last 10 s).
  On: +15 dB with the last 6 frames within 6 dB (steady); off: under floor +7 dB for 5 frames; a run ≥ 2 s counts.
  Thresholds are guesses (synthetic tests only, `GrindDetectorTest`). Brew guide step 2 (Macina) opens the mic via
  `PumpProbe(prefix = "grind")` (now generic over a `MicDetector`): a row on the open card shows "In ascolto della
  macina" / "Macino… N s" and a level meter; a full grind heard ending moves to step 3 with a haptic. Tapping on
  still works and marks "next". Recordings `grind_<ms>.wav` + `.json` (grind_on/off + next) kept when the grinder
  was heard or Next tapped; `tools/dock/pull-audio.sh` pulls them. Tune against them next.
- Coach v2 (`data/Coach.kt`): reads main-run time (vs 25–30 s), yield and taste. Yield is weighed in
  grams (stored in `shot.yieldMl`, 1 g ≈ 1 ml) and judged ±15 % against "the usual": median of the last
  8 weighed shots of the same drink + strength, any coffee, once there are 3 (`Coach.usualYield`). Before
  that only a yield > 15 % under the preset is flagged (the owner's singles pour 27 g+ for 22.5 ml, so
  over the preset means nothing). The timer's yield card starts at the usual and "L'ho pesata" counts as
  weighed. Then then one step: match RECOMMENDED → (time agrees with taste: one grind click,
  community, unless that grind was already tried with the opposite taste) → strength toward the taste
  (skipped for sour + over-yield) → temperature → grind click. Notes (max 2): channeling when taste and
  time disagree, over/under-yield, stale beans, settling. Right panel scrolls.
  Puck in the evaluation (owner, 2026-12-09: "important"): Gemini also classes each puck photo in `puck.issue`
  (ok / channeling / uneven / wet / unclear; older rows have none). The coach reads the shot's after-brew puck:
  shown as a chip with the photo in the summary ("Puck: channeling", amber when off; "Puck non fotografato"
  otherwise) and in the reading sentence; channeling or uneven + a non-balanced taste → step PUCK_PREP first
  ("Prima sistema il puck": level, tamp until the tamper meets the funnel, clean rim; settings unchanged),
  since time and taste then say nothing about the grind; balanced + channeling/uneven → note; wet → note except
  the luxe basket (manual: water on a quad puck is normal); a good puck silences the "spesso è channeling" note.
  Wet puck = "too fine" evidence (2026-12-09, owner: Gemini said "too wet, too fine"): bitter + wet → one click
  coarser even with the time in the window (`Reason.PUCK_AND_TASTE`); sour + wet → never a finer click, note
  `PUCK_WET_SOUR` (underfilled basket / tamp); not on the luxe basket. Gemini's first "!" line shows under the
  chips; a photo with no `issue` gets "Rianalizza" (`vm.reanalyse`, context rebuilt from the saved shot).
  `PuckEntity.file(filesDir)` falls back to the file name under this app's `pucks/` (copied databases).
  Puck rules are community, labelled so. The advice updates live when the verdict arrives (`CoachPuckTest`,
  `CoachScreenShots` → `app/build/shots/coach_puck_*.png`).
- Coach is two steps (2026-12-09, owner chose proposal A "Tre manopole" from
  https://claude.ai/artifact/QzmsTbrJcd6LARQTXDk23p, with better taste choices): step 1 "Com'era?" alone, breathing
  amber glow, three glass cards (steel knob with a taste wave: sour jagged, balanced round, bitter a heavy dip; word;
  how it feels) over a citrus→roast strip. Tap → the card lifts, the others dim, 0.8 s later the evaluation slides in:
  left "Lo shot in breve" (tiles: main run on the 25–30 s bar, yield vs usual/preset, grind vs recommended,
  intensity · temp) + puck tile (photo, class, Gemini's first warning, Rianalizza) + delete; right the one next
  step and "Salva nel registro". "Cambia" goes back. A shot already rated opens on step 2.
  Screenshots `docs/screenshots/coach_ask_dark.png`, `coach_result_dark.png`.
- Brew guide layout F (2026-12-11, owner chose it on https://claude.ai/artifact/4MxyAcZqQECTydGU9PdhFR: "A, with the
  indicator glowing and sizes of B"): header = drink name + tags (basket, dose → output, intensity and temp tags that
  cycle on a tap); left a vertical step column (`StepColumn`, 6 dp bars, done half amber, open one amber with a breathing
  glow, short names, no numbers, tap to jump); the open card holds "← Indietro" and the amber Avanti / "Sono pronto"
  (`StepActions`) inside, bottom right. The settings column and the horizontal dots are gone. The step text takes the card's free height, so ear/extra/actions sit at the bottom on every step (owner 2026-12-11: they moved with the text). Owner chose on https://claude.ai/artifact/7xB5BBAqsMS6kUMbn3GNvP (2026-12-11): grind step G3 (no clip in the card,
  no auto-play: `MachineDisplay` shows "current · la tua" lit and "recommended" dimmed like the machine's display; "?" opens
  the clip over the whole screen at its own ratio, a tap closes it) and main action B "Anello liquido" (`Cta`: dark core,
  2 dp liquid-metal rim, sweep gradient turning every 5 s with a warm flash, drawn silver halo; no amber fill, no knob,
  label centred; `trailing` is ignored). C "Acciaio tornito" is kept aside as `CtaStyle.Turned` (owner likes it):
  `LocalCtaStyle` switches every Cta. The metal stays still for 8 s on screen, then turns (`CTA_STILL_MS`, owner 2026-12-12). Step guides (brew, recipes, setup) share `BackNext`: grey "← Indietro" link + the Cta filling the rest of the row; without a way back the Cta takes the whole row. Dial 176 dp on step 2.
- Brew guide steps (2026-12-10): 1 basket, 2 grind, 3 tamp, 4 lock, 5 "Display su espresso|americano|cold-pressed"
  (centre dial on the ESPRESSO menu; the machine keeps the last drink, owner brewed with a leftover americano), 6 brew.
  Opens on step 1 (it opened on 2 since the first slice). Video help (owner chose proposal C on
  https://claude.ai/artifact/YGE94sWDx3t3PpithDFuGz, 2026-12-10): the grind dial shows only on step 2; on every other step
  it slides away and the step card widens (text keeps the 290 dp column, the step's clip fills the rest of the card and
  fades in under the text, `CompositingStrategy.Offscreen` + DstIn gradient). Since 2026-12-12 the clip plays at once (no 5 s ring; owner); earlier it waited as a dim still with an
  amber ring that filled in 5 s; "?"/the ring plays it
  at once; a tap on the clip stops it and it stays stopped on that step. On step 2 the ring sits in the card's corner
  and the whole card turns into the clip (title + grinder ear over it, dark palette and a text shadow; after 1.8 s the
  words shrink 21→16 sp and the scrim lowers so the clip shows, owner 2026-12-10). Clips `res/raw/brew_01..06.mp4` (600×480,
  ~830 KB) + `drawable-nodpi/brew_poster_0N.jpg` from `tools/setup-video/brew_clips.py` (DIwZvdYx9jo: basket 143–151 s,
  grind 153.5–160.5, tamp 180–188, lock 199–204, display/centre dial 212–217, pour 218–222). `ui/components/Clip.kt`:
  `ClipView` (shared with the setup guide) and `Clip` (centre-crop, poster beneath, dim still). Renders:
  `-Pscreens=brew,brew_grind,brew_grind_video,brew_tamp_video,brew_select`. Not yet seen on the phone (the fade mask
  over a TextureView in particular).
- Brew guide: step 3 (tamp) has "Foto del puck · facoltativa" (before photo); step 6 (Eroga) holds the only
  forward action, "Sono pronto" → timer (no CTA in the right column). Step 6 listens for the pump (2026-12-11, owner): entering it arms the timer
  (`startTimerFor`) and opens the mic (`vm.startProbe("brew")`, holders counted so the timer route takes it over without a
  gap); the first pulse starts the shot and the guide jumps to the running timer. "In ascolto della pompa" row on the card. Timer while waiting: the ring face says
  "Premi sulla macchina / START / BREW" (second labels hidden), "In ascolto" below, "Avvia a mano" as
  fallback. Puck and taste buttons stay dim until the shot ends, then light up in turn (taste becomes the
  amber CTA with a breathing halo).
- Puck link "Impossibile raggiungere l'indirizzo" (2026-11-12): the Pixel sent nothing to the dock (iptables
  counters on the dock stayed at 0) while the dock pinged it fine; fixed on the owner's side by putting the Pixel on
  Wi-Fi only (airplane mode + Wi-Fi: mobile data / VPN routing was the cause). The dock answers a test page at
  `http://<dock>:8765/` while the puck screen is open.
- Pump probe (`audio/PumpProbe.kt`): while the timer screen is open, records the mic (16 kHz mono,
  UNPROCESSED source, 5 min cap) to `filesDir/audio/shot_<ms>.wav` plus a `.json` with the
  start/drip/stop taps as sample positions; files without a Start tap are deleted. RECORD_AUDIO
  granted with `adb shell pm grant` (2026-11-12). Pull with `tools/dock/pull-audio.sh`
  (→ `tools/dock/audio/`, git-ignored). Off with setting `probe.audio=off`. Purpose: tune a
  pump detector against real shots, quiet and noisy kitchen.
- Motion probe (2026-12-15, `audio/MotionLog.kt`, owner: "the accelerometer is pretty neat"): with "Save WAV and sensor
  debug clips" on, every kept shot/grind/froth recording also gets `<name>.motion.csv` (`t_s,s,x,y,z`: `a` accelerometer,
  `g` gyro, `m` compass, `p` proximity, `b` battery °C once a second; all sensors at FASTEST, same zero as the WAV, 5 min
  cap) and a `motion` block in its JSON (sensor names, minDelay, delivered Hz, clock skew, battery start/end). Plot with
  `tools/dock/plot_motion.py <dir|recording>` (mic 50 Hz vs accel vibration vs gyro/compass, dB contrast pump vs idle).
  Purpose: see whether the pump and grinder shake the phone clearly enough for a vibration detector. Ideas ranked in
  https://claude.ai/artifact/Gi9wskhuQyzJJgHwyuGHJ3 (hand wave dropped by owner; BLE scale: owner buying one, Bookoo
  Themis suggested for its open protocol). First run 2026-12-15 (twin build, 1 quiet + 1 noisy shot): BMI120 accel
  202 Hz (gyro same, AK09918 compass 50 Hz); pump vs idle +34–35 dB on the accelerometer, as much as the mic's 50 Hz;
  gyro +20, compass +3 (dropped); the grinder did not show (one grind only, unconfirmed). Proximity's first event is
  stale (on-change replay), so `clockSkewMs` now comes from the accelerometer. `audio/VibrationDetector.kt`: std dev
  of |a| per 100 ms frame in dB(mg) vs the floor (quieter tenth of 10 s), 3 frames over +15 dB AND tonal (last 200 ms:
  mains line ≥ 10 dB over ±15 Hz; the pump's vibration is one narrow 50 Hz line, +62 dB over the median bin, while
  handling jolts of 0.3–1 s, which fooled the level alone, are broadband). Level-only replay: edges within 0.04–0.18 s of
  the mic on both shots. Runs live inside
  MotionLog and marks `vibe_on`/`vibe_off` in the recording's JSON. Not wired to the timer yet; replay real files with
  `tools/dock/vibe_edges.py` (same maths, prints edges vs the mic's) and tune before it drives anything.
- Self-update (2026-12-09, `update/Updater.kt`, `UpdateReceiver.kt`, `.github/workflows/release.yml`,
  setup in `docs/updates.md`): "Run workflow" builds the release APK in GitHub Actions (signed with the Mac's
  debug keystore from secret `DEBUG_KEYSTORE`) and publishes release `build-<N>` with `luxe-<N>.apk`; versionCode
  = commit count (`git rev-list --count HEAD`, versionName `0.1.<N>`). The phone reads `releases/latest` with a
  fine-grained read token (`github.token` in `local.properties` → `BuildConfig.UPDATE_TOKEN`, secret `UPDATE_TOKEN`
  in CI) every 4 h from the idle loop and on Cura → "Cerca aggiornamenti", downloads to `cacheDir/update`,
  installs with PackageInstaller (silent as device owner) only while the shelf shows and no shot runs, or on
  "Installa ora". Keys `update.checked|pending|done|failed|tokenExp`. Since 2026-12-19 (issue #20, Play Protect "harmful app"): no `REQUEST_INSTALL_PACKAGES`; only the device-owner dock
  downloads and installs (Android waives the permission for a device owner); any other phone gets "Download", which opens the
  APK in the browser. release.yml fails if an install permission comes back. A failed version is not auto-retried.
  First release build-25 (2026-12-11, workflow green): on 0.1.21 and 0.1.25, Care crashed as soon as the download was
  ready (the 40 dp "Installa ora" Cta got a negative end padding); fixed in the next build (`UpdateRowTest`). An auto check
  that lands while Care is closed still installs on the shelf, so 25 can reach 26 by itself. Build-31 was refused as
  "firma diversa": CI builds 25 and 31 had different certificates (2ef20567… vs c79f4990…). The workflow now
  signs with `-Pluxe.keystore=<decoded secret>` (`signingConfigs.dock` in app/build.gradle.kts), checks the
  keystore against `signing-sha256.txt` (the phone app's cert, to be added by the owner) and the APK against the
  keystore before publishing.
- First-time setup guide (`SetupScreen.kt`, route `setup`, 2026-12-07): 13 steps in the manual's
  "Getting started" order (printed pp. 68–75: place, unbox + accessory checklist, hand-wash, hardness
  strip, hd on the machine, water filter soak/rinse, date +2 months, reservoir, hopper, lock the
  portafilter, CLASSIC M+ flush, ready). Each step plays a short looping clip of real footage cut from
  Ninja's official "Getting started" video (YouTube DIwZvdYx9jo, owner downloaded it 2026-12-09; sources on
  branch `video-source`, `media/source/`). History of the art: flat line art → on-device Canvas "3D" ("PS2
  graphics") → three.js studio renders (direction A, 2026-12-08: "still looks like a 2008 videogame", removed,
  `tools/setup-art` is in git history) → real footage (direction C, 2026-12-09). Clips: `res/raw/setup_NN.mp4`
  (660×792 H.264, no audio, 1.4–10 s, ~2.7 MB in all) + `drawable-nodpi/setup_poster_NN.jpg`, made by
  `tools/setup-video/clips.py` (README there: time ranges and crops per step, 0.5 s dissolve loop). Played
  by `ClipView` (MediaPlayer on a TextureView, muted, looping, fades in on the first frame; poster beneath;
  under Robolectric only the poster). Ninja's video has no shot for placing the machine (step 2 shows a
  front close-up) nor for the water filter soak/date (steps 7–8 reuse the reservoir shot): own clips could
  replace them. The hd step shows the machine's own hd 05→03 (no overlay). The hardness picker writes `care.hd`; leaving the date step forward writes
  `care.filter` = today; finishing writes `setup.done`. Countdown timers (strip 10 s / 1 min,
  filter 5 min / 60 s) sit under the clip (the clip is lifted). Entry: "Prima configurazione" on Care (Home's "?" went
  with the Vetrina redesign), or Home's hero card offers it ("Inizia") while there are no shots and no `setup.done`. The intro step's QR (`QrCode` in
  Components, shared with the puck screen) opens the full Ninja video on YouTube (DIwZvdYx9jo; it was the owner's
  Vimeo link https://vimeo.com/1090531954 until 2026-12-09, a 37 s Spanish promo, not a tutorial): the dock has no browser in kiosk mode, so the Pixel opens it.
  Owner chose setup over a daily-use tour (2026-12-07). Clips not yet seen on the Mi A2 Lite.
- Gemini reads the shot (2026-12-12, owner approved G1–G4 + catalog on https://claude.ai/artifact/1iY2SK8zKJe6BPbGdMeuc7):
  `gemini/ShotReader.kt` (+ `ShotPrompt.kt`, UI in `ui/screens/GeminiParts.kt`). The rule coach answers first and stays; once the
  evaluation shows, `vm.readShot` looks the coffee up once with Google Search (`bean.info.<id>`: species, roast, origin, sources) and
  streams the reading (SSE, responseSchema, pieces drawn as each closes: agrees, reading, causes ≤ 3, change ≤ 1, compare, tip, puck).
  Gemini gets machine, drink, settings, times, yield/usual, taste, puck, coffee facts, last 3 shots and the coach's step; it agrees or
  offers ONE change, checked against the machine (grind 1–25, intensity 1–3, temp LO/M/HI; same as the coach's = agreement; anything
  else = failure). Disagreement shows "Coach" vs "Gemini" cards; "Salva e imposta" applies the selected one (`gem.<shotId>.pick`).
  Done readings kept in `gem.<shotId>` (with the taste/step signature). No key / timeout / bad answer: the coach as before plus
  "Gemini non disponibile: …" and "Riprova". Badge beside the panel label. Renders `coach_gem_{stream,agree,differ,fail}`
  (`vm.gemPreview`). Models as for the puck (lite 25 s, then 45 s). Not yet seen against the real API.
- Froth / recipe clips (V1, 2026-12-12): `RStep.video` (`RecipeClip`): froth guide MILK TYPE `froth_01`, START FROTH and every
  recipe froth step `froth_02`, a recipe's espresso step `brew_06`; the left panel plays it (tap stops), words forced light, the
  glass shrinks to a 104×118 corner inset; the jug drawing stays on the fill step. `tools/setup-video/froth_clips.py` (DIwZvdYx9jo
  280–282.6 s and 291–295.3 s; the video cuts to the presenter in between). Hot water and filter have no footage.
- Custom drinks ("Mine" category, `data/machine/MyDrinks.kt`, `ui/screens/MyDrinkScreen.kt`, 2026-12-15): one JSON row per
  drink in `setting` (`mydrink.<id>`), no schema change. Parts: coffee base, milk ml + froth (null = cold) + `plant`, ice,
  `cup`/`top` lists of `Extra` (preset `ExtraKind` with teaspoons, or OTHER with the owner's words; first-slice "cup"/"finish"
  text loads as OTHER). Editor layer by layer (owner chose row A of https://claude.ai/artifact/DKrjynYuowDqZncpA1HoDm): a new
  drink walks Coffee → Milk → In the glass → On top → Name, a saved one opens on a summary of rows; rail hidden while editing.
  Steps and glass are generated (`MyDrinks.steps/layers/pours`). Renders `mine_new,mine_edit,mine_milk,mine_glass,mine_top,mine_name`.
  2026-12-15 test feedback: cold milk (froth null) means no steam; the glass draws the toppings (`GlassSpec.toppings`: cream dome,
  drizzle, cocoa/cinnamon dust, shavings, pistachios) once every layer is in; extras tiles share the full height; Italian amounts
  read "2 cc di …". Empty "Mine" is one centred card with the Cta (`mine_empty`).
- Guest / Airbnb mode (2026-12-21, `data/Guest.kt`, `ui/screens/GuestScreen.kt`, web `guest.ts` + `screens/guest.tsx`):
  keys `guest.on|pin|drinks|note` (PIN 4 digits, default 0000; drinks CSV, defaults filtered by `MachineProfile.supports`).
  Settings → "Ospiti" tab (web: card in Settings) sets them and shows a QR menu: `https://davidmarinangeli.github.io/Luxe/#guest=<b64url JSON>`
  (v, model, region, lang, bean, grind per allowed drink, strength, temp, drinks, note); Android shares the link, web copies
  it or prints a card (`window.print`). Guest view: no rail, only the chosen drinks + bean (read-only) + note; grind/strength/
  temp/good/recipe.single writes are refused while on; shot/recipe end → guest home, no coach/puck; 2 min idle → guest home;
  the host leaves with the PIN pad. A `#guest=` visit on the web runs in an in-memory sandbox (`store.setSandbox`) and never
  writes the visitor's localStorage ("Esci dal menu ospiti" drops the hash). Codec vector shared by `GuestTest` / `guest.test.ts`;
  web QR encoder `qr.ts` (checked against ZXing, v1–40). Owner's first run on the phone (2026-12-21): the notch cut the guest
  home and the steps, and guides had no way back. Now guides get `GuestRail` (back + the host's menu, as wide as `NavRail`), the
  guest home starts past the cutout, and the PIN pad replaces the menu instead of floating over it. Renders
  `guest_home,guest_pin,guest_brew,guest_recipe` (web shots `guest_home,guest_pin`).
- Bean bag (2026-12-21, `data/BeanMeta.kt`, `gemini/BagScanner.kt`, `ui/screens/BeanBag.kt`, web `bagscan.ts`): setting
  `bean.meta.<id>` = JSON {roaster, roastLevel light|medium|dark, origin, notes, photo} (no schema change). Photo: phone
  `filesDir/beans/bag_<id>.jpg` (480 px thumb), web a data URL (≤ 400 px); either side reads the other's form. Bean editor
  (New / Edit) scrolls: name, roast date, roast level (sets _h06: light HI, medium M, dark LO, "Impostata dalla tostatura"),
  temperature (Edit too now), roaster, origin, notes; header has the bag (photo or a drawn bag in the roast's colour) and
  "Scansiona il sacchetto". Phone: the camera app (`TakePuckPhoto`), or on the kiosk dock (no camera app in lock task) a QR
  to the companion page, stage `bag` on the puck server (port 8765, one-time token). Offline-first: no Gemini key = photo
  only + "with a key Luxe reads the label"; with a key the puck's model cascade reads the label (responseSchema, prompt in
  the app language), `BagScan.parse` / `parseScan` checks it (roast date only if printed as such, not future, ≤ 2 years)
  and fills the editor. Hero + list show photo/badge, roast pill, roaster · origin, notes. Tests `BeanMetaTest`,
  `bagscan.test.ts`; renders `beans_scan`, `beans_nokey`. Not yet tried against the real API or on the phone.
- Cloud builds: `./gradlew assembleRelease -Ptwin` makes "Luxe test" (`com.luxe.companion.test`), which installs
  next to the dock's app: a cloud build is signed with another debug key, so it cannot update the real app (the
  Mac's `~/.android/debug.keystore` signs that one). No Gemini key built in (type it on the dock), not device owner
  (no kiosk), RECORD_AUDIO needs `pm grant`.
- Screen map + design-system audit (2026-12-12): every render dark/light with notes on https://claude.ai/artifact/1GSvPXvghL3Kr9qrf24Cc7, audit in `docs/design-system.md` (no type/radius/spacing tokens in code yet; Care has three button heights; BackNext 48 vs 56).
- Design review 2026-12-09 (owner: tiles basic, chips/CTAs basic, text too small, log items small; "do it again from
  the ground up"): `AllScreensShots` renders every screen inside the rail with a lived-in DB (`app/build/shots/all_*.png`;
  `-Pscreens=beans,care` renders only those). Three proposals on https://claude.ai/artifact/G4GjLshMWVwfAHjd9eKxQd (A Vetrina,
  B Strumento, C Rivista). **Owner chose A "Vetrina" and it is applied to every screen** (2026-12-09, overview sheets
  `docs/screenshots/vetrina_{dark,light}.jpg`). Owner's comments on the canvas, both applied: log rows were "too tight,
  seems cramped" (rows ≥ 74 dp, 16 dp gaps); tiles must not differ by their text ("adapted to the worst case":
  `fitOneLine` picks one size for every name/spec of a grid, `TileName` keeps glass and spec at the same place).
  Rules of A: type scale display 40 / title 26 / head 20 / step 18 / body 16 / caption 14 (no sentence under 14 sp) /
  eyebrow 12; one `Cta` per screen, bottom right (steel "Anello liquido" since 2026-12-11), `Ghost` 52 dp for the rest, `LinkAction`
  for quiet ones; never truncate: action labels and long names shrink (`Txt`/`H` `minSize`, Compose auto-size) instead;
  a dimmed action says why (`DimReason`). Pieces in `ui/components/Vetrina.kt`: `DrinkGlass` (real layered glass per
  drink, pour + steam + amber floor glow, `glassOf(drink)`), `Tag`, `TasteChip` (sour/balanced/bitter colours in the
  theme), `NoteCard`, `NumberDisc`, `ProgressDots`, `Segmented`, `DayHeader`, `BigFigure`, `RoundIcon`, `fadeBottom`;
  icon chips are `Pill(icon = …)`. Screens: Home hero card holds the bean (ring, name, day) and "Prepara"; categories
  are icon chips (Community stays a chip); Log groups by day with a trend toggle; Beans shows grind as a drink × basket
  grid (big = my grind, dial glyph = machine) and the bean list with "Altro caffè" as its last row, "Nuovo sacchetto"
  bottom right; Care has status chips and the way into the setup guide; Puck keeps one photo at a time with the
  floating chip.
- Screenshot tests on the JVM (Robolectric, native graphics): `./gradlew testDebugUnitTest -Pshots`
  writes `app/build/shots/*.png` (`SetupScreenShots`, both themes); skipped without `-Pshots`. Overview
  sheets in `docs/screenshots/setup_guide_{dark,light}.png` (posters on the stage), animated preview
  `setup_guide_motion.gif` (from the clips). Cloud sessions can build:
  JDK 17 + Android SDK (platform 36, build-tools 36) install from dl.google.com, `sdk.dir` in
  `local.properties`.
- `ui/theme/LuxeTheme.kt`: tokens from `design/luxe.css`. `ui/components/Components.kt`:
  shared pieces. `ui/screens/`: Main, Brew, Timer, Beans, Soon (placeholder).
- No Material dependency and no real-time blur: glass is a translucent gradient.
- Layout departs from the design canvas on owner feedback (2026-11-11): no 40 dp notch
  spacer; the rail sits on the left edge with two icons above and two below the notch
  (notch is y 120–273 dp of 393); greeting moved into the "usual" card label; drink tiles
  show the drink's glass, name and dose → output, and animate in (stagger + pouring glass).
- Theme switch for now: long-press the "Buonasera · il tuo solito" label, or
  `adb shell am start -n com.luxe.companion/.MainActivity --es theme light|dark`.
- Brew guide: drag around the dial like the machine's crown (haptic tick per click).
  "La tua" / "Macchina" switch picks which value the crown sets; the open step is large,
  tap it to advance. Timer: drip button next to Stop, drip marker on the ring, phases
  card (first drop / flow / total); yield is optional (the machine pours a preset volume).

- Trustworthy evaluation (2026-12-15, owner: "I feel like I'm always wrong"; dock log: singles pour 27–40 g, median
  ~34 g, balanced shots run 15–22 s of main run): the taste is the verdict. A balanced shot is never amber (coach tiles,
  log) and Gemini may not change it; Gemini's change must go the taste's way (`ShotReader.towardTaste`, else the next
  model is asked). Time is judged against the owner's balanced shots of the same coffee + drink (`Coach.timeBand`:
  ≥ 2, range ± 3 s; timer ring, window line, coach bar, Gemini prompt), the 25–30 s window only before that. Gemini is
  told the manual's output is nominal and judges the yield only against the usual. Optional weighed dose per shot
  (timer yield card → "Ho pesato anche la dose", tare the empty portafilter, weigh after grinding) → ratio. The app
  logs its own intensity, not the machine's: the brew step calls out an intensity different from the last shot,
  and the coach's intensity tile cycles to correct a logged shot. `gemSig` carries `v2` so old readings are redone.
  Flow evaluator (2026-12-15, owner said "let's try this theory"; doc https://claude.ai/artifact/XV9P9E13h7sro48SpsWS1K):
  the Luxe is volumetric, so a weighed shot is judged on flow = cup g / main-run s (`Coach.flow`) against the balanced
  NEAT shots of the coffee + drink (`flowBand`, ≥ 2, ± 0.2 g/s; recipe shots were tasted in milk and stay out), else
  `REFERENCE_FLOW` 1.3–2.3 g/s; shown as seconds for that cup (`Reading.timeBand`, `bandKind`). Unweighed: seconds as
  above. `CoachAdvice.confidence`: flow backing the taste = HIGH (personal) / MEDIUM; flow against it = LOW →
  step `REPEAT` (same shot, careful prep, taste neat), once. Weighed dose > 0.5 g off nominal → note `DOSE_OFF`.
  Timer: `Coach.expectedSeconds` over the usual cup ("Previsto per 34 g: 15–26 s").
  Calmer evaluation (2026-12-16, owner chose "keep Gemini visible" on https://claude.ai/artifact/G9mNSFvtfKFQDy1GQDS9af):
  the coach's step 2 is `Verdict`: left one number (`Measure`: flow on a 1–3 g/s bar vs the band, or main-run seconds
  when unweighed; a balanced shot reads "counts toward your range") + one facts line; right "Next shot" + `GemBadge`,
  the head, only the lever that moves (`FromTo`, or the 3 prep/repeat steps), one why line (Gemini's sentence when it
  agrees, else the coach's short reason), Gemini's other idea in one amber line with "Use it", then "Details" + Cta.
  `Details` holds the 4 tiles, puck, delete, the coach's full reading, notes, next hint and Gemini's whole reading
  (causes, tip, retry). Renders `coach_bitter`, `coach_bitter_differ`, `coach_details`.

## Read first

- `docs/es601eu-manual-facts.md`: machine facts from the official EU manual. **Engine
  source of truth.** Never contradict it; mark anything unconfirmed as VERIFY.
- `ninja_luxe_es601eu_reddit_guide.md`: community guide the owner compiled with Google
  Antigravity. AI-synthesized and wrong in places (see the disagreement table at the end
  of the manual facts file). Use it for optional tips and recipes only.

## Decided

- Engine starts from the ES601EU manual; community advice is a separate, clearly
  labelled layer.
- Puck photo analysis may use the Gemini API free tier over Wi-Fi (owner supplies the key).
- There will be a recipe mode for composed and non-coffee drinks (e.g. matcha latte).
- Puck photos are taken with the owner's **Pixel 10 Pro XL** and sent to the dock phone,
  which runs the analysis and stores the result. The dock phone's own camera is not used
  for pucks (too weak). Transfer mechanism is open (see Open questions).
- The lectern-style puck shelf is dropped. The dock is a plain upright stand that must
  look like part of the machine: no visibly DIY or "nerdy" shapes.
- The dock phone stays plugged in permanently with charge capped at about 80%.
  Mechanism is open (see Open questions).
- App language: **Italian**.
- Americano works with single, double and luxe baskets (owner confirmed on the unit).
- Recipes: keep the official double-based version as the default and offer a "single"
  variant, adapted sensibly rather than blindly halved: scale milk to keep the
  coffee-to-milk ratio (single is 9 g → 22.5 ml vs double 18 g → 45 ml), but respect the
  milk jug's minimum fill line (volume unknown, VERIFY): if the scaled milk is below it,
  froth the minimum and pour only what the recipe needs.
- Filter styles (Classic, Rich, Over Ice, Cold Brew) all need the luxe basket. The owner
  has not tried them, fearing a quad-sized caffeine hit. The manual does not state the
  grams ground per filter size/strength, so this is unknown, not confirmed. Keep filter
  drinks in the app but low priority; a useful feature is logging the real dose (weigh
  the portafilter before and after grinding) so the owner can see what each size uses.
- Bean freshness window: the owner accepts beans up to **90 days** from roast (2026-12-09,
  `BrewPrefs.BEAN_OK_DAYS`): rings, "giorno N di 90", the stale warning and the coach's stale note use it;
  the texts still quote the manual's "use within 20 days" (`MachineFacts.BEAN_FRESH_DAYS`). Roast-date
  −/+ buttons repeat while held.
- Owner's unit (confirmed by owner 2026-11-10): has single, double and luxe baskets and
  mostly uses the single; froth styles are steamed, thin, thick and cold foam (no
  Extra-Thick); all filter styles use the luxe basket.
- Visual design is chosen (owner approved 2026-11-11): dark graphite ground, brushed
  stainless bezels and knobs, frosted-glass cards, one crema-amber accent, plus a light
  Nordic theme of the same screens. Type follows the Ninja site: Plus Jakarta Sans Bold
  headings, DM Sans body, pill buttons. Sources are in `design/`: `luxe.css` holds the
  tokens for both themes and every shared component style; one `.dc.html` per screen
  (Main, Brew, Timer, Puck, Coach, Recipe, Beans, Log, Care, Idle; `*Light` files are
  thin wrappers). Canvas: https://claude.ai/artifact/DrWFxFxJu9R1bsRsqXWJWR. Screens are
  829×393 dp landscape with a 40 dp notch inset on the left. Design copy is English and
  sample data is placeholder; the app itself is Italian.
- Components follow proposal A "Vetrina" (owner, 2026-12-09): see the design-review note in the code map.
- Shot timer is manual: tap Start when pressing START BREW, optional "first drip" tap,
  tap Stop when the flow ends. Time is compared only to the community 25–30 s window.

## Target device

Xiaomi Mi A2 Lite, Android 10 (API 29), Snapdragon 625, 3–4 GB RAM, 5.84" 2280×1080
19:9 notched LCD, **micro-USB** (not USB-C), rear dual camera at the top-left of the back
with flash, 5 MP front camera. Build only for this device: full-screen, notch-aware,
kiosk-like (always on, dim when idle, start at boot). Keep it light: old SoC.
Permanently on charge next to a hot machine: consider battery-swelling mitigation
(timer plug) in the dock notes.

## The machine cannot talk to the app

No Wi-Fi/Bluetooth on the machine as far as we know. Every value is entered by the user
or measured by the phone (timer taps, possibly microphone pump detection, camera).

## Feature ideas (all open)

1. Drink picker: machine drinks (espresso single/double/quad, americano, cold-pressed,
   filter Classic/Rich/Over Ice/Cold Brew, hot water, five froth styles) and recipes.
   Each opens a step-by-step guide with the settings for the current bean.
2. Bean profiles: roast date, freshness countdown, last known-good settings per drink.
3. Shot log: grind used vs recommended, strength, temperature, time, yield, taste, notes.
4. Dial-in coach: turns taste/time/yield into one next step. Manual rules first
   (match recommended grind, ratio, _h06), community nudges as optional extras.
5. Shot timer: tap, or auto from pump sound. Time targets are community-only.
6. Yield check against the strength ratio; flag repeated large swings.
7. Puck check before and after brewing: guided photo on the shelf, on-device basic
   checks plus Gemini verdict, photo saved to the shot. The manual has no puck criteria,
   so the rules are ours.
8. New-bag workflow: switch beans per manual, _h04 reset, 2–3 settling shots.
9. Maintenance: clean/descale log, filter date, hidden menu reference (_h01–_h08).
10. Grind drift chart per bean over time.
11. Recipes from the community guide: matcha cloud, one-jug hot matcha, iced matcha,
    iced brown sugar oat espresso, vanilla sweet cream cold foam, coffee ice cubes.

## Phone position (decided by owner, photo supplied 2026-11-10)

No free space beside the machine. The phone sits **on top of the machine in landscape**,
standing on its long edge directly behind the top lip of the control panel, above the
Ninja logo, screen facing the user. So the UI is **landscape** (2280×1080, notch on a
short side). All that is needed is a small, discreet part that stops the phone sliding
or tipping: e.g. a black clip or wedge that hooks the panel's top edge, with a lip for
the phone's lower edge and a low back rest. Nothing glued to the machine. Micro-USB is
on a short edge, so the L-cable exits sideways.

Holder direction (2026-11-10): the top of the machine is a flat surface as deep as the
machine, so no clip on the panel is needed. Use a free-standing black bar with an
angled slot for the phone's long edge and non-slip feet, hidden behind the panel lip.
It needs no machine measurements, only the phone's thickness: 8.8 mm, no case (owner confirmed), so a slot of roughly
9.5 mm; test-fit before a final print.

Update (2026-11-12, owner photos + Amazon's 3D model viewed on the owner's Pixel): the top
deck is not flat. Bean hopper (clear lid) is front-left, ribbed cup-warmer tray front-right
(they meet near the middle, no free strip), black block with two slots at the rear. The
control panel's stainless top edge is **17 × 235 mm** (owner measured) and joins the body
with no gap. Owner decided: **shell A "twin caps"** sitting entirely ON that edge, centred
on the Ninja logo: base ≤ 15.6 mm deep with a 3 mm hook over the panel front, silicone
pads, chin under the phone, end caps both sides; the right cap hides a PAXO-style
right-angle micro-USB plug (head ≤ 40 mm out of the phone), cable pointing **down**
(not bought yet). Cable leaves the back of the shell, lies in the hopper/tray seam and
drops down behind the machine (no other power route). Preview:
https://claude.ai/artifact/XvQytJHifmWPqa8zSQvwvK (v4). Hopper lid is ~5 mm above the panel
edge and well behind (owner: not a concern). Printable model: `hardware/dock/shell_a.scad`
+ `README.md` (PETG, upright, supports only under the hook). Rendered with OpenSCAD
snapshot (`openscad` on PATH, manifold backend); STLs + test slices + renders in
`hardware/dock/out/`. Not printed yet. Cable changed to a Keple 90° micro-USB (TomTom
cable, compact head ~9 × 11.7 mm + 8.4 mm strain relief, 4.2 mm cable; scaled from the
product photo, VERIFY on arrival); the cavity is sized for it.

Heat: owner confirms the spot gets warm but the machine switches off after about
30 minutes and considers it a non-issue. Accepted; do not re-raise.

## Photo transfer (decided direction)

Dock phone runs a small HTTP server on the local Wi-Fi. For each puck check it shows a
**QR code** containing a URL with the dock phone's LAN address and a one-time token tied
to the current shot and stage (before/after). The owner scans it with the Pixel camera;
the browser opens a page served by the dock phone, takes a photo with the Pixel's rear
camera (file input with capture) and uploads it. No app on the Pixel. Note: a QR code
can only open a URL, so this is HTTP over a local socket, not a raw socket.

## Charge cap

Owner wants an 80% cap. Originally deferred (no root); on 2026-11-11 the owner asked
for a rooting plan: `docs/dock-phone-root-plan.md` (bootloader unlock + Magisk, debloat,
device-owner kiosk, charge-cap boot script). **Rooted 2026-11-12** (Magisk 31.1, slot b,
adb shell has root via `adb shell su -c …`). Phone wiped: no Google account, no screen
lock; Luxe app reinstalled (data empty). Debloated (`tools/dock/debloat.sh`, 39 apps).
**80 % charge cap live** (`tools/dock/charge-cap.sh` as a Magisk service.d script, holds
75–80 %; details in the plan doc). **Kiosk live**: the app is device owner, home app and
in lock task (`kiosk/Kiosk.kt`); boots straight into it. Hidden exit to Settings: 7 quick
taps on the empty middle of the left rail (beside the notch); Home returns to the kiosk.
Firmware, stock and patched boot images in `/Volumes/ExtremeSSD/daisy-root/`.

## Open questions

- Tech stack: built as native Kotlin/Compose; owner has not objected but not confirmed.
- How the owner switches theme (long-press is a stopgap), and whether strength other than
  the default should show an espresso output (manual gives none).
- Grams of coffee ground per filter size and strength (not in the manual; ask the
  community via Antigravity or measure).
- Milk jug minimum fill volume.
- Holder shape and measurements for the top-of-machine position; heat at that spot.
- How much of the community layer to show by default.

## Working notes for Claude

- Reddit is blocked in every web tool available to Claude here. The owner fetches
  community material via Antigravity and drops it into this folder.
- A Mobbin-style screen/flow search connector was present in the planning session; use
  it for the design session if available.
- The official manual is readable page by page at the manualpdf.in URL in the facts file.
