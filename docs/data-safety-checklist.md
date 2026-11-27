# Google Play Data Safety Form Answers — PlaceVerify

This document provides exact, verified answers for the Google Play Console **Data Safety** questionnaire.

---

## 1. Data Collection & Sharing Overview

- **Does your app collect or share any of the required user data types?**  
  👉 **Yes**
- **Is all of the user data collected by your app encrypted in transit?**  
  👉 **Yes** (All communication uses TLS 1.3 / HTTPS)
- **Do you provide a way for users to request that their data be deleted?**  
  👉 **Yes** (Directly via profile settings or student support email)

---

## 2. Data Types Breakdown

### A. Personal Info
| Data Type | Collected? | Shared? | Purpose | Optional / Required |
|---|---|---|---|---|
| **Email Address** | Yes | No | Account management, Firebase Auth | Required |
| **Name** | No | No | N/A | N/A |
| **User IDs (Firebase UID)** | Yes | No | App functionality, user authentication | Required |

### B. Educational Information
| Data Type | Collected? | Shared? | Purpose | Optional / Required |
|---|---|---|---|---|
| **Academic Profile (Branch, Batch, CGPA)** | Yes | No | App personalization ("You are eligible" filter) | Optional |

### C. App Activity
| Data Type | Collected? | Shared? | Purpose | Optional / Required |
|---|---|---|---|---|
| **User Submissions (Placement Notices)** | Yes | Yes (Anonymized to LLM API for verification) | App functionality (Scam & credibility scoring) | Optional |
| **In-app Actions (Confirm/Report Votes, Bookmarks)** | Yes | No | Community verification signals | Optional |

### D. Device or Other IDs
| Data Type | Collected? | Shared? | Purpose | Optional / Required |
|---|---|---|---|---|
| **FCM Device Registration Token** | Yes | Yes (Firebase Cloud Messaging) | Push notifications (Deadline reminders & verified alerts) | Optional |

### E. Photos and Videos
| Data Type | Collected? | Shared? | Purpose | Optional / Required |
|---|---|---|---|---|
| **Screenshots (OCR)** | **No** (Processed on-device via ML Kit, raw image never uploaded) | No | On-device text recognition | Optional |

---

## 3. Ephemeral Processing
- **Is image data processed ephemerally on-device?**  
  👉 **Yes.** ML Kit Text Recognition processes screenshot bitmaps completely in-memory on the Android device; no image files or candidate chat screenshots are stored or transmitted.

---

## 4. Third-Party SDK Disclosures
1. **Firebase Authentication (Google LLC):** Collects email and authentication identifiers for token validation.
2. **Firebase Cloud Messaging (Google LLC):** Collects device registration tokens to route push notifications.
3. **ML Kit (Google LLC):** On-device inference, no data transmitted off device.
4. **Backend LLM Provider (Anthropic / Google Gemini):** Receives PII-scrubbed job notification text for extraction. No candidate personal identifiers are shared.

