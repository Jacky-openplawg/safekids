import express from 'express';
import path from 'path';
import { register, login, authMiddleware } from './services/auth';
import { listFamilies, createFamily, getFamily, addChild, removeChild, updateRules } from './services/family';
import { syncUsage, getDailyReport, getAlerts, applyRules } from './services/usage';

const app = express();
app.use(express.json());

// Serve static H5 page
app.use(express.static(path.join(__dirname, '../public')));
app.get('/', (_, res) => {
  res.sendFile(path.join(__dirname, '../public/index.html'));
});

// Auth routes
app.post('/auth/register', register);
app.post('/auth/login', login);

// Family routes (require auth)
app.get('/family', authMiddleware, listFamilies);
app.post('/family', authMiddleware, createFamily);
app.get('/family/:id', authMiddleware, getFamily);
app.post('/family/:id/children', authMiddleware, addChild);
app.delete('/family/:familyId/children/:childId', authMiddleware, removeChild);
app.put('/family/:id/rules', authMiddleware, updateRules);

// Usage routes
app.post('/usage/sync', authMiddleware, syncUsage);
// 儿童端日报和告警不需要认证（通过child_id访问）
app.get('/report/daily/:childId', getDailyReport);
app.get('/report/alerts/:childId', getAlerts);
app.put('/rules/apply', authMiddleware, applyRules);

// Health check
app.get('/health', (_, res) => res.json({ ok: true }));

const PORT = process.env.PORT || 3000;
app.listen(PORT, () => {
  console.log(`SafeKids backend running on port ${PORT}`);
});