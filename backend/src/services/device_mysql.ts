import { Request, Response, NextFunction } from 'express';
import { query, getOne } from './database';

// POST /device/register
export async function registerDevice(req: Request, res: Response, next: NextFunction) {
  try {
    const { child_id, device_token } = req.body;

    if (!child_id || !device_token) {
      return res.status(400).json({ error: 'child_id and device_token required' });
    }

    // 验证child_id存在
    const child = await getOne('SELECT id FROM children WHERE id = ?', [child_id]);
    if (!child) {
      return res.status(404).json({ error: 'child not found' });
    }

    // 更新device_token
    await query('UPDATE children SET device_token = ? WHERE id = ?', [device_token, child_id]);

    res.json({ ok: true });
  } catch (err) {
    next(err);
  }
}

// GET /rules/:childId
export async function getChildRules(req: Request, res: Response, next: NextFunction) {
  try {
    const childId = req.params.childId;

    // 验证child_id存在
    const child = await getOne('SELECT id, family_id FROM children WHERE id = ?', [childId]);
    if (!child) {
      return res.status(404).json({ error: 'child not found' });
    }

    // 获取该孩子的规则（child_id匹配或child_id为null的全局规则）
    const rules = await query(
      'SELECT id, family_id, child_id, type, config, enabled, created_at FROM rules WHERE family_id = ? AND (child_id = ? OR child_id IS NULL)',
      [(child as any).family_id, childId]
    );

    res.json({ rules });
  } catch (err) {
    next(err);
  }
}