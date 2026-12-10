package com.example.data

import com.example.model.LegalDocument
import com.example.model.LegalSection

object LegalCatalog {
    val categories = listOf(
        "ALL" to "All Documents",
        "LEGAL" to "Legal & General",
        "PAYMENTS_WALLET" to "Payments & Wallet",
        "DATA_VERIFICATION" to "Data & Verification",
        "SECURITY_USE" to "Security & Compliance"
    )

    val documents: List<LegalDocument> = listOf(
        LegalDocument(
            id = "privacy-policy",
            title = "SmartLink Nigeria Privacy Policy",
            shortTitle = "Privacy Policy",
            category = "LEGAL",
            summary = "Explains how Smart Link Computer Business (SmartLink NG, CAC RC 9347502) collects, encrypts, and safeguards personal, financial, and identity data under NDPA 2023.",
            version = "2.4.0 (Active)",
            lastUpdated = "October 13, 2026",
            highlights = listOf(
                "Strict compliance with Nigeria Data Protection Act (NDPA 2023)",
                "End-to-end encryption for NIN, BVN, phone, and financial records",
                "Zero unauthorized third-party sharing or monetization",
                "Full data subject rights: access, rectification, and erasure"
            ),
            sections = listOf(
                LegalSection(
                    title = "1. Introduction & Corporate Identity",
                    paragraphs = listOf(
                        "Smart Link Computer Business ('SmartLink NG', CAC Registration Number: RC 9347502) is a registered Nigerian enterprise committed to safeguarding personal data and informational security.",
                        "SmartLink NG operates digital verification, corporate CAC filing support, and utility payment services in adherence to the Nigeria Data Protection Act 2023 (NDPA), NDPR, and Central Bank of Nigeria guidelines."
                    ),
                    callout = "SmartLink NG never sells personal identity lookups or financial records to third-party advertisers."
                ),
                LegalSection(
                    title = "2. Information Collected & Purpose",
                    paragraphs = listOf(
                        "Account Information: Full name, email address, Nigerian phone number, and encrypted transaction PIN hashes.",
                        "Verification Inputs: 11-digit NIN, BVN, or RC/BN corporate numbers submitted strictly with data owner consent for real-time verification."
                    )
                ),
                LegalSection(
                    title = "3. Security & Data Retention",
                    paragraphs = listOf(
                        "All wallet ledger records and verification receipts carry tamper-evident SmartLink reference hashes and scannable verification QR codes.",
                        "You may request account review or deletion at support@smartlinkng.com.ng."
                    )
                )
            )
        ),
        LegalDocument(
            id = "terms-of-service",
            title = "Terms & Conditions of Service",
            shortTitle = "Terms of Service",
            category = "LEGAL",
            summary = "Governs user accounts, authorized use of NIN/BVN verification tools, CAC registration assistance, and bill payment transactions.",
            version = "2.5.0 (Active)",
            lastUpdated = "October 13, 2026",
            highlights = listOf(
                "User authorization required before every identity query",
                "Instant wallet-backed fulfillment with deterministic receipts",
                "Clear dispute resolution and support SLA"
            ),
            sections = listOf(
                LegalSection(
                    title = "1. Acceptance of Terms",
                    paragraphs = listOf(
                        "By creating an account or transacting on SmartLink NG, you agree to comply with Nigerian laws, NDPA consent requirements, and anti-fraud controls.",
                        "SmartLink NG serves as a private digital technology facilitator and is not a government agency."
                    )
                ),
                LegalSection(
                    title = "2. Authorized Verification Usage & Lookup Fees",
                    paragraphs = listOf(
                        "Users must obtain explicit, verifiable consent from an identity holder before performing NIN, BVN, or demographic queries.",
                        "If an invalid or incorrect NIN or BVN is submitted and returns 'No Record Found' or 'Invalid ID', a ₦50 registry query fee is deducted from your wallet instead of the full slip or card price.",
                        "Misuse of identity slips or falsification of printed records is strictly prohibited."
                    )
                )
            )
        ),
        LegalDocument(
            id = "wallet-terms",
            title = "Digital Wallet & Virtual Account Terms",
            shortTitle = "Wallet Terms",
            category = "PAYMENTS_WALLET",
            summary = "Rules governing stored-value Naira wallets, dedicated virtual bank accounts, card top-ups, and automated ledger reconciliation.",
            version = "2.2.0 (Active)",
            lastUpdated = "October 10, 2026",
            highlights = listOf(
                "Dedicated NUBAN virtual accounts for instant bank transfers",
                "Atomic balance checks before any service debit",
                "4-digit Transaction PIN protection option"
            ),
            sections = listOf(
                LegalSection(
                    title = "1. Wallet Funding & Settlement",
                    paragraphs = listOf(
                        "Funds transferred to your dedicated virtual account are credited automatically in Nigerian Naira (NGN).",
                        "Wallet balances are held strictly for purchasing verified digital services, utility tokens, exam PINs, and corporate filings on SmartLink NG."
                    )
                )
            )
        ),
        LegalDocument(
            id = "refund-policy",
            title = "Refund, Invalid ID Fee & Failover Policy",
            shortTitle = "Refund & Lookup Policy",
            category = "PAYMENTS_WALLET",
            summary = "Covers automatic reversals for failed VTU/bill transactions, ₦50 deduction for invalid/not-found NIN or BVN queries, and provider outage failover.",
            version = "2.3.0 (Active)",
            lastUpdated = "December 09, 2026",
            highlights = listOf(
                "Invalid or wrong NIN/BVN ('No Record Found') deducts ₦50 instead of full slip/card price",
                "Automatic backup failover runs ONLY on service downtime, never on invalid IDs",
                "Zero deduction if identity verification service is unreachable",
                "Automatic wallet refund when a VTU or utility bill provider fails"
            ),
            sections = listOf(
                LegalSection(
                    title = "1. Invalid or Non-Existent NIN / BVN Queries (₦50 Fee)",
                    paragraphs = listOf(
                        "When you submit an invalid or wrong 11-digit NIN or BVN and the registry returns 'Record Not Found' or 'Invalid ID', the system immediately halts without retrying backup channels.",
                        "In such cases, you are charged a ₦50 verification attempt fee rather than the full slip or card generation price (e.g., ₦180 / ₦200)."
                    ),
                    callout = "Invalid NIN or BVN lookup ('No Record Found') deducts ₦50 only — never the full slip or card fee."
                ),
                LegalSection(
                    title = "2. Service Failover & Failed Transactions",
                    paragraphs = listOf(
                        "If the primary verification channel is unreachable or experiencing downtime, SmartLink NG automatically routes through a backup channel so your verification succeeds without failing.",
                        "If the verification service is completely unreachable, no wallet deduction is made. Successfully queried records, generated slips/cards, and VTU data/bills follow standard instant settlement rules."
                    )
                )
            )
        ),
        LegalDocument(
            id = "kyc-notice",
            title = "KYC & Identity Verification Consent Notice",
            shortTitle = "KYC Consent Notice",
            category = "DATA_VERIFICATION",
            summary = "Mandatory NDPA 2023 consent disclosure, ₦50 invalid-lookup charge notice, and compliance rules for NIN and BVN slip/card generation.",
            version = "2.4.0 (Active)",
            lastUpdated = "December 09, 2026",
            highlights = listOf(
                "Explicit subject consent required per lookup under NDPA 2023",
                "₦50 charge applies if entered NIN/BVN returns 'No Record Found'",
                "Masked ID storage and QR authenticity verification",
                "Compliant with NIMC & CBN data protection standards"
            ),
            sections = listOf(
                LegalSection(
                    title = "1. Lawful Basis & Fee Transparency",
                    paragraphs = listOf(
                        "Every NIN or BVN verification initiated on SmartLink NG requires confirmation that the identity owner authorized the check for legitimate KYC, employment, banking, or personal retrieval purposes.",
                        "Verify digits carefully before submitting: if the submitted NIN or BVN is invalid or returns no record, a ₦50 lookup fee is deducted rather than the full slip/card price, and no secondary provider retry is performed."
                    )
                )
            )
        ),
        LegalDocument(
            id = "security",
            title = "Platform Security & Anti-Fraud Policy",
            shortTitle = "Security Policy",
            category = "SECURITY_USE",
            summary = "Details transaction PIN security, OTP-verified credential updates, session timeout protection, QR receipt verification, and acceptable use enforcement.",
            version = "2.1.0 (Active)",
            lastUpdated = "December 10, 2026",
            highlights = listOf(
                "4-digit Transaction PIN & Email OTP verification controls",
                "Automatic inactivity & background session timeout",
                "Cryptographically signed verification QR seals",
                "Zero tolerance for unauthorized scraping or abuse"
            ),
            sections = listOf(
                LegalSection(
                    title = "1. Account & Session Security",
                    paragraphs = listOf(
                        "Users are responsible for safeguarding their account passwords, 4-digit transaction PINs, and email verification OTP codes.",
                        "Report suspicious activity immediately to support@smartlinkng.com.ng or +234 808 549 0982."
                    )
                )
            )
        )
    )
}
