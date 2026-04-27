import { Request, Response, NextFunction } from 'express';
import { v4 as uuidv4 } from 'uuid';
import { Family, Child, Rule, CreateFamilyRequest, AddChildRequest, UpdateRulesRequest } from '../models';
import { authMiddleware } from './auth';

// In-memory stores (prototype)
const families: Map<string, Family> = new Map();
const children: Map<string, Child> = new Map();
const rules: Map<string, Rule> = new Map();

export function requireAuth(req: Request, res: Response, next: NextFunction) {
  authMiddleware(req, res, () => {
    // userId attached by authMiddleware
    next();
  });
}

// GET /family
export async function listFamilies(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const userFamilies = Array.from(families.values())
      .filter(f => f.owner_id === userId)
      .map(f => ({
        id: f.id,
        owner_id: f.owner_id,
        name: f.name,
        created_at: f.created_at
      }));
    res.json({ families: userFamilies });
  } catch (err) {
    next(err);
  }
}

// POST /family
export async function createFamily(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const { name }: CreateFamilyRequest = req.body;

    if (!name) {
      return res.status(400).json({ error: 'name required' });
    }

    const family: Family = {
      id: uuidv4(),
      owner_id: userId,
      name,
      created_at: new Date(),
    };

    families.set(family.id, family);
    // Explicitly include owner_id in response
    res.status(201).json({
      family: {
        id: family.id,
        owner_id: family.owner_id,
        name: family.name,
        created_at: family.created_at
      }
    });
  } catch (err) {
    next(err);
  }
}

// GET /family/:id
export async function getFamily(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const family = families.get(req.params.id);

    if (!family || family.owner_id !== userId) {
      return res.status(404).json({ error: 'family not found' });
    }

    const familyChildren = Array.from(children.values()).filter(c => c.family_id === family.id);
    const familyRules = Array.from(rules.values()).filter(r => r.family_id === family.id);

    res.json({
      family: {
        id: family.id,
        owner_id: family.owner_id,
        name: family.name,
        created_at: family.created_at
      },
      children: familyChildren,
      rules: familyRules
    });
  } catch (err) {
    next(err);
  }
}

// POST /family/:id/children
export async function addChild(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const family = families.get(req.params.id);

    if (!family || family.owner_id !== userId) {
      return res.status(404).json({ error: 'family not found' });
    }

    const { name, device_type, device_token }: AddChildRequest = req.body;
    if (!name || !device_type) {
      return res.status(400).json({ error: 'name and device_type required' });
    }

    const child: Child = {
      id: uuidv4(),
      family_id: family.id,
      device_token: device_token || null,
      device_type,
      name,
      created_at: new Date(),
    };

    children.set(child.id, child);
    res.status(201).json({ child });
  } catch (err) {
    next(err);
  }
}

// DELETE /family/:familyId/children/:childId
export async function removeChild(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const family = families.get(req.params.familyId);
    const child = children.get(req.params.childId);

    if (!family || family.owner_id !== userId || child?.family_id !== family.id) {
      return res.status(404).json({ error: 'child not found' });
    }

    children.delete(child.id);
    // Also delete child's rules
    for (const [ruleId, rule] of rules.entries()) {
      if (rule.child_id === child.id) rules.delete(ruleId);
    }

    res.json({ ok: true });
  } catch (err) {
    next(err);
  }
}

// PUT /family/:id/rules
export async function updateRules(req: Request, res: Response, next: NextFunction) {
  try {
    const userId = (req as any).userId;
    const family = families.get(req.params.id);

    if (!family || family.owner_id !== userId) {
      return res.status(404).json({ error: 'family not found' });
    }

    const { child_id, type, config, enabled }: UpdateRulesRequest = req.body;
    if (!type || config === undefined || enabled === undefined) {
      return res.status(400).json({ error: 'type, config, enabled required' });
    }

    // Find existing rule for this family+child+type, or create new
    let rule = Array.from(rules.values()).find(
      r => r.family_id === family.id && r.child_id === (child_id || null) && r.type === type
    );

    if (rule) {
      rule.config = config;
      rule.enabled = enabled;
    } else {
      rule = {
        id: uuidv4(),
        family_id: family.id,
        child_id: child_id || null,
        type,
        config,
        enabled,
        created_at: new Date(),
      };
      rules.set(rule.id, rule);
    }

    res.json({ rule });
  } catch (err) {
    next(err);
  }
}

export { families, children, rules };
