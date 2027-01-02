import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import fs from 'fs';
import path from 'path';
import {defineConfig} from 'vite';

function readAndroidVersion(): { versionName: string; versionCode: number } {
  const propsPath = path.resolve(__dirname, 'android/version.properties');
  const defaults = { versionName: '1.15.1', versionCode: 25 };
  try {
    if (!fs.existsSync(propsPath)) return defaults;
    const raw = fs.readFileSync(propsPath, 'utf-8');
    const map: Record<string, string> = {};
    for (const line of raw.split(/\r?\n/)) {
      const trimmed = line.trim();
      if (!trimmed || trimmed.startsWith('#')) continue;
      const idx = trimmed.indexOf('=');
      if (idx > 0) {
        map[trimmed.slice(0, idx).trim()] = trimmed.slice(idx + 1).trim();
      }
    }
    const major = map.VERSION_MAJOR ?? '1';
    const minor = map.VERSION_MINOR ?? '15';
    const patch = map.VERSION_PATCH ?? '1';
    const code = Number(map.VERSION_CODE);
    return {
      versionName: `${major}.${minor}.${patch}`,
      versionCode: Number.isFinite(code) && code > 0 ? code : defaults.versionCode,
    };
  } catch {
    return defaults;
  }
}

export default defineConfig(() => {
  const androidVersion = readAndroidVersion();
  return {
    define: {
      __APP_VERSION__: JSON.stringify(androidVersion.versionName),
      __APP_BUILD_CODE__: JSON.stringify(androidVersion.versionCode),
    },
    plugins: [
      react(),
      tailwindcss(),
      // Copies src/assets into dist/ so root-relative URLs like
      // "/src/assets/images/..." (e.g. generate_image output) still resolve
      // in production builds. Do not remove.
      {
        name: 'copy-unbundled-src-assets',
        apply: 'build',
        closeBundle(error?: Error): void {
          if (error) {
            return;
          }
          const distDir = path.resolve(__dirname, 'dist');
          const srcAssets = path.resolve(__dirname, 'src/assets');
          const distAssets = path.resolve(distDir, 'src/assets');
          if (fs.existsSync(distDir) && fs.existsSync(srcAssets)) {
            fs.cpSync(srcAssets, distAssets, {recursive: true, force: true});
          }
        },
      },
    ],
    // Pre-bundle pre-installed React hook libraries at boot so lazy discovery
    // with HMR disabled cannot split React across mismatched .vite/deps hashes.
    optimizeDeps: {
      include: ['react', 'react-dom', 'react-dom/client', 'lucide-react'],
    },
    resolve: {
      dedupe: ['react', 'react-dom'],
      alias: {
        '@': path.resolve(__dirname, '.'),
      },
    },
    server: {
      // HMR is disabled in AI Studio via DISABLE_HMR env var.
      // Do not modify—file watching is disabled to prevent flickering during agent edits.
      hmr: process.env.DISABLE_HMR !== 'true',
      // Disable file watching when DISABLE_HMR is true to save CPU during agent edits.
      watch: process.env.DISABLE_HMR === 'true' ? null : {},
    },
  };
});
