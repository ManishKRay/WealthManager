package com.example.domain

import com.example.data.local.DaArrearEntity
import com.example.data.local.InvestmentEntity
import com.example.data.local.SalaryEntryEntity
import com.example.data.local.TransactionEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

data class BankPreset(
    val code: String,
    val name: String,
    val shortLabel: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val defaultSlabsSpec: String
)

data class CurrencyOption(
    val code: String,
    val symbol: String,
    val name: String
) {
    val displayLabel: String get() = "$code - $name"
}

data class InterestSlab(
    val maxAmount: Double?, // null means infinity (Above previous threshold)
    val ratePercent: Double
)

data class ProgressiveInterestResult(
    val annualInterest: Double,
    val monthlyInterest: Double,
    val dailyAccrual: Double,
    val effectiveRatePercent: Double,
    val slabBreakdown: List<Triple<String, Double, Double>>, // (label, slabBalance, slabAnnualInterest)
    val isLowYieldIdleAlert: Boolean
)

data class SalaryComputation(
    val basicPay: Double,
    val daAmount: Double,
    val hraAmount: Double,
    val taAmount: Double,
    val medicalAllowance: Double,
    val grossPay: Double,
    val employeeNps: Double,
    val tdsAmount: Double,
    val profTaxAmount: Double,
    val gisInsAmount: Double,
    val otherDeductions: Double,
    val employerNps: Double,
    val totalNpsDeposit: Double,
    val totalDeductions: Double,
    val netInHand: Double,
    val totalCtc: Double
)

data class DaArrearComputation(
    val daDiffPercent: Double,
    val monthlyDiff: Double,
    val grossArrear: Double,
    val employeeNps: Double,
    val netCashInHand: Double,
    val employerNps: Double
)

object IndianBanks {
    val presets: List<BankPreset> = listOf(
        // Major Indian Banks
        BankPreset("SBI", "State Bank of India", "SBI", 0xFF1A4F9C, 0xFF00B5EF, "10000000:2.70;MAX:3.00"),
        BankPreset("HDFC", "HDFC Bank", "HDFC", 0xFF004C8F, 0xFFED232A, "5000000:3.00;MAX:3.50"),
        BankPreset("ICICI", "ICICI Bank", "ICICI", 0xFFB02A30, 0xFFF37021, "5000000:3.00;MAX:3.50"),
        BankPreset("AXIS", "Axis Bank", "Axis", 0xFF97144D, 0xFFD94A84, "5000000:3.00;MAX:3.50"),
        BankPreset("KOTAK", "Kotak Mahindra Bank", "Kotak", 0xFFED1C24, 0xFF003874, "5000000:3.50;MAX:4.00"),
        BankPreset("BOB", "Bank of Baroda", "BoB", 0xFFF26522, 0xFFFFB81C, "10000000:2.75;MAX:3.35"),
        BankPreset("PNB", "Punjab National Bank", "PNB", 0xFFA20A3A, 0xFFFBBB00, "1000000:2.70;MAX:3.00"),
        BankPreset("CANARA", "Canara Bank", "Canara", 0xFF0091D5, 0xFFFFC20E, "5000000:2.90;MAX:3.25"),
        BankPreset("UNION", "Union Bank of India", "Union", 0xFFD71920, 0xFF005DAA, "5000000:2.75;MAX:3.25"),
        BankPreset("IDFC", "IDFC FIRST Bank", "IDFC", 0xFF9C1D26, 0xFFE3A72F, "500000:3.00;MAX:7.25"),
        BankPreset("INDUSIND", "IndusInd Bank", "IndusInd", 0xFF832729, 0xFFE0A96D, "1000000:3.50;MAX:6.75"),
        BankPreset("YES", "YES Bank", "YES", 0xFF0051A2, 0xFFE31837, "1000000:3.00;MAX:5.00"),
        BankPreset("FEDERAL", "Federal Bank", "Federal", 0xFF004D99, 0xFFFDB913, "500000:3.05;MAX:3.50"),
        BankPreset("UNITY_SFB", "Unity Small Finance Bank", "Unity SFB", 0xFF0057A8, 0xFF00B4D8, "100000:6.00;500000:7.00;MAX:7.50"),
        BankPreset("SLICE_SFB", "slice Small Finance Bank", "slice Bank", 0xFF6B21A8, 0xFFE879F9, "MAX:5.50"),
        BankPreset("SURYODAY", "Suryoday Small Finance Bank", "Suryoday", 0xFFF47920, 0xFF1D428A, "100000:3.00;500000:5.00;MAX:7.25"),
        BankPreset("SARVODAYA", "Sarvodaya Bank", "Sarvodaya", 0xFF0D6E6E, 0xFFF59E0B, "100000:3.00;MAX:4.00"),
        BankPreset("AU_SFB", "AU Small Finance Bank", "AU SFB", 0xFF5B21B6, 0xFFF97316, "100000:3.50;1000000:5.00;MAX:7.00"),
        BankPreset("EQUITAS_SFB", "Equitas Small Finance Bank", "Equitas SFB", 0xFF1D4ED8, 0xFFF59E0B, "100000:3.50;500000:5.25;MAX:7.00"),
        BankPreset("JANA_SFB", "Jana Small Finance Bank", "Jana SFB", 0xFF9D174D, 0xFFFBBF24, "100000:3.50;500000:5.50;MAX:7.50"),
        BankPreset("UJJIVAN_SFB", "Ujjivan Small Finance Bank", "Ujjivan SFB", 0xFF0F766E, 0xFF84CC16, "100000:3.50;500000:5.50;MAX:7.25"),
        BankPreset("IPPB", "India Post Payments Bank", "IPPB", 0xFFB91C1C, 0xFFFACC15, "MAX:2.00"),
        BankPreset("AIRTEL_PB", "Airtel Payments Bank", "Airtel PB", 0xFFE40000, 0xFFFFFFFF, "100000:2.00;MAX:7.00"),
        BankPreset("JIO_PB", "Jio Payments Bank", "Jio PB", 0xFF0A2885, 0xFF38BDF8, "MAX:3.50"),
        // Digital App Wallets
        BankPreset("GPAY", "Google Pay", "GPay", 0xFF1A73E8, 0xFF34A853, "MAX:0.0"),
        BankPreset("PHONEPE", "PhonePe Wallet", "PhonePe", 0xFF5F259F, 0xFFC084FC, "MAX:0.0"),
        BankPreset("PAYTM", "Paytm Wallet", "Paytm", 0xFF002E6E, 0xFF00BAF2, "MAX:0.0"),
        BankPreset("AMAZON_PAY", "Amazon Pay", "Amazon Pay", 0xFF232F3E, 0xFFFF9900, "MAX:0.0"),
        BankPreset("UPI_LITE", "BHIM UPI Lite", "UPI Lite", 0xFF0B6E4F, 0xFFFF9933, "MAX:0.0"),
        BankPreset("CRED", "CRED Pay / Cash", "CRED", 0xFF18181B, 0xFFE4E4E7, "MAX:0.0"),
        BankPreset("MOBIKWIK", "MobiKwik Wallet", "MobiKwik", 0xFF1D4ED8, 0xFF38BDF8, "MAX:0.0"),
        BankPreset("FASTAG", "NETC FASTag", "FASTag", 0xFFEA580C, 0xFF14B8A6, "MAX:0.0"),
        BankPreset("APP_WALLET", "Other App Wallet", "Wallet", 0xFF4F46E5, 0xFF818CF8, "MAX:0.0"),
        BankPreset("CASH", "Cash in Hand", "Cash", 0xFF15803D, 0xFF4ADE80, "MAX:0.0"),
        BankPreset("CUSTOM", "Other Bank", "Other Bank", 0xFF334E68, 0xFF627D98, "100000:2.5;500000:3.5;MAX:5.0")
    )

    val walletCodes: Set<String> = setOf(
        "GPAY", "PHONEPE", "PAYTM", "AMAZON_PAY", "UPI_LITE", "CRED", "MOBIKWIK", "FASTAG", "APP_WALLET"
    )

    fun findByCode(code: String): BankPreset =
        presets.find { it.code.equals(code, ignoreCase = true) } ?: presets.last()
}

object FinanceCalculators {
    val expenseCategories = listOf(
        "Food & Dining", "Groceries", "Fuel & Commute", "Bills & Utilities",
        "Rent & Home", "Shopping", "Health & Medical", "Travel",
        "Entertainment", "Education", "EMI & Loans", "Investment", "Other"
    )

    val incomeCategories = listOf(
        "Salary", "Investment", "Returned Purchase", "Bonus",
        "Interest income", "Reimbursement", "Rental income",
        "DA Arrear", "Dividend", "Other Income"
    )

    val extraIncomeCategories = listOf(
        "Honorarium", "Bank Interest", "Reimbursement", "Bonus", "Dividend",
        "Exam / Evaluation Duty", "Side Income", "Gift", "Other"
    )

    val salaryMemberRelations = listOf(
        "Self", "Spouse", "Father", "Mother", "Brother", "Sister", "Child", "Other"
    )

    val bullionCities = listOf(
        "Delhi", "Mumbai", "Kolkata", "Chennai", "Bengaluru", "Hyderabad", "Ahmedabad"
    )

    val supportedCurrencies = listOf(
        CurrencyOption("INR", "₹", "Indian Rupee"),
        CurrencyOption("USD", "$", "US Dollar"),
        CurrencyOption("EUR", "€", "Euro"),
        CurrencyOption("GBP", "£", "British Pound"),
        CurrencyOption("AED", "د.إ", "UAE Dirham"),
        CurrencyOption("SGD", "S$", "Singapore Dollar"),
        CurrencyOption("AUD", "A$", "Australian Dollar"),
        CurrencyOption("CAD", "C$", "Canadian Dollar"),
        CurrencyOption("JPY", "¥", "Japanese Yen")
    )

    @Volatile
    var activeCurrencyCode: String = "INR"
        private set

    @Volatile
    var activeCurrencySymbol: String = "₹"
        private set

    fun setCurrency(code: String) {
        val opt = supportedCurrencies.find { it.code.equals(code, ignoreCase = true) } ?: supportedCurrencies.first()
        activeCurrencyCode = opt.code
        activeCurrencySymbol = opt.symbol
    }

    fun activeCurrencyOption(code: String = activeCurrencyCode): CurrencyOption =
        supportedCurrencies.find { it.code.equals(code, ignoreCase = true) } ?: supportedCurrencies.first()

    val profiles = listOf("All", "Personal", "Family", "Official")
    val familyMembers = listOf("All", "Self", "Spouse", "Parents", "Children")

    /**
     * Parses slab string e.g. "100000:2.5;500000:3.5;MAX:5.0" into ordered progressive slabs.
     * Capped tiers are sorted ascending by upper balance limit; MAX (uncapped) is always last.
     */
    fun parseSlabs(spec: String): List<InterestSlab> {
        val parsed = spec.split(";")
            .mapNotNull { token ->
                val parts = token.trim().split(":")
                if (parts.size != 2) return@mapNotNull null
                val maxAmt = if (parts[0].equals("MAX", ignoreCase = true) || parts[0].isBlank()) {
                    null
                } else {
                    parts[0].replace(",", "").trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                }
                val rate = parts[1].replace("%", "").trim().toDoubleOrNull() ?: return@mapNotNull null
                InterestSlab(maxAmt, rate.coerceAtLeast(0.0))
            }
        if (parsed.isEmpty()) return listOf(InterestSlab(null, 2.5))
        val capped = parsed.filter { it.maxAmount != null }.sortedBy { it.maxAmount }
        val uncapped = parsed.lastOrNull { it.maxAmount == null }
        return if (uncapped != null) capped + uncapped else capped
    }

    /**
     * Encodes ordered InterestSlab list back into canonical storage spec ("100000:2.5;500000:3.5;MAX:5.0").
     */
    fun encodeSlabs(slabs: List<InterestSlab>): String {
        if (slabs.isEmpty()) return "MAX:2.5"
        val capped = slabs.filter { (it.maxAmount ?: 0.0) > 0.0 }.sortedBy { it.maxAmount }
        val uncapped = slabs.lastOrNull { it.maxAmount == null } ?: InterestSlab(null, capped.lastOrNull()?.ratePercent ?: 2.5)
        val ordered = capped + uncapped
        return ordered.joinToString(";") { slab ->
            val capStr = slab.maxAmount?.let { amt ->
                if (amt % 1.0 == 0.0) amt.roundToLong().toString() else "%.2f".format(Locale.US, amt)
            } ?: "MAX"
            val rateStr = trimRate(slab.ratePercent.coerceAtLeast(0.0))
            "$capStr:$rateStr"
        }
    }

    fun formatSlabsSummary(spec: String): String {
        val slabs = parseSlabs(spec)
        var prev = 0.0
        return slabs.joinToString(" • ") { slab ->
            val label = if (slab.maxAmount == null) {
                if (prev == 0.0) "All Balance" else "Above ${compactInr(prev)}"
            } else if (prev == 0.0) {
                "Up to ${compactInr(slab.maxAmount)}"
            } else {
                "${compactInr(prev)}–${compactInr(slab.maxAmount)}"
            }
            if (slab.maxAmount != null) prev = slab.maxAmount
            "$label @ ${trimRate(slab.ratePercent)}%"
        }
    }

    /**
     * Progressive / Tiered Slab Interest calculation (just like Indian SFB & private banks).
     * Example: Balance ₹6,00,000 with Up to ₹1L @ 2.5%, ₹1L–₹5L @ 3.5%, Above ₹5L @ 5.0%:
     *   Slab 1: ₹1L * 2.5% = ₹2,500
     *   Slab 2: ₹4L * 3.5% = ₹14,000
     *   Slab 3: ₹1L * 5.0% = ₹5,000
     *   Total = ₹21,500/yr (Effective 3.58%)
     */
    fun calculateProgressiveInterest(balance: Double, slabsSpec: String): ProgressiveInterestResult {
        if (balance <= 0.0) {
            return ProgressiveInterestResult(0.0, 0.0, 0.0, 0.0, emptyList(), false)
        }
        val slabs = parseSlabs(slabsSpec)
        var lowerBound = 0.0
        var totalAnnual = 0.0
        val breakdown = mutableListOf<Triple<String, Double, Double>>()

        for (slab in slabs) {
            val upper = slab.maxAmount ?: Double.POSITIVE_INFINITY
            if (balance <= lowerBound) break
            val applicable = (minOf(balance, upper) - lowerBound).coerceAtLeast(0.0)
            if (applicable > 0.0) {
                val annual = applicable * (slab.ratePercent / 100.0)
                totalAnnual += annual
                val rangeLabel = if (slab.maxAmount == null) {
                    if (lowerBound == 0.0) "All Balance @ ${trimRate(slab.ratePercent)}%"
                    else "Above ${compactInr(lowerBound)} @ ${trimRate(slab.ratePercent)}%"
                } else if (lowerBound == 0.0) {
                    "Up to ${compactInr(slab.maxAmount)} @ ${trimRate(slab.ratePercent)}%"
                } else {
                    "${compactInr(lowerBound)}–${compactInr(slab.maxAmount)} @ ${trimRate(slab.ratePercent)}%"
                }
                breakdown.add(Triple(rangeLabel, applicable, annual))
            }
            if (slab.maxAmount == null) break
            lowerBound = slab.maxAmount
        }

        val effectiveRate = if (balance > 0.0) (totalAnnual / balance) * 100.0 else 0.0
        val isIdleAlert = balance >= 100_000.0 && effectiveRate < 3.5

        return ProgressiveInterestResult(
            annualInterest = totalAnnual,
            monthlyInterest = totalAnnual / 12.0,
            dailyAccrual = totalAnnual / 365.0,
            effectiveRatePercent = effectiveRate,
            slabBreakdown = breakdown,
            isLowYieldIdleAlert = isIdleAlert
        )
    }

    /**
     * FD / Bond compounding maturity calculator.
     */
    fun calculateMaturityValue(
        principal: Double,
        annualRatePercent: Double,
        compoundingFrequency: String,
        startMillis: Long,
        maturityMillis: Long
    ): Pair<Double, Double> { // (maturityValue, currentAccruedValue)
        if (principal <= 0.0) return 0.0 to 0.0
        val n = when (compoundingFrequency.uppercase()) {
            "MONTHLY" -> 12.0
            "QUARTERLY" -> 4.0
            "HALF_YEARLY" -> 2.0
            else -> 1.0
        }
        val r = annualRatePercent / 100.0
        val totalYears = if (maturityMillis > startMillis) {
            (maturityMillis - startMillis).toDouble() / (365.25 * 24 * 3600 * 1000.0)
        } else 1.0
        val elapsedYears = ((System.currentTimeMillis() - startMillis).toDouble() / (365.25 * 24 * 3600 * 1000.0))
            .coerceIn(0.0, totalYears)

        val maturityValue = principal * (1.0 + r / n).pow(n * totalYears)
        val currentAccrued = principal * (1.0 + r / n).pow(n * elapsedYears)
        return maturityValue to currentAccrued
    }

    fun investmentEffectiveValue(inv: InvestmentEntity): Double {
        return when (inv.assetClass) {
            "FD", "BOND" -> {
                if (inv.maturityDateMillis > inv.startDateMillis) {
                    calculateMaturityValue(
                        inv.investedAmount,
                        inv.interestRate,
                        inv.compoundingFrequency,
                        inv.startDateMillis,
                        inv.maturityDateMillis
                    ).second
                } else {
                    if (inv.currentValue > 0.0) inv.currentValue else inv.investedAmount
                }
            }
            "STOCK", "MUTUAL_FUND" -> {
                if (inv.units > 0.0 && inv.currentUnitPrice > 0.0) inv.units * inv.currentUnitPrice
                else if (inv.currentValue > 0.0) inv.currentValue
                else inv.investedAmount
            }
            else -> if (inv.currentValue > 0.0) inv.currentValue else inv.investedAmount
        }
    }

    fun computeSalary(entry: SalaryEntryEntity): SalaryComputation {
        val da = entry.basicPay * (entry.daPercent / 100.0)
        val hra = if (entry.hraAmountOverride >= 0.0) entry.hraAmountOverride else entry.basicPay * (entry.hraPercent / 100.0)
        val gross = entry.basicPay + da + hra + entry.taAmount + entry.medicalAllowance
        val empNps = (entry.basicPay + da) * (entry.employeeNpsPercent / 100.0)
        val govtNps = (entry.basicPay + da) * (entry.employerNpsPercent / 100.0)
        val totalDed = empNps + entry.tdsAmount + entry.profTaxAmount + entry.gisInsAmount + entry.taxAndOtherDeductions
        val net = (gross - totalDed).coerceAtLeast(0.0)
        val ctc = gross + govtNps
        return SalaryComputation(
            basicPay = entry.basicPay,
            daAmount = da,
            hraAmount = hra,
            taAmount = entry.taAmount,
            medicalAllowance = entry.medicalAllowance,
            grossPay = gross,
            employeeNps = empNps,
            tdsAmount = entry.tdsAmount,
            profTaxAmount = entry.profTaxAmount,
            gisInsAmount = entry.gisInsAmount,
            otherDeductions = entry.taxAndOtherDeductions,
            employerNps = govtNps,
            totalNpsDeposit = empNps + govtNps,
            totalDeductions = totalDed,
            netInHand = net,
            totalCtc = ctc
        )
    }

    fun computeDaArrear(arrear: DaArrearEntity): DaArrearComputation {
        val diffPct = (arrear.announcedDaPercent - arrear.receivedDaPercent).coerceAtLeast(0.0)
        val monthlyDiff = arrear.basicPayBasis * (diffPct / 100.0)
        val gross = if (arrear.grossArrearOverride >= 0.0) arrear.grossArrearOverride else monthlyDiff * arrear.monthsCovered
        val empNps = if (arrear.employeeNpsOverride >= 0.0) arrear.employeeNpsOverride else gross * (arrear.employeeNpsPercent / 100.0)
        val net = (gross - empNps).coerceAtLeast(0.0)
        val govtNps = if (arrear.employerNpsOverride >= 0.0) arrear.employerNpsOverride else gross * (arrear.employerNpsPercent / 100.0)
        return DaArrearComputation(diffPct, monthlyDiff, gross, empNps, net, govtNps)
    }

    fun currentMonthKey(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    /**
     * Returns days remaining until the next occurrence of dayOfMonth (0 = due today).
     */
    fun daysUntilDayOfMonth(dayOfMonth: Int): Int {
        val now = Calendar.getInstance()
        val today = now.get(Calendar.DAY_OF_MONTH)
        val maxInCurrent = now.getActualMaximum(Calendar.DAY_OF_MONTH)
        val clampedCurrent = dayOfMonth.coerceIn(1, maxInCurrent)
        return if (clampedCurrent >= today) {
            clampedCurrent - today
        } else {
            val nextMonth = (now.clone() as Calendar).apply {
                add(Calendar.MONTH, 1)
                set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
            ((nextMonth.timeInMillis - now.timeInMillis) / (24L * 3600L * 1000L)).toInt().coerceAtLeast(1)
        }
    }

    /**
     * Computes Indian Old vs New Tax Regime (FY 2025-26 slabs with ₹75,000 standard deduction in New Regime
     * and ₹50,000 + 80C/80D/NPS deductions in Old Regime).
     */
    fun computeIndianIncomeTax(
        annualGross: Double,
        deductionsOldRegime: Double = 200_000.0
    ): Pair<Double, Double> { // (oldRegimeTax, newRegimeTax)
        // New Regime (FY 25-26): Std Ded 75,000; 0-4L:0%, 4-8L:5%, 8-12L:10%, 12-16L:15%, 16-20L:20%, 20-24L:25%, >24L:30%
        // Sec 87A rebate up to ₹12L taxable income
        val taxableNew = (annualGross - 75_000.0).coerceAtLeast(0.0)
        val rawNewTax = if (taxableNew <= 1_200_000.0) 0.0 else {
            var tax = 0.0
            val slabs = listOf(
                400_000.0 to 0.0,
                800_000.0 to 0.05,
                1_200_000.0 to 0.10,
                1_600_000.0 to 0.15,
                2_000_000.0 to 0.20,
                2_400_000.0 to 0.25,
                Double.POSITIVE_INFINITY to 0.30
            )
            var prev = 0.0
            for ((limit, rate) in slabs) {
                if (taxableNew <= prev) break
                tax += (minOf(taxableNew, limit) - prev) * rate
                prev = limit
            }
            tax
        }
        val newTaxWithCess = rawNewTax * 1.04

        // Old Regime: Std Ded 50,000 + user deductions; 0-2.5L:0%, 2.5-5L:5%, 5-10L:20%, >10L:30%
        val taxableOld = (annualGross - 50_000.0 - deductionsOldRegime).coerceAtLeast(0.0)
        val rawOldTax = if (taxableOld <= 500_000.0) 0.0 else {
            var tax = 0.0
            if (taxableOld > 250_000.0) tax += (minOf(taxableOld, 500_000.0) - 250_000.0) * 0.05
            if (taxableOld > 500_000.0) tax += (minOf(taxableOld, 1_000_000.0) - 500_000.0) * 0.20
            if (taxableOld > 1_000_000.0) tax += (taxableOld - 1_000_000.0) * 0.30
            tax
        }
        val oldTaxWithCess = rawOldTax * 1.04
        return oldTaxWithCess to newTaxWithCess
    }

    /**
     * Simple & Compound Interest calculator supporting both % Annual and Rupees (₹ per ₹100/month).
     */
    fun calculateInterest(
        principal: Double,
        rateInput: Double,
        isRupeesPer100PerMonth: Boolean,
        totalYears: Double,
        isCompound: Boolean,
        compoundingPeriodsPerYear: Int
    ): Pair<Double, Double> { // (interest, totalAmount)
        if (principal <= 0.0 || rateInput < 0.0 || totalYears <= 0.0) return 0.0 to principal
        val annualRatePercent = if (isRupeesPer100PerMonth) rateInput * 12.0 else rateInput
        val r = annualRatePercent / 100.0
        val total = if (!isCompound) {
            principal * (1.0 + r * totalYears)
        } else {
            val n = compoundingPeriodsPerYear.coerceAtLeast(1).toDouble()
            principal * (1.0 + r / n).pow(n * totalYears)
        }
        return (total - principal) to total
    }

    /**
     * Standard EMI Calculator returning (monthlyEmi, totalInterest, totalPayment).
     */
    fun calculateEmi(principal: Double, annualRatePercent: Double, tenureMonths: Int): Triple<Double, Double, Double> {
        if (principal <= 0.0 || tenureMonths <= 0) return Triple(0.0, 0.0, 0.0)
        if (annualRatePercent <= 0.0) {
            val emi = principal / tenureMonths
            return Triple(emi, 0.0, principal)
        }
        val r = (annualRatePercent / 12.0) / 100.0
        val factor = (1.0 + r).pow(tenureMonths)
        val emi = principal * r * factor / (factor - 1.0)
        val totalPay = emi * tenureMonths
        return Triple(emi, totalPay - principal, totalPay)
    }

    /**
     * Calculates part-payment impact under Reduce Tenure mode (keeping original EMI constant).
     * Returns (newTenureMonths, newTotalInterest, interestSaved, monthsSaved).
     */
    fun calculatePartPaymentReduceTenure(
        outstandingPrincipal: Double,
        annualRatePercent: Double,
        remainingMonths: Int,
        partPaymentAmount: Double
    ): List<Double> {
        val (origEmi, origInterest, _) = calculateEmi(outstandingPrincipal, annualRatePercent, remainingMonths)
        val newPrincipal = (outstandingPrincipal - partPaymentAmount).coerceAtLeast(0.0)
        if (newPrincipal <= 0.0 || origEmi <= 0.0) {
            return listOf(0.0, 0.0, origInterest, remainingMonths.toDouble())
        }
        val r = (annualRatePercent / 12.0) / 100.0
        val newMonths: Int = if (r <= 0.0) {
            kotlin.math.ceil(newPrincipal / origEmi).toInt()
        } else {
            val ratio = (newPrincipal * r) / origEmi
            if (ratio >= 1.0) remainingMonths
            else kotlin.math.ceil(-kotlin.math.ln(1.0 - ratio) / kotlin.math.ln(1.0 + r)).toInt().coerceIn(1, remainingMonths)
        }
        val newTotalPaid = origEmi * newMonths
        val newInterest = (newTotalPaid - newPrincipal).coerceAtLeast(0.0)
        val saved = (origInterest - newInterest).coerceAtLeast(0.0)
        val monthsSaved = (remainingMonths - newMonths).coerceAtLeast(0)
        return listOf(newMonths.toDouble(), newInterest, saved, monthsSaved.toDouble())
    }

    /**
     * Parses dd-MM-yyyy or dd/MM/yyyy into epoch millis (local noon to avoid DST drift).
     */
    fun parseDateDdMmYyyy(raw: String): Long? {
        val cleaned = raw.trim().replace("/", "-")
        val fmt = SimpleDateFormat("dd-MM-yyyy", Locale.US).apply { isLenient = false }
        return runCatching {
            val parsed = fmt.parse(cleaned) ?: return@runCatching null
            Calendar.getInstance().apply {
                time = parsed
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }.getOrNull()
    }

    /**
     * Adds exact calendar months to a timestamp (ideal for FD maturity calculation).
     */
    fun addCalendarMonths(startMillis: Long, months: Int): Long {
        return Calendar.getInstance().apply {
            timeInMillis = startMillis
            add(Calendar.MONTH, months.coerceAtLeast(1))
        }.timeInMillis
    }

    /**
     * Computes exact (years, months, days) difference between two dates + fractional totalYears.
     */
    fun dateRangeBreakdown(fromMillis: Long, toMillis: Long): Pair<Triple<Int, Int, Int>, Double> {
        if (toMillis <= fromMillis) return Triple(0, 0, 0) to 0.0
        val start = Calendar.getInstance().apply { timeInMillis = fromMillis }
        val end = Calendar.getInstance().apply { timeInMillis = toMillis }
        var years = end.get(Calendar.YEAR) - start.get(Calendar.YEAR)
        var months = end.get(Calendar.MONTH) - start.get(Calendar.MONTH)
        var days = end.get(Calendar.DAY_OF_MONTH) - start.get(Calendar.DAY_OF_MONTH)
        if (days < 0) {
            months -= 1
            val prevMonth = (end.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
            days += prevMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
        }
        if (months < 0) {
            years -= 1
            months += 12
        }
        val totalDays = ((toMillis - fromMillis).toDouble() / (24.0 * 3600.0 * 1000.0)).coerceAtLeast(0.0)
        return Triple(years.coerceAtLeast(0), months.coerceAtLeast(0), days.coerceAtLeast(0)) to (totalDays / 365.0)
    }

    /**
     * Parses CSV statements (SBI, ICICI, HDFC, Axis, or Generic) into TransactionEntity list,
     * deduplicating against existing transactions using date + amount + reference/description.
     */
    fun parseCsvTransactions(
        csvText: String,
        existing: List<TransactionEntity>,
        targetAccountId: Long,
        dateCol: Int,
        descCol: Int,
        debitCol: Int,
        creditCol: Int
    ): Pair<List<TransactionEntity>, Int> { // (newTransactions, skippedDuplicates)
        val existingKeys = existing.map {
            "${dayKey(it.dateMillis)}|${it.amount.roundToLong()}|${it.merchantOrNote.lowercase().take(24)}"
        }.toMutableSet()

        val dateFormats = listOf(
            SimpleDateFormat("dd-MM-yyyy", Locale.US),
            SimpleDateFormat("dd/MM/yyyy", Locale.US),
            SimpleDateFormat("yyyy-MM-dd", Locale.US),
            SimpleDateFormat("dd-MMM-yyyy", Locale.US),
            SimpleDateFormat("dd MMM yyyy", Locale.US)
        )

        fun parseDate(raw: String): Long {
            val cleaned = raw.trim().replace("\"", "")
            for (fmt in dateFormats) {
                runCatching { return fmt.parse(cleaned)?.time ?: System.currentTimeMillis() }
            }
            return System.currentTimeMillis()
        }

        fun parseAmount(raw: String): Double {
            return raw.replace("\"", "").replace(",", "").replace("₹", "").trim().toDoubleOrNull() ?: 0.0
        }

        val added = mutableListOf<TransactionEntity>()
        var skipped = 0
        val lines = csvText.lines().filter { it.isNotBlank() }

        for (lineIndex in 1 until lines.size) { // skip header
            val cols = splitCsvRow(lines[lineIndex])
            val maxRequired = maxOf(dateCol, descCol, debitCol, creditCol)
            if (cols.size <= maxRequired) continue

            val dateMillis = parseDate(cols[dateCol])
            val desc = cols[descCol].replace("\"", "").trim().ifBlank { "Imported Entry" }
            val debit = parseAmount(cols[debitCol])
            val credit = parseAmount(cols[creditCol])

            val (type, amount) = when {
                debit > 0.0 -> "EXPENSE" to debit
                credit > 0.0 -> "INCOME" to credit
                else -> continue
            }

            val dedupKey = "${dayKey(dateMillis)}|${amount.roundToLong()}|${desc.lowercase().take(24)}"
            if (existingKeys.contains(dedupKey)) {
                skipped++
                continue
            }
            existingKeys.add(dedupKey)
            added.add(
                TransactionEntity(
                    type = type,
                    amount = amount,
                    category = inferCategory(desc, type),
                    merchantOrNote = desc,
                    dateMillis = dateMillis,
                    accountId = targetAccountId,
                    referenceId = "CSV-$lineIndex"
                )
            )
        }
        return added to skipped
    }

    private fun splitCsvRow(row: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in row) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        result.add(current.toString())
        return result
    }

    private fun inferCategory(desc: String, type: String): String {
        val lower = desc.lowercase()
        if (type == "INCOME") {
            return when {
                "salary" in lower || "sal " in lower -> "Salary"
                "int" in lower -> "Interest"
                "div" in lower -> "Dividend"
                else -> "Other Income"
            }
        }
        return when {
            "irctc" in lower || "uber" in lower || "ola" in lower || "flight" in lower -> "Travel"
            "swiggy" in lower || "zomato" in lower || "cafe" in lower -> "Food & Dining"
            "blinkit" in lower || "dmart" in lower || "bigbasket" in lower -> "Groceries"
            "petrol" in lower || "hpcl" in lower || "iocl" in lower || "fuel" in lower -> "Fuel & Commute"
            "amazon" in lower || "flipkart" in lower || "myntra" in lower -> "Shopping"
            "electricity" in lower || "airtel" in lower || "jio" in lower || "bill" in lower -> "Bills & Utilities"
            "pharmacy" in lower || "hospital" in lower || "med" in lower -> "Health & Medical"
            "emi" in lower || "loan" in lower -> "EMI & Loans"
            "sip" in lower || "zerodha" in lower || "groww" in lower -> "Investment"
            else -> "Other"
        }
    }

    fun dayKey(millis: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))

    fun formatDateDdMmYyyy(millis: Long): String = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(millis))

    fun formatMonthYear(year: Int, month: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMM yyyy", Locale.US).format(cal.time)
    }

    /**
     * Multi-currency formatting: uses Indian Lakh/Crore grouping for INR and standard 3-digit grouping for other currencies.
     * Automatically masks when privacy mode is active.
     */
    fun formatInr(amount: Double, masked: Boolean = false, showDecimals: Boolean = false): String {
        val sym = activeCurrencySymbol
        if (masked) return "$sym •••••"
        val sign = if (amount < 0) "-" else ""
        val absVal = abs(amount)
        val whole = if (showDecimals) absVal.toLong() else absVal.roundToLong()
        val frac = if (showDecimals) {
            val cents = ((absVal - whole) * 100.0).roundToLong().coerceIn(0, 99)
            ".%02d".format(cents)
        } else ""

        val str = whole.toString()
        val formatted = if (str.length <= 3) {
            str
        } else if (activeCurrencyCode == "INR") {
            val last3 = str.takeLast(3)
            val rest = str.dropLast(3)
            val sb = StringBuilder()
            var count = 0
            for (i in rest.length - 1 downTo 0) {
                sb.append(rest[i])
                count++
                if (count % 2 == 0 && i != 0) sb.append(',')
            }
            sb.reverse().toString() + "," + last3
        } else {
            val sb = StringBuilder()
            var count = 0
            for (i in str.length - 1 downTo 0) {
                sb.append(str[i])
                count++
                if (count % 3 == 0 && i != 0) sb.append(',')
            }
            sb.reverse().toString()
        }
        return "${sign}$sym$formatted$frac"
    }

    fun compactInr(amount: Double, masked: Boolean = false): String {
        val sym = activeCurrencySymbol
        if (masked) return "$sym ••••"
        val sign = if (amount < 0) "-" else ""
        val absVal = abs(amount)
        return if (activeCurrencyCode == "INR") {
            when {
                absVal >= 1_00_00_000.0 -> "${sign}$sym%.2fCr".format(absVal / 1_00_00_000.0)
                absVal >= 1_00_000.0 -> "${sign}$sym%.2fL".format(absVal / 1_00_000.0)
                absVal >= 1_000.0 -> "${sign}$sym%.1fK".format(absVal / 1_000.0)
                else -> "${sign}$sym${absVal.roundToLong()}"
            }
        } else {
            when {
                absVal >= 1_000_000_000.0 -> "${sign}$sym%.2fB".format(absVal / 1_000_000_000.0)
                absVal >= 1_000_000.0 -> "${sign}$sym%.2fM".format(absVal / 1_000_000.0)
                absVal >= 1_000.0 -> "${sign}$sym%.1fK".format(absVal / 1_000.0)
                else -> "${sign}$sym${absVal.roundToLong()}"
            }
        }
    }

    fun trimRate(rate: Double): String {
        return if (rate % 1.0 == 0.0) "%.1f".format(rate) else "%.2f".format(rate).trimEnd('0').trimEnd('.')
    }
}
