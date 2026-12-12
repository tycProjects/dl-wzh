import http from 'node:http';
import path from 'node:path';
import cors from 'cors';
import express from 'express';
import helmet from 'helmet';
import { Server } from '@colyseus/core';
import { WebSocketTransport } from '@colyseus/ws-transport';
import { SERVER_CONFIG } from './config';
import { createRateLimiter } from './middleware/rateLimit';
import { KokboruRoom } from './rooms/KokboruRoom';
import { adminRouter } from './routes/admin';
import { assetsRouter } from './routes/assets';
import { matchmakingRouter } from './routes/matchmaking';
import { shopRouter } from './routes/shop';

const app = express();
app.use(
  helmet({
    contentSecurityPolicy: false // Allow embedded admin/game scripts cleanly when served over HTTP/HTTPS
  })
);
app.use(cors({ origin: process.env.CORS_ALLOWED_ORIGINS || '*' }));
app.use(express.json({ limit: '2mb' }));

const apiLimiter = createRateLimiter(120, 60_000);
app.use('/api/matchmaking', apiLimiter, matchmakingRouter);
app.use('/api/shop', apiLimiter, shopRouter);
app.use('/api/assets', assetsRouter);
app.use('/api/admin', apiLimiter, adminRouter);

app.get('/api/health', (_req, res) => {
  res.json({
    ok: true,
    service: 'kokboru-elite-server',
    projectId: SERVER_CONFIG.firebaseProjectId,
    databaseId: SERVER_CONFIG.firestoreDatabaseId,
    uptimeSec: Math.round(process.uptime()),
    timestamp: new Date().toISOString()
  });
});

// Serve Admin Web Dashboard & PC Web Build cleanly if present
const adminDir = path.resolve(process.cwd(), '../admin');
const gameWebDir = path.resolve(process.cwd(), '../app/src/main/assets/kokboru');
app.use('/admin', express.static(adminDir));
app.use('/play', express.static(gameWebDir));

const httpServer = http.createServer(app);
const gameServer = new Server({
  transport: new WebSocketTransport({
    server: httpServer
  })
});

gameServer.define('kokboru_match', KokboruRoom);

if (require.main === module) {
  httpServer.listen(SERVER_CONFIG.port, SERVER_CONFIG.host, () => {
    console.log(
      `KOKBORU ELITE Server listening on http://${SERVER_CONFIG.host}:${SERVER_CONFIG.port} (DB=${SERVER_CONFIG.firestoreDatabaseId})`
    );
  });
}

export { app, gameServer, httpServer };
