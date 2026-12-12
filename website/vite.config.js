import { defineConfig } from 'vite';
import { svelte } from '@sveltejs/vite-plugin-svelte';

export default defineConfig({
  build: {
    rolldownOptions: {
      input: { peachy: 'index.html', quota: 'quota/index.html' },
    },
  },
  plugins: [svelte()],
});
