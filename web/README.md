# Luxe web app

The Luxe companion as a web app (PWA) for any phone, iPhone included: step-by-step guides,
recipes and a tap shot timer for the Ninja Luxe Café ES501 / ES601 / ES701. Free, offline,
no account; everything stays on the phone (localStorage).

It shares its facts and words with the Android app, so the two never disagree:

- `src/gen/strings.{en,it}.json` come from `app/src/main/res/values{,-it}/strings.xml`
  (`npm run strings`, run before every dev/build).
- `src/gen/machine.json` (drinks, doses, outputs, which drinks each model supports) is written
  from `MachineFacts`, `CommunityAdvice` and `MachineProfile` by the `WebDataExport` unit test.
  It fails when the JSON is stale; `./gradlew testDebugUnitTest -Pwebdata --tests '*WebDataExport*'` rewrites it.
- `src/steps.ts` ports the brew and recipe step lists (`BrewScreen.brewSteps`, `RecipeScreen.recipeSteps`)
  using the same string keys.

```
npm install
npm run dev       # http://localhost:5173/Luxe/
npm run build     # dist/, what GitHub Pages serves
npm run shots     # screenshots of the real build (needs Playwright), dark + light
SHOTS_SIZES=iphone,iphone_se,iphone_max npm run shots   # iPhones on their side: notch insets + the scaled dock layout (src/fit.ts)
```

Deploy: `.github/workflows/web.yml` publishes `dist/` to https://davidmarinangeli.github.io/Luxe/ on every
push to main that touches `web/` or the strings.
