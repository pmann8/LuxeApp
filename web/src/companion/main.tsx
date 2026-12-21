// The companion page: what the phone in your pocket opens when it scans a QR code on the dock. Served by the
// dock (PuckServer) over the local Wi-Fi, never from GitHub Pages: it talks to the dock's own endpoints.
// Same design system as the app (styles.css, ui.tsx), laid out for a phone held in portrait.
import { render } from 'preact';
import { useEffect, useRef, useState } from 'preact/hooks';
import { parseLang, setLang, t } from '../i18n';
import { Cta, Ghost, Icon, Lab, NumberDisc, type IconName } from '../ui';
import '../styles.css';
import './companion.css';

type Cfg =
  | { kind: 'home' }
  | { kind: 'puck'; token: string; stage: 'before' | 'after' | 'bag'; maxPx?: number }
  | { kind: 'key'; token: string }
  | { kind: 'clips'; token: string; model: string }
  | { kind: 'expired'; what?: 'puck' | 'key' | 'clips' };

/** Puck verdict or key test, as the dock reports it on /s/<token>. */
type Status = { state: 'unknown' | 'analysing' | 'testing' | 'done' | 'failed'; verdict?: string; issue?: string; source?: string; checks?: string[]; error?: string };

function config(): Cfg & { lang?: string } {
  const raw = (window as any).LUXE;
  if (raw && typeof raw === 'object') return raw;
  // Opened outside the dock (vite dev): the query string stands in for the config.
  const q = new URLSearchParams(location.search);
  return { kind: (q.get('kind') as any) ?? 'home', token: q.get('token') ?? 'dev', stage: q.get('stage') ?? 'after', model: q.get('model') ?? 'es601', what: q.get('what') ?? 'puck', lang: q.get('lang') ?? undefined } as any;
}

const cfg = config();
setLang(parseLang(cfg.lang) ?? parseLang(navigator.language) ?? 'en');
// The page follows the pocket phone's own light/dark setting.
const light = matchMedia('(prefers-color-scheme: light)');
const applyTheme = () => document.documentElement.className = light.matches ? 'light' : 'dark';
applyTheme();
light.addEventListener?.('change', applyTheme);

/** Polls the dock until the job behind [token] settles (puck analysed, key tested). */
function useStatus(token: string | null): Status | null {
  const [st, setSt] = useState<Status | null>(null);
  useEffect(() => {
    if (!token) return;
    let stop = false;
    let wait = 700;
    const tick = async () => {
      if (stop) return;
      try {
        const r = await fetch(`/s/${token}`, { cache: 'no-store' });
        const s = (await r.json()) as Status;
        setSt(s);
        if (s.state === 'done' || s.state === 'failed') return;
      } catch { /* the dock may be busy: try again */ }
      wait = Math.min(wait * 1.3, 3000);
      setTimeout(tick, wait);
    };
    tick();
    return () => { stop = true; };
  }, [token]);
  return st;
}

/** POST with upload progress (fetch has none). Resolves to the HTTP status, 0 when the dock can't be reached. */
function send(url: string, body: Blob | string, type: string, onProgress?: (f: number) => void): Promise<number> {
  return new Promise((resolve) => {
    const x = new XMLHttpRequest();
    x.open('POST', url);
    x.setRequestHeader('Content-Type', type);
    if (onProgress) x.upload.onprogress = (e) => e.lengthComputable && onProgress(e.loaded / e.total);
    x.onload = () => resolve(x.status);
    x.onerror = () => resolve(0);
    x.send(body);
  });
}

/** Shrinks a camera photo to [max] px on its long side, JPEG 0.85 (the dock takes ≤ 8 MB, JPEG only). */
async function shrink(file: File, max: number): Promise<Blob> {
  const img = await createImageBitmap(file);
  const k = Math.min(1, max / Math.max(img.width, img.height));
  const c = document.createElement('canvas');
  c.width = Math.round(img.width * k);
  c.height = Math.round(img.height * k);
  c.getContext('2d')!.drawImage(img, 0, 0, c.width, c.height);
  return new Promise((r) => c.toBlob((b) => r(b!), 'image/jpeg', 0.85));
}

function Shell({ title, children, action }: { title: string; children: preact.ComponentChildren; action?: preact.ComponentChildren }) {
  return (
    <main class="cmp">
      <header class="cmp-top"><span class="cmp-mark"><Icon name="Cup" size={18} /></span><Lab>{t('cmp_dock')}</Lab></header>
      <h1 class="h title">{title}</h1>
      <div class="cmp-body">{children}</div>
      {action ? <div class="cmp-action">{action}</div> : null}
    </main>
  );
}

/** A thin ring drawn around the round photo: upload progress, then a breathing glow while the dock works. */
function PhotoRing({ src, progress, busy }: { src: string; progress?: number; busy?: boolean }) {
  const r = 47, c = 2 * Math.PI * r;
  return (
    <div class={`cmp-photo ${busy ? 'busy' : ''}`}>
      <img src={src} alt="" />
      <svg viewBox="0 0 100 100" aria-hidden="true">
        <circle cx="50" cy="50" r={r} class="track" />
        {progress != null ? <circle cx="50" cy="50" r={r} class="arc" stroke-dasharray={`${c * progress} ${c}`} /> : null}
      </svg>
    </div>
  );
}

/** The framing guide before the photo: a basket seen from above inside the viewfinder's corners. */
function Framing() {
  return (
    <svg class="cmp-frame" viewBox="0 0 200 200" aria-hidden="true">
      <path class="corner" d="M20 52V20h32M148 20h32v32M180 148v32h-32M52 180H20v-32" />
      <circle cx="100" cy="100" r="62" class="rim" />
      <circle cx="100" cy="100" r="52" class="puck" />
      <circle cx="100" cy="100" r="52" class="puck-sheen" />
      <circle cx="100" cy="100" r="3" class="dot" />
    </svg>
  );
}

function Tip({ icon, text }: { icon: IconName; text: string }) {
  return <div class="cmp-tip"><span class="cmp-tip-ic"><Icon name={icon} size={18} /></span><span>{text}</span></div>;
}

function CheckLine({ line }: { line: string }) {
  const ok = line.startsWith('+');
  return (
    <div class={`cmp-check ${ok ? 'ok' : 'warn'}`}>
      <span class="cmp-check-ic">{ok ? <Icon name="Check" size={16} /> : '!'}</span>
      <span>{line.replace(/^[+!]\s*/, '')}</span>
    </div>
  );
}

function Puck({ token, stage, maxPx = 1600 }: { token: string; stage: 'before' | 'after' | 'bag'; maxPx?: number }) {
  // The bean editor's "Scan the bag" on the dock: same upload, another title and tips; the dock reads the label.
  const bag = stage === 'bag';
  const input = useRef<HTMLInputElement>(null);
  const [photo, setPhoto] = useState<{ url: string; blob: Blob } | null>(null);
  const [phase, setPhase] = useState<'pick' | 'preparing' | 'preview' | 'sending' | 'sent' | 'error'>('pick');
  const [progress, setProgress] = useState(0);
  const [error, setError] = useState('');
  const status = useStatus(phase === 'sent' ? token : null);
  const title = t(bag ? 'cmp_bag' : stage === 'before' ? 'cmp_before' : 'cmp_after');

  const take = () => input.current?.click();
  const picked = async () => {
    const f = input.current?.files?.[0];
    if (!f) return;
    setPhase('preparing');
    const blob = await shrink(f, maxPx);
    if (photo) URL.revokeObjectURL(photo.url);
    setPhoto({ url: URL.createObjectURL(blob), blob });
    setPhase('preview');
    if (input.current) input.current.value = '';
  };
  const upload = async () => {
    if (!photo) return;
    setPhase('sending');
    setProgress(0);
    const code = await send(`/u/${token}`, photo.blob, 'image/jpeg', setProgress);
    if (code === 200) { setProgress(1); setPhase('sent'); return; }
    setError(code === 0 ? t('cmp_offline') : t('cmp_rejected', String(code)));
    setPhase(code === 0 ? 'preview' : 'error');
  };

  const file = <input ref={input} type="file" accept="image/*" capture="environment" hidden onChange={picked} />;

  if (phase === 'pick' || phase === 'preparing') {
    return (
      <Shell title={title} action={<Cta wide icon="Camera" label={phase === 'preparing' ? t('cmp_preparing') : t('cmp_take')} onClick={take} disabled={phase === 'preparing'} />}>
        {file}
        {bag ? null : <Framing />}
        <div class="cmp-tips glass card">
          {bag ? (
            <>
              <Tip icon="Check" text={t('cmp_bag_tip_label')} />
              <Tip icon="Arrow" text={t('cmp_bag_tip_date')} />
              <Tip icon="Drop" text={t('cmp_tip_light')} />
            </>
          ) : (
            <>
              <Tip icon="Arrow" text={t('cmp_tip_above')} />
              <Tip icon="Check" text={t('cmp_tip_rim')} />
              <Tip icon="Drop" text={t('cmp_tip_light')} />
            </>
          )}
        </div>
      </Shell>
    );
  }

  if (phase === 'preview' || phase === 'sending' || phase === 'error') {
    return (
      <Shell title={title} action={phase === 'error' ? null : (
        <div class="backnext">
          <Ghost label={t('cmp_retake')} icon="Refresh" onClick={take} disabled={phase === 'sending'} />
          <Cta wide label={phase === 'sending' ? t('cmp_sending', Math.round(progress * 100)) : t('cmp_send')} onClick={upload} disabled={phase === 'sending'} />
        </div>
      )}>
        {file}
        <PhotoRing src={photo!.url} progress={phase === 'sending' ? progress : undefined} />
        {error ? <p class="note-card">{error}</p> : null}
      </Shell>
    );
  }

  if (bag) {
    return (
      <Shell title={title}>
        <PhotoRing src={photo!.url} />
        <p class="caption center">{t('cmp_bag_sent')}</p>
      </Shell>
    );
  }

  // Sent: the dock analyses it and the verdict shows here as well as on the dock.
  const s = status;
  const settled = s?.state === 'done' || s?.state === 'failed';
  const issue = s?.issue;
  const off = issue && issue !== 'ok';
  return (
    <Shell title={title}>
      <PhotoRing src={photo!.url} busy={!settled} />
      {!settled ? (
        <div class="cmp-wait"><p class="h head">{t('cmp_analysing')}</p><p class="caption">{t('cmp_analysing_sub')}</p></div>
      ) : s!.state === 'failed' ? (
        <p class="note-card">{t('cmp_failed')}</p>
      ) : (
        <section class="glass card cmp-verdict rise">
          <div class="row">
            {issue ? <span class={`cmp-issue ${off ? 'off' : ''}`}><i />{t('coach_chip_puck', t(`coach_puck_${issue}`))}</span> : <Lab>{t('cmp_verdict')}</Lab>}
            <span class="caption">{t(s!.source === 'gemini' ? 'cmp_src_gemini' : 'cmp_src_device')}</span>
          </div>
          {s!.verdict ? <p class="h head">{s!.verdict}</p> : null}
          {(s!.checks ?? []).map((l) => <CheckLine line={l} />)}
        </section>
      )}
      {settled ? <p class="caption center">{stage === 'before' ? `${t('cmp_saved_before')} · ` : ''}{t('cmp_on_dock_too')}</p> : null}
    </Shell>
  );
}

function Key({ token }: { token: string }) {
  const [key, setKey] = useState('');
  const [phase, setPhase] = useState<'edit' | 'sending' | 'sent'>('edit');
  const [error, setError] = useState('');
  const status = useStatus(phase === 'sent' ? token : null);
  const go = async () => {
    const v = key.trim();
    if (v.length < 10) { setError(t('cmp_key_short')); return; }
    setError('');
    setPhase('sending');
    const code = await send(`/k/${token}`, v, 'text/plain');
    if (code === 200) { setPhase('sent'); return; }
    setPhase('edit');
    setError(code === 0 ? t('cmp_offline') : code === 410 ? t('cmp_expired_body') : t('cmp_rejected', String(code)));
  };
  if (phase === 'sent') {
    const s = status;
    const settled = s?.state === 'done' || s?.state === 'failed';
    return (
      <Shell title={t('cmp_key_title')}>
        <div class={`cmp-seal ${settled ? (s!.state === 'done' ? 'ok' : 'bad') : 'busy'}`}>{settled && s!.state === 'done' ? <Icon name="Check" size={44} /> : settled ? '!' : <Icon name="Bean" size={40} />}</div>
        <p class="h head center">{!settled ? t('cmp_key_testing') : s!.state === 'done' ? t('cmp_key_ok') : t('cmp_key_bad', s!.error ?? '?')}</p>
        {settled ? <p class="caption center">{t('cmp_on_dock_too')}</p> : null}
      </Shell>
    );
  }
  return (
    <Shell title={t('cmp_key_title')} action={<Cta wide label={t('cmp_send')} onClick={go} disabled={phase === 'sending' || key.trim().length === 0} />}>
      <section class="glass card cmp-steps">
        {['cmp_key_1', 'cmp_key_2', 'cmp_key_3'].map((k, i) => <div class="cmp-step"><NumberDisc n={i + 1} open={i === (key ? 2 : 0)} /><span>{t(k)}</span></div>)}
      </section>
      <a class="ghost-btn glass wide" href="https://aistudio.google.com/apikey" target="_blank" rel="noopener">{t('cmp_key_open')}<Icon name="Arrow" size={18} /></a>
      <input class="cmp-field glass" value={key} onInput={(e) => setKey((e.target as HTMLInputElement).value)} placeholder={t('cmp_key_ph')}
        autocomplete="off" autocapitalize="off" spellcheck={false} />
      {error ? <p class="note-card">{error}</p> : null}
    </Shell>
  );
}

type Up = { name: string; size: number; p: number; state: 'wait' | 'up' | 'ok' | 'bad' };

function Clips({ token, model }: { token: string; model: string }) {
  const input = useRef<HTMLInputElement>(null);
  const [files, setFiles] = useState<Up[]>([]);
  const [copied, setCopied] = useState(false);
  const cmd = `python3 tools/setup-video/build_clips.py --model ${model} --download --push ${location.origin}${location.pathname}`;
  const picked = async () => {
    const list = [...(input.current?.files ?? [])];
    if (!list.length) return;
    const ups: Up[] = list.map((f) => ({ name: f.name, size: f.size, p: 0, state: 'wait' }));
    setFiles(ups);
    for (let i = 0; i < list.length; i++) {
      const upd = (u: Partial<Up>) => { ups[i] = { ...ups[i], ...u }; setFiles([...ups]); };
      upd({ state: 'up' });
      const code = await send(`/c/${token}?file=${encodeURIComponent(list[i].name)}`, list[i], 'application/octet-stream', (p) => upd({ p }));
      upd({ state: code === 200 ? 'ok' : 'bad', p: 1 });
    }
  };
  const copy = () => {
    // The page is plain http on the LAN, so navigator.clipboard is off: a hidden field and execCommand still copy.
    const ta = document.createElement('textarea');
    ta.value = cmd;
    document.body.appendChild(ta);
    ta.select();
    const ok = document.execCommand('copy');
    ta.remove();
    setCopied(ok);
  };
  const done = files.filter((f) => f.state === 'ok').length;
  return (
    <Shell title={t('cmp_clips_title', model.toUpperCase())} action={<Cta wide label={t('cmp_clips_pick')} onClick={() => input.current?.click()} />}>
      <input ref={input} type="file" accept=".mp4,.jpg,video/mp4,image/jpeg" multiple hidden onChange={picked} />
      <p class="soft">{t('cmp_clips_body')}</p>
      {files.length ? (
        <section class="glass card cmp-files">
          <Lab>{t('cmp_clips_done', done, files.length)}</Lab>
          {files.map((f) => (
            <div class={`cmp-file ${f.state}`}>
              <span class="name">{f.name}</span>
              <span class="bar"><i style={{ width: `${Math.round(f.p * 100)}%` }} /></span>
              <span class="mark">{f.state === 'ok' ? <Icon name="Check" size={16} /> : f.state === 'bad' ? '!' : ''}</span>
            </div>
          ))}
        </section>
      ) : null}
      <section class="glass card">
        <span class="caption">{t('cmp_clips_cmd')}</span>
        <code class="cmp-cmd" onClick={copy}>{cmd}</code>
        {copied ? <span class="caption amber-text">✓</span> : null}
      </section>
    </Shell>
  );
}

function Home() {
  // Where each QR lives on the dock, in the dock's own labels.
  const path = (...k: string[]) => k.map((x) => t(x)).join(' → ');
  const rows: [IconName, string, string][] = [
    ['Camera', 'cmp_home_puck', t('cmp_home_puck_how', t('check_puck'))],
    ['Bean', 'cmp_home_key', path('set_title', 'set_tab_ai', 'set_ai_qr_show')],
    ['Play', 'cmp_home_clips', path('set_title', 'set_tab_machine', 'set_clips_receive')],
  ];
  return (
    <Shell title={t('cmp_home_title')}>
      <div class="cmp-seal ok"><Icon name="Check" size={44} /></div>
      <p class="soft">{t('cmp_home_body')}</p>
      <section class="glass card cmp-list">
        {rows.map(([ic, name, how]) => (
          <div class="cmp-row"><span class="cmp-tip-ic"><Icon name={ic} size={20} /></span><div><div class="name">{t(name)}</div><div class="caption">{how}</div></div></div>
        ))}
      </section>
    </Shell>
  );
}

function Expired() {
  return (
    <Shell title={t('cmp_expired_title')}>
      <div class="cmp-seal bad">!</div>
      <p class="soft">{t('cmp_expired_body')}</p>
    </Shell>
  );
}

function Companion() {
  switch (cfg.kind) {
    case 'puck': return <Puck token={cfg.token} stage={cfg.stage} maxPx={cfg.maxPx} />;
    case 'key': return <Key token={cfg.token} />;
    case 'clips': return <Clips token={cfg.token} model={cfg.model} />;
    case 'expired': return <Expired />;
    default: return <Home />;
  }
}

render(<Companion />, document.getElementById('app')!);
