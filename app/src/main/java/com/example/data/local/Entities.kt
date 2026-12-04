package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bank_accounts")
data class BankAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bankCode: String, // SBI, ICICI, HDFC, AXIS, KOTAK, UNITY_SFB, SLICE_SFB, SURYODAY, SARVODAYA, GPAY, PHONEPE, PAYTM, etc.
    val bankName: String,
    val accountLabel: String,
    val last4Digits: String = "",
    val accountNumber: String = "",
    val ifscCode: String = "",
    val walletMobileNumber: String = "",
    val upiId: String = "",
    val accountType: String = "SAVINGS", // SAVINGS, CURRENT, APP_WALLET, CASH, CREDIT_CARD
    val balance: Double = 0.0,
    val creditLimit: Double = 0.0,
    val statementDay: Int = 1,
    val dueDay: Int = 15,
    // Encoded as "upto:rate;upto:rate;MAX:rate" e.g. "100000:2.5;500000:3.5;MAX:5.0"
    val interestSlabsSpec: String = "100000:2.5;500000:3.5;MAX:5.0",
    val profileTag: String = "Personal",
    val familyMember: String = "Self",
    val nomineeName: String = "",
    val nomineeRelation: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // EXPENSE, INCOME, TRANSFER
    val amount: Double,
    val category: String,
    val merchantOrNote: String,
    val dateMillis: Long,
    val accountId: Long = 0,
    val toAccountId: Long = 0,
    val receiptPath: String? = null,
    val referenceId: String = "",
    val profileTag: String = "Personal",
    val familyMember: String = "Self",
    val tripName: String = ""
)

@Entity(tableName = "category_budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val monthlyLimit: Double,
    val profileTag: String = "Personal"
)

@Entity(tableName = "investments")
data class InvestmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val assetClass: String, // FD, BOND, STOCK, MUTUAL_FUND, GOLD_SILVER, REAL_ESTATE
    val name: String,
    val bankOrInstitutionCode: String = "SBI",
    val bankOrInstitutionName: String = "State Bank of India",
    val linkedBankAccountId: Long = 0,
    val tickerOrSchemeCode: String = "",
    val investedAmount: Double = 0.0,
    val currentValue: Double = 0.0,
    val units: Double = 0.0,
    val avgBuyPrice: Double = 0.0,
    val currentUnitPrice: Double = 0.0,
    val interestRate: Double = 7.0,
    val compoundingFrequency: String = "QUARTERLY", // MONTHLY, QUARTERLY, HALF_YEARLY, YEARLY
    val startDateMillis: Long = System.currentTimeMillis(),
    val maturityDateMillis: Long = 0L,
    val monthlySipAmount: Double = 0.0,
    val monthlyRentalIncome: Double = 0.0,
    val profileTag: String = "Personal",
    val familyMember: String = "Self",
    val nomineeName: String = "",
    val nomineeRelation: String = "",
    val notes: String = ""
)

@Entity(tableName = "crypto_holdings")
data class CryptoHoldingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val coinId: String, // CoinGecko ID: bitcoin, ethereum, solana, tether, binancecoin, etc.
    val symbol: String, // BTC, ETH, SOL, USDT
    val coinName: String,
    val walletName: String, // MetaMask, Trust Wallet, Ledger, Binance, CoinDCX, Custom
    val publicAddress: String = "",
    val quantity: Double,
    val avgBuyPriceInr: Double,
    val currentPriceInr: Double = 0.0,
    val currentPriceUsd: Double = 0.0,
    val change24hPercent: Double = 0.0,
    val stakingApy: Double = 0.0,
    val lastSyncedMillis: Long = 0L,
    val profileTag: String = "Personal",
    val familyMember: String = "Self",
    val nomineeName: String = ""
)

/**
 * Member profile inside Salary Tracker (Self + Family Members) with manual joining date.
 */
@Entity(tableName = "salary_members")
data class SalaryMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, // e.g., "Self", "Spouse", "Father", or custom name
    val relation: String = "Self", // Self, Spouse, Father, Mother, Brother, Sister, Other
    val designation: String = "",
    val joiningDateMillis: Long = 0L, // 0L means not yet set manually
    val targetEndDateMillis: Long = 0L,
    val isDefaultSelf: Boolean = false
)

@Entity(tableName = "salary_entries")
data class SalaryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberName: String = "Self",
    val year: Int,
    val month: Int, // 1..12
    val creditDateMillis: Long = 0L, // Date of credit (0L = not set)
    val basicPay: Double,
    val daPercent: Double,
    val hraPercent: Double,
    val hraAmountOverride: Double = -1.0, // >= 0 overrides basicPay * hraPercent / 100
    val taAmount: Double = 0.0,
    val medicalAllowance: Double = 0.0,
    val employeeNpsPercent: Double = 10.0,
    val employerNpsPercent: Double = 14.0,
    val tdsAmount: Double = 0.0,
    val profTaxAmount: Double = 0.0,
    val gisInsAmount: Double = 0.0,
    val taxAndOtherDeductions: Double = 0.0, // Other miscellaneous deductions
    val slipImagePath: String? = null,
    val notes: String = "",
    val profileTag: String = "Personal"
)

@Entity(tableName = "da_arrears")
data class DaArrearEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberName: String = "Self",
    val eventTitle: String,
    val periodLabel: String = "", // e.g., "May 2025 - Jun 2025 (2 Months)"
    val monthsCovered: Int,
    val basicPayBasis: Double,
    val receivedDaPercent: Double,
    val announcedDaPercent: Double,
    val status: String = "PENDING", // PENDING, CREDITED
    val creditDateMillis: Long = 0L, // 0L when Pending
    val employeeNpsPercent: Double = 10.0,
    val employerNpsPercent: Double = 14.0,
    val grossArrearOverride: Double = -1.0, // >= 0 overrides computed gross (e.g., joining arrear bill)
    val employeeNpsOverride: Double = -1.0,
    val employerNpsOverride: Double = -1.0
)

/**
 * Extra & Miscellaneous Income Ledger (Honorarium, Bank Interest, Reimbursements, Bonus, etc.)
 */
@Entity(tableName = "extra_incomes")
data class ExtraIncomeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberName: String = "Self",
    val creditDateMillis: Long = System.currentTimeMillis(),
    val amount: Double,
    val category: String = "Honorarium", // Honorarium, Bank Interest, Reimbursement, Bonus, Dividend, Other
    val description: String = "", // For What (Description)
    val paymentModeOrBank: String = "", // Payment Mode / Bank Account
    val isTaxable: Boolean = true, // true = Taxable, false = Exempt
    val notes: String = ""
)

@Entity(tableName = "insurance_policies")
data class InsurancePolicyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val policyType: String, // HEALTH, TERM_LIFE, VEHICLE, GENERAL
    val insurerName: String,
    val planName: String,
    val policyNumber: String,
    val sumAssured: Double,
    val premiumAmount: Double,
    val premiumFrequency: String = "ANNUAL", // ANNUAL, HALF_YEARLY, QUARTERLY, MONTHLY
    val nextRenewalMillis: Long,
    val coveredMember: String = "Self",
    val nomineeName: String = "",
    val nomineeRelation: String = "",
    val nomineeSharePercent: Int = 100,
    val policyImagePath: String? = null,
    val notes: String = "",
    val profileTag: String = "Personal"
)

@Entity(tableName = "lending_entries")
data class LendingEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personName: String,
    val type: String, // LENT, BORROWED
    val principalAmount: Double,
    val repaidAmount: Double = 0.0,
    val interestRate: Double = 0.0,
    val isRupeesPer100Mode: Boolean = false,
    val startDateMillis: Long = System.currentTimeMillis(),
    val dueDateMillis: Long = 0L,
    val notes: String = ""
)

/**
 * Recurring Bills, EMIs, and SIP Auto-Reminders.
 */
@Entity(tableName = "recurring_items")
data class RecurringItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String = "EXPENSE", // EXPENSE, EMI, SIP, INCOME
    val amount: Double,
    val category: String = "Bills & Utilities",
    val dayOfMonth: Int = 5, // 1..31
    val accountId: Long = 0L,
    val isActive: Boolean = true,
    val lastLoggedMonthKey: String = "", // "yyyy-MM"
    val profileTag: String = "Personal",
    val notes: String = ""
)
