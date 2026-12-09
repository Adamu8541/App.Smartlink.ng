# Smart Link NG — Android Application

Native Android application for **Smart Link NG** (operated by **Smart Link Computer Business**, CAC RC `9347502`), rewritten in **Kotlin** and **Jetpack Compose (Material 3)**.

## Features

- **Public Portal & Authentication**: Landing page with FAQs and WhatsApp/Legal links, Sign In, Registration with NDPA 2023 & Legal consent gates, and Password Reset.
- **Dashboard & Services Explorer**: Naira wallet card with visibility toggle, quick solutions dock, popular recharges, searchable 8-category catalog, and role-gated Admin filing queue.
- **Identity Verification Engine**: NIN (11-digit, phone lookup, demography, slip formats: Regular, CR80 Premium Card, Improved Green Guilloche), BVN & BVN Card/Slip, CAC Corporate lookup, TIN, Bank Account (NUBAN), Driver License, Passport, and Voter Card with scannable QR verification seals.
- **Bills & Utilities Engine**: Data bundles (MTN, Airtel, Glo, 9mobile with SME/Corporate/Gifting/Direct & validity filters), Electricity tokens across all 12 Nigerian DisCos (Prepaid/Postpaid + customer validation + STS tokens), Cable TV (DStv, GOtv, StarTimes, Showmax), Exam PINs (WAEC, NECO, JAMB, NABTEB), Broadband Internet, and Betting wallet top-ups.
- **Wallet Funding Portal**: Dedicated PalmPay Virtual NUBAN account with Copy & QR Modal, instant bank transfer top-up, and Debit Card payment flow.
- **Corporate & Manual Filings**: Dynamic forms for CAC Business Name (`₦28,000`), CAC LTD (`₦35,000`), NIN/BVN Modifications, IPE Clearance, Passport Booking, and ICT Portal Design, plus direct WhatsApp Desk launch for NGO, Annual Returns, and SCUML.
- **Ledger, Security & Legal Center**: Chronological wallet/slip/filing history with QR receipts, 4-digit Transaction PIN protection, Developer API Key management, Light/Dark theme switch, and 6 NDPA/CBN Legal Center documents.

## Build Requirements

- Android Studio / Gradle 9.3.1 (Kotlin DSL)
- AGP `9.1.1`, Kotlin `2.2.10`, Android `compileSdk = 36`, `minSdk = 26`
- Build Debug APK: `./gradlew :app:assembleDebug`
