import { defineConfig } from 'vite';
import preact from '@preact/preset-vite';

// The companion page the dock serves to the phone in your pocket (puck photo, Gemini key, clips) over the LAN.
// Built into the APK's assets; PuckServer serves companion.html and everything under /a/.
// `npm run companion` rebuilds it; commit the output with the change.
export default defineConfig({
  base: '/a/',
  plugins: [preact()],
  publicDir: false,
  build: {
    outDir: '../app/src/main/assets/companion',
    emptyOutDir: true,
    assetsDir: 'x',
    rollupOptions: { input: 'companion.html' },
  },
  server: { fs: { allow: ['..'] } },
});
