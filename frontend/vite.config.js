import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// В разработке фронтенд (порт 5173) проксирует запросы к Spring Boot (порт 8080),
// поэтому для браузера всё выглядит как один сайт и CORS не нужен.
export default defineConfig({
  plugins: [react()],
  // Одна копия React в бандле: защита от «Cannot read properties of null (reading 'useRef')»,
  // если в дереве зависимостей случайно появится вторая версия.
  resolve: {
    dedupe: ['react', 'react-dom'],
  },
  server: {
    proxy: {
      '/api': 'http://localhost:8080',
      '/ws': { target: 'ws://localhost:8080', ws: true },
    },
  },
  build: {
    // `npm run build` кладёт готовый сайт прямо в статические ресурсы Spring Boot.
    // Внимание: папка очищается перед сборкой.
    outDir: '../src/main/resources/static',
    emptyOutDir: true,
  },
});
