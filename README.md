# Luxe

A touchscreen companion for the Ninja Luxe Café — as a **free web app** for iPhone, Android and desktop, or a **native Android app** for an old phone docked on the machine.

**Try the web app:** [https://davidmarinangeli.github.io/Luxe/](https://davidmarinangeli.github.io/Luxe/) (no install, no account, works offline).

I keep a spare Android phone standing on top of my ES601. It walks me through each drink with the right basket and settings for the bag of beans I'm using, starts the shot timer by itself when it hears the pump, tells me what to change when a shot tastes sour or bitter, and turns into a clock when nobody is using it. The web app brings the same guides, timer, coach, recipes and bean tracking to any phone — iPhone included.

No account, no sign-up, no cloud. Your data stays on your device.

<p align="center">
  <img src="docs/media/espresso.gif" alt="Pulling a single espresso: the guide walks through basket, grind, tamp, lock and display, the timer starts on the pump, then the taste question and the coach's next step" width="100%" />
  <br /><sub>A single espresso, from the guide to the timer to the coach's next step (sped up).</sub>
</p>

<p align="center">
  <img src="docs/media/new-drink.gif" alt="Ticking what's in the kitchen, browsing the menu, building a new drink layer by layer and following its recipe" width="100%" />
  <br /><sub>My inventory, then a new drink built layer by layer and brewed from its recipe (sped up).</sub>
</p>

<p align="center">
  <img src="docs/screenshots/hero_dock.jpg" alt="An old phone running Luxe on top of a Ninja Luxe Café" width="60%" />
</p>

<p align="center">
  <img src="docs/screenshots/en_home_dark.jpg" alt="Home screen with drink tiles and the current beans" width="100%" />
</p>

## What it does

- **Step by step drinks.** Pick espresso, americano, a filter style, frothed milk or a recipe, and it shows each step with the basket, grind and strength for your machine and your current beans.
- **Hands-free shot timer.** The phone's mic listens for the pump's hum. The timer starts when the pump does, tells the pre-infusion pulse apart from the main run, and stops when the shot ends. There's a Start button if you'd rather tap. It also hears the beep when the grinder finishes and moves the guide on to tamping.
- **Beans remember their settings.** Your grind per drink, the machine's recommended grind, and the brew temperature live with each coffee. Switch bags and they come back. A ring shows how many days since roast.
- **A coach for dialing in.** After a shot, tap sour, balanced or bitter. It looks at time, yield, taste and your last few shots, and suggests one change. It follows the order from Ninja's manual (grind first, then strength, then temperature) and labels anything that comes from the community instead of the manual.
- **Puck check.** Take a photo of the puck right with your phone's camera (or scan a QR from your pocket phone if Luxe is running on a dock). With an optional Gemini key it flags channeling, an uneven tamp or a soupy puck, and feeds that into the coach.
- **Recipes, pantry and custom drinks.** The manual's recipes, about 20 from the community (cortado, marocchino, shakerato, espresso tonic, dirty chai and so on), plus a layer-by-layer editor for your own drinks. Tick what you have in **My inventory** and the menu shows what you can make now (and what's one ingredient away). A glass on screen fills layer by layer as you pour, and milk amounts respect the jug's MIN and MAX lines.
- **Care reminders.** Water filter, clean and descale dates, and a cheat sheet for the hidden _h01 to _h08 menu.
- **Shelf clock (Android & web dock mode).** After an idle timeout (5 / 10 / 30 min) it fades to a dim OLED clock with your current beans, last shot and usual drink, shifting pixels gently every minute. On Android brightness follows the room light; on the web it uses pure black and optional Screen Wake Lock to save battery.
- **English, Italian, German, Czech, Spanish, Portuguese and French**, switchable any time (more translations welcome — see below).

<table>
  <tr>
    <td width="50%"><img src="docs/screenshots/en_brew_grind_dark.jpg" alt="Brew guide on the grind step" /><br/>The guide on the grind step, with your grind and the machine's</td>
    <td width="50%"><img src="docs/screenshots/en_timer_dark.jpg" alt="Shot timer after a shot" /><br/>The timer after a shot</td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/en_taste_dark.jpg" alt="Taste picker" /><br/>How did it taste?</td>
    <td><img src="docs/screenshots/en_coach_dark.jpg" alt="Coach with a Gemini second opinion" /><br/>The coach's next step, with Gemini's opinion next to it</td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/en_recipe_dark.jpg" alt="Recipe with a glass that fills step by step" /><br/>A recipe, the glass fills as you pour</td>
    <td><img src="docs/screenshots/en_beans_dark.jpg" alt="Beans screen with roast date and grind per drink" /><br/>Your beans, roast date and grind per drink</td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/en_log_dark.jpg" alt="Shot log" /><br/>The shot log</td>
    <td><img src="docs/screenshots/en_shelf_dark.jpg" alt="Shelf clock" /><br/>The clock it turns into when idle</td>
  </tr>
</table>

There's a light theme too.

<p align="center">
  <img src="docs/screenshots/en_home_light.jpg" alt="Home screen in the light theme" width="49%" />
  <img src="docs/screenshots/en_recipe_light.jpg" alt="Recipe screen in the light theme" width="49%" />
</p>

## Try it

### Web app (iPhone, Android, desktop)

The fastest way to try Luxe — and the way to run it on an iPhone.

1. Open **[https://davidmarinangeli.github.io/Luxe/](https://davidmarinangeli.github.io/Luxe/)**.
2. Install it so it opens full screen and works offline:
   - **iPhone:** Safari → **Share** → **Add to Home Screen**.
   - **Android:** Chrome → tap the **Install** banner (or Chrome menu → **Install app**).
3. Pick your language, machine and region. Everything is stored locally on your phone, with a backup file under **Settings**, and updates land automatically via the service worker when you reopen it online.

### Android app (best for a dedicated dock)

Same UI and features, plus background reliability, the idle shelf clock, light-sensor dimming and kiosk mode for a phone that stays on the machine. Needs any phone or tablet on Android 10 or newer.

1. On that phone, open the [latest release](https://github.com/davidmarinangeli/Luxe/releases/latest) and download the `luxe-*.apk` file.
2. Open the downloaded file. Android will ask you to allow installs from your browser. Allow it and install. Play Protect may warn you because the app isn't from the Play Store. That's normal for any app installed this way.
3. Turn the phone sideways (the app only runs in landscape) and go through the short welcome setup. You pick your language, your machine and your region, and you can let it use the microphone for the automatic timer.

That's it. Your shots, beans and settings stay on the phone.

New versions show up under **Care**, where you can tap "Check for updates" and install. The app also checks on its own every few hours. Your shot log is kept across updates.

### Gemini is optional

Everything above works without it. If you want a second opinion on your shots and puck photos, get a free API key from [Google AI Studio](https://aistudio.google.com/apikey). On the web app (or a single Android phone), paste it in **Settings** (or straight from the puck screen banner). On a docked phone, tap **"Scan QR from phone"** in Care → Settings → AI & Dock, scan it with your everyday phone on the same Wi-Fi, and paste the key there.

With a key, the coach gets a Gemini reading next to its own advice (and you pick which change to apply), and puck photos get a verdict. Puck photos, shot details and the name of your coffee are sent to Google when you use these features. Without a key nothing leaves the phone except the update check (and Ninja's public guide photos, cached once fetched).

### Privacy and security

The app asks for three permissions. Here is what each one does and when.

- **Microphone (optional).** Only open on three screens: the grind step and the brew step of a guide, and the shot timer. It listens for the pump's hum and the grinder, works out the sound on the phone in real time and keeps nothing. Leave the screen and the mic closes. Turn the permission off and the timer works with the Start button. (There is a hidden developer setting that saves shot recordings, plus the phone's motion sensor readings and battery temperature, to the phone for tuning the detectors. It is off by default, and the files never leave the phone unless you pull them over USB.)
- **Internet.** Used for three things only: the update check (GitHub's public releases page, every few hours and from Care), Gemini if you added a key (see above), and a small web page on your own Wi-Fi so your everyday phone can send a puck photo or paste a key. That page only runs while the puck, key or video screen is open, takes one upload per one-time link and the link expires after 15 minutes. The app does not open anything to the internet: only devices on your Wi-Fi can reach that page.
- **Install apps.** So the app can install its own updates, which are signed with the same key as the APK you installed. Android refuses an update signed with any other key.

There are no accounts, no analytics, no ads and no tracking. Your beans, shots, photos and settings live in the app's own storage on the phone. The code is all here if you want to check, and if you find a problem please [open an issue](https://github.com/davidmarinangeli/Luxe/issues).

## Supported machines

| Machine | Model | What's different in the app |
|---|---|---|
| Essential | ES501 | Double and Luxe baskets, thin and thick froth |
| Premier | ES601, ES655 | Single, Double and Luxe baskets, cold brew and cold-pressed, four froth styles |
| Pro | ES701 | Ristretto and Lungo, built-in lever tamper, extra-thick froth, XL jug (65 to 355 ml) |

During setup you also pick EU/UK (50 Hz, ml) or US/CA (60 Hz, oz). The pump hums at your mains frequency, so this is what the automatic timer listens for.

To be upfront, I own an ES601EU and that's the only one I've used it with. The ES501 and ES701 profiles come from their manuals, and the 60 Hz detection hasn't met a real US machine yet. If something is off for your model, please [open an issue](https://github.com/davidmarinangeli/Luxe/issues).

## Making it a permanent kitchen dock

The app is happy on a phone you pick up now and then. But it really shines when a spare phone lives next to the machine, always on and always plugged in. Here's how mine is set up.

### The phone and the stand

The layout and the stand were both built around a **Xiaomi Mi A2 Lite** (Android 10, 2280×1080, notch on the left in landscape). It's cheap second hand and the screen is a good size for this.

Other Android 10+ phones and tablets work too. The app scales itself to fit, so a tall phone or a tablet gets the same layout with some extra room around it.

The stand sits on the stainless top edge of the control panel, above the Ninja logo, with no glue and thin silicone pads underneath. The right end hides a 90° micro-USB plug so the cable goes down behind the machine. The model is [`hardware/dock/shell_a.scad`](hardware/dock/shell_a.scad) (OpenSCAD). Every measurement is a parameter at the top of the file, so for another phone you change the phone size and export again. Print it in PETG or ASA since the top of the machine gets warm and PLA can soften. Do the two 10 minute test prints for the phone fit and the plug first. Settings and measurements are in [`hardware/dock/README.md`](hardware/dock/README.md).

### Please look after the battery

A phone that sits at 100 percent around the clock, on top of a warm machine, will wear its battery out and can end up with a swollen one. If your dock phone stays plugged in all the time, cap the charge.

**What I did, and what I'd recommend for a dedicated spare phone, is root it.** I rooted my Mi A2 Lite with Claude walking me through every step, and a small boot script ([`tools/dock/charge-cap.sh`](tools/dock/charge-cap.sh)) now keeps the battery between 75 and 80 percent forever. The full write-up is in [`docs/dock-phone-root-plan.md`](docs/dock-phone-root-plan.md). Rooting wipes the phone and can go wrong, so only do it on a phone you don't need for anything else, and at your own risk.

If you'd rather not root:
- Many recent phones (Samsung, Pixel and others) have a battery setting that stops charging at 80 or 85 percent. Turn it on.
- Or put the charger on a smart plug or a plain timer plug that only gives it power for a few hours a day.

### Kiosk mode (optional)

- In Care → Settings → AI & Dock, turn on "Enable as Home launcher" and the phone boots straight into Luxe.
- For a locked kiosk with silent updates, make Luxe the device owner. This only works on a freshly reset phone with no Google account on it. With USB debugging on, run
  ```bash
  adb shell dpm set-device-owner com.luxe.companion/.kiosk.DockAdminReceiver
  ```
- To get out of kiosk mode, tap the empty middle of the left rail (next to the notch) 7 times quickly. Android settings open.
- [`tools/dock/debloat.sh`](tools/dock/debloat.sh) removes apps a dock phone doesn't need, and [`tools/dock/dt2w.sh`](tools/dock/dt2w.sh) turns on double tap to wake where the kernel supports it. Both were written for the Mi A2 Lite.

---

## For developers and tinkerers

Nothing below is needed to use the app.

### Build it

You need JDK 17 and the Android SDK (platform 36, build tools 36).

```bash
git clone https://github.com/davidmarinangeli/Luxe.git
```

```bash
cd Luxe
```

```bash
./gradlew assembleRelease
```

No keys or secrets are needed to build, test or run it.

A build you make yourself is signed with your own debug key, so it can't update an install from this repo's releases. Android would make you uninstall first, and that deletes the shot log. To try a build next to the real app, add `-Ptwin` and you get a separate "Luxe test" app.

### `local.properties`

This file is git-ignored. Everything in it is optional apart from `sdk.dir`.

```properties
sdk.dir=/path/to/Android/sdk

# Build a Gemini key into the app (it can also be added on the phone)
gemini.key=YOUR_GEMINI_API_KEY

# Point the updater at your fork's releases (default davidmarinangeli/Luxe)
github.repo=your-username/Luxe

# Only for a private fork. Public repos are read without a token.
github.token=github_pat_with_contents_read_only
```

### Releases for your fork

[`.github/workflows/release.yml`](.github/workflows/release.yml) builds a signed APK and publishes it as release `build-<N>` with the file `luxe-<N>.apk`, where N is the commit count. That's what the app's updater looks for.

1. Base64 your signing keystore and add it as the Actions secret `DEBUG_KEYSTORE`. On a Mac, `base64 -i ~/.android/debug.keystore | pbcopy` copies it.
2. Put the keystore's SHA-256 fingerprint in [`signing-sha256.txt`](signing-sha256.txt). The workflow refuses to publish if the key doesn't match. [`docs/updates.md`](docs/updates.md) has the `keytool` line.
3. Run Actions → Release → Run workflow.
4. Set `github.repo` to your fork, install that build once, and from then on it updates from your releases.

### Tests

```bash
./gradlew testDebugUnitTest
```

That covers the pump and grinder detectors at 50 and 60 Hz, the coach, the machine profiles and the Gemini parsing. Screenshots of every screen render on the JVM with Robolectric and land in `app/build/shots/`.

```bash
./gradlew testDebugUnitTest -Pshots
```

### Step video clips

The guides can play short muted clips for each step. Ninja's official videos are copyrighted, so none are in this repo or in the APK. Out of the box the app shows its own step visuals and a QR to Ninja's video for your model.

If you want clips on your own dock, `tools/setup-video/build_clips.py` cuts them from Ninja's video and sends them to the phone over Wi-Fi. You need Python 3, `ffmpeg` and `yt-dlp`.

1. On the dock, open Care → Settings → Machine and tap "Receive over Wi-Fi". It shows a QR and a short address with a 4-digit code, like `192.168.1.42:8765/c/4821`.
2. Open that address in your computer's browser and tap "Copy Mac/PC command", or type the command yourself with your model (`es501`, `es601` or `es701`).
   ```bash
   python3 tools/setup-video/build_clips.py --model es601 --download --push http://192.168.1.42:8765/c/4821
   ```
3. Run it from the repo folder. It downloads the video, cuts the clips and uploads them to the dock. The code works for 15 minutes.

The clips are stored in the app's own storage, so they survive updates. Leave out `--push` to put them in `app/src/main/assets/clips/<model>/` for a local build instead (that folder is git-ignored). More in [`tools/setup-video/README.md`](tools/setup-video/README.md).

### Web app

The PWA lives in [`web/`](web/README.md) (Preact + TypeScript + Vite) and shares its strings and machine facts with the Android app.

```bash
cd web && npm install
npm test            # unit tests (coach, pump, grinder, viewport fit, repeat steppers)
npm run build       # static bundle for GitHub Pages (dist/)
npm run companion   # rebuilds the phone-to-dock companion page in app/src/main/assets/companion/
```

Every push to `main` touching `web/` or the string files deploys automatically to [https://davidmarinangeli.github.io/Luxe/](https://davidmarinangeli.github.io/Luxe/).

### Translations

Luxe currently ships in English, Italian, German, Czech, Spanish, Portuguese and French. Both the Android app and the web app pull their copy from the same two places:

- [`app/src/main/res/values/strings.xml`](app/src/main/res/values/strings.xml) (shared app strings; translations live in `values-it/`, `values-de/`, `values-cs/`, `values-es/`, `values-pt/`, `values-fr/`)
- [`web/src/web-strings.ts`](web/src/web-strings.ts) (a handful of web-only labels like Install, dock mode and backup)

If you'd like to refine an existing translation or add another language (Dutch, Polish, Japanese, …), open an issue or PR with a translated copy of those two files.

### How it's put together

- Kotlin and Jetpack Compose, no Material components. The brushed steel, glass cards and drink glasses are drawn by hand (`ui/theme/LuxeTheme.kt`, `ui/components/`).
- Room for beans, shots, puck photos and settings, with every migration kept.
- Pump detection is a Goertzel filter at the mains frequency compared with the bands either side and the room's own hum (`audio/PumpDetector.kt`). Grinder and beep detectors sit next to it.
- The puck, key and clip QR codes all point at a tiny HTTP server on port 8765 that only runs while that screen is open, with one-time tokens (`puck/PuckServer.kt`).
- Machine facts come from the official manuals ([`docs/es601eu-manual-facts.md`](docs/es601eu-manual-facts.md)). Community advice is kept separate and labelled in the app.

---

## Support Luxe

Luxe is free, offline and open source — no accounts, no ads, no paywalls. If it helped you dial in a good cup, you can **[buy me a bag of coffee](https://ko-fi.com/davidmarinangeli)** (totally optional).

---

MIT licensed, see [LICENSE](LICENSE). Do what you like with the code.

Luxe is a personal project and has nothing to do with SharkNinja. Ninja and Ninja Luxe Café are their trademarks.
