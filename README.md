# MedBid — Pakistan Medicine Marketplace ("inDrive for Medicines")

MedBid is an Android marketplace (Kotlin + Jetpack Compose + Material 3 + Firebase) connecting patients in Pakistan with KYC-verified pharmacies that compete on price, unit availability, delivery fee, and ETA.

## Architecture & Roles

- **Customer**: Upload prescriptions (Camera / Photo / PDF) or enter medicines with dosage/unit -> receive competing private quotes -> sort & inspect itemized bids -> accept one quote (atomic order creation) -> track delivery live on map or view store pickup directions -> rate pharmacy & report disputes.
- **Pharmacy**: Multi-section KYC registration (Store Info, CNIC, Drug Sale License, Qualified Person, Province-specific documents) -> 30-day free trial followed by Rs. 500/mo Basic Marketplace Access -> view city-matched requests -> quote by selling units (`tablet`, `strip`, `box`, `bottle`, `sachet`, `tube`, `piece`, `pack`, `other`) + partial availability -> confirm/prepare orders & assign riders.
- **Rider**: Claim invited profile by email -> Online/Offline GPS toggle -> Google Maps turn-by-turn navigation -> broadcast live GPS coordinates -> mark delivered with proof note.
- **Admin**: Bootstrapped admin (`ats7531331@gmail.com`) -> KYC verification queue with Approve / Reject / Request Correction / Suspend + immutable audit logs -> subscription & visibility management -> Cities & Medicines master CRUD -> dispute resolution -> one-click Pakistan seed data -> role preview switcher.

## Firebase Setup

- **Database**: Named Firestore Enterprise database configured in `app/src/main/res/values/firebase_applet_config.xml` (`ai-studio-android-medbid-2cbeb465-4375-4f86-ace4-97bf9e616f8b`).
- **Security Rules**: `firestore.rules` and `storage.rules` enforce zero-trust role boundaries, private competitor quotes, private prescriptions/KYC documents, verified-only quoting, and immutable admin audit logs.
- **Local Rules Testing**:
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```

## Companion Cloud Functions & Admin Web Dashboard

- `/functions`: Firebase Cloud Functions (TypeScript) for server-side request matching, review/order rating aggregation, scheduled quote/subscription expiry, and admin KYC callable.
  ```bash
  cd functions && npm install && npm run build && npm run deploy
  ```
- `/admin-web`: Next.js + Tailwind Admin Web Portal for desktop KYC review and audit logs.
  ```bash
  cd admin-web && npm install && npm run dev
  ```

## Test Accounts & Development Seed Data

1. Sign in with **Google Sign-In** (`ats7531331@gmail.com` is bootstrapped with Admin privileges).
2. In the **Admin** dashboard -> **Overview** -> tap **Seed Pakistan Marketplace Data** to populate 6 Pakistani cities (Lahore, Karachi, Islamabad, Rawalpindi, Faisalabad, Multan), 10 common medicines, global platform settings, and 2 `[SEED]` sample Lahore pharmacies.
3. Use **Preview Role Modes** in Admin Overview to inspect Customer, Pharmacy, and Rider workflows, or sign in with separate Google accounts to test each role independently.
