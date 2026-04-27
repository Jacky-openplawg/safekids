import { Request, Response, NextFunction } from 'express';
import bcrypt from 'bcryptjs';
import jwt from 'jsonwebtoken';
import { v4 as uuidv4 } from 'uuid';
import { query, getOne } from './database';

const JWT_SECRET = process.env.JWT_SECRET || 'safekids-dev-secret';
const JWT_EXPIRES_IN = '7d';

export async function register(req: Request, res: Response, next: NextFunction) {
  try {
    const { phone, password } = req.body;

    if (!phone || !password) {
      return res.status(400).json({ error: 'phone and password required' });
    }

    // Check if exists
    const existing = await getOne('SELECT id FROM users WHERE phone = ?', [phone]);
    if (existing) {
      return res.status(409).json({ error: 'phone already registered' });
    }

    const id = uuidv4();
    const password_hash = await bcrypt.hash(password, 12);

    await query(
      'INSERT INTO users (id, phone, password_hash, created_at) VALUES (?, ?, ?, NOW())',
      [id, phone, password_hash]
    );

    const token = jwt.sign({ user_id: id }, JWT_SECRET, { expiresIn: JWT_EXPIRES_IN });

    res.status(201).json({
      token,
      user: { id, phone },
    });
  } catch (err) {
    next(err);
  }
}

export async function login(req: Request, res: Response, next: NextFunction) {
  try {
    const { phone, password } = req.body;

    if (!phone || !password) {
      return res.status(400).json({ error: 'phone and password required' });
    }

    const user = await getOne('SELECT id, phone, password_hash FROM users WHERE phone = ?', [phone]) as any;
    if (!user) {
      return res.status(401).json({ error: 'invalid credentials' });
    }

    const valid = await bcrypt.compare(password, user.password_hash);
    if (!valid) {
      return res.status(401).json({ error: 'invalid credentials' });
    }

    const token = jwt.sign({ user_id: user.id }, JWT_SECRET, { expiresIn: JWT_EXPIRES_IN });

    res.json({
      token,
      user: { id: user.id, phone: user.phone },
    });
  } catch (err) {
    next(err);
  }
}

export function authMiddleware(req: Request, res: Response, next: NextFunction) {
  const authHeader = req.headers.authorization;
  if (!authHeader?.startsWith('Bearer ')) {
    return res.status(401).json({ error: 'missing authorization header' });
  }

  const token = authHeader.slice(7);
  try {
    const payload = jwt.verify(token, JWT_SECRET) as { user_id: string };
    (req as any).userId = payload.user_id;
    next();
  } catch {
    return res.status(401).json({ error: 'invalid token' });
  }
}