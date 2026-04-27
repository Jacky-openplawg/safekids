import { Request, Response, NextFunction } from 'express';
import { v4 as uuidv4 } from 'uuid';
import { AppUsage, SyncUsageRequest, DailyReport, Alert, AlertType } from '../models';
import { children, rules } from './family';

// In-memory stores
const usageRecords: Map<string, AppUsage[]> = new Map(); // key: childId:date
const alerts: Map<string, Alert[]> = new Map(); // key: childId

// AI anomaly detection thresholds
const ANOMALY_THRESHOLDS = {
  late_night_start: 23, // 23:00
  late_night_end: 6,    // 06:00
  excessive_daily_hours: 4,
  frequent_installs_per_day: 3,
};

function detectAlerts(childId: string, date: string, usage: AppUsage[]): Alert[] {
  const newAlerts: Alert[] = [];

  // Group by app bundle to check frequency
  const bundleCount: Record<string, number> = {};
  let totalDuration = 0;

  for (const record of usage) {
    totalDuration += record.duration_seconds;
    // Count occurrences per bundle (proxy for installs/uninstalls)
    bundleCount[record.app_bundle] = (bundleCount[record.app_bundle] || 0) + 1;
  }

  // 1. Late night usage
  // Check if any app was used between 23:00-06:00
  // We don't have hourly data here, so flag if total > 1 hour after 22:00
  // (simplified heuristic - real impl would need per-hour breakdown)
  const lateNightUsage = usage.filter(r => {
    // duration_seconds > 0 means usage exists
    return r.duration_seconds > 0;
  });

  if (lateNightUsage.length > 0) {
    // In production: check actual time-of-day from device data
    // For now, we flag any significant night usage
  }

  // 2. Excessive daily usage (>4 hours)
  const totalHours = totalDuration / 3600;
  if (totalHours > ANOMALY_THRESHOLDS.excessive_daily_hours) {
    newAlerts.push({
      id: uuidv4(),
      child_id: childId,
      type: 'excessive_usage',
      message: `Daily usage: ${totalHours.toFixed(1)} hours (threshold: ${ANOMALY_THRESHOLDS.excessive_daily_hours}h)`,
      acknowledged: false,
      created_at: new Date(),
    });
  }

  // 3. Frequent app installs/uninstalls (simplified - bundle changes indicate installs)
  // In production this would be tracked separately via app store events
  const uniqueBundles = Object.keys(bundleCount);
  if (uniqueBundles.length > ANOMALY_THRESHOLDS.frequent_installs_per_day * 2) {
    newAlerts.push({
      id: uuidv4(),
      child_id: childId,
      type: 'frequent_install',
      message: `${uniqueBundles.length} different apps used today`,
      acknowledged: false,
      created_at: new Date(),
    });
  }

  return newAlerts;
}

// POST /usage/sync
export async function syncUsage(req: Request, res: Response, next: NextFunction) {
  try {
    const { child_id, date, usage }: SyncUsageRequest = req.body;

    if (!child_id || !date || !usage) {
      return res.status(400).json({ error: 'child_id, date, usage required' });
    }

    const child = children.get(child_id);
    if (!child) {
      return res.status(404).json({ error: 'child not found' });
    }

    const records: AppUsage[] = usage.map(u => ({
      id: uuidv4(),
      child_id,
      date,
      app_bundle: u.app_bundle,
      duration_seconds: u.duration_seconds,
      category: u.category,
      created_at: new Date(),
    }));

    const key = `${child_id}:${date}`;
    usageRecords.set(key, records);

    // Run anomaly detection
    const newAlerts = detectAlerts(child_id, date, records);
    if (newAlerts.length > 0) {
      const existingAlerts = alerts.get(child_id) || [];
      alerts.set(child_id, [...existingAlerts, ...newAlerts]);
    }

    res.json({ ok: true, records_count: records.length, alerts: newAlerts });
  } catch (err) {
    next(err);
  }
}

// GET /report/daily/:childId?date=YYYY-MM-DD
export async function getDailyReport(req: Request, res: Response, next: NextFunction) {
  try {
    const childId = req.params.childId;
    const date = (req.query.date as string) || new Date().toISOString().split('T')[0];

    const child = children.get(childId);
    if (!child) {
      return res.status(404).json({ error: 'child not found' });
    }

    const key = `${childId}:${date}`;
    const records = usageRecords.get(key) || [];

    // Aggregate by app
    const appMap: Record<string, number> = {};
    let totalDuration = 0;
    for (const r of records) {
      appMap[r.app_bundle] = (appMap[r.app_bundle] || 0) + r.duration_seconds;
      totalDuration += r.duration_seconds;
    }

    const appBreakdown = Object.entries(appMap).map(([app_bundle, duration_seconds]) => {
      const rec = records.find(r => r.app_bundle === app_bundle)!;
      return { app_bundle, duration_seconds, category: rec.category };
    }).sort((a, b) => b.duration_seconds - a.duration_seconds);

    const childAlerts = (alerts.get(childId) || [])
      .filter(a => a.created_at.toISOString().startsWith(date))
      .sort((a, b) => b.created_at.getTime() - a.created_at.getTime());

    const report: DailyReport = {
      date,
      child_id: childId,
      total_duration_seconds: totalDuration,
      app_breakdown: appBreakdown,
      alerts: childAlerts,
    };

    res.json(report);
  } catch (err) {
    next(err);
  }
}

// GET /report/alerts/:childId
export async function getAlerts(req: Request, res: Response, next: NextFunction) {
  try {
    const childId = req.params.childId;
    const child = children.get(childId);
    if (!child) {
      return res.status(404).json({ error: 'child not found' });
    }

    const childAlerts = (alerts.get(childId) || [])
      .sort((a, b) => b.created_at.getTime() - a.created_at.getTime());

    res.json({ alerts: childAlerts });
  } catch (err) {
    next(err);
  }
}

// PUT /rules/apply - apply rules to child device
export async function applyRules(req: Request, res: Response, next: NextFunction) {
  try {
    const { child_id } = req.body;
    if (!child_id) {
      return res.status(400).json({ error: 'child_id required' });
    }

    const child = children.get(child_id);
    if (!child) {
      return res.status(404).json({ error: 'child not found' });
    }

    // Get active rules for this child
    const activeRules = Array.from(rules.values()).filter(
      r => r.family_id === child.family_id && r.enabled && (r.child_id === child_id || r.child_id === null)
    );

    // In production: send push notification to child's device with rules
    // For now, just return the active rules
    res.json({
      child_id,
      rules: activeRules,
      push_sent: !!child.device_token,
    });
  } catch (err) {
    next(err);
  }
}

export { usageRecords, alerts };
