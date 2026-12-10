package com.example.data

import com.example.model.BillCategoryType
import com.example.model.BillPlan
import com.example.model.BillProvider
import com.example.model.FieldType
import com.example.model.ServiceCategory
import com.example.model.ServiceField
import com.example.model.ServiceItem
import com.example.model.SlipFormatOption

object CatalogData {

    val ninSlipOptions = listOf(
        SlipFormatOption(
            id = "NIN_PREMIUM_WHITE",
            name = "Premium Card",
            badge = "CR80 Card",
            price = 200.0,
            dimensions = "CR80 Plastic Card Size",
            description = "High-fidelity wallet-sized CR80 plastic ID card layout with 2D QR code."
        ),
        SlipFormatOption(
            id = "NIN_REGULAR",
            name = "Regular Slip",
            badge = "Basic Slip",
            price = 180.0,
            dimensions = "Standard A4 / Letter",
            description = "Printable regular NIN verification slip with tracking ID and QR seal."
        )
    )

    val bvnSlipOptions = listOf(
        SlipFormatOption(
            id = "BVN_SLIP_1",
            name = "BVN Slip",
            badge = "Digital Slip",
            price = 200.0,
            dimensions = "Standard A4 / Letter",
            description = "Official BVN verification printout with scannable QR verification seal."
        ),
        SlipFormatOption(
            id = "BVN_CARD",
            name = "BVN Card",
            badge = "Plastic Card",
            price = 200.0,
            dimensions = "CR80 Plastic Card Size",
            description = "Verified BVN premium wallet identity card with banking security watermark."
        )
    )

    val smartLinkServices: List<ServiceItem> = listOf(
        // 1. NIN & IDENTITY
        ServiceItem(
            id = "id_nin_ver",
            name = "NIN Verification",
            category = ServiceCategory.IDENTITY,
            description = "Verify NIN profiles instantly using the candidate's 11-digit National Identification Number.",
            price = 500.0,
            actionLabel = "Verify NIN Profile",
            badge = "Instant"
        ),
        ServiceItem(
            id = "id_slip_gen",
            name = "NIN ID Card & Slip Generation",
            category = ServiceCategory.IDENTITY,
            description = "Generate and preview printable Regular and Premium CR80 Plastic NIN slips.",
            price = 200.0,
            actionLabel = "Generate NIN Slip",
            badge = "Printable"
        ),
        ServiceItem(
            id = "id_nin_phone",
            name = "NIN Search by Phone",
            category = ServiceCategory.IDENTITY,
            description = "Retrieve and verify NIN identity records using registered 11-digit Nigerian phone number.",
            priceLabel = "Coming Soon",
            actionLabel = "Coming Soon",
            badge = "Coming Soon",
            processingTime = "Coming Soon"
        ),
        ServiceItem(
            id = "id_nin_demography",
            name = "NIN Demographic Search",
            category = ServiceCategory.IDENTITY,
            description = "Lookup NIMC identity record using First Name, Surname, Gender, and Date of Birth.",
            priceLabel = "Coming Soon",
            actionLabel = "Coming Soon",
            badge = "Coming Soon",
            processingTime = "Coming Soon"
        ),
        ServiceItem(
            id = "id_nin_val",
            name = "NIN Validation",
            category = ServiceCategory.IDENTITY,
            description = "Verify legal validation status of a National Identification Number against federal registries.",
            price = 500.0,
            actionLabel = "Validate NIN"
        ),

        // 2. BVN & BANKING
        ServiceItem(
            id = "id_bvn_ver",
            name = "BVN Verification",
            category = ServiceCategory.BANKING,
            description = "Validate Central Bank of Nigeria Bank Verification Number records against CBN/NIBSS servers.",
            price = 500.0,
            actionLabel = "Verify BVN",
            badge = "Instant"
        ),
        ServiceItem(
            id = "id_premium_slip",
            name = "BVN Slip & Plastic ID Card",
            category = ServiceCategory.BANKING,
            description = "Generate and print verified BVN identity slips and CR80 plastic wallet cards.",
            price = 200.0,
            actionLabel = "Generate BVN Slip",
            badge = "Verified"
        ),
        ServiceItem(
            id = "id_bvn_retrieval",
            name = "BVN Phone Retrieval",
            category = ServiceCategory.BANKING,
            description = "Retrieve BVN details securely using registered phone number and biographical record match.",
            price = 500.0,
            actionLabel = "Retrieve BVN"
        ),

        // 3. VTU & UTILITIES
        ServiceItem(
            id = "vtu_data",
            name = "VTU Telecom Data Bundles",
            category = ServiceCategory.VTU,
            description = "Discounted MTN SME, Airtel Corporate, Glo Gifting, and 9mobile data bundles with instant delivery.",
            priceLabel = "From ₦150",
            actionLabel = "Buy Data Bundle",
            badge = "Hot"
        ),
        ServiceItem(
            id = "vtu_electricity",
            name = "Electricity Token (Prepaid/Postpaid)",
            category = ServiceCategory.VTU,
            description = "Instant STS meter tokens for all 12 Nigerian DisCos (IKEDC, EKEDC, AEDC, KEDCO, IBEDC & more).",
            priceLabel = "Pay bill",
            actionLabel = "Buy Power Token",
            badge = "24/7"
        ),
        ServiceItem(
            id = "vtu_cable",
            name = "Cable TV Subscription",
            category = ServiceCategory.VTU,
            description = "Instant decoder renewal for DStv, GOtv, StarTimes, and Showmax with smartcard verification.",
            priceLabel = "Select bouquet",
            actionLabel = "Renew Cable TV"
        ),

        // 4. EDUCATION SCRATCH CARDS
        ServiceItem(
            id = "edu_waec",
            name = "WAEC Result Checker e-Pin",
            category = ServiceCategory.EDUCATION,
            description = "Official WAEC result checker scratch card PIN & serial delivered instantly.",
            price = 3200.0,
            actionLabel = "Buy WAEC PIN",
            badge = "Direct"
        ),
        ServiceItem(
            id = "edu_neco",
            name = "NECO Result Token",
            category = ServiceCategory.EDUCATION,
            description = "Official National Examination Council (NECO) result checker token.",
            price = 1500.0,
            actionLabel = "Buy NECO Token",
            badge = "Instant"
        ),
        ServiceItem(
            id = "edu_jamb",
            name = "JAMB ePIN Processing",
            category = ServiceCategory.EDUCATION,
            description = "Official JAMB UTME / Direct Entry registration ePINs and profile verification.",
            price = 4500.0,
            actionLabel = "Buy JAMB ePIN"
        ),
        ServiceItem(
            id = "edu_nabteb",
            name = "NABTEB Scratch Card",
            category = ServiceCategory.EDUCATION,
            description = "Official NABTEB result checker scratch card PIN for instant result retrieval.",
            price = 1500.0,
            actionLabel = "Buy NABTEB PIN"
        ),

        // 5. CAC & CORPORATE
        ServiceItem(
            id = "id_cac_verification",
            name = "CAC Company Verification",
            category = ServiceCategory.CAC,
            description = "Official Corporate Affairs Commission lookup: RC/BN status, incorporation date, address & directors.",
            price = 500.0,
            actionLabel = "Verify CAC Status",
            badge = "Official"
        ),
        ServiceItem(
            id = "cac_biz_name",
            name = "CAC Business Name Registration",
            category = ServiceCategory.CAC,
            description = "Official Business Name registration with Certificate of Incorporation & Status Report.",
            price = 28000.0,
            actionLabel = "Start Business Filing",
            processingTime = "24 - 48 Hours",
            fields = listOf(
                ServiceField("proposedName1", "Proposed Business Name (Choice 1)", FieldType.TEXT, "First choice business name"),
                ServiceField("proposedName2", "Proposed Business Name (Choice 2)", FieldType.TEXT, "Alternative name"),
                ServiceField("natureOfBusiness", "Nature of Business", FieldType.TEXT, "e.g. ICT Services, Logistics"),
                ServiceField("objectives", "Objectives of Business", FieldType.TEXTAREA, "Describe principal business activities"),
                ServiceField("proprietorName", "Proprietor Full Legal Name", FieldType.TEXT, "Must match NIN"),
                ServiceField("proprietorNin", "Proprietor 11-Digit NIN", FieldType.NUMBER, "e.g. 12345678901"),
                ServiceField("proprietorPhone", "Proprietor Phone Number", FieldType.PHONE, "e.g. 08031234567")
            )
        ),
        ServiceItem(
            id = "cac_ltd_co",
            name = "CAC Limited Company (LTD)",
            category = ServiceCategory.CAC,
            description = "Full private limited company incorporation with MEMART and automatic FIRS TIN.",
            price = 35000.0,
            actionLabel = "Start LTD Filing",
            processingTime = "48 - 72 Hours",
            fields = listOf(
                ServiceField("proposedName1", "Proposed Company Name (Choice 1)", FieldType.TEXT, "First choice LTD name"),
                ServiceField("proposedName2", "Proposed Company Name (Choice 2)", FieldType.TEXT, "Alternative LTD name"),
                ServiceField("shareCapital", "Authorized Share Capital", FieldType.SELECT, options = listOf("1,000,000 Ordinary Shares", "2,000,000 Ordinary Shares", "5,000,000 Ordinary Shares")),
                ServiceField("natureOfBusiness", "Nature of Business", FieldType.TEXT, "Principal sector"),
                ServiceField("directorName", "First Director Full Name", FieldType.TEXT, "Director legal name"),
                ServiceField("directorNin", "First Director NIN", FieldType.NUMBER, "11-digit NIN"),
                ServiceField("directorPhone", "Director Phone", FieldType.PHONE, "e.g. 08031234567")
            )
        ),
        ServiceItem(
            id = "cac_ngo",
            name = "CAC NGO & Trustees Filing",
            category = ServiceCategory.CAC,
            description = "Incorporate Non-Governmental Organizations, Foundations, Charities, and Associations via our WhatsApp Desk.",
            priceLabel = "WhatsApp Desk",
            actionLabel = "Open WhatsApp Desk",
            isWhatsAppDesk = true
        ),
        ServiceItem(
            id = "cac_scuml",
            name = "SCUML Certificate Registration",
            category = ServiceCategory.CAC,
            description = "Official EFCC SCUML anti-money laundering certification for corporate accounts & NGOs.",
            priceLabel = "WhatsApp Desk",
            actionLabel = "Open WhatsApp Desk",
            isWhatsAppDesk = true
        ),

        // 6. ICT & PORTALS
        ServiceItem(
            id = "ict_website",
            name = "Website / App Creation",
            category = ServiceCategory.ICT,
            description = "Custom websites, Android/iOS mobile apps, and web portals for schools, businesses, personal brands, e-commerce stores & fintech.",
            price = null,
            priceLabel = "Free Consultation",
            actionLabel = "Request Build",
            badge = "Web • App • Portal",
            processingTime = "Consultation within 4h",
            fields = listOf(
                ServiceField(
                    name = "solutionFormat",
                    label = "Solution Type (Website / App / Portal)",
                    type = FieldType.SELECT,
                    options = listOf(
                        "Website",
                        "Mobile App (Android / iOS)",
                        "Web Portal & Dashboard",
                        "Website + Mobile App Bundle",
                        "E-Commerce Online Store"
                    )
                ),
                ServiceField(
                    name = "targetCategory",
                    label = "Who Is It For?",
                    type = FieldType.SELECT,
                    options = listOf(
                        "Business / Corporate",
                        "School / Academy",
                        "Personal / Portfolio",
                        "E-Commerce / Retail",
                        "Fintech / VTU Platform",
                        "NGO / Religious / Community",
                        "Hospital / Real Estate / Other"
                    )
                ),
                ServiceField(
                    name = "orgName",
                    label = "Business, School, or Personal Name",
                    type = FieldType.TEXT,
                    placeholder = "e.g. Apex Academy, BrightMart, or Amina Bello"
                ),
                ServiceField(
                    name = "projectType",
                    label = "Package / Primary Focus",
                    type = FieldType.SELECT,
                    options = listOf(
                        "Corporate Business Website",
                        "School Portal & Result Checker",
                        "Personal Portfolio / Blog",
                        "Android & iOS Mobile App",
                        "E-Commerce Online Store",
                        "Fintech / VTU Reseller Portal",
                        "Custom Enterprise System"
                    )
                ),
                ServiceField(
                    name = "scope",
                    label = "Required Features, Pages & Goals",
                    type = FieldType.TEXTAREA,
                    placeholder = "e.g. Online payments, student portal, booking, WhatsApp chat, admin dashboard..."
                ),
                ServiceField(
                    name = "contactPhone",
                    label = "WhatsApp / Phone Number",
                    type = FieldType.PHONE,
                    placeholder = "e.g. 08031234567"
                ),
                ServiceField(
                    name = "contactEmail",
                    label = "Contact Email",
                    type = FieldType.EMAIL,
                    placeholder = "e.g. manager@example.com"
                )
            )
        )
    )

    val billProviders: List<BillProvider> = listOf(
        // DATA
        BillProvider("mtn", "MTN", "MTN Nigeria", BillCategoryType.DATA),
        BillProvider("airtel", "AIRTEL", "Airtel Nigeria", BillCategoryType.DATA),
        BillProvider("glo", "GLO", "Glo Nigeria", BillCategoryType.DATA),
        BillProvider("9mobile", "9MOBILE", "9mobile Nigeria", BillCategoryType.DATA),

        // ELECTRICITY (12 DisCos)
        BillProvider("ikedc", "IKEDC", "Ikeja Electric (IKEDC)", BillCategoryType.ELECTRICITY, listOf("PREPAID", "POSTPAID")),
        BillProvider("ekedc", "EKEDC", "Eko Electricity (EKEDC)", BillCategoryType.ELECTRICITY, listOf("PREPAID", "POSTPAID")),
        BillProvider("aedc", "AEDC", "Abuja Electricity (AEDC)", BillCategoryType.ELECTRICITY, listOf("PREPAID", "POSTPAID")),
        BillProvider("ibedc", "IBEDC", "Ibadan Electricity (IBEDC)", BillCategoryType.ELECTRICITY, listOf("PREPAID", "POSTPAID")),
        BillProvider("kedco", "KEDCO", "Kano Electricity (KEDCO)", BillCategoryType.ELECTRICITY, listOf("PREPAID", "POSTPAID")),
        BillProvider("phed", "PHED", "Port Harcourt (PHED)", BillCategoryType.ELECTRICITY, listOf("PREPAID", "POSTPAID")),
        BillProvider("eedc", "EEDC", "Enugu Electricity (EEDC)", BillCategoryType.ELECTRICITY, listOf("PREPAID", "POSTPAID")),
        BillProvider("jedc", "JEDC", "Jos Electricity (JEDC)", BillCategoryType.ELECTRICITY, listOf("PREPAID", "POSTPAID")),
        BillProvider("kaedco", "KAEDCO", "Kaduna Electric (KAEDCO)", BillCategoryType.ELECTRICITY, listOf("PREPAID", "POSTPAID")),
        BillProvider("bedc", "BEDC", "Benin Electricity (BEDC)", BillCategoryType.ELECTRICITY, listOf("PREPAID", "POSTPAID")),
        BillProvider("yedc", "YEDC", "Yola Electricity (YEDC)", BillCategoryType.ELECTRICITY, listOf("PREPAID", "POSTPAID")),
        BillProvider("aple", "APLE", "Aba Power (APLE)", BillCategoryType.ELECTRICITY, listOf("PREPAID", "POSTPAID")),

        // CABLE TV
        BillProvider("dstv", "DSTV", "DStv Nigeria", BillCategoryType.CABLE_TV),
        BillProvider("gotv", "GOTV", "GOtv Nigeria", BillCategoryType.CABLE_TV),
        BillProvider("startimes", "STARTIMES", "StarTimes", BillCategoryType.CABLE_TV),
        BillProvider("showmax", "SHOWMAX", "Showmax", BillCategoryType.CABLE_TV),

        // EDUCATION
        BillProvider("waec", "WAEC", "WAEC Result PIN", BillCategoryType.EDUCATION),
        BillProvider("neco", "NECO", "NECO Result Token", BillCategoryType.EDUCATION),
        BillProvider("jamb", "JAMB", "JAMB ePIN", BillCategoryType.EDUCATION),
        BillProvider("nabteb", "NABTEB", "NABTEB Scratch Card", BillCategoryType.EDUCATION)
    )

    val billPlans: List<BillPlan> = listOf(
        // MTN Data
        BillPlan("mtn_500_sme", "MTN", "MTN 500MB SME", "SME", "30 Days", 160.0, BillCategoryType.DATA),
        BillPlan("mtn_1gb_sme", "MTN", "MTN 1GB SME", "SME", "30 Days", 300.0, BillCategoryType.DATA),
        BillPlan("mtn_2gb_sme", "MTN", "MTN 2GB SME", "SME", "30 Days", 600.0, BillCategoryType.DATA),
        BillPlan("mtn_3gb_cg", "MTN", "MTN 3GB Corporate", "CORPORATE", "30 Days", 900.0, BillCategoryType.DATA),
        BillPlan("mtn_5gb_sme", "MTN", "MTN 5GB SME", "SME", "30 Days", 1500.0, BillCategoryType.DATA),
        BillPlan("mtn_10gb_cg", "MTN", "MTN 10GB Corporate", "CORPORATE", "30 Days", 2950.0, BillCategoryType.DATA),
        BillPlan("mtn_1_5gb_wk", "MTN", "MTN 1.5GB Weekly", "DIRECT", "7 Days", 480.0, BillCategoryType.DATA),
        BillPlan("mtn_1gb_day", "MTN", "MTN 1GB Daily", "DIRECT", "1 Day", 350.0, BillCategoryType.DATA),

        // Airtel Data
        BillPlan("air_500_cg", "AIRTEL", "Airtel 500MB Corporate", "CORPORATE", "30 Days", 155.0, BillCategoryType.DATA),
        BillPlan("air_1gb_cg", "AIRTEL", "Airtel 1GB Corporate", "CORPORATE", "30 Days", 295.0, BillCategoryType.DATA),
        BillPlan("air_2gb_cg", "AIRTEL", "Airtel 2GB Corporate", "CORPORATE", "30 Days", 590.0, BillCategoryType.DATA),
        BillPlan("air_5gb_cg", "AIRTEL", "Airtel 5GB Corporate", "CORPORATE", "30 Days", 1475.0, BillCategoryType.DATA),
        BillPlan("air_10gb_cg", "AIRTEL", "Airtel 10GB Corporate", "CORPORATE", "30 Days", 2900.0, BillCategoryType.DATA),

        // Glo Data
        BillPlan("glo_1gb_cg", "GLO", "Glo 1GB Corporate", "CORPORATE", "30 Days", 280.0, BillCategoryType.DATA),
        BillPlan("glo_2gb_cg", "GLO", "Glo 2GB Corporate", "CORPORATE", "30 Days", 560.0, BillCategoryType.DATA),
        BillPlan("glo_5gb_gft", "GLO", "Glo 5GB Gifting", "GIFTING", "30 Days", 1400.0, BillCategoryType.DATA),
        BillPlan("glo_10gb_cg", "GLO", "Glo 10GB Corporate", "CORPORATE", "30 Days", 2800.0, BillCategoryType.DATA),

        // 9mobile Data
        BillPlan("9m_1gb_cg", "9MOBILE", "9mobile 1GB Corporate", "CORPORATE", "30 Days", 220.0, BillCategoryType.DATA),
        BillPlan("9m_2gb_cg", "9MOBILE", "9mobile 2GB Corporate", "CORPORATE", "30 Days", 440.0, BillCategoryType.DATA),
        BillPlan("9m_5gb_cg", "9MOBILE", "9mobile 5GB Corporate", "CORPORATE", "30 Days", 1100.0, BillCategoryType.DATA),

        // Cable TV
        BillPlan("dstv_padi", "DSTV", "DStv Padi", "BOUQUET", "30 Days", 3600.0, BillCategoryType.CABLE_TV),
        BillPlan("dstv_yanga", "DSTV", "DStv Yanga", "BOUQUET", "30 Days", 5100.0, BillCategoryType.CABLE_TV),
        BillPlan("dstv_confam", "DSTV", "DStv Confam", "BOUQUET", "30 Days", 9300.0, BillCategoryType.CABLE_TV),
        BillPlan("dstv_compact", "DSTV", "DStv Compact", "BOUQUET", "30 Days", 15700.0, BillCategoryType.CABLE_TV),
        BillPlan("gotv_smallie", "GOTV", "GOtv Smallie", "BOUQUET", "30 Days", 1575.0, BillCategoryType.CABLE_TV),
        BillPlan("gotv_jinja", "GOTV", "GOtv Jinja", "BOUQUET", "30 Days", 3300.0, BillCategoryType.CABLE_TV),
        BillPlan("gotv_jolli", "GOTV", "GOtv Jolli", "BOUQUET", "30 Days", 4850.0, BillCategoryType.CABLE_TV),
        BillPlan("gotv_max", "GOTV", "GOtv Max", "BOUQUET", "30 Days", 7200.0, BillCategoryType.CABLE_TV),
        BillPlan("star_nova", "STARTIMES", "StarTimes Nova", "BOUQUET", "30 Days", 1900.0, BillCategoryType.CABLE_TV),
        BillPlan("star_basic", "STARTIMES", "StarTimes Basic", "BOUQUET", "30 Days", 3300.0, BillCategoryType.CABLE_TV),
        BillPlan("star_smart", "STARTIMES", "StarTimes Smart", "BOUQUET", "30 Days", 4200.0, BillCategoryType.CABLE_TV),
        BillPlan("show_mobile", "SHOWMAX", "Showmax Mobile", "STREAM", "30 Days", 1600.0, BillCategoryType.CABLE_TV),
        BillPlan("show_ent", "SHOWMAX", "Showmax Entertainment", "STREAM", "30 Days", 3500.0, BillCategoryType.CABLE_TV),

        // Education
        BillPlan("waec_pin", "WAEC", "WAEC Result Checker e-PIN", "DIRECT", "Instant PIN", 3200.0, BillCategoryType.EDUCATION),
        BillPlan("neco_pin", "NECO", "NECO Result Token", "DIRECT", "Instant Token", 1500.0, BillCategoryType.EDUCATION),
        BillPlan("jamb_utme", "JAMB", "JAMB UTME / DE ePIN", "DIRECT", "Instant ePIN", 4500.0, BillCategoryType.EDUCATION),
        BillPlan("nabteb_pin", "NABTEB", "NABTEB Result Scratch Card", "DIRECT", "Instant PIN", 1500.0, BillCategoryType.EDUCATION)
    )
}
