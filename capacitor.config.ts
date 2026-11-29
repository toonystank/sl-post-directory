import type { CapacitorConfig } from '@capacitor/cli';

/**
 * Note: Mobile app distribution currently targets the installable PWA + Android TWA
 * (verified via `src/app/.well-known/assetlinks.json`), because this Next.js app
 * uses SSR, Prisma, NextAuth, and live tracking API routes rather than static `output: 'export'`.
 * If wrapping with Capacitor in the future, configure `server.url` to point to the hosted origin.
 */
const config: CapacitorConfig = {
  appId: 'com.toonystank.slpostdirectory',
  appName: 'Lanka Post',
  webDir: 'out',
  backgroundColor: '#FBF7EF',
  android: {
    backgroundColor: '#FBF7EF',
  },
  ios: {
    backgroundColor: '#FBF7EF',
    contentInset: 'never',
  },
};

export default config;
