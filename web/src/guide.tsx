// Ninja's photos and clips in the guides (GuidePhotos.kt, GuidePhotoView.kt, Clip.kt on the phone).
//
// Photos: hotlinked from Ninja's own image server (assets.sharkninja.com allows it, with CORS), never copied into
// this repository. The service worker keeps them once seen, and they are fetched as soon as the machine is picked,
// as the phone downloads them during onboarding.
// Clips: Ninja's official ES601 "Getting started" video on YouTube, played as the segment for the step on demand
// ("?"), muted and looping. The phone plays local cuts of the same video inside the card; the web cannot ship those.
import { useEffect, useRef, useState } from 'preact/hooks';
import { t } from './i18n';
import { M } from './machine';
import { Icon } from './ui';

export interface Spot { photo: string; fx: number; fy: number; r: number; win: number; motion: 'pulse' | 'turn' | 'lock'; label: string }
type Guide = { photos: Record<string, string>; spots: Record<string, Spot> };
const G = (M as unknown as { guidePhotos: Record<string, Guide> }).guidePhotos;

/** The brew guide's spot for step 1 (basket) … 6 (brew) on this machine, with the photo's URL. */
export function brewSpot(model: string, step: number): (Spot & { url: string }) | null {
  const g = G[model];
  const s = g?.spots[String(step)];
  return s && g.photos[s.photo] ? { ...s, url: g.photos[s.photo] } : null;
}

/** Fetch a machine's photos now so the guide never waits on the network (the service worker keeps them). */
export function prefetchPhotos(model: string) {
  Object.values(G[model]?.photos ?? {}).forEach((u) => { void fetch(u, { mode: 'cors' }).catch(() => {}); });
}

// ----- clips: segments of Ninja's official video (times as tools/setup-video/brew_clips.py cuts them) -----
const ES601_VIDEO = 'DIwZvdYx9jo';
const ES601_BREW: Record<number, [number, number]> = { 1: [143, 151], 2: [153.5, 160.5], 3: [180, 188], 4: [199, 204], 5: [212, 217], 6: [218, 222] };
export interface ClipRef { video: string; from: number; to: number }
/** Only the ES601 has an official video whose steps are timed so far. */
export const brewClip = (model: string, step: number): ClipRef | null =>
  model === 'es601' && ES601_BREW[step] ? { video: ES601_VIDEO, from: ES601_BREW[step][0], to: ES601_BREW[step][1] } : null;

/**
 * The clip over the whole screen (the phone's "?" on a step): YouTube's privacy-enhanced player, muted, looping the
 * step's seconds. It talks to the player with postMessage (no YouTube script on the page). A tap closes it.
 */
export function ClipOverlay({ clip, onClose }: { clip: ClipRef; onClose: () => void }) {
  const frame = useRef<HTMLIFrameElement>(null);
  const origin = 'https://www.youtube-nocookie.com';
  const src = `${origin}/embed/${clip.video}?start=${Math.floor(clip.from)}&end=${Math.ceil(clip.to)}&autoplay=1&mute=1&playsinline=1&controls=0&rel=0&modestbranding=1&enablejsapi=1&origin=${encodeURIComponent(location.origin)}`;
  useEffect(() => {
    const send = (func: string, args: unknown[] = []) => frame.current?.contentWindow?.postMessage(JSON.stringify({ event: 'command', func, args }), origin);
    const onMsg = (e: MessageEvent) => {
      if (e.origin !== origin || typeof e.data !== 'string') return;
      try {
        const m = JSON.parse(e.data);
        const time = m.info?.currentTime;
        // Ended (state 0) or past the step's end: back to its start.
        if (m.info?.playerState === 0 || (typeof time === 'number' && time >= clip.to - 0.15)) { send('seekTo', [clip.from, true]); send('playVideo'); }
      } catch { /* not the player's message */ }
    };
    addEventListener('message', onMsg);
    const listen = setInterval(() => frame.current?.contentWindow?.postMessage(JSON.stringify({ event: 'listening' }), origin), 500);
    const key = (e: KeyboardEvent) => e.key === 'Escape' && onClose();
    addEventListener('keydown', key);
    return () => { removeEventListener('message', onMsg); removeEventListener('keydown', key); clearInterval(listen); };
  }, [clip.video, clip.from, clip.to]);
  return (
    <div class="clip-over" onClick={onClose} role="dialog" aria-label={t('brew_video_label')}>
      {/* Taps on the video stay with YouTube (an ad's Skip, David 2026-12-16); outside it or ✕ closes the clip. */}
      <div class="clip-box" onClick={(e) => e.stopPropagation()}>
        <iframe ref={frame} src={src} title={t('brew_video_label')} allow="autoplay; encrypted-media" />
      </div>
      <button class="round-ic glass clip-close" onClick={onClose} aria-label={t('web_close')}><Icon name="Close" size={20} /></button>
      <span class="caption clip-note">{t('web_clip_close')} · {t('web_clip_source')}</span>
    </div>
  );
}

/** The "?" in a step card's corner that opens the step's clip. */
export function ClipButton({ onClick }: { onClick: () => void }) {
  return <button class="clip-btn glass" onClick={onClick} aria-label={t('brew_video_show')}><Icon name="Help" size={20} /></button>;
}

/**
 * Ninja's photo of the owner's machine, zoomed on the control the step is about (GuidePhotoView): the view drifts
 * slowly toward the control, the amber ring draws itself and then pulses, the label rises in, and the motion hint
 * shows what the hand does (a dial turned back and forth, or the portafilter swinging from insert to lock).
 */
export function GuidePhoto({ spot, url }: { spot: Spot; url: string }) {
  const box = useRef<HTMLDivElement>(null);
  const [size, setSize] = useState<[number, number] | null>(null);
  const [img, setImg] = useState<[number, number] | null>(null);
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    const el = box.current;
    if (!el) return;
    const ro = new ResizeObserver(() => setSize([el.clientWidth, el.clientHeight]));
    ro.observe(el);
    return () => ro.disconnect();
  }, []);
  // A photo already in the browser's cache can finish loading before this effect runs (steps 3 and 4 reuse step 1's
  // photo): clearing the size here then hid it for good (David, 2026-12-16). Read it from the image when it is complete.
  const pic = useRef<HTMLImageElement>(null);
  useEffect(() => {
    setFailed(false);
    const i = pic.current;
    setImg(i && i.complete && i.naturalWidth > 0 ? [i.naturalWidth, i.naturalHeight] : null);
  }, [url]);
  const ready = size && img && size[0] > 0 && size[1] > 0;
  // The window of the photo the card shows: spot.win of its width, 9% tighter at the end of the drift (z 0 → 1).
  const view = (z: number) => {
    const [w, h] = size!, [iw, ih] = img!;
    const ww = Math.min(spot.win * iw * (1 - 0.09 * z), iw);
    const wh = Math.min(ww * h / w, ih);
    const left = Math.max(0, Math.min(spot.fx * iw - ww / 2, iw - ww));
    const top = Math.max(0, Math.min(spot.fy * ih - wh / 2, ih - wh));
    const k = w / ww;
    return { k, left, top, cx: (spot.fx * iw - left) * k, cy: (spot.fy * ih - top) * k, r: spot.r * iw * k };
  };
  const a = ready ? view(0) : null, b = ready ? view(1) : null, mid = ready ? view(0.5) : null;
  const tf = (v: { k: number; left: number; top: number }) => `scale(${v.k}) translate(${-v.left}px, ${-v.top}px)`;
  const ix = spot.fx * (img?.[0] ?? 0), iy = spot.fy * (img?.[1] ?? 0), ir = spot.r * (img?.[0] ?? 0);
  const px = mid ? 1 / mid.k : 1; // one screen pixel in the photo's own units
  return (
    <div class="gphoto" ref={box}>
      {failed ? null : (
        <div class="gp-layer" style={ready ? { '--a': tf(a!), '--b': tf(b!), width: `${img![0]}px`, height: `${img![1]}px` } as Record<string, string> : { visibility: 'hidden' }}>
          <img ref={pic} crossOrigin="anonymous" src={url} alt="" onLoad={(e) => { const i = e.currentTarget; setImg([i.naturalWidth, i.naturalHeight]); }} onError={() => setFailed(true)} />
          {ready ? (
            <svg class={`gp-marks ${spot.motion}`} viewBox={`0 0 ${img![0]} ${img![1]}`} style={{ '--px': `${px}` } as Record<string, string>} aria-hidden="true">
              <rect class="gp-dim" x="0" y="0" width={img![0]} height={img![1]} />
              <circle class="gp-ping" cx={ix} cy={iy} r={ir} stroke-width={2 * px} />
              <circle class="gp-ring" cx={ix} cy={iy} r={ir} stroke-width={3.5 * px} pathLength={100} transform={`rotate(-90 ${ix} ${iy})`} />
              {spot.motion === 'turn' ? <Turn x={ix} y={iy} r={ir * 1.35} px={px} /> : null}
              {spot.motion === 'lock' ? <Lock x={ix} y={iy} r={ir} px={px} /> : null}
            </svg>
          ) : null}
        </div>
      )}
      {ready ? <span class="gp-label" style={{ top: `${Math.min(mid!.cy + mid!.r * 1.5, size![1] - 48)}px` }}>{t(spot.label)}</span> : null}
      {ready ? <span class="gp-credit">{t('photo_credit')}</span> : null}
    </div>
  );
}

/** An arc with an arrowhead over the dial, rocking back and forth: "turn this". */
function Turn({ x, y, r, px }: { x: number; y: number; r: number; px: number }) {
  const at = (deg: number) => [x + r * Math.cos((deg * Math.PI) / 180), y + r * Math.sin((deg * Math.PI) / 180)];
  const [sx, sy] = at(-140), [ex, ey] = at(-40);
  const h = 9 * px;
  return (
    <g class="gp-turn" style={{ transformOrigin: `${x}px ${y}px` }}>
      <path d={`M${sx} ${sy} A${r} ${r} 0 0 1 ${ex} ${ey}`} stroke-width={3 * px} />
      <path d={`M${ex - h} ${ey - h * 0.35} L${ex} ${ey} L${ex - h * 0.15} ${ey - h}`} stroke-width={3 * px} />
    </g>
  );
}

/** A swing under the group head, drawn from the insert mark to lock: "in at the left, turn to the right". */
function Lock({ x, y, r, px }: { x: number; y: number; r: number; px: number }) {
  const span = r * 1.9;
  const fx = x - span, fy = y + r * 0.55, tx = x + span, ty = y + r * 0.55, cx = x, cy = y + r * 2.1;
  const h = 9 * px;
  return (
    <g class="gp-lock">
      <path class="swing" d={`M${fx} ${fy} Q${cx} ${cy} ${tx} ${ty}`} stroke-width={3 * px} pathLength={100} />
      <circle class="from" cx={fx} cy={fy} r={5 * px} />
      <path class="head" d={`M${tx - h} ${ty - h * 0.2} L${tx} ${ty} L${tx - h * 0.5} ${ty + h * 0.8}`} stroke-width={3 * px} />
    </g>
  );
}
