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
                        "Verification Inputs: 11-digit NIN, BVN, RC/BN corporate numbers, or TIN identifiers submitted strictly with data owner consent for real-time verification."
                    )
                ),
                LegalSection(
                    title = "3. Security & Data Retention",
                    paragraphs = listOf(
                        "All wallet ledger records and verification receipts carry tamper-evident SmartLink reference hashes and scannable verification QR codes.",
                        "You may request account review or deletion at Smartlinkcomputerbusiness@gmail.com."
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
                    title = "2. Authorized Verification Usage",
                    paragraphs = listOf(
                        "Users must obtain explicit, verifiable consent from an identity holder before performing NIN, BVN, or demographic queries.",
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
            title = "Refund & Reversal Policy",
            shortTitle = "Refund Policy",
            category = "PAYMENTS_WALLET",
            summary = "Covers instant automatic reversals for failed VTU/bill transactions and non-refundable completed identity lookups.",
            version = "2.1.0 (Active)",
            lastUpdated = "October 05, 2026",
            highlights = listOf(
                "Automatic wallet refund when a bill or VTU provider fails to deliver",
                "Completed registry lookups and issued exam PINs cannot be reversed",
                "24-hour resolution desk via WhatsApp or email"
            ),
            sections = listOf(
                LegalSection(
                    title = "1. Failed Transactions",
                    paragraphs = listOf(
                        "If a VTU data bundle, electricity token, or cable subscription fails after debit, the exact amount is reversed back into your SmartLink wallet.",
                        "Successfully queried NIMC/NIBSS/CAC records or generated scratch card ePINs are final."
                    )
                )
            )
        ),
        LegalDocument(
            id = "kyc-notice",
            title = "KYC & Identity Verification Consent Notice",
            shortTitle = "KYC Consent Notice",
            category = "DATA_VERIFICATION",
            summary = "Mandatory NDPA 2023 consent disclosure for NIN, vNIN, BVN, phone lookup, and slip generation services.",
            version = "2.3.0 (Active)",
            lastUpdated = "October 12, 2026",
            highlights = listOf(
                "Explicit subject consent required per lookup",
                "Masked ID storage and QR authenticity verification",
                "Compliant with NIMC & CBN data protection standards"
            ),
            sections = listOf(
                LegalSection(
                    title = "1. Lawful Basis for Processing",
                    paragraphs = listOf(
                        "Every NIN or BVN verification initiated on SmartLink NG requires confirmation that the identity owner authorized the check for legitimate KYC, employment, banking, or personal retrieval purposes."
                    )
                )
            )
        ),
        LegalDocument(
            id = "security",
            title = "Platform Security & Anti-Fraud Policy",
            shortTitle = "Security Policy",
            category = "SECURITY_USE",
            summary = "Details transaction PIN security, developer API key management, QR receipt verification, and acceptable use enforcement.",
            version = "2.0.0 (Active)",
            lastUpdated = "October 01, 2026",
            highlights = listOf(
                "4-digit Transaction PIN & Developer Bearer Key controls",
                "Cryptographically signed verification QR seals",
                "Zero tolerance for unauthorized scraping or abuse"
            ),
            sections = listOf(
                LegalSection(
                    title = "1. Account & API Security",
                    paragraphs = listOf(
                        "Users are responsible for safeguarding their account passwords, 4-digit transaction PINs, and generated Developer API keys.",
                        "Report suspicious activity immediately to Smartlinkcomputerbusiness@gmail.com or +234 808 549 0982."
                    )
                )
            )
        )
    )
}
