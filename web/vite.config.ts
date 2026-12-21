/// <reference types="vitest/config" />
import { defineConfig } from 'vite';
import preact from '@preact/preset-vite';

// GitHub Pages serves the site under /Luxe/; LUXE_BASE overrides it (e.g. "/" for a custom domain).
export default defineConfig({
  base: process.env.LUXE_BASE ?? '/Luxe/',
  plugins: [preact()],
  server: { fs: { allow: ['..'] } },
  test: { setupFiles: ['src/test-setup.ts'] },
});
