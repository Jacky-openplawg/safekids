# SafeKids - 青少年监护 SaaS

## 1. Overview

- **Type**: Full-stack SaaS (iOS + Android + Backend)
- **Core functionality**: Parental control app with usage tracking, app blocking, time controls, and AI-powered anomaly detection
- **Target users**: Parents of K12 students (ages 6-18) in China

## 2. Tech Stack

| Layer | Technology |
|-------|------------|
| Backend | Node.js + TypeScript + Express |
| Database | MySQL (Alibaba Cloud RDS) |
| Push | APNs (iOS) + 极光/厂商推送 (Android) |
| AI | 阿里云百炼/通义千问 API |
| iOS SDK | Screen Time API (Family Controls) |
| Android SDK | 华为/小米家长助手 SDK |
| Deploy | 阿里云 ECS |

## 3. Core Features (MVP)

### 3.1 Authentication
- [x] User registration (parent)
- [x] Login/logout
- [x] JWT token management

### 3.2 Family Management
- [ ] Create family
- [ ] Add child device
- [ ] Remove child device
- [ ] Family member management

### 3.3 Screen Time Controls
- [ ] App usage statistics collection
- [ ] App blacklist/whitelist
- [ ] Time-based restrictions (e.g., 19:00-21:00)
- [ ] One-click pause
- [ ] Daily/weekly usage reports

### 3.4 AI Anomaly Detection
- [ ] Late-night usage alerts (>23:00)
- [ ] Excessive daily usage (>4 hours)
- [ ] Frequent app installs/uninstalls (>3/day)
- [ ] Unusual app category usage

### 3.5 Notifications
- [ ] Daily usage report push (parent)
- [ ] Anomaly alerts (parent)
- [ ] Child mode activation confirmation

## 4. Backend API Design

### Base URL
`https://api.safekids.example.com/v1`

### Authentication
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /auth/register | Register parent account |
| POST | /auth/login | Login |
| POST | /auth/refresh | Refresh JWT |

### Family
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /family | Create family |
| GET | /family/:id | Get family info |
| POST | /family/:id/children | Add child device |
| DELETE | /family/:id/children/:childId | Remove child |
| PUT | /family/:id/rules | Update family rules |

### Reports
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | /report/daily/:childId | Daily usage report |
| GET | /report/weekly/:childId | Weekly summary |
| GET | /report/alerts/:childId | Recent alerts |

### Usage (from device)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /usage/sync | Sync app usage from device |
| PUT | /rules/apply | Apply rules to child device |

## 5. Database Schema

### users
| Column | Type | Description |
|--------|------|-------------|
| id | VARCHAR(36) | UUID |
| phone | VARCHAR(20) | Phone number (login) |
| password_hash | VARCHAR(255) | Bcrypt hash |
| created_at | DATETIME | |

### families
| Column | Type | Description |
|--------|------|-------------|
| id | VARCHAR(36) | UUID |
| owner_id | VARCHAR(36) | FK to users |
| name | VARCHAR(100) | Family name |
| created_at | DATETIME | |

### children
| Column | Type | Description |
|--------|------|-------------|
| id | VARCHAR(36) | UUID |
| family_id | VARCHAR(36) | FK to families |
| device_token | VARCHAR(255) | Push token |
| device_type | ENUM('ios','android','huawei','xiaomi') | |
| name | VARCHAR(100) | Child nickname |
| created_at | DATETIME | |

### app_usage
| Column | Type | Description |
|--------|------|-------------|
| id | VARCHAR(36) | UUID |
| child_id | VARCHAR(36) | FK to children |
| date | DATE | |
| app_bundle | VARCHAR(255) | App bundle ID |
| duration_seconds | INT | |
| category | VARCHAR(50) | |
| created_at | DATETIME | |

### rules
| Column | Type | Description |
|--------|------|-------------|
| id | VARCHAR(36) | UUID |
| family_id | VARCHAR(36) | FK to families |
| child_id | VARCHAR(36) | FK to children (nullable) |
| type | ENUM('app_blacklist','app_whitelist','time_window','pause') | |
| config | JSON | Rule configuration |
| enabled | BOOLEAN | |
| created_at | DATETIME | |

### alerts
| Column | Type | Description |
|--------|------|-------------|
| id | VARCHAR(36) | UUID |
| child_id | VARCHAR(36) | FK to children |
| type | ENUM('late_night','excessive_usage','frequent_install','unusual_category') | |
| message | TEXT | |
| acknowledged | BOOLEAN | |
| created_at | DATETIME | |

## 6. Project Structure

```
SafeKids/
├── backend/
│   ├── src/
│   │   ├── routes/       # Express routes
│   │   ├── services/     # Business logic
│   │   ├── models/       # TypeScript interfaces
│   │   ├── middleware/   # Auth, error handling
│   │   └── index.ts     # Entry point
│   ├── package.json
│   └── tsconfig.json
├── ios/                  # iOS app (future)
├── android/              # Android app (future)
└── SPEC.md
```
