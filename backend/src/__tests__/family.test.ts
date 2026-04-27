import {
  listFamilies,
  createFamily,
  getFamily,
  addChild,
  removeChild,
  updateRules,
  families,
  children,
  rules,
} from '../services/family';
import { Request, Response, NextFunction } from 'express';
import { authMiddleware } from '../services/auth';

jest.mock('uuid', () => ({
  v4: jest.fn().mockReturnValue('test-uuid'),
}));

// Attach userId to request by bypassing authMiddleware
const withUserId = (userId: string) => (req: Partial<Request>): Partial<Request> => {
  (req as any).userId = userId;
  return req;
};

const mockRequest = (
  body: Record<string, unknown> = {},
  params: Record<string, string> = {},
  query: Record<string, string> = {},
  userId = 'owner-001'
): Partial<Request> => {
  const req = { body, params, query } as Partial<Request>;
  return withUserId(userId)(req);
};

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
  families.clear();
  children.clear();
  rules.clear();
  jest.clearAllMocks();
});

describe('family service', () => {
  describe('createFamily', () => {
    it('returns 400 when name is missing', async () => {
      const { res, statusMock } = mockResponse();
      await createFamily(mockRequest({}) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(400);
    });

    it('creates and returns family on success', async () => {
      const { res, jsonMock, statusMock } = mockResponse();
      await createFamily(mockRequest({ name: 'My Family' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(201);
      expect(jsonMock).toHaveBeenCalledWith({
        family: expect.objectContaining({ id: 'test-uuid', owner_id: 'owner-001', name: 'My Family' }),
      });
      expect(families.size).toBe(1);
    });
  });

  describe('listFamilies', () => {
    it('returns empty array when no families', async () => {
      const { res, jsonMock } = mockResponse();
      await listFamilies(mockRequest() as Request, res as Response, mockNext);
      expect(jsonMock).toHaveBeenCalledWith({ families: [] });
    });

    it('returns only families owned by user', async () => {
      // Create families for two users
      families.set('fam-001', { id: 'fam-001', owner_id: 'owner-001', name: 'Mine', created_at: new Date() });
      families.set('fam-002', { id: 'fam-002', owner_id: 'owner-002', name: 'Not Mine', created_at: new Date() });

      const { res, jsonMock } = mockResponse();
      await listFamilies(mockRequest() as Request, res as Response, mockNext);
      const result = jsonMock.mock.calls[0][0];
      expect(result.families).toHaveLength(1);
      expect(result.families[0].name).toBe('Mine');
    });
  });

  describe('getFamily', () => {
    it('returns 404 when family does not exist', async () => {
      const { res, statusMock } = mockResponse();
      await getFamily(mockRequest({}, { id: 'nonexistent' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(404);
    });

    it('returns 404 when user is not owner', async () => {
      families.set('fam-001', { id: 'fam-001', owner_id: 'other-owner', name: 'Private', created_at: new Date() });
      const { res, statusMock } = mockResponse();
      await getFamily(mockRequest({}, { id: 'fam-001' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(404);
    });

    it('returns family with children and rules', async () => {
      families.set('fam-001', { id: 'fam-001', owner_id: 'owner-001', name: 'My Family', created_at: new Date() });
      children.set('child-001', {
        id: 'child-001', family_id: 'fam-001', name: 'Alice', device_type: 'ios',
        device_token: null, created_at: new Date(),
      });
      rules.set('rule-001', {
        id: 'rule-001', family_id: 'fam-001', child_id: 'child-001', type: 'app_blacklist',
        config: { apps: ['com.example.game'] }, enabled: true, created_at: new Date(),
      });

      const { res, jsonMock } = mockResponse();
      await getFamily(mockRequest({}, { id: 'fam-001' }) as Request, res as Response, mockNext);
      const result = jsonMock.mock.calls[0][0];
      expect(result.family.name).toBe('My Family');
      expect(result.children).toHaveLength(1);
      expect(result.rules).toHaveLength(1);
    });
  });

  describe('addChild', () => {
    it('returns 404 when family not found', async () => {
      const { res, statusMock } = mockResponse();
      await addChild(mockRequest({ name: 'Alice', device_type: 'ios' }, { id: 'nonexistent' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(404);
    });

    it('returns 400 when name or device_type missing', async () => {
      families.set('fam-001', { id: 'fam-001', owner_id: 'owner-001', name: 'Test', created_at: new Date() });
      const { res, statusMock } = mockResponse();
      await addChild(mockRequest({ name: 'Alice' }, { id: 'fam-001' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(400);
    });

    it('creates child and returns it', async () => {
      families.set('fam-001', { id: 'fam-001', owner_id: 'owner-001', name: 'Test', created_at: new Date() });
      const { res, jsonMock, statusMock } = mockResponse();
      await addChild(
        mockRequest({ name: 'Alice', device_type: 'ios', device_token: 'token-xyz' }, { id: 'fam-001' }) as Request,
        res as Response, mockNext
      );
      expect(statusMock).toHaveBeenCalledWith(201);
      expect(jsonMock).toHaveBeenCalledWith({
        child: expect.objectContaining({ name: 'Alice', device_type: 'ios', device_token: 'token-xyz' }),
      });
      expect(children.size).toBe(1);
    });
  });

  describe('removeChild', () => {
    it('returns 404 when family not found', async () => {
      const { res, statusMock } = mockResponse();
      await removeChild(mockRequest({}, { familyId: 'nonexistent', childId: 'child-001' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(404);
    });

    it('returns 404 when child not found or not in family', async () => {
      families.set('fam-001', { id: 'fam-001', owner_id: 'owner-001', name: 'Test', created_at: new Date() });
      const { res, statusMock } = mockResponse();
      await removeChild(mockRequest({}, { familyId: 'fam-001', childId: 'nonexistent' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(404);
    });

    it('deletes child and associated rules', async () => {
      families.set('fam-001', { id: 'fam-001', owner_id: 'owner-001', name: 'Test', created_at: new Date() });
      children.set('child-001', {
        id: 'child-001', family_id: 'fam-001', name: 'Alice', device_type: 'ios',
        device_token: null, created_at: new Date(),
      });
      rules.set('rule-001', {
        id: 'rule-001', family_id: 'fam-001', child_id: 'child-001', type: 'app_blacklist',
        config: { apps: [] }, enabled: true, created_at: new Date(),
      });

      const { res, jsonMock } = mockResponse();
      await removeChild(mockRequest({}, { familyId: 'fam-001', childId: 'child-001' }) as Request, res as Response, mockNext);
      expect(jsonMock).toHaveBeenCalledWith({ ok: true });
      expect(children.has('child-001')).toBe(false);
      expect(rules.has('rule-001')).toBe(false);
    });
  });

  describe('updateRules', () => {
    it('returns 404 when family not found', async () => {
      const { res, statusMock } = mockResponse();
      await updateRules(mockRequest({ type: 'app_blacklist', config: { apps: [] }, enabled: true }, { id: 'nonexistent' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(404);
    });

    it('returns 400 when type, config, or enabled missing', async () => {
      families.set('fam-001', { id: 'fam-001', owner_id: 'owner-001', name: 'Test', created_at: new Date() });
      const { res, statusMock } = mockResponse();
      await updateRules(mockRequest({ type: 'app_blacklist' }, { id: 'fam-001' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(400);
    });

    it('creates new rule when none exists', async () => {
      families.set('fam-001', { id: 'fam-001', owner_id: 'owner-001', name: 'Test', created_at: new Date() });
      const { res, jsonMock } = mockResponse();
      await updateRules(
        mockRequest({ type: 'time_window', config: { start_hour: 19, end_hour: 21, days: [1, 2, 3, 4, 5] }, enabled: true }, { id: 'fam-001' }) as Request,
        res as Response, mockNext
      );
      expect(jsonMock).toHaveBeenCalledWith({
        rule: expect.objectContaining({ type: 'time_window', enabled: true }),
      });
      expect(rules.size).toBe(1);
    });

    it('updates existing rule', async () => {
      families.set('fam-001', { id: 'fam-001', owner_id: 'owner-001', name: 'Test', created_at: new Date() });
      rules.set('rule-001', {
        id: 'rule-001', family_id: 'fam-001', child_id: null, type: 'app_blacklist',
        config: { apps: ['old'] }, enabled: false, created_at: new Date(),
      });
      const { res, jsonMock } = mockResponse();
      await updateRules(
        mockRequest({ type: 'app_blacklist', config: { apps: ['new', 'apps'] }, enabled: true }, { id: 'fam-001' }) as Request,
        res as Response, mockNext
      );
      expect(jsonMock).toHaveBeenCalledWith({
        rule: expect.objectContaining({ id: 'rule-001', config: { apps: ['new', 'apps'] }, enabled: true }),
      });
      expect(rules.size).toBe(1);
    });
  });
});
