import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';
import { VitePWA } from 'vite-plugin-pwa';
import { api } from './server/vite-api.js';
import { KIT } from './src/kit.js';

// `--mode android` makes the files that go inside the Android app.
export default defineConfig(({ mode }) => ({
  resolve: { alias: { 'react-native': 'react-native-web' } },
  server: { port: 5173, host: true },
  build: { outDir: mode === 'android' ? 'dist-android' : 'dist' },
  plugins: [
    react(),
    api(),
    mode !== 'android' && VitePWA({
      registerType: 'autoUpdate',
      includeAssets: ['icon.svg'],
      workbox: {
        globPatterns: ['**/*.{js,css,html,svg,png,wav,woff2}'],
        navigateFallbackDenylist: [/^\/api\//],
      },
      manifest: {
        name: 'Bangerboy',
        short_name: 'Bangerboy',
        description: `Gun sounds and ${KIT}, fired together.`,
        display: 'standalone',
        background_color: '#FEF5E1',
        theme_color: '#141414',
        icons: [
          { src: 'icon-192.png', sizes: '192x192', type: 'image/png' },
          { src: 'icon-512.png', sizes: '512x512', type: 'image/png' },
          { src: 'icon-maskable.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
        ],
      },
    }),
  ],
}));
