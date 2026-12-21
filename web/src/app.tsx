import { useEffect, useRef, useState } from 'preact/hooks';
import { LANGS, t, currentLang, setLang, type Lang } from './i18n';
import { DOCK_KEEP_ON, DOCK_SHELF, DOCK_SHELF_MIN, SHELF_MINUTES, createIdleController, createWakeLock, shelfTimeoutMs } from './dock';
import { M, drinkById, profileOf } from './machine';
import { backupJson, restoreJson, useSetting } from './store';
import { BackButton, Cta, Ghost, Icon, Lab, TabBar } from './ui';
import { CLOCK_KEY, type Go, type Route } from './nav';
import { Home } from './screens/home';
import { Brew, Recipe } from './screens/brew';
import { Timer } from './screens/timer';
import { PuckCheck } from './screens/puck';
import { ios, standalone, useInstall } from './install';
import { InstallChip } from './screens/install';
import { GEMINI_KEY } from './puck';
import { AI_SHOT, testKey } from './shotreader';
import { prefetchPhotos } from './guide';
import { Coach } from './screens/coach';
import { Log } from './screens/log';
import { Beans } from './screens/beans';
import { Care } from './screens/care';
import { Inventory, Unlock } from './screens/pantry';
import { ImportDrink, MyDrinkEditor } from './screens/mydrink';
import { drinkInHash } from './mine';
import { Shelf } from './screens/shelf';
import { GiftBeanButton, Support, supportUrl } from './screens/support';
import { GuestCard, GuestHome } from './screens/guest';
import { GUEST_ON, IDLE_MS, guestActive, visitingHost } from './guest';
import { set } from './store';

export function App() {
  const [model, setModel] = useSetting('machine.model', '');
  const [region, setRegion] = useSetting('machine.region', navigator.language.endsWith('US') ? 'us' : 'eu');
  const [theme, setTheme] = useSetting('theme', matchMedia('(prefers-color-scheme: light)').matches ? 'light' : 'dark');
  const [lang, setL] = useState<Lang>(currentLang());
  const [shelfOn] = useSetting(DOCK_SHELF, 'off');
  const [shelfMin] = useSetting(DOCK_SHELF_MIN, '10');
  const [keepOn] = useSetting(DOCK_KEEP_ON, 'off');
  const [shelf, setShelf] = useState(false);
  const idleRef = useRef<ReturnType<typeof createIdleController> | null>(null);
  const wakeRef = useRef<ReturnType<typeof createWakeLock> | null>(null);
  // A route in the hash (`#{"name":"brew",...}`) opens that screen directly: screenshots, and later shared links.
  const [route, setRoute] = useState<Route>(() => {
    if (guestActive()) return { name: 'guest' };
    const shared = drinkInHash(location.hash);
    if (shared) return { name: 'import', code: shared };
    try { if (location.hash.length > 1) return JSON.parse(decodeURIComponent(location.hash.slice(1))) as Route; } catch { /* ignore */ }
    return model ? { name: 'home' } : { name: 'setup' };
  });
  useEffect(() => {
    const idle = createIdleController({ timeoutMs: shelfTimeoutMs(shelfMin), onIdle: () => setShelf(true) });
    const wl = createWakeLock();
    idleRef.current = idle;
    wakeRef.current = wl;
    return () => { idle.dispose(); wl.dispose(); };
  }, []);
  useEffect(() => {
    const suppress = shelf || route.name === 'timer' || route.name === 'setup';
    idleRef.current?.configure({ enabled: shelfOn === 'on', suppressed: suppress, timeoutMs: shelfTimeoutMs(shelfMin) });
  }, [shelfOn, shelfMin, shelf, route.name]);
  useEffect(() => {
    wakeRef.current?.setEnabled(keepOn === 'on' || shelf);
  }, [keepOn, shelf]);
  const wake = () => { setShelf(false); idleRef.current?.poke(); };
  const go: Go = (r, replace) => {
    setRoute(r);
    if (replace) history.replaceState(r, ''); else history.pushState(r, '');
    window.scrollTo(0, 0);
  };
  useEffect(() => {
    // A host's menu keeps its link, so a reload opens it again.
    history.replaceState(route, '', visitingHost() ? location.pathname + location.hash : location.pathname);
    const onPop = (e: PopStateEvent) => setRoute(e.state ?? { name: 'home' });
    addEventListener('popstate', onPop);
    return () => removeEventListener('popstate', onPop);
  }, []);
  useEffect(() => { document.documentElement.className = theme; }, [theme]);
  // Guest / Airbnb mode: only the guest home and the guides; back to the guest home after 2 min without a touch.
  const guest = guestActive();
  useEffect(() => {
    if (!guest) return;
    let last = Date.now();
    const touch = () => { last = Date.now(); };
    const evs = ['pointerdown', 'keydown', 'touchstart', 'wheel'];
    evs.forEach((e) => addEventListener(e, touch, { passive: true }));
    const timer = setInterval(() => { if (Date.now() - last >= IDLE_MS && history.state?.name !== 'guest') { last = Date.now(); go({ name: 'guest' }, true); } }, 5000);
    return () => { evs.forEach((e) => removeEventListener(e, touch)); clearInterval(timer); };
  }, [guest]);
  const switchLang = (l: Lang) => { setLang(l); setL(l); };
  // Ninja's photos for this machine, fetched as soon as it is picked so the guide never waits (the phone's onboarding).
  useEffect(() => { if (model) prefetchPhotos(model); }, [model]);
  const p = profileOf(model || 'es601', region);
  const code = p.code;
  const top = (
    <div class="top-actions">
      <InstallChip where="top" />
      <GiftBeanButton onClick={() => go({ name: 'support' })} />
      {shelfOn === 'on' ? (
        <button class="round-ic glass" onClick={() => setShelf(true)} aria-label={t('shelf_label')}>
          <Icon name="Clock" size={18} />
        </button>
      ) : null}
      <button class="round-ic glass" onClick={() => setTheme(theme === 'dark' ? 'light' : 'dark')} aria-label="theme">
        <Icon name={theme === 'dark' ? 'Drop' : 'Cup'} size={18} />
      </button>
      <button class="chip" onClick={() => go({ name: 'setup' })}>{code}</button>
    </div>
  );
  if (guest) {
    const ok = route.name === 'brew' || route.name === 'recipe' || route.name === 'timer';
    const gd = ok && 'id' in route && typeof route.id === 'string' ? drinkById(route.id) : undefined;
    return (
      <div class="app guest-app" key={lang}>
        {route.name === 'brew' && gd && <Brew key={gd.id} d={gd} p={p} from={route.from} step={route.step} go={go} />}
        {route.name === 'recipe' && gd && <Recipe key={gd.id} d={gd} p={p} start={route.step ?? 0} go={go} />}
        {route.name === 'timer' && gd && <Timer d={gd} p={p} from={route.from} go={go} mainsHz={p.mainsHz} />}
        {!gd ? <GuestHome p={p} go={go} /> : null}
        {shelf ? <Shelf p={p} onWake={wake} /> : null}
      </div>
    );
  }
  const tab = route.name === 'log' || route.name === 'coach' || (route.name === 'puck' && route.shot != null) ? 'log' : route.name === 'beans' ? 'beans' : route.name === 'care' ? 'care' : 'drinks';
  const showTabs = route.name === 'home' || route.name === 'log' || (route.name === 'beans' && !route.edit) || (route.name === 'care' && !route.topic);
  const d = 'id' in route && typeof route.id === 'string' ? drinkById(route.id) : undefined;

  return (
    <div class={`app ${showTabs ? 'with-tabs' : ''}`} key={lang}>
      {route.name !== 'setup' ? <TabBar tab={tab} onTab={(k) => go(k === 'log' || k === 'beans' || k === 'care' ? { name: k } : { name: 'home' }, true)} labels={{ drinks: t('nav_drinks'), beans: t('nav_beans'), log: t('nav_log'), care: t('nav_care') }} /> : null}
      {route.name === 'setup' && (
        <Setup model={model} region={region} lang={lang} onLang={switchLang} onRegion={setRegion}
          onPick={(m) => { const first = !model; setModel(m); if (first) go({ name: 'home' }, true); }}
          onDone={model ? () => go({ name: 'home' }, true) : undefined}
          onOpenClock={() => { go({ name: 'home' }, true); setShelf(true); }}
          onSupport={() => go({ name: 'support' })}
          onGuest={() => go({ name: 'guest' }, true)}
          wakeSupported={wakeRef.current?.supported ?? (typeof navigator !== 'undefined' && 'wakeLock' in navigator)} />
      )}
      {route.name === 'home' && <Home p={p} cat={route.cat} go={go} top={top} />}
      {route.name === 'brew' && d && <Brew key={d.id} d={d} p={p} from={route.from} step={route.step} go={go} />}
      {route.name === 'recipe' && d && <Recipe key={d.id} d={d} p={p} start={route.step ?? 0} go={go} />}
      {route.name === 'timer' && d && <Timer d={d} p={p} from={route.from} go={go} mainsHz={p.mainsHz} />}
      {route.name === 'puck' && <PuckCheck key={`${route.shot}-${route.id}`} p={p} shot={route.shot} id={route.id} go={go} />}
      {route.name === 'coach' && <Coach key={route.shot} id={route.shot} startDetails={route.details} go={go} />}
      {route.name === 'log' && <Log p={p} go={go} />}
      {route.name === 'care' && <Care key={route.topic} p={p} topic={route.topic} go={go} />}
      {route.name === 'inventory' && <Inventory go={go} />}
      {route.name === 'unlock' && <Unlock p={p} go={go} />}
      {route.name === 'import' && <ImportDrink key={route.code} p={p} code={route.code} go={go} />}
      {route.name === 'mine' && <MyDrinkEditor key={`${route.id}-${route.page}`} p={p} id={route.id} page={route.page} go={go} />}
      {route.name === 'beans' && <Beans key={`${route.edit}-${route.id}`} p={p} edit={route.edit} id={route.id} go={go} />}
      {route.name === 'support' && <Support go={go} />}
      {shelf ? <Shelf p={p} onWake={wake} /> : null}
    </div>
  );
}


/** First run: the machine. Later (the machine chip on Home): language, machine, region, dock, audio, AI, backup, install. */
function Setup(props: {
  model: string; region: string; lang: Lang; onLang: (l: Lang) => void; onRegion: (r: string) => void;
  onPick: (m: string) => void; onDone?: () => void; onOpenClock: () => void; onSupport: () => void; onGuest: () => void; wakeSupported: boolean;
}) {
  const [msg, setMsg] = useState('');
  const curIsMini = M.models.find((m) => m.id === props.model)?.isMini ?? false;
  const [familyMini, setFamilyMini] = useState(curIsMini);
  const [scaleNote, setScaleNote] = useState(false);
  useEffect(() => { if (props.model) setFamilyMini(curIsMini); }, [props.model, curIsMini]);
  const familyModels = M.models.filter((m) => m.isMini === familyMini);
  const pick = (id: string) => {
    const nextMini = M.models.find((m) => m.id === id)?.isMini ?? false;
    if (props.model && nextMini !== curIsMini) setScaleNote(true);
    props.onPick(id);
  };
  const save = () => {
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([backupJson()], { type: 'application/json' }));
    a.download = `luxe-backup-${new Date().toISOString().slice(0, 10)}.json`;
    a.click();
  };
  const restore = (f?: File) => { if (f) f.text().then((txt) => { const n = restoreJson(txt); setMsg(n == null ? t('web_import_bad') : t('web_imported', n)); }); };
  const inst = useInstall();
  return (
    <main class="page setup">
      {props.onDone ? <div class="title-row"><BackButton onClick={props.onDone} /><div class="lab">{t('web_settings')}</div></div> : <div class="lab">{t('onb_eyebrow')}</div>}
      <h1 class="h title">{t('onb_machine_title')}</h1>
      <div class="segmented lang-seg">
        {LANGS.map((l) => (
          <button class={props.lang === l ? 'on' : ''} onClick={() => props.onLang(l)}>{t(`onb_lang_${l}`)}</button>
        ))}
      </div>
      <div class="segmented">
        <button class={!familyMini ? 'on' : ''} onClick={() => { setFamilyMini(false); if (props.model && curIsMini) pick('es601'); }}>{t('onb_family_full')}</button>
        <button class={familyMini ? 'on' : ''} onClick={() => { setFamilyMini(true); if (props.model && !curIsMini) pick('es351'); }}>{t('onb_family_mini')}</button>
      </div>
      <div class="machines">
        {familyModels.map((m) => (
          <button class={`glass card machine ${props.model === m.id ? 'sel' : ''}`} onClick={() => pick(m.id)}>
            <span class="code">{m.code}</span>
            <span class="h head">{t(m.name)}</span>
            <span class="caption">{t(m.summary)}</span>
          </button>
        ))}
      </div>
      {scaleNote ? <p class="note-card inline">{t('set_grind_scale_note')}</p> : null}
      <Lab>{t('onb_region_label')}</Lab>
      <div class="segmented">
        {['eu', 'us'].map((r) => (
          <button class={props.region === r ? 'on' : ''} onClick={() => props.onRegion(r)}>{t(`region_${r}_short`)}</button>
        ))}
      </div>
      {props.onDone ? (
        <>
          {!standalone() ? (
            <section class="glass card">
              <Lab>{t('web_install')}</Lab>
              <p class="soft">{ios() ? t('web_install_ios') : t('web_install_android')}</p>
              {inst.can ? <Ghost icon="Arrow" label={t('web_install_go')} onClick={() => void inst.install()} /> : null}
            </section>
          ) : null}
          <DockCard onOpenClock={props.onOpenClock} wakeSupported={props.wakeSupported} />
          <AudioCard />
          <AiCard />
          <GuestCard p={profileOf(props.model || 'es601', props.region)} model={props.model || 'es601'} region={props.region}
            onStart={() => { set(GUEST_ON, 'on'); props.onGuest(); }} />
          <section class="glass card">
            <Lab>{t('web_backup')}</Lab>
            <p class="soft">{t('web_backup_body')}</p>
            <div class="row">
              <Ghost icon="Arrow" label={t('web_export')} onClick={save} />
              <label class="ghost-btn glass file"><Icon name="Refresh" size={18} /><span>{t('web_import')}</span>
                <input type="file" accept="application/json,.json" hidden onChange={(e) => restore((e.target as HTMLInputElement).files?.[0])} />
              </label>
            </div>
            {msg ? <p class="caption">{msg}</p> : null}
          </section>
          <SupportCard onOpen={props.onSupport} />
          <div class="backnext"><Cta wide label={t('web_done')} onClick={props.onDone} /></div>
        </>
      ) : null}
    </main>
  );
}

/** Gemini AI (Settings on the phone): the owner's own free key, kept in this browser and sent only to Google. */
function AiCard() {
  const [key, setKey] = useSetting(GEMINI_KEY, '');
  const [shot, setShot] = useSetting(AI_SHOT, 'on');
  const [text, setText] = useState('');
  const [test, setTest] = useState<string | null>(null);
  const has = key.trim() !== '';
  return (
    <section class="glass card">
      <Lab>{t('set_ai_sec')}</Lab>
      <p class="soft">{t(has ? 'set_ai_key_set' : 'set_ai_key_unset')}</p>
      <div class="pk-key-edit">
        <input class="well" type="password" autoComplete="off" placeholder={t('set_ai_key')} value={text} onInput={(e) => setText((e.target as HTMLInputElement).value)} />
        <button class="link acc" disabled={!text.trim()} onClick={() => { setKey(text.trim()); setText(''); setTest(null); }}>{t('pk_key_save')}</button>
        {has ? <button class="link" onClick={async () => { setTest(t('set_ai_testing')); setTest((await testKey(key.trim())) ?? t('set_ai_ok')); }}>{t('set_ai_test')}</button> : null}
      </div>
      {test ? <p class="caption">{test}</p> : null}
      <div class="setting-row">
        <span>{t('set_ai_shot')}</span>
        <div class="segmented fill">
          {['off', 'on'].map((v) => <button class={(shot === 'off' ? 'off' : 'on') === v ? 'on' : ''} onClick={() => setShot(v)}>{t(`set_${v}`)}</button>)}
        </div>
      </div>
    </section>
  );
}

/** Dock / idle clock settings on the web (low-power OLED standby clock + optional Wake Lock). */
function DockCard({ onOpenClock, wakeSupported }: { onOpenClock: () => void; wakeSupported: boolean }) {
  const [shelf, setShelf] = useSetting(DOCK_SHELF, 'off');
  const [mins, setMins] = useSetting(DOCK_SHELF_MIN, '10');
  const [keep, setKeep] = useSetting(DOCK_KEEP_ON, 'off');
  const [clock, setClock] = useSetting(CLOCK_KEY, 'auto');
  return (
    <section class="glass card">
      <Lab>{t('set_dock_sec')}</Lab>
      <div class="setting-row">
        <span>{t('set_clock')}</span>
        <div class="segmented fill">
          {([['auto', 'set_units_auto'], ['12', 'set_clock_12'], ['24', 'set_clock_24']] as const).map(([v, k]) => (
            <button class={(clock || 'auto') === v ? 'on' : ''} onClick={() => setClock(v)}>{t(k)}</button>
          ))}
        </div>
      </div>
      <div class="setting-row">
        <span>{t('set_dock_shelf')}</span>
        <div class="segmented fill">
          {['off', 'on'].map((x) => <button class={(shelf === 'on' ? 'on' : 'off') === x ? 'on' : ''} onClick={() => setShelf(x)}>{t(`set_${x}`)}</button>)}
        </div>
      </div>
      {shelf === 'on' ? (
        <div class="setting-row">
          <span>{t('set_dock_timeout')}</span>
          <div class="segmented fill">
            {SHELF_MINUTES.map((m) => <button class={String(m) === mins ? 'on' : ''} onClick={() => setMins(String(m))}>{m}</button>)}
          </div>
        </div>
      ) : null}
      <div class="setting-row">
        <span>{t('set_dock_keep_on')}</span>
        <div class="segmented fill">
          {['off', 'on'].map((x) => <button disabled={!wakeSupported && x === 'on'} class={(keep === 'on' ? 'on' : 'off') === x ? 'on' : ''} onClick={() => setKeep(x)}>{t(`set_${x}`)}</button>)}
        </div>
      </div>
      <p class="caption">{t('web_dock_note')}</p>
      {!wakeSupported ? <p class="caption">{t('web_dock_no_wakelock')}</p> : null}
      <div class="row">
        <Ghost icon="Clock" label={t('web_dock_now')} onClick={onOpenClock} />
      </div>
    </section>
  );
}

/** Audio sensing (Settings on the phone): only the pump ear exists on the web so far. */
function AudioCard() {
  return (
    <section class="glass card">
      <Lab>{t('set_audio_sec')}</Lab>
      <OnOff k="audio.pump" label="set_audio_pump" />
      <OnOff k="audio.grind" label="set_audio_grind" />
      <OnOff k="audio.beep" label="set_audio_beep" />
      <p class="caption">{t('web_mic_note')}</p>
    </section>
  );
}

function OnOff({ k, label }: { k: string; label: string }) {
  const [v, setV] = useSetting(k, 'on');
  return (
    <div class="setting-row">
      <span>{t(label)}</span>
      <div class="segmented fill">
        {['off', 'on'].map((x) => <button class={(v === 'off' ? 'off' : 'on') === x ? 'on' : ''} onClick={() => setV(x)}>{t(`set_${x}`)}</button>)}
      </div>
    </div>
  );
}

/** Optional voluntary tip link opening the standalone Support screen. Hidden when M.supportUrl is blank. */
function SupportCard({ onOpen }: { onOpen: () => void }) {
  if (!supportUrl()) return null;
  return (
    <section class="glass card">
      <Lab>{t('support_sec')}</Lab>
      <p class="soft">{t('support_settings_hint')}</p>
      <div class="row">
        <Ghost icon="Bean" label={t('support_cta')} onClick={onOpen} />
      </div>
    </section>
  );
}
