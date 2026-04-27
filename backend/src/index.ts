import express from 'express';
import path from 'path';
import { register, login } from './services/auth_mysql';
import { listFamilies, createFamily, getFamily, addChild, removeChild, updateRules } from './services/family_mysql';
import { syncUsage, getDailyReport, getAlerts, applyRules } from './services/usage_mysql';
import { submitUnlockRequest, listRequests, approveRequest, rejectRequest, getUnlockStatus } from './services/request_mysql';
import { registerDevice, getChildRules } from './services/device_mysql';
import { authMiddleware } from './services/auth_mysql';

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
app.post('/usage/sync', syncUsage); // 儿童端上报无需认证
app.get('/report/daily/:childId', getDailyReport); // 儿童端无需认证
app.get('/report/alerts/:childId', getAlerts);
app.put('/rules/apply', authMiddleware, applyRules);

// Device routes (儿童端)
app.post('/device/register', registerDevice);
app.get('/rules/:childId', getChildRules);

// Unlock request routes
app.post('/request/unlock', submitUnlockRequest); // 儿童端提交申请
app.get('/request/list', authMiddleware, listRequests); // 家长端获取列表
app.put('/request/:id/approve', authMiddleware, approveRequest); // 家长端批准
app.put('/request/:id/reject', authMiddleware, rejectRequest); // 家长端拒绝
app.get('/request/status/:childId', getUnlockStatus); // 儿童端获取状态

// Health check
app.get('/health', (_, res) => res.json({ ok: true }));

const PORT = process.env.PORT || 3000;
app.listen(PORT, () => {
  console.log(`SafeKids backend running on port ${PORT}`);
});