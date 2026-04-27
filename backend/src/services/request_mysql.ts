import { Request, Response, NextFunction } from 'express';
import { v4 as uuidv4 } from 'uuid';
import { query, getOne } from './database';
import { authMiddleware } from './auth_mysql';

// POST /request/unlock - 儿童端提交解锁申请
export async function submitUnlockRequest(req: Request, res: Response, next: NextFunction) {
  try {
    const { child_id, reason, requested_minutes } = req.body;

    if (!child_id || !reason || !requested_minutes) {
      return res.status(400).json({ error: 'child_id, reason, requested_minutes required' });
    }

    // Verify child exists
    const child = await getOne('SELECT id, name FROM children WHERE id = ?', [child_id]);
    if (!child) {
      return res.status(404).json({ error: 'child not found' });
    }

    const id = uuidv4();
    await query(
      'INSERT INTO unlock_requests (id, child_id, reason, requested_minutes, status, created_at) VALUES (?, ?, ?, ?, \'pending\', NOW())',
      [id, child_id, reason, requested_minutes]
    );

    res.status(201).json({
      request: {
        id,
        child_id,
        child_name: (child as any).name,
        reason,
        requested_minutes,
        status: 'pending',
        created_at: new Date()
      }
    });
  } catch (err) {
    next(err);
  }
}

// GET /request/list - 家长端获取待处理申请列表
export async function listRequests(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const childId = req.query.child_id as string;

    let sql = `SELECT r.id, r.child_id, c.name as child_name, r.reason, r.requested_minutes, r.status, r.created_at, r.approved_minutes, r.approved_at, r.expires_at
               FROM unlock_requests r
               JOIN children c ON r.child_id = c.id
               JOIN families f ON c.family_id = f.id
               WHERE f.owner_id = ?`;
    const params: any[] = [userId];

    if (childId) {
      sql += ' AND r.child_id = ?';
      params.push(childId);
    }

    sql += ' ORDER BY r.created_at DESC LIMIT 50';

    const requests = await query(sql, params);
    res.json({ requests });
  } catch (err) {
    next(err);
  }
}

// PUT /request/:id/approve - 家长端批准申请
export async function approveRequest(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const requestId = req.params.id;
    const { approved_minutes } = req.body;

    if (!approved_minutes || approved_minutes < 5) {
      return res.status(400).json({ error: 'approved_minutes required (min 5)' });
    }

    // Verify request exists and belongs to user's family
    const request = await getOne(
      `SELECT r.id, r.child_id, r.status
       FROM unlock_requests r
       JOIN children c ON r.child_id = c.id
       JOIN families f ON c.family_id = f.id
       WHERE r.id = ? AND f.owner_id = ?`,
      [requestId, userId]
    );

    if (!request) {
      return res.status(404).json({ error: 'request not found' });
    }

    if ((request as any).status !== 'pending') {
      return res.status(400).json({ error: 'request already processed' });
    }

    // Calculate expiry time
    const expiresAt = new Date(Date.now() + approved_minutes * 60 * 1000);

    await query(
      `UPDATE unlock_requests
       SET status = 'approved', approved_minutes = ?, approved_at = NOW(), expires_at = ?
       WHERE id = ?`,
      [approved_minutes, expiresAt, requestId]
    );

    // Create/update unlock state for child
    const childId = (request as any).child_id;
    await query(
      `INSERT INTO unlock_states (child_id, unlocked, expires_at, created_at)
       VALUES (?, true, ?, NOW())
       ON DUPLICATE KEY UPDATE unlocked = true, expires_at = ?, created_at = NOW()`,
      [childId, expiresAt, expiresAt]
    );

    res.json({
      request: {
        id: requestId,
        status: 'approved',
        approved_minutes,
        expires_at: expiresAt
      }
    });
  } catch (err) {
    next(err);
  }
}

// PUT /request/:id/reject - 家长端拒绝申请
export async function rejectRequest(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const requestId = req.params.id;

    // Verify request exists and belongs to user's family
    const request = await getOne(
      `SELECT r.id, r.status
       FROM unlock_requests r
       JOIN children c ON r.child_id = c.id
       JOIN families f ON c.family_id = f.id
       WHERE r.id = ? AND f.owner_id = ?`,
      [requestId, userId]
    );

    if (!request) {
      return res.status(404).json({ error: 'request not found' });
    }

    if ((request as any).status !== 'pending') {
      return res.status(400).json({ error: 'request already processed' });
    }

    await query(
      `UPDATE unlock_requests SET status = 'rejected', approved_at = NOW() WHERE id = ?`,
      [requestId]
    );

    res.json({ request: { id: requestId, status: 'rejected' } });
  } catch (err) {
    next(err);
  }
}

// GET /request/status/:childId - 儿童端获取当前解锁状态
export async function getUnlockStatus(req: Request, res: Response, next: NextFunction) {
  try {
    const childId = req.params.childId;

    const state = await getOne(
      'SELECT unlocked, expires_at FROM unlock_states WHERE child_id = ?',
      [childId]
    );

    if (!state) {
      return res.json({ unlocked: false, expires_at: null });
    }

    // Check if expired
    const expiresAt = (state as any).expires_at;
    if (expiresAt && new Date(expiresAt) < new Date()) {
      // Expired, update state
      await query('UPDATE unlock_states SET unlocked = false WHERE child_id = ?', [childId]);
      return res.json({ unlocked: false, expires_at: null });
    }

    res.json({ unlocked: (state as any).unlocked, expires_at: expiresAt });
  } catch (err) {
    next(err);
  }
}

export { authMiddleware };