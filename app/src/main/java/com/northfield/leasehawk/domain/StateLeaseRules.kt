package com.northfield.leasehawk.domain

object StateLeaseRules {
    private val autoRenewalStates = setOf("CA", "DE", "FL", "IL", "MI", "MN", "NJ", "NY", "TX", "WI")

    private fun r(
        code: String,
        name: String,
        cap: Double?,
        ret: Int,
        notice: Int,
        summary: String,
    ) = StateLeaseRule(
        stateCode = code,
        stateName = name,
        maxDepositMonths = cap,
        depositReturnDays = ret,
        defaultNoticeDays = notice,
        autoRenewalDisclosureRequired = code in autoRenewalStates,
        statuteSummary = summary,
    )

    val allRules: List<StateLeaseRule> = listOf(
        r("AL", "Alabama", 1.0, 60, 30, "Ala. Code 35-9A-201 caps deposits at 1 month rent."),
        r("AK", "Alaska", 2.0, 14, 30, "Alaska Stat. 34.03.070 caps deposits at 2 months rent."),
        r("AZ", "Arizona", 1.5, 14, 30, "A.R.S. 33-1321 caps security deposits at 1.5 months rent."),
        r("AR", "Arkansas", 2.0, 60, 30, "Ark. Code 18-16-304 caps deposits at 2 months for 6+ units."),
        r("CA", "California", 1.0, 21, 30, "Cal. Civ. Code 1950.5 (AB 12) caps deposits at 1 month rent."),
        r("CO", "Colorado", 2.0, 30, 21, "Colo. Rev. Stat. 38-12-102.5 caps deposits at 2 months rent."),
        r("CT", "Connecticut", 2.0, 21, 30, "Conn. Gen. Stat. 47a-21 caps deposits at 2 months (1 if 62+)."),
        r("DE", "Delaware", 1.0, 20, 60, "25 Del. C. 5514 caps deposits at 1 month for 1+ year leases."),
        r("DC", "District of Columbia", 1.0, 45, 30, "D.C. Code 42-3502.17 caps deposits at 1 month rent."),
        r("FL", "Florida", null, 15, 30, "Fla. Stat. 83.49 has no deposit cap; 15-30d return rules."),
        r("GA", "Georgia", null, 30, 30, "O.C.G.A. 44-7-30 requires escrow/bond and 30-day return."),
        r("HI", "Hawaii", 1.0, 14, 45, "Haw. Rev. Stat. 521-44 caps security deposits at 1 month."),
        r("ID", "Idaho", null, 21, 30, "Idaho Code 6-321 has no statutory cap; 21-day return."),
        r("IL", "Illinois", null, 30, 30, "765 ILCS 710 applies to 5+ units; Chicago RLTO adds interest."),
        r("IN", "Indiana", null, 45, 30, "Ind. Code 32-31-3 requires itemized list within 45 days."),
        r("IA", "Iowa", 2.0, 30, 30, "Iowa Code 562A.12 caps security deposits at 2 months rent."),
        r("KS", "Kansas", 1.0, 30, 30, "Kan. Stat. 58-2550 caps unfurnished deposits at 1 month."),
        r("KY", "Kentucky", null, 30, 30, "KRS 383.580 requires separate escrow and move-in checklist."),
        r("LA", "Louisiana", null, 30, 30, "La. R.S. 9:3251 requires deposit return within 30 days."),
        r("ME", "Maine", 2.0, 30, 30, "14 M.R.S. 6032 caps security deposits at 2 months rent."),
        r("MD", "Maryland", 1.0, 45, 30, "Md. Real Prop. 8-203 generally caps deposits at 1 month."),
        r("MA", "Massachusetts", 1.0, 30, 30, "M.G.L. c. 186 15B caps deposits at 1 month in escrow."),
        r("MI", "Michigan", 1.5, 30, 30, "MCL 554.602 caps deposits at 1.5 months; checklist required."),
        r("MN", "Minnesota", null, 21, 30, "Minn. Stat. 504B.178 mandates 21-day return and notices."),
        r("MS", "Mississippi", null, 45, 30, "Miss. Code 89-8-21 requires itemized return in 45 days."),
        r("MO", "Missouri", 2.0, 30, 30, "Mo. Rev. Stat. 535.300 caps deposits at 2 months rent."),
        r("MT", "Montana", null, 30, 30, "Mont. Code 70-25-202 requires 10-30 day deposit return."),
        r("NE", "Nebraska", 1.0, 14, 30, "Neb. Rev. Stat. 76-1416 caps deposits at 1 month rent."),
        r("NV", "Nevada", 3.0, 30, 30, "NRS 118A.242 caps security deposits at 3 months rent."),
        r("NH", "New Hampshire", 1.0, 30, 30, "RSA 540-A:6 caps deposits at 1 month rent or $100."),
        r("NJ", "New Jersey", 1.5, 30, 30, "N.J.S.A. 46:8-21.2 caps security deposits at 1.5 months."),
        r("NM", "New Mexico", 1.0, 30, 30, "N.M. Stat. 47-8-18 caps deposits at 1 month (<1 yr term)."),
        r("NY", "New York", 1.0, 14, 30, "N.Y. GOL 7-108 caps deposits at 1 month; 14-day return."),
        r("NC", "North Carolina", 2.0, 30, 30, "N.C.G.S. 42-51 caps deposits at 2 months for long terms."),
        r("ND", "North Dakota", 1.0, 30, 30, "N.D.C.C. 47-16-07.1 caps deposits at 1 month (2x w/ pet)."),
        r("OH", "Ohio", null, 30, 30, "Ohio Rev. Code 5321.16 requires 30-day return + 5% interest."),
        r("OK", "Oklahoma", null, 45, 30, "41 O.S. 115 requires escrow account and 45-day return."),
        r("OR", "Oregon", null, 31, 30, "ORS 90.300 requires 31-day accounting; local fee caps."),
        r("PA", "Pennsylvania", 2.0, 30, 30, "68 P.S. 250.511a caps deposits at 2 mo Yr 1, 1 mo Yr 2+."),
        r("RI", "Rhode Island", 1.0, 20, 30, "R.I. Gen. Laws 34-18-19 caps deposits at 1 month rent."),
        r("SC", "South Carolina", null, 30, 30, "S.C. Code 27-40-410 requires 30-day itemized accounting."),
        r("SD", "South Dakota", 1.0, 14, 30, "S.D.C.L. 43-32-6.1 caps security deposits at 1 month."),
        r("TN", "Tennessee", null, 30, 30, "Tenn. Code 66-28-301 requires separate deposit account."),
        r("TX", "Texas", null, 30, 30, "Tex. Prop. Code 92.103 mandates 30-day deposit return."),
        r("UT", "Utah", null, 30, 15, "Utah Code 57-17-3 requires 30-day return & fee notice."),
        r("VT", "Vermont", null, 14, 30, "9 V.S.A. 4461 requires 14-day return (Burlington 1x cap)."),
        r("VA", "Virginia", 2.0, 45, 30, "Va. Code 55.1-1226 caps security deposits at 2 months."),
        r("WA", "Washington", null, 30, 20, "RCW 59.18.260 requires move-in checklist before deposit."),
        r("WV", "West Virginia", null, 60, 30, "W. Va. Code 37-6A-2 requires itemized return in 60 days."),
        r("WI", "Wisconsin", null, 21, 28, "Wis. Stat. 704.15 mandates auto-renewal reminder notice."),
        r("WY", "Wyoming", null, 30, 30, "Wyo. Stat. 1-21-1208 requires 30-day deposit return."),
    )

    private val byCode: Map<String, StateLeaseRule> = allRules.associateBy { it.stateCode }

    fun findByCode(code: String): StateLeaseRule = byCode[code.uppercase()] ?: byCode.getValue("CA")
}
