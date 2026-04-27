import { Request, Response, NextFunction } from 'express';
import bcrypt from 'bcryptjs';
import jwt from 'jsonwebtoken';
import { v4 as uuidv4 } from 'uuid';
import { User, AuthRegisterRequest, AuthLoginRequest, AuthResponse } from '../models';

// In-memory store for prototype (replace with MySQL in production)
const users: Map<string, User> = new Map();

const JWT_SECRET = process.env.JWT_SECRET || 'safekids-dev-secret-change-in-production';
const JWT_EXPIRES_IN = '7d';

export async function register(req: Request, res: Response, next: NextFunction) {
  try {
    const { phone, password }: AuthRegisterRequest = req.body;

    if (!phone || !password) {
      return res.status(400).json({ error: 'phone and password required' });
    }

    if (users.has(phone)) {
      return res.status(409).json({ error: 'phone already registered' });
    }

    const password_hash = await bcrypt.hash(password, 12);
    const user: User = {
      id: uuidv4(),
      phone,
      password_hash,
      created_at: new Date(),
    };

    users.set(phone, user);

    const token = jwt.sign({ user_id: user.id }, JWT_SECRET, { expiresIn: JWT_EXPIRES_IN });

    res.status(201).json({
      token,
      user: { id: user.id, phone: user.phone },
    } as AuthResponse);
  } catch (err) {
    next(err);
  }
}

export async function login(req: Request, res: Response, next: NextFunction) {
  try {
    const { phone, password }: AuthLoginRequest = req.body;

    if (!phone || !password) {
      return res.status(400).json({ error: 'phone and password required' });
    }

    const user = users.get(phone);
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
    } as AuthResponse);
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

export { users };
