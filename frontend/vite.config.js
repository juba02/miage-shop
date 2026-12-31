import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  // En développement, l'API est celle de la gateway ouverte avec port-forward
  server: { proxy: { '/api': 'http://localhost:8080' } },
})
