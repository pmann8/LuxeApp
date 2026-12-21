// A phone on its side is narrower than the dock's 829 dp design, and an iPhone also loses its notch and home-bar
// insets on both sides. The phone app keeps the design width by scaling Compose's density (MainActivity); the web
// does the same through the viewport meta tag: the layout gets the design width (plus the insets) and the browser
// scales the page down to the screen, so every screen keeps the dock's layout, only smaller. Portrait phones,
// tablets and desktops keep `width=device-width` (desktop browsers ignore the tag anyway).

/** The dock's landscape canvas (MainActivity's DESIGN_WIDTH_DP × DESIGN_HEIGHT_DP). */
export const DESIGN_W = 829, DESIGN_H = 390;

/**
 * Layout width for a phone held sideways: `w` × `h` is the screen in CSS px (either way round), `right` the right
 * safe-area inset (the left nav rail straddles any left notch, like Android's NavRail) and `bottom` the home bar's,
 * in the same px. Like MainActivity, the scale is clamped by both width and height. Null when the screen already
 * holds the design, or is a tablet.
 */
export function fitWidth(w: number, h: number, right: number, bottom: number): number | null {
  const long = Math.max(w, h), short = Math.min(w, h);
  if (short > 600) return null;
  const need = Math.max(DESIGN_W + right, long * (DESIGN_H + bottom) / short);
  return long < need - .5 ? Math.ceil(need) : null;
}

const BASE = 'width=device-width, initial-scale=1, viewport-fit=cover';

/** Safe-area insets in screen px (right, bottom), read on a probe whatever the page's current scale. */
function insets(): { right: number; bottom: number } {
  const p = document.createElement('div');
  p.style.cssText = 'position:fixed;visibility:hidden;padding:0 var(--sa-r) var(--sa-b) 0';
  document.body.append(p);
  const cs = getComputedStyle(p);
  const right = parseFloat(cs.paddingRight), bottom = parseFloat(cs.paddingBottom);
  p.remove();
  // The probe reads layout px; on a scaled-down page one layout px is smaller than a screen px.
  const k = Math.max(screen.width, screen.height) / Math.max(innerWidth, 1);
  return { right: right * k, bottom: bottom * k };
}

/** Keeps the viewport meta in step with the orientation. Call once at start. */
export function fitViewport() {
  const meta = document.querySelector<HTMLMetaElement>('meta[name=viewport]');
  if (!meta || !matchMedia('(pointer: coarse)').matches) return;
  let last = '';
  const apply = () => {
    const landscape = matchMedia('(orientation: landscape)').matches;
    // screen.* is the device in CSS px at scale 1 (on iOS always the portrait way round): never the scaled layout,
    // so setting the tag cannot feed back into the next measurement.
    const sa = landscape ? insets() : null;
    const w = sa ? fitWidth(screen.width, screen.height, sa.right, sa.bottom) : null;
    // The scale is pinned too: a page taller than the screen would otherwise keep its old scale of 1 (Chromium does).
    const k = w ? (Math.max(screen.width, screen.height) / w).toFixed(4) : '';
    const content = w ? `width=${w}, initial-scale=${k}, minimum-scale=${k}, maximum-scale=${k}, viewport-fit=cover` : BASE;
    if (content !== last) { meta.content = content; last = content; }
  };
  apply();
  addEventListener('orientationchange', () => setTimeout(apply, 120));
  matchMedia('(orientation: landscape)').addEventListener('change', apply);
}
