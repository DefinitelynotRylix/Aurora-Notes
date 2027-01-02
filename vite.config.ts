import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';

const ghRunNumber = process.env.GITHUB_RUN_NUMBER ? parseInt(process.env.GITHUB_RUN_NUMBER, 10) : null;
const envBuildCode = process.env.AURORA_VERSION_CODE ? parseInt(process.env.AURORA_VERSION_CODE, 10) : null;
const computedAppVersion = process.env.VITE_APP_VERSION || process.env.AURORA_VERSION_NAME || (ghRunNumber !== null && !isNaN(ghRunNumber)
  ? (ghRunNumber >= 100 ? `1.4.${ghRunNumber - 100}` : `1.3.${ghRunNumber}`)
  : '1.4.0');
const computedBuildCode = envBuildCode !== null && !isNaN(envBuildCode)
  ? envBuildCode
  : (ghRunNumber !== null && !isNaN(ghRunNumber) ? 100 + ghRunNumber : 200);

// https://vitejs.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  define: {
    __APP_BUILD_VERSION__: JSON.stringify(computedAppVersion),
    __APP_BUILD_CODE__: JSON.stringify(computedBuildCode),
  },
  server: {
    port: 3000,
    host: '0.0.0.0',
    allowedHosts: true,
    hmr: false,
    ws: false,
  },
});
