// One item away (UnlockScreen) and My inventory (InventoryScreen) of the phone app.
import { useEffect, useRef, useState } from 'preact/hooks';
import { t } from '../i18n';
import { M, type Profile, drinkName } from '../machine';
import { have, ingName, menuDrinks, note, saveNote, tick, unlocks } from '../pantry';
import { BEAN_OK_DAYS, activeBean, beanDay, useStore } from '../store';
import { FreshRing, Ghost, Icon, Lab, LinkAction } from '../ui';
import type { Go } from '../nav';

function Head({ title, sub, children }: { title: string; sub: string; children?: preact.ComponentChildren }) {
  return (
    <header class="sub-head">
      <button class="round-ic glass back" aria-label={t('rc_back')} onClick={() => history.back()}><Icon name="Back" size={20} /></button>
      <div class="sub-title"><h1 class="h title">{title}</h1><p class="caption">{sub}</p></div>
      {children}
    </header>
  );
}

/** Each ingredient that would bring hidden drinks onto the Menu, most drinks first, with "I have it". */
export function Unlock({ p, go }: { p: Profile; go: Go }) {
  useStore();
  const u = unlocks(menuDrinks(p), have());
  return (
    <main class="page sub unlock">
      <Head title={t('unlock_title')} sub={t('unlock_sub')} />
      <div class="unlock-list">
        {u.length === 0 ? <p class="soft">{t('unlock_none')}</p> : null}
        {u.map(([ing, ds]) => (
          <div class="glass unlock-row" key={ing.id}>
            <span class="plus-disc">+{ds.length}</span>
            <div class="unlock-text"><b class="h">{ingName(ing)}</b><span>{ds.map((d) => drinkName(d)).join(' · ')}</span></div>
            <Ghost icon="Check" label={t('unlock_have')} onClick={() => tick(ing.id, true)} />
          </div>
        ))}
      </div>
      <footer class="unlock-foot">
        <p class="caption">{t('unlock_foot')}</p>
        <LinkAction label={t('menu_inventory')} onClick={() => go({ name: 'inventory' })} />
      </footer>
    </main>
  );
}

/**
 * My inventory: generic ingredients in three groups, a tick each; a long press (or right click) adds a brand or a note.
 * The coffee in the hopper heads the list as one read-only row that opens Beans.
 */
export function Inventory({ go }: { go: Go }) {
  useStore();
  const h = have();
  const b = activeBean();
  const day = b ? beanDay(b) : null;
  const [editing, setEditing] = useState<string | null>(null);
  return (
    <main class="page sub inventory">
      <Head title={t('inv_title')} sub={t('inv_sub')}>
        <button class="glass hopper" onClick={() => go({ name: 'beans' })}>
          <FreshRing fraction={day == null ? 0 : day / BEAN_OK_DAYS} size={30} stale={day != null && day > BEAN_OK_DAYS} />
          <span class="hopper-text">
            <span class="lab">{t('inv_bean')}</span>
            <b>{[b?.name ?? t('bean_none'), day != null ? t('bean_day_of', day, BEAN_OK_DAYS) : null].filter(Boolean).join(' · ')}</b>
          </span>
          <Icon name="Arrow" size={16} />
        </button>
      </Head>
      <div class="shelves">
        {Object.keys(M.shelves).map((s) => (
          <section class={`glass inv-shelf inv-${s}`} key={s}>
            <Lab>{t(M.shelves[s])}</Lab>
            <div class="ticks">
              {M.ingredients.filter((i) => i.shelf === s).map((i) => (
                <TickChip key={i.id} label={ingName(i)} note={note(i.id)} on={h.has(i.id)}
                  onTap={() => tick(i.id, !h.has(i.id))} onLong={() => setEditing(i.id)} />
              ))}
            </div>
          </section>
        ))}
      </div>
      {editing ? <NoteEditor id={editing} onClose={() => setEditing(null)} /> : null}
    </main>
  );
}

function TickChip({ label, note, on, onTap, onLong }: { label: string; note: string | null; on: boolean; onTap: () => void; onLong: () => void }) {
  const timer = useRef<number | undefined>(undefined);
  const long = useRef(false);
  const down = () => { long.current = false; timer.current = window.setTimeout(() => { long.current = true; onLong(); }, 500); };
  const up = () => clearTimeout(timer.current);
  return (
    <button class={`tick-chip ${on ? 'on' : ''} ${note ? 'noted' : ''}`} aria-pressed={on}
      onPointerDown={down} onPointerUp={up} onPointerLeave={up} onPointerCancel={up}
      onClick={() => { if (!long.current) onTap(); long.current = false; }}
      onContextMenu={(e) => { e.preventDefault(); clearTimeout(timer.current); if (!long.current) onLong(); }}>
      <span class="tick">{on ? <Icon name="Check" size={16} /> : null}</span>
      <span class="tick-text"><b>{label}</b>{note ? <span>{note}</span> : null}</span>
    </button>
  );
}

function NoteEditor({ id, onClose }: { id: string; onClose: () => void }) {
  const [text, setText] = useState(note(id) ?? '');
  const input = useRef<HTMLInputElement>(null);
  useEffect(() => { input.current?.focus(); }, []);
  const save = (v: string) => { saveNote(id, v); onClose(); };
  const ing = M.ingredients.find((i) => i.id === id)!;
  return (
    <div class="scrim" onClick={onClose}>
      <div class="glass note-editor" onClick={(e) => e.stopPropagation()}>
        <h2 class="h head">{ingName(ing)}</h2>
        <input ref={input} class="name-input" value={text} maxLength={32} placeholder={t('inv_note_hint')} autocapitalize="words"
          onInput={(e) => setText((e.target as HTMLInputElement).value)} onKeyDown={(e) => { if (e.key === 'Enter') save(text); if (e.key === 'Escape') onClose(); }} />
        <div class="row end">
          <Ghost label={t('inv_note_clear')} onClick={() => save('')} />
          <Ghost icon="Check" label={t('inv_note_save')} onClick={() => save(text)} />
        </div>
      </div>
    </div>
  );
}
