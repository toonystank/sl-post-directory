import type { CapacitorConfig } from '@capacitor/cli';
import { KeyboardResize, KeyboardStyle } from '@capacitor/keyboard';

const serverUrl = process.env.CAPACITOR_SERVER_URL?.trim() || 'http://192.168.1.26:3000';
const isCleartext = serverUrl.startsWith('http://');

const config: CapacitorConfig = {
  appId: 'com.toonystank.slpostdirectory',
  appName: 'Lanka Post',
  webDir: 'capacitor-web',
  backgroundColor: '#FBF7EF',
  server: {
    url: serverUrl,
    cleartext: isCleartext,
    errorPath: 'offline.html',
  },
  android: {
    backgroundColor: '#FBF7EF',
    captureInput: true,
    webContentsDebuggingEnabled: process.env.CAPACITOR_DEBUG === 'true',
  },
  ios: {
    backgroundColor: '#FBF7EF',
    contentInset: 'never',
  },
  plugins: {
    SystemBars: {
      insetsHandling: 'css',
      style: 'DEFAULT',
      hidden: false,
    },
    SplashScreen: {
      launchAutoHide: false,
      launchShowDuration: 0,
      backgroundColor: '#FBF7EF',
      showSpinner: false,
      androidScaleType: 'CENTER_INSIDE',
      splashFullScreen: false,
      splashImmersive: false,
    },
    Keyboard: {
      resize: KeyboardResize.Body,
      style: KeyboardStyle.Default,
    },
  },
};

export default config;
