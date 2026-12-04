import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '..', '');
  return {
    plugins: [react(), tailwindcss()],
    server: {
      port: Number(env.FRONTEND_PORT || 5175),
      proxy: {
        '/api': {
          target: env.VITE_API_BASE_URL || 'http://localhost:8085',
          changeOrigin: true,
        },
      },
    },
  };
});
