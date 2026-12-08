import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import basicSsl from '@vitejs/plugin-basic-ssl'

// In development every /api call is forwarded to the Spring Boot server.
// `npm run dev:phone` serves over https on your Wi-Fi so phones can use the camera (QR scanning).
export default defineConfig(({ mode }) => ({
  plugins: [react(), ...(mode === 'phone' ? [basicSsl()] : [])],
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:8080' },
  },
}))
