// Jest mocks must not reference variables from outer scope in factory (TDZ issue)
// So we define mock functions as mutable objects that jest.mock can close over
const mocks = {
  bcryptCompare: true,
  jwtUserId: 'user-xyz',
};

jest.mock('bcryptjs', () => ({
  hash: jest.fn().mockResolvedValue('hashed_password'),
  compare: jest.fn().mockImplementation(() => Promise.resolve(mocks.bcryptCompare)),
}));

jest.mock('jsonwebtoken', () => ({
  sign: jest.fn().mockReturnValue('mock.jwt.token'),
  verify: jest.fn().mockImplementation(() => {
    if (mocks.jwtUserId === 'throw') throw new Error('invalid');
    return { user_id: mocks.jwtUserId };
  }),
}));

jest.mock('uuid', () => ({
  v4: jest.fn().mockReturnValue('test-uuid-1234'),
}));

import { register, login, authMiddleware, users } from '../services/auth';
import { Request, Response, NextFunction } from 'express';

const mockRequest = (body: Record<string, unknown> = {}, headers: Record<string, string> = {}): Partial<Request> => ({
  body,
  headers,
});

const mockResponse = (): { res: Partial<Response>; jsonMock: jest.Mock; statusMock: jest.Mock } => {
  const jsonMock = jest.fn();
  const statusMock = jest.fn().mockReturnThis();
  return {
    res: { json: jsonMock, status: statusMock } as unknown as Partial<Response>,
    jsonMock,
    statusMock,
  };
};

const mockNext: NextFunction = jest.fn();

beforeEach(() => {
  users.clear();
  mocks.bcryptCompare = true;
  mocks.jwtUserId = 'user-xyz';
  jest.clearAllMocks();
});

describe('auth service', () => {
  describe('register', () => {
    it('returns 400 when phone is missing', async () => {
      const { res, statusMock } = mockResponse();
      await register(mockRequest({ password: 'pass123' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(400);
    });

    it('returns 400 when password is missing', async () => {
      const { res, statusMock } = mockResponse();
      await register(mockRequest({ phone: '13800000000' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(400);
    });

    it('returns 409 when phone already registered', async () => {
      users.set('13800000000', {
        id: 'existing-id',
        phone: '13800000000',
        password_hash: 'hash',
        created_at: new Date(),
      });
      const { res, statusMock } = mockResponse();
      await register(mockRequest({ phone: '13800000000', password: 'pass123' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(409);
    });

    it('creates user and returns token on success', async () => {
      const { res, jsonMock, statusMock } = mockResponse();
      await register(mockRequest({ phone: '13800000000', password: 'pass123' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(201);
      expect(jsonMock).toHaveBeenCalledWith({
        token: 'mock.jwt.token',
        user: { id: 'test-uuid-1234', phone: '13800000000' },
      });
      expect(users.has('13800000000')).toBe(true);
    });
  });

  describe('login', () => {
    beforeEach(() => {
      users.set('13800000000', {
        id: 'user-001',
        phone: '13800000000',
        password_hash: 'hashed_password',
        created_at: new Date(),
      });
    });

    it('returns 400 when phone is missing', async () => {
      const { res, statusMock } = mockResponse();
      await login(mockRequest({ password: 'pass123' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(400);
    });

    it('returns 400 when password is missing', async () => {
      const { res, statusMock } = mockResponse();
      await login(mockRequest({ phone: '13800000000' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(400);
    });

    it('returns 401 when user not found', async () => {
      const { res, statusMock } = mockResponse();
      await login(mockRequest({ phone: '13900000000', password: 'pass123' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(401);
    });

    it('returns 401 when password is wrong', async () => {
      mocks.bcryptCompare = false;
      const { res, statusMock } = mockResponse();
      await login(mockRequest({ phone: '13800000000', password: 'wrongpass' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(401);
    });

    it('returns token and user on success', async () => {
      const { res, jsonMock } = mockResponse();
      await login(mockRequest({ phone: '13800000000', password: 'correctpass' }) as Request, res as Response, mockNext);
      expect(jsonMock).toHaveBeenCalledWith({
        token: 'mock.jwt.token',
        user: { id: 'user-001', phone: '13800000000' },
      });
    });
  });

  describe('authMiddleware', () => {
    it('returns 401 when authorization header is missing', () => {
      const { res, statusMock } = mockResponse();
      authMiddleware(mockRequest() as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(401);
    });

    it('returns 401 when authorization header does not start with Bearer', () => {
      const { res, statusMock } = mockResponse();
      authMiddleware(mockRequest({}, { authorization: 'Basic xyz' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(401);
    });

    it('returns 401 when token is invalid', () => {
      mocks.jwtUserId = 'throw';
      const { res, statusMock } = mockResponse();
      authMiddleware(mockRequest({}, { authorization: 'Bearer bad.token.here' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(401);
    });

    it('calls next and attaches userId when token is valid', () => {
      const { res } = mockResponse();
      const req = mockRequest({}, { authorization: 'Bearer valid.token' }) as Request;
      authMiddleware(req, res as Response, mockNext);
      expect(mockNext).toHaveBeenCalled();
      expect((req as any).userId).toBe('user-xyz');
    });
  });
});