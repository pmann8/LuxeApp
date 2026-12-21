# Ninja Luxe Café Mini (ES301) & Mini Plus (ES351 / ES352) machine facts

Checked 2026-12-19 against Ninja's own documents. Anything not in one of them is marked **VERIFY**, and the
app does not act on it. Community notes are labelled as such and live in the community layer only.

## Sources

| Ref | Document | Covers |
| --- | --- | --- |
| IB301 | ES301UK Series Owner's Guide (`ES301UKSeries_IB_MP`, ninjakitchen.ie) | ES301UK, 220–240 V |
| IG301 | ES301UK Quick Start Guide (`ES301UK_IG_MP_Mv3`, ninjakitchen.ie) | ES301UK |
| IG350 | ES350UK Series guide (Amazon-hosted PDF `C1a32X67qOL.pdf`) | ES351UK, ES352UK ("specific to ES352" steps marked) |
| RB352 | ES351EU / ES352EU recipe + quick guide booklet (manuals.coolblue.nl) | ES351EU, ES352EU |
| SN301 | sharkninja.com ES301 product page ("In the box") | ES301 US |
| SN351 | sharkninja.com ES351 product page ("In the box") | ES351 US |
| SNUK | sharkninja.co.uk ES351UK / ES352UK product pages | ES351UK, ES352UK |
| CC | coffeecorner.com Mini review (third party) | US drip sizes per basket only |

## Models in the app

| `MachineModel` | Sold as | Froth | Hot water |
| --- | --- | --- | --- |
| `ES301` | Mini: ES301 (US/CA), ES301EU, ES301UK | Manual steam wand with a STEAM / BREW valve (IB301) | No |
| `ES351` | Mini Plus: ES351 (US/CA), ES351EU, ES351UK | 3 hands-free presets: steamed, thin, thick, plus a MANUAL mode (IG350) | No (SNUK, SN351) |
| `ES352` | Mini Plus with hot water: ES352EU, ES352UK | as ES351 | Yes, 200 ml if not stopped, TEMP sets its temperature (IG350) |

No Mini has cold brew, cold-pressed, ristretto / lungo, cold foam or extra-thick froth. No Mini document lists an
americano, so the app offers none on a Mini.

## Baskets

| Region | ES301 | ES351 / ES352 |
| --- | --- | --- |
| EU / UK | Double only (IB301 accessories, IG301) | Single + double (IG350, SNUK, RB352) |
| US / CA | Double + Luxe (SN301) | Double + Luxe (SN351) |

- Single espresso: 9 g → 22.5 ml. Double espresso: 18 g → 45 ml. Outputs ±10 % (IB301, IG350).
- The Mini's Luxe basket is not a quad basket: no Mini guide lists a quad or triple espresso. Its dose: **VERIFY**.
- Strength: 4:1 / 2.5:1 (default) / 2:1 water to grounds, coffee Mild / Default / Bold (IB301, IG301).

## Filter coffee

- EU / UK: Classic, Rich and Over Ice in **175 ml or 235 ml**, brewed in the **double basket**; tamp them like
  espresso so the grounds do not spill (IB301, IG301, IG350). Over Ice: fill the cup with ice first.
- US / CA: 6, 8, 10 and 12 oz; 6 and 8 oz in the double basket, 10 and 12 oz in the Luxe basket (CC, third party;
  **VERIFY** in a US guide). The app maps them to 175 / 235 / 295 / 355 ml.
- The guides name sizes by volume, so the app shows volumes, not the full-size S…XL letters.

## Grinder, temperature, timing

- Grind 1 (finest) to 60 (coarsest) (IB301, IG350). The coach nudges by 2 clicks; grind settings are kept apart
  from 25-step machines (`@60` keys, `shot.grindMax`).
- Brew temperature: hold TEMP/STRENGTH 3 s until TEMP lights, then LO / M / HI (IB301, IG350). It is **not** in
  the hidden menu on the Minis.
- IB301 extraction guide: under 20 s under-extracted; **28–38 s optimum**; over 38 s over-extracted. The app passes
  this to Gemini; the coach's own window is unchanged (it judges the main run after pre-infusion, not total time).

## Hidden menu ("additional settings")

Open: ES301 hold DESCALE 3 s (IB301); Mini Plus press MENU, press again to leave (IG350). Turn the centre dial,
START BREW to select.

| Code | Mini / Mini Plus | Full-size (for comparison) |
| --- | --- | --- |
| _h01–_h05 | beeps, eco, recommended grind, Barista Assist reset, factory reset | same |
| _h06 | **froth temperature** LO / M / HI | brew temperature |
| _h07 | **water hardness** hd 0–5 | froth temperature |
| _h08 | froth volume + ON / OFF (Mini Plus only) | water hardness |

`MachineProfile.codes()` rewrites full-size texts on a Mini (_h06 → TEMP, _h07 → _h06).

## Milk

- ES301 manual frothing (IB301): PRE-HEAT until the check mark lights; tip between 2 and 4 o'clock, a finger from
  the wall, just under the surface; valve to STEAM; thin froth 5–7 s, thick 8–12 s near the surface (gentle
  paper-tearing sound); lower the jug and heat until too hot to touch; valve to BREW before removing; wipe, wand
  down, STEAM 10 s, back to BREW.
- Mini Plus (IG350): dry jug, wand in, MILK TYPE (dairy / plant), FROTH, pick the preset on the froth dial; pushing
  the wand down purges. No whisk is mentioned.
- Jug fill lines: "between MIN and MAX" (IG350). Volumes in ml: **VERIFY** (the app still uses 65 / 235 ml).

## Not in the app for the Minis yet

- First-time setup guide: it follows the full-size manual (water filter, M+ flush), so it is hidden on the Minis.
- Water filter card in Care: no Mini guide lists a filter (**VERIFY**), so it is hidden on the Minis.
- Descale: the Mini guides use 475 ml white vinegar or Ninja powder in 1.1 L water (ES352); the app shows that and
  points to the guide for the rest.
- Official getting-started video: none found; the QR / link opens Ninja's product page for the model.
- Pump and grinder sound on the Minis are unmeasured.

## Community (labelled in the app)

- Lukewarm Mini Plus milk: raise _h06 (froth temperature) to HI and wipe the wand's sensor (Reddit, unverified).
