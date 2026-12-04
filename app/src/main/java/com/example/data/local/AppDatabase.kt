package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BankAccountEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        InvestmentEntity::class,
        CryptoHoldingEntity::class,
        SalaryMemberEntity::class,
        SalaryEntryEntity::class,
        DaArrearEntity::class,
        ExtraIncomeEntity::class,
        InsurancePolicyEntity::class,
        LendingEntryEntity::class,
        RecurringItemEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bankAccountDao(): BankAccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun investmentDao(): InvestmentDao
    abstract fun cryptoDao(): CryptoDao
    abstract fun salaryMemberDao(): SalaryMemberDao
    abstract fun salaryDao(): SalaryDao
    abstract fun daArrearDao(): DaArrearDao
    abstract fun extraIncomeDao(): ExtraIncomeDao
    abstract fun insuranceDao(): InsuranceDao
    abstract fun lendingDao(): LendingDao
    abstract fun recurringItemDao(): RecurringItemDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS salary_members (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        relation TEXT NOT NULL DEFAULT 'Self',
                        designation TEXT NOT NULL DEFAULT '',
                        joiningDateMillis INTEGER NOT NULL DEFAULT 0,
                        targetEndDateMillis INTEGER NOT NULL DEFAULT 0,
                        isDefaultSelf INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS extra_incomes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        memberName TEXT NOT NULL DEFAULT 'Self',
                        creditDateMillis INTEGER NOT NULL DEFAULT 0,
                        amount REAL NOT NULL DEFAULT 0.0,
                        category TEXT NOT NULL DEFAULT 'Honorarium',
                        description TEXT NOT NULL DEFAULT '',
                        paymentModeOrBank TEXT NOT NULL DEFAULT '',
                        isTaxable INTEGER NOT NULL DEFAULT 1,
                        notes TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recurring_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        type TEXT NOT NULL DEFAULT 'EXPENSE',
                        amount REAL NOT NULL DEFAULT 0.0,
                        category TEXT NOT NULL DEFAULT 'Bills & Utilities',
                        dayOfMonth INTEGER NOT NULL DEFAULT 5,
                        accountId INTEGER NOT NULL DEFAULT 0,
                        isActive INTEGER NOT NULL DEFAULT 1,
                        lastLoggedMonthKey TEXT NOT NULL DEFAULT '',
                        profileTag TEXT NOT NULL DEFAULT 'Personal',
                        notes TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                // Upgrade salary_entries columns safely
                db.execSQL("ALTER TABLE salary_entries ADD COLUMN memberName TEXT NOT NULL DEFAULT 'Self'")
                db.execSQL("ALTER TABLE salary_entries ADD COLUMN creditDateMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE salary_entries ADD COLUMN hraAmountOverride REAL NOT NULL DEFAULT -1.0")
                db.execSQL("ALTER TABLE salary_entries ADD COLUMN tdsAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE salary_entries ADD COLUMN profTaxAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE salary_entries ADD COLUMN gisInsAmount REAL NOT NULL DEFAULT 0.0")

                // Upgrade da_arrears columns safely
                db.execSQL("ALTER TABLE da_arrears ADD COLUMN memberName TEXT NOT NULL DEFAULT 'Self'")
                db.execSQL("ALTER TABLE da_arrears ADD COLUMN periodLabel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE da_arrears ADD COLUMN grossArrearOverride REAL NOT NULL DEFAULT -1.0")
                db.execSQL("ALTER TABLE da_arrears ADD COLUMN employeeNpsOverride REAL NOT NULL DEFAULT -1.0")
                db.execSQL("ALTER TABLE da_arrears ADD COLUMN employerNpsOverride REAL NOT NULL DEFAULT -1.0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bank_accounts ADD COLUMN accountNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bank_accounts ADD COLUMN ifscCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bank_accounts ADD COLUMN walletMobileNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bank_accounts ADD COLUMN upiId TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "dhanvault.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
