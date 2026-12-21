// "Install" on Home while the app runs in a browser tab (install.ts): one tap where the browser can install it, the
// Share → Add to Home Screen steps on iPhone. Gone once installed. A chip in the header on the dock layout; a full-width
// bar under the header on a phone, where the header has no room.
import { useState } from 'preact/hooks';
import { t } from '../i18n';
import { useInstall } from '../install';
import { Cta, Icon, Lab, useDock } from '../ui';

export function InstallChip({ where }: { where: 'top' | 'bar' }) {
  const inst = useInstall();
  const dock = useDock();
  const [help, setHelp] = useState(false);
  if ((!inst.can && !inst.iosHint) || dock !== (where === 'top')) return null;
  return (
    <>
      <button class={where === 'top' ? 'chip install-chip' : 'glass install-bar'} onClick={() => (inst.can ? void inst.install() : setHelp(true))}>
        <Icon name="Arrow" size={16} />
        {where === 'bar' ? <span class="grow">{t('web_install_bar')}</span> : null}
        <b>{t('web_install_go')}</b>
      </button>
      {help ? (
        <div class="clip-over" onClick={() => setHelp(false)}>
          <section class="glass card install-help" onClick={(e) => e.stopPropagation()}>
            <Lab>{t('web_install')}</Lab>
            <p class="soft">{t('web_install_ios')}</p>
            <div class="backnext"><Cta wide label={t('web_done')} onClick={() => setHelp(false)} /></div>
          </section>
        </div>
      ) : null}
    </>
  );
}
