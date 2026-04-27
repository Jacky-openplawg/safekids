import { Request, Response, NextFunction } from 'express';
import { v4 as uuidv4 } from 'uuid';
import { query, getOne } from './database';
import { authMiddleware } from './auth_mysql';

export function requireAuth(req: Request, res: Response, next: NextFunction) {
  authMiddleware(req, res, next);
}

// GET /family
export async function listFamilies(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const families = await query(
      'SELECT id, owner_id, name, created_at FROM families WHERE owner_id = ?',
      [userId]
    );
    res.json({ families });
  } catch (err) {
    next(err);
  }
}

// POST /family
export async function createFamily(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const { name } = req.body;

    if (!name) {
      return res.status(400).json({ error: 'name required' });
    }

    const id = uuidv4();
    await query(
      'INSERT INTO families (id, owner_id, name, created_at) VALUES (?, ?, ?, NOW())',
      [id, userId, name]
    );

    const family = await getOne('SELECT id, owner_id, name, created_at FROM families WHERE id = ?', [id]);
    res.status(201).json({ family });
  } catch (err) {
    next(err);
  }
}

// GET /family/:id
export async function getFamily(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const family = await getOne(
      'SELECT id, owner_id, name, created_at FROM families WHERE id = ? AND owner_id = ?',
      [req.params.id, userId]
    );

    if (!family) {
      return res.status(404).json({ error: 'family not found' });
    }

    const children = await query(
      'SELECT id, family_id, device_token, device_type, name, created_at FROM children WHERE family_id = ?',
      [req.params.id]
    );

    const rules = await query(
      'SELECT id, family_id, child_id, type, config, enabled, created_at FROM rules WHERE family_id = ?',
      [req.params.id]
    );

    res.json({ family, children, rules });
  } catch (err) {
    next(err);
  }
}

// POST /family/:id/children
export async function addChild(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const family = await getOne('SELECT id FROM families WHERE id = ? AND owner_id = ?', [req.params.id, userId]);

    if (!family) {
      return res.status(404).json({ error: 'family not found' });
    }

    const { name, device_type, device_token } = req.body;
    if (!name || !device_type) {
      return res.status(400).json({ error: 'name and device_type required' });
    }

    const id = uuidv4();
    await query(
      'INSERT INTO children (id, family_id, device_token, device_type, name, created_at) VALUES (?, ?, ?, ?, ?, NOW())',
      [id, req.params.id, device_token || null, device_type, name]
    );

    const child = await getOne('SELECT id, family_id, device_token, device_type, name, created_at FROM children WHERE id = ?', [id]);
    res.status(201).json({ child });
  } catch (err) {
    next(err);
  }
}

// DELETE /family/:familyId/children/:childId
export async function removeChild(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const family = await getOne('SELECT id FROM families WHERE id = ? AND owner_id = ?', [req.params.familyId, userId]);

    if (!family) {
      return res.status(404).json({ error: 'family not found' });
    }

    await query('DELETE FROM rules WHERE child_id = ?', [req.params.childId]);
    await query('DELETE FROM children WHERE id = ? AND family_id = ?', [req.params.childId, req.params.familyId]);

    res.json({ ok: true });
  } catch (err) {
    next(err);
  }
}

// PUT /family/:id/rules
export async function updateRules(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const family = await getOne('SELECT id FROM families WHERE id = ? AND owner_id = ?', [req.params.id, userId]);

    if (!family) {
      return res.status(404).json({ error: 'family not found' });
    }

    const { child_id, type, config, enabled } = req.body;
    if (!type || config === undefined || enabled === undefined) {
      return res.status(400).json({ error: 'type, config, enabled required' });
    }

    // Check existing rule
    const existing = await getOne(
      'SELECT id FROM rules WHERE family_id = ? AND child_id <=> ? AND type = ?',
      [req.params.id, child_id || null, type]
    );

    if (existing) {
      await query(
        'UPDATE rules SET config = ?, enabled = ? WHERE id = ?',
        [JSON.stringify(config), enabled, (existing as any).id]
      );
      const rule = await getOne('SELECT * FROM rules WHERE id = ?', [(existing as any).id]);
      res.json({ rule });
    } else {
      const id = uuidv4();
      await query(
        'INSERT INTO rules (id, family_id, child_id, type, config, enabled, created_at) VALUES (?, ?, ?, ?, ?, ?, NOW())',
        [id, req.params.id, child_id || null, type, JSON.stringify(config), enabled]
      );
      const rule = await getOne('SELECT * FROM rules WHERE id = ?', [id]);
      res.json({ rule });
    }
  } catch (err) {
    next(err);
  }
}