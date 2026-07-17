import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

export default defineConfig({
  plugins: [react()],
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules')) {
            if (id.includes('react-router-dom')) return 'vendor-router';
            if (id.includes('react')) return 'vendor';
            return 'vendor-misc';
          }
          if (id.includes('/src/components/ui/')) return 'ui';
          if (id.includes('/src/pages/')) return 'pages';
          return undefined;
        },
      },
    },
  },
  server: {
    port: 5174,
    proxy: {
      "/api": "http://localhost:8081",
      "/export": "http://localhost:8081",
    },
  },
});
