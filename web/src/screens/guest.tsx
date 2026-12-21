// Guest / Airbnb mode (GuestScreen + the Guests tab of Settings on the phone): the guest home, the host's PIN pad,
// the host's setup card and the printable countertop QR menu.
import { useEffect, useMemo, useState } from 'preact/hooks';
import { t } from '../i18n';
import { drinkById, drinkName, type Drink, type Profile } from '../machine';
import { activeBean, get, set, tempKey, useSetting, useStore } from '../store';
import {
  GUEST_DRINKS, GUEST_NOTE, GUEST_ON, GUEST_PIN, NOTE_MAX, allowedDrinks, checkPin, guestUrl, hostConfig, toggleDrink, validPin, visitingHost,
} from '../guest';
import { encodeQr, qrPath } from '../qr';
import { Cta, Ghost, Icon, Lab } from '../ui';
import { Columns, openDrink } from './home';
import type { Go } from '../nav';

/** A QR code as inline SVG, light square behind it so phones read it in the dark theme too. */
export function QrSvg({ text, size = 180 }: { text: string; size?: number }) {
  const q = useMemo(() => encodeQr(text), [text]);
  const n = q.size + 4;
  return (
    <svg class="qr" width={size} height={size} viewBox={`0 0 ${n} ${n}`} shape-rendering="crispEdges" role="img" aria-label="QR">
      <rect width={n} height={n} rx={n / 14} fill="#F2EFEA" />
      <path d={qrPath(q)} fill="#15181B" />
    </svg>
  );
}

export function GuestHome({ p, go }: { p: Profile; go: Go }) {
  useStore();
  const visit = visitingHost();
  const drinks = allowedDrinks(get(GUEST_DRINKS), p).map((id) => drinkById(id)).filter((d): d is Drink => !!d);
  const note = (get(GUEST_NOTE) ?? '').trim();
  const bean = activeBean();
  const temp = get(tempKey());
  const [pin, setPin] = useState(false);
  const leave = () => { location.href = location.pathname; };
  return (
    <main class="page guest">
      <header class="top">
        <h1 class="h title">{t('guest_welcome')}</h1>
        <div class="top-actions">
          {visit ? <Ghost icon="Back" label={t('web_guest_leave')} onClick={leave} />
            : <Ghost icon="Lock" label={t('guest_host')} onClick={() => setPin(true)} />}
        </div>
      </header>
      {note ? <p class="note-card guest-note">{note}</p> : null}
      <section class="glass card guest-bean">
        <Lab>{t('guest_bean')}</Lab>
        {bean ? <h2 class="h head">{bean.name}</h2> : <p class="soft">{t('guest_no_bean')}</p>}
        <div class="row tags">
          {temp ? <span class="tag"><span class="dim">{t('brew_temp_tag')}</span> <b>{temp}</b></span> : null}
          <span class="caption locked"><Icon name="Lock" size={14} /> {t('guest_locked')}</span>
        </div>
      </section>
      <Lab>{t('guest_pick')}</Lab>
      <Columns groups={[{ key: 'guest', items: drinks }]} go={go} />
      {visit ? <p class="caption center">{t('web_guest_visit')}</p> : null}
      {pin ? <PinPad check={(x) => checkPin(get(GUEST_PIN), x)} onOk={() => { setPin(false); set(GUEST_ON, 'off'); go({ name: 'home' }, true); }} onCancel={() => setPin(false)} /> : null}
    </main>
  );
}

/** Four dots and a keypad; checked when the fourth digit is in, a wrong PIN clears with a word. */
export function PinPad({ check, onOk, onCancel }: { check: (pin: string) => boolean; onOk: () => void; onCancel: () => void }) {
  const [v, setV] = useState('');
  const [wrong, setWrong] = useState(false);
  const type = (d: string) => {
    if (v.length >= 4) return;
    const n = v + d;
    setWrong(false);
    if (n.length < 4) { setV(n); return; }
    if (check(n)) onOk(); else { setWrong(true); setV(''); }
  };
  useEffect(() => {
    const k = (e: KeyboardEvent) => {
      if (/^\d$/.test(e.key)) type(e.key);
      else if (e.key === 'Backspace') setV((x) => x.slice(0, -1));
      else if (e.key === 'Escape') onCancel();
    };
    addEventListener('keydown', k);
    return () => removeEventListener('keydown', k);
  });
  return (
    <div class="pin-over" onClick={onCancel}>
      <div class="glass card pin-card" onClick={(e) => e.stopPropagation()}>
        <div class="pin-text">
          <h2 class="h head">{t('guest_pin_title')}</h2>
          <p class="soft">{t('guest_pin_body')}</p>
          <div class={`pin-dots ${wrong ? 'wrong' : ''}`}>{[0, 1, 2, 3].map((i) => <span class={i < v.length ? 'on' : ''} />)}</div>
          <p class="caption acc">{wrong ? t('guest_pin_wrong') : ' '}</p>
          <Ghost label={t('ed_cancel')} onClick={onCancel} />
        </div>
        <div class="pin-keys">
          {['1', '2', '3', '4', '5', '6', '7', '8', '9', '', '0', '⌫'].map((k) => (k === '' ? <span /> : (
            <button class="glass pin-key" onClick={() => (k === '⌫' ? (setV(v.slice(0, -1)), setWrong(false)) : type(k))}>{k}</button>
          )))}
        </div>
      </div>
    </div>
  );
}

/** The host's card in Settings: PIN, drinks, note, the countertop QR menu, and the switch into guest mode. */
export function GuestCard({ p, model, region, onStart }: { p: Profile; model: string; region: string; onStart: () => void }) {
  useStore();
  const [csv, setCsv] = useSetting(GUEST_DRINKS, '');
  const [note, setNote] = useSetting(GUEST_NOTE, '');
  const [pinDraft, setPinDraft] = useState('');
  const [pinMsg, setPinMsg] = useState<string | null>(null);
  const [menu, setMenu] = useState(false);
  const allowed = allowedDrinks(csv, p);
  const choices = ['espresso', 'cold', 'coffee', 'milk', 'recipes', 'community']
    .flatMap((c) => p.drinks.map((id) => drinkById(id)).filter((d): d is Drink => !!d && d.category === c));
  return (
    <section class="glass card guest-setup">
      <Lab>{t('guest_sec')}</Lab>
      <p class="soft">{t('guest_body')}</p>
      <div class="setting-row">
        <span>{t('guest_pin')}<br /><span class={`caption ${pinMsg === 'guest_pin_bad' ? 'acc' : ''}`}>{t(pinMsg ?? 'guest_pin_hint')}</span></span>
        <div class="pk-key-edit">
          <input class="well pin-input" type="password" inputMode="numeric" autoComplete="off" maxLength={4} placeholder="••••" value={pinDraft}
            onInput={(e) => { setPinDraft((e.target as HTMLInputElement).value.replace(/\D/g, '').slice(0, 4)); setPinMsg(null); }} />
          <button class="link acc" onClick={() => { if (validPin(pinDraft)) { set(GUEST_PIN, pinDraft); setPinDraft(''); setPinMsg('guest_pin_saved'); } else setPinMsg('guest_pin_bad'); }}>{t('ed_save')}</button>
        </div>
      </div>
      <div class="guest-drinks-head"><span>{t('guest_drinks')}</span><span class="caption acc">{t('guest_drinks_count', allowed.length)}</span></div>
      <div class="chip-wrap">
        {choices.map((d) => (
          <button class={`chip ${allowed.includes(d.id) ? 'on' : ''}`} onClick={() => setCsv(toggleDrink(csv, p, d.id))}>{drinkName(d)}</button>
        ))}
      </div>
      <label class="guest-note-field">
        <span>{t('guest_note')}</span>
        <input class="well" maxLength={NOTE_MAX} placeholder={t('guest_note_ph')} value={note} onInput={(e) => setNote((e.target as HTMLInputElement).value.slice(0, NOTE_MAX))} />
      </label>
      <div class="row">
        <Ghost icon="Share" label={t('guest_qr')} onClick={() => setMenu(true)} />
        <Cta label={t('guest_start')} onClick={onStart} />
      </div>
      {menu ? <MenuCard url={guestUrl(hostConfig(model, region))} onClose={() => setMenu(false)} /> : null}
    </section>
  );
}

/** The countertop QR menu: the link as a QR, copy, and a print-styled card (only it prints). */
export function MenuCard({ url, onClose }: { url: string; onClose: () => void }) {
  const [copied, setCopied] = useState(false);
  const copy = async () => {
    try { await navigator.clipboard.writeText(url); setCopied(true); } catch { prompt('', url); }
  };
  const bean = activeBean();
  const note = (get(GUEST_NOTE) ?? '').trim();
  return (
    <div class="pin-over" onClick={onClose}>
      <div class="glass card menu-card print-card" onClick={(e) => e.stopPropagation()}>
        <div class="menu-card-qr"><QrSvg text={url} size={220} /></div>
        <div class="menu-card-text">
          <Lab>{t('guest_qr')}</Lab>
          <h2 class="h title">{t('guest_card_title')}</h2>
          {bean ? <p class="h head">{bean.name}</p> : null}
          {note ? <p class="soft">{note}</p> : null}
          <p class="caption">{t('web_guest_scan')}</p>
          <p class="caption menu-url">{url}</p>
          <div class="row no-print">
            <Ghost icon="Share" label={copied ? t('web_guest_copied') : t('web_guest_copy')} onClick={() => void copy()} />
            <Ghost icon="Log" label={t('web_guest_print')} onClick={() => window.print()} />
            <Ghost label={t('web_close')} onClick={onClose} />
          </div>
        </div>
      </div>
    </div>
  );
}

