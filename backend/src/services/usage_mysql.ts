import { Request, Response, NextFunction } from 'express';
import { v4 as uuidv4 } from 'uuid';
import { query, getOne } from './database';
import { authMiddleware } from './auth_mysql';

// POST /usage/sync - 儿童端上报使用数据（无需认证）
export async function syncUsage(req: Request, res: Response, next: NextFunction) {
  try {
    const { child_id, date, usage } = req.body;

    if (!child_id || !date || !usage) {
      return res.status(400).json({ error: 'child_id, date, usage required' });
    }

    // Verify child exists
    const child = await getOne('SELECT id FROM children WHERE id = ?', [child_id]);
    if (!child) {
      return res.status(404).json({ error: 'child not found' });
    }

    // Clear existing usage for this date
    await query('DELETE FROM app_usage WHERE child_id = ? AND date = ?', [child_id, date]);

    // Insert new usage
    for (const item of usage) {
      const id = uuidv4();
      await query(
        'INSERT INTO app_usage (id, child_id, date, app_bundle, duration_seconds, category, created_at) VALUES (?, ?, ?, ?, ?, ?, NOW())',
        [id, child_id, date, item.app_bundle, item.duration_seconds, item.category]
      );
    }

    res.json({ ok: true, synced: usage.length });
  } catch (err) {
    next(err);
  }
}

// GET /report/daily/:childId
export async function getDailyReport(req: Request, res: Response, next: NextFunction) {
  try {
    const childId = req.params.childId;
    const date = req.query.date as string || new Date().toISOString().split('T')[0];

    const usage = await query(
      'SELECT app_bundle, duration_seconds, category FROM app_usage WHERE child_id = ? AND date = ?',
      [childId, date]
    ) as any[];

    const total_duration_seconds = usage.reduce((sum, u) => sum + u.duration_seconds, 0);

    const alerts = await query(
      'SELECT id, child_id, type, message, acknowledged, created_at FROM alerts WHERE child_id = ? AND DATE(created_at) = ?',
      [childId, date]
    );

    res.json({
      date,
      child_id: childId,
      total_duration_seconds,
      app_breakdown: usage,
      alerts,
    });
  } catch (err) {
    next(err);
  }
}

// GET /report/alerts/:childId
export async function getAlerts(req: Request, res: Response, next: NextFunction) {
  try {
    const childId = req.params.childId;
    const alerts = await query(
      'SELECT id, child_id, type, message, acknowledged, created_at FROM alerts WHERE child_id = ? ORDER BY created_at DESC LIMIT 50',
      [childId]
    );
    res.json({ alerts });
  } catch (err) {
    next(err);
  }
}

// PUT /rules/apply
export async function applyRules(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const { child_id } = req.body;

    const child = await getOne(
      'SELECT c.id, c.family_id, c.device_token FROM children c JOIN families f ON c.family_id = f.id WHERE c.id = ? AND f.owner_id = ?',
      [child_id, userId]
    );

    if (!child) {
      return res.status(404).json({ error: 'child not found' });
    }

    const rules = await query(
      'SELECT id, type, config, enabled FROM rules WHERE family_id = ? AND (child_id = ? OR child_id IS NULL)',
      [(child as any).family_id, child_id]
    );

    // TODO: Push rules to child device via device_token

    res.json({ child_id, rules, push_sent: false });
  } catch (err) {
    next(err);
  }
}