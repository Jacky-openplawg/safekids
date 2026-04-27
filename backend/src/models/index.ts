// Database models / TypeScript interfaces for SafeKids

export interface User {
  id: string;
  phone: string;
  password_hash: string;
  created_at: Date;
}

export interface Family {
  id: string;
  owner_id: string;
  name: string;
  created_at: Date;
}

export type DeviceType = 'ios' | 'android' | 'huawei' | 'xiaomi';

export interface Child {
  id: string;
  family_id: string;
  device_token: string | null;
  device_type: DeviceType;
  name: string;
  created_at: Date;
}

export type RuleType = 'app_blacklist' | 'app_whitelist' | 'time_window' | 'pause';

export interface Rule {
  id: string;
  family_id: string;
  child_id: string | null;
  type: RuleType;
  config: RuleConfig;
  enabled: boolean;
  created_at: Date;
}

export type RuleConfig =
  | AppBlacklistConfig
  | AppWhitelistConfig
  | TimeWindowConfig
  | PauseConfig;

export interface AppBlacklistConfig {
  apps: string[]; // bundle IDs
}

export interface AppWhitelistConfig {
  apps: string[]; // allowed apps
}

export interface TimeWindowConfig {
  start_hour: number; // e.g. 19
  end_hour: number;   // e.g. 21
  days: number[];     // 0=Sun, 1=Mon, ..., 6=Sat
}

export interface PauseConfig {
  paused: boolean;
  reason?: string;
}

export interface AppUsage {
  id: string;
  child_id: string;
  date: string; // YYYY-MM-DD
  app_bundle: string;
  duration_seconds: number;
  category: string;
  created_at: Date;
}

export type AlertType =
  | 'late_night'
  | 'excessive_usage'
  | 'frequent_install'
  | 'unusual_category';

export interface Alert {
  id: string;
  child_id: string;
  type: AlertType;
  message: string;
  acknowledged: boolean;
  created_at: Date;
}

// API request/response types
export interface AuthRegisterRequest {
  phone: string;
  password: string;
}

export interface AuthLoginRequest {
  phone: string;
  password: string;
}

export interface AuthResponse {
  token: string;
  user: { id: string; phone: string };
}

export interface CreateFamilyRequest {
  name: string;
}

export interface AddChildRequest {
  name: string;
  device_type: DeviceType;
  device_token?: string;
}

export interface UpdateRulesRequest {
  child_id?: string;
  type: RuleType;
  config: RuleConfig;
  enabled: boolean;
}

export interface SyncUsageRequest {
  child_id: string;
  date: string;
  usage: Array<{
    app_bundle: string;
    duration_seconds: number;
    category: string;
  }>;
}

export interface DailyReport {
  date: string;
  child_id: string;
  total_duration_seconds: number;
  app_breakdown: Array<{
    app_bundle: string;
    duration_seconds: number;
    category: string;
  }>;
  alerts: Alert[];
}
