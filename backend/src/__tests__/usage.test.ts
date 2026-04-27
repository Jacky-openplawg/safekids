import {
  syncUsage,
  getDailyReport,
  getAlerts,
  applyRules,
  usageRecords,
  alerts,
} from '../services/usage';
import { children, rules } from '../services/family';
import { Request, Response, NextFunction } from 'express';

jest.mock('uuid', () => ({
  v4: jest.fn().mockReturnValue('test-uuid'),
}));

const mockRequest = (
  body: Record<string, unknown> = {},
  params: Record<string, string> = {},
  query: Record<string, string> = {}
): Partial<Request> => ({ body, params, query });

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

// Helper: set up a ready child inside a family
const setupFamilyWithChild = (childId = 'child-001', deviceToken: string | null = 'token-xyz') => {
  const familyId = 'fam-001';
  families.set(familyId, { id: familyId, owner_id: 'owner-001', name: 'Test Family', created_at: new Date() });
  children.set(childId, {
    id: childId, family_id: familyId, name: 'Alice', device_type: 'ios',
    device_token: deviceToken, created_at: new Date(),
  });
};

beforeEach(() => {
  usageRecords.clear();
  alerts.clear();
  families.clear();
  children.clear();
  rules.clear();
  jest.clearAllMocks();
});

// Minimal re-export from family for use in setup — family.test.ts already tests families/children
const families = require('../services/family').families;

describe('usage service', () => {
  describe('syncUsage', () => {
    it('returns 400 when child_id, date, or usage missing', async () => {
      const { res, statusMock } = mockResponse();
      await syncUsage(mockRequest({}) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(400);

      await syncUsage(mockRequest({ child_id: 'c1', date: '2026-04-21' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(400);
    });

    it('returns 404 when child not found', async () => {
      const { res, statusMock } = mockResponse();
      await syncUsage(
        mockRequest({ child_id: 'nonexistent', date: '2026-04-21', usage: [] }) as Request,
        res as Response, mockNext
      );
      expect(statusMock).toHaveBeenCalledWith(404);
    });

    it('stores usage records and returns ok', async () => {
      setupFamilyWithChild();
      const { res, jsonMock } = mockResponse();
      await syncUsage(
        mockRequest({
          child_id: 'child-001',
          date: '2026-04-21',
          usage: [
            { app_bundle: 'com.example.game', duration_seconds: 3600, category: 'game' },
            { app_bundle: 'com.youtube.kids', duration_seconds: 1800, category: 'video' },
          ],
        }) as Request,
        res as Response, mockNext
      );
      expect(jsonMock).toHaveBeenCalledWith(
        expect.objectContaining({ ok: true, records_count: 2 })
      );
      const key = 'child-001:2026-04-21';
      expect(usageRecords.has(key)).toBe(true);
      expect(usageRecords.get(key)!).toHaveLength(2);
    });

    it('triggers excessive_usage alert when daily hours > 4', async () => {
      setupFamilyWithChild();
      const { res, jsonMock } = mockResponse();
      await syncUsage(
        mockRequest({
          child_id: 'child-001',
          date: '2026-04-21',
          usage: [
            { app_bundle: 'com.example.game', duration_seconds: 18000, category: 'game' }, // 5 hours
          ],
        }) as Request,
        res as Response, mockNext
      );
      const result = jsonMock.mock.calls[0][0] as { alerts: Array<{ type: string }> };
      expect(result.alerts.some((a: any) => a.type === 'excessive_usage')).toBe(true);
    });

    it('does not trigger excessive_usage alert under threshold', async () => {
      setupFamilyWithChild();
      const { res, jsonMock } = mockResponse();
      await syncUsage(
        mockRequest({
          child_id: 'child-001',
          date: '2026-04-21',
          usage: [
            { app_bundle: 'com.example.game', duration_seconds: 3600, category: 'game' }, // 1 hour
          ],
        }) as Request,
        res as Response, mockNext
      );
      const result = jsonMock.mock.calls[0][0] as { alerts: Array<any> };
      expect(result.alerts.some((a: any) => a.type === 'excessive_usage')).toBe(false);
    });
  });

  describe('getDailyReport', () => {
    it('returns 404 when child not found', async () => {
      const { res, statusMock } = mockResponse();
      await getDailyReport(mockRequest({}, { childId: 'nonexistent' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(404);
    });

    it('returns aggregated report sorted by duration descending', async () => {
      setupFamilyWithChild();
      const key = 'child-001:2026-04-21';
      usageRecords.set(key, [
        { id: 'r1', child_id: 'child-001', date: '2026-04-21', app_bundle: 'com.game', duration_seconds: 3600, category: 'game', created_at: new Date() },
        { id: 'r2', child_id: 'child-001', date: '2026-04-21', app_bundle: 'com.youtube', duration_seconds: 7200, category: 'video', created_at: new Date() },
      ]);

      const { res, jsonMock } = mockResponse();
      await getDailyReport(mockRequest({}, { childId: 'child-001' }, { date: '2026-04-21' }) as Request, res as Response, mockNext);
      const report = jsonMock.mock.calls[0][0];
      expect(report.total_duration_seconds).toBe(10800);
      expect(report.app_breakdown[0].app_bundle).toBe('com.youtube'); // longest first
      expect(report.app_breakdown[1].app_bundle).toBe('com.game');
    });

    it('uses today date when date not provided', async () => {
      setupFamilyWithChild();
      const today = new Date().toISOString().split('T')[0];
      const { res, jsonMock } = mockResponse();
      await getDailyReport(mockRequest({}, { childId: 'child-001' }) as Request, res as Response, mockNext);
      const report = jsonMock.mock.calls[0][0];
      expect(report.date).toBe(today);
    });

    it('returns empty report for date with no records', async () => {
      setupFamilyWithChild();
      const { res, jsonMock } = mockResponse();
      await getDailyReport(mockRequest({}, { childId: 'child-001' }, { date: '2026-04-01' }) as Request, res as Response, mockNext);
      const report = jsonMock.mock.calls[0][0];
      expect(report.total_duration_seconds).toBe(0);
      expect(report.app_breakdown).toHaveLength(0);
    });
  });

  describe('getAlerts', () => {
    it('returns 404 when child not found', async () => {
      const { res, statusMock } = mockResponse();
      await getAlerts(mockRequest({}, { childId: 'nonexistent' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(404);
    });

    it('returns all alerts sorted by created_at desc', async () => {
      setupFamilyWithChild();
      const oldDate = new Date('2026-04-20T10:00:00Z');
      const newDate = new Date('2026-04-21T10:00:00Z');
      alerts.set('child-001', [
        { id: 'a1', child_id: 'child-001', type: 'excessive_usage', message: 'old', acknowledged: false, created_at: oldDate },
        { id: 'a2', child_id: 'child-001', type: 'late_night', message: 'new', acknowledged: false, created_at: newDate },
      ]);

      const { res, jsonMock } = mockResponse();
      await getAlerts(mockRequest({}, { childId: 'child-001' }) as Request, res as Response, mockNext);
      const result = jsonMock.mock.calls[0][0];
      expect(result.alerts[0].id).toBe('a2'); // newest first
      expect(result.alerts[1].id).toBe('a1');
    });
  });

  describe('applyRules', () => {
    it('returns 400 when child_id missing', async () => {
      const { res, statusMock } = mockResponse();
      await applyRules(mockRequest({}) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(400);
    });

    it('returns 404 when child not found', async () => {
      const { res, statusMock } = mockResponse();
      await applyRules(mockRequest({ child_id: 'nonexistent' }) as Request, res as Response, mockNext);
      expect(statusMock).toHaveBeenCalledWith(404);
    });

    it('returns active rules for child', async () => {
      setupFamilyWithChild();
      rules.set('rule-001', {
        id: 'rule-001', family_id: 'fam-001', child_id: 'child-001', type: 'app_blacklist',
        config: { apps: ['com.game'] }, enabled: true, created_at: new Date(),
      });
      rules.set('rule-002', {
        id: 'rule-002', family_id: 'fam-001', child_id: 'child-001', type: 'time_window',
        config: { start_hour: 19, end_hour: 21, days: [1, 2, 3, 4, 5] }, enabled: false, created_at: new Date(),
      });

      const { res, jsonMock } = mockResponse();
      await applyRules(mockRequest({ child_id: 'child-001' }) as Request, res as Response, mockNext);
      const result = jsonMock.mock.calls[0][0];
      expect(result.rules).toHaveLength(1);
      expect(result.rules[0].id).toBe('rule-001');
      expect(result.push_sent).toBe(true); // device_token was set
    });

    it('push_sent is false when child has no device_token', async () => {
      setupFamilyWithChild('child-no-token', null);
      rules.set('rule-001', {
        id: 'rule-001', family_id: 'fam-001', child_id: 'child-no-token', type: 'app_blacklist',
        config: { apps: [] }, enabled: true, created_at: new Date(),
      });

      const { res, jsonMock } = mockResponse();
      await applyRules(mockRequest({ child_id: 'child-no-token' }) as Request, res as Response, mockNext);
      const result = jsonMock.mock.calls[0][0];
      expect(result.push_sent).toBe(false);
    });
  });
});
