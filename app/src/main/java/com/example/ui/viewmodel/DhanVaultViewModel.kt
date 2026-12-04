package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.network.LiveMarketApi
import com.example.data.preferences.AppFontOption
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.data.security.ImageCompressionUtil
import com.example.data.security.LocalSnapshotInfo
import com.example.data.security.VaultCryptoManager
import com.example.domain.FinanceCalculators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class DhanVaultViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val prefsRepo = AppPreferencesRepository(application)

    private val initialPrefs: UserPreferences = prefsRepo.readSnapshotSync().also {
        FinanceCalculators.setCurrency(it.currencyCode)
    }

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialPrefs)

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _isDecoyMode = MutableStateFlow(false)
    val isDecoyMode: StateFlow<Boolean> = _isDecoyMode.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isSyncingLivePrices = MutableStateFlow(false)
    val isSyncingLivePrices: StateFlow<Boolean> = _isSyncingLivePrices.asStateFlow()

    private val _localSnapshots = MutableStateFlow<List<LocalSnapshotInfo>>(emptyList())
    val localSnapshots: StateFlow<List<LocalSnapshotInfo>> = _localSnapshots.asStateFlow()

    val rawBankAccounts: StateFlow<List<BankAccountEntity>> = db.bankAccountDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rawTransactions: StateFlow<List<TransactionEntity>> = db.transactionDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val budgets: StateFlow<List<BudgetEntity>> = db.budgetDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rawInvestments: StateFlow<List<InvestmentEntity>> = db.investmentDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rawCryptoHoldings: StateFlow<List<CryptoHoldingEntity>> = db.cryptoDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val salaryMembers: StateFlow<List<SalaryMemberEntity>> = db.salaryMemberDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val salaryEntries: StateFlow<List<SalaryEntryEntity>> = db.salaryDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val daArrears: StateFlow<List<DaArrearEntity>> = db.daArrearDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val extraIncomes: StateFlow<List<ExtraIncomeEntity>> = db.extraIncomeDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rawInsurancePolicies: StateFlow<List<InsurancePolicyEntity>> = db.insuranceDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lendingEntries: StateFlow<List<LendingEntryEntity>> = db.lendingDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recurringItems: StateFlow<List<RecurringItemEntity>> = db.recurringItemDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Profile & Family-filtered views (and Decoy clean profile isolation)
    val bankAccounts: StateFlow<List<BankAccountEntity>> = combine(
        rawBankAccounts, preferences, isDecoyMode
    ) { list, prefs, decoy ->
        if (decoy) emptyList() else list.filter { matchesFilters(it.profileTag, it.familyMember, prefs) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactions: StateFlow<List<TransactionEntity>> = combine(
        rawTransactions, preferences, isDecoyMode
    ) { list, prefs, decoy ->
        if (decoy) emptyList() else list.filter { matchesFilters(it.profileTag, it.familyMember, prefs) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val investments: StateFlow<List<InvestmentEntity>> = combine(
        rawInvestments, preferences, isDecoyMode
    ) { list, prefs, decoy ->
        if (decoy) emptyList() else list.filter { matchesFilters(it.profileTag, it.familyMember, prefs) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cryptoHoldings: StateFlow<List<CryptoHoldingEntity>> = combine(
        rawCryptoHoldings, preferences, isDecoyMode
    ) { list, prefs, decoy ->
        if (decoy) emptyList() else list.filter { matchesFilters(it.profileTag, it.familyMember, prefs) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val insurancePolicies: StateFlow<List<InsurancePolicyEntity>> = combine(
        rawInsurancePolicies, preferences, isDecoyMode
    ) { list, prefs, decoy ->
        if (decoy) emptyList() else list.filter { matchesFilters(it.profileTag, it.coveredMember, prefs) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshLocalSnapshots()
        viewModelScope.launch {
            if (db.salaryMemberDao().getAllOnce().isEmpty()) {
                db.salaryMemberDao().upsert(
                    SalaryMemberEntity(
                        name = "Self",
                        relation = "Self",
                        designation = "",
                        joiningDateMillis = 0L,
                        isDefaultSelf = true
                    )
                )
            }
        }
    }

    private fun matchesFilters(profile: String, member: String, prefs: UserPreferences): Boolean {
        val profileOk = prefs.activeProfile == "All" || profile.equals(prefs.activeProfile, ignoreCase = true)
        val memberOk = prefs.activeFamilyMember == "All" || member.equals(prefs.activeFamilyMember, ignoreCase = true)
        return profileOk && memberOk
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    // --- PIN Lock & Decoy ---
    fun verifyPin(pin: String): Boolean {
        val prefs = preferences.value
        val hash = VaultCryptoManager.hashPin(pin)
        return when {
            prefs.pinHash.isNotEmpty() && hash == prefs.pinHash -> {
                _isDecoyMode.value = false
                _isUnlocked.value = true
                true
            }
            prefs.decoyPinHash.isNotEmpty() && hash == prefs.decoyPinHash -> {
                _isDecoyMode.value = true
                _isUnlocked.value = true
                true
            }
            else -> false
        }
    }

    fun lockNow() {
        if (preferences.value.isAppLockEnabled) {
            _isUnlocked.value = false
        }
    }

    fun unlockWithBiometric() {
        _isDecoyMode.value = false
        _isUnlocked.value = true
    }

    fun setBiometricEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setBiometricEnabled(enabled)
        showMessage(if (enabled) "Biometric unlock enabled." else "Biometric unlock disabled.")
    }

    fun saveBullionRates(city: String, gold24k10g: Double, gold22k10g: Double, silverKg: Double) = viewModelScope.launch {
        prefsRepo.saveBullionRates(city, gold24k10g, gold22k10g, silverKg)
        showMessage("Saved $city Gold & Silver rates.")
    }

    fun saveAppLockConfig(enabled: Boolean, primaryPin: String, decoyPin: String) {
        viewModelScope.launch {
            if (enabled && primaryPin.length < 4) {
                showMessage("Primary PIN must be at least 4 digits.")
                return@launch
            }
            val pHash = if (enabled) VaultCryptoManager.hashPin(primaryPin) else ""
            val dHash = if (enabled && decoyPin.length >= 4) VaultCryptoManager.hashPin(decoyPin) else ""
            prefsRepo.saveAppLock(enabled, pHash, dHash)
            _isUnlocked.value = true
            _isDecoyMode.value = false
            showMessage(if (enabled) "App PIN Lock enabled." else "App PIN Lock disabled.")
        }
    }

    // --- Preferences & Theme Studio ---
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    fun setFontOption(font: AppFontOption) = viewModelScope.launch { prefsRepo.setFontOption(font) }
    fun setAccentColor(argb: Int) = viewModelScope.launch { prefsRepo.setAccentColor(argb) }
    fun togglePrivacyMode() = viewModelScope.launch {
        prefsRepo.togglePrivacyMasked(!preferences.value.isPrivacyMasked)
    }
    fun setActiveProfile(profile: String) = viewModelScope.launch { prefsRepo.setActiveProfile(profile) }
    fun setActiveFamilyMember(member: String) = viewModelScope.launch { prefsRepo.setActiveFamilyMember(member) }
    fun setFiscalYearMode(isAprMar: Boolean) = viewModelScope.launch { prefsRepo.setFiscalYearMode(isAprMar) }
    fun setModuleToggle(key: String, enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setModuleToggle(key, enabled)
    }
    fun setCurrencyCode(code: String) = viewModelScope.launch {
        FinanceCalculators.setCurrency(code)
        prefsRepo.setCurrencyCode(code)
        val opt = FinanceCalculators.activeCurrencyOption(code)
        showMessage("Currency switched to ${opt.displayLabel} (${opt.symbol}).")
    }
    fun addCustomCategory(name: String) = viewModelScope.launch {
        val trimmed = name.trim()
        if (trimmed.isNotBlank()) {
            prefsRepo.addCustomCategory(trimmed)
            showMessage("Category \"$trimmed\" added.")
        }
    }
    fun clearSuggestionHistory() = viewModelScope.launch {
        prefsRepo.clearSuggestionHistory()
        showMessage("Auto-suggestion history cleared.")
    }

    // --- Attachments ---
    suspend fun compressAttachment(uri: Uri, prefix: String): String? {
        return ImageCompressionUtil.compressAndSaveUri(getApplication(), uri, prefix)
    }

    // --- Bank Accounts ---
    fun saveBankAccount(account: BankAccountEntity) = viewModelScope.launch {
        db.bankAccountDao().upsert(account)
        showMessage("${account.bankName} account saved.")
    }

    fun deleteBankAccount(id: Long) = viewModelScope.launch {
        db.bankAccountDao().deleteById(id)
        showMessage("Account deleted.")
    }

    // --- Transactions ---
    fun saveTransaction(tx: TransactionEntity, isEdit: Boolean = false) = viewModelScope.launch {
        db.transactionDao().upsert(tx)
        if (!isEdit) {
            when (tx.type) {
                "EXPENSE" -> if (tx.accountId > 0) db.bankAccountDao().adjustBalance(tx.accountId, -tx.amount)
                "INCOME" -> if (tx.accountId > 0) db.bankAccountDao().adjustBalance(tx.accountId, tx.amount)
                "TRANSFER" -> {
                    if (tx.accountId > 0) db.bankAccountDao().adjustBalance(tx.accountId, -tx.amount)
                    if (tx.toAccountId > 0) db.bankAccountDao().adjustBalance(tx.toAccountId, tx.amount)
                }
            }
        }
        showMessage("${tx.type.lowercase().replaceFirstChar { it.uppercase() }} saved.")
    }

    fun deleteTransaction(tx: TransactionEntity) = viewModelScope.launch {
        db.transactionDao().deleteById(tx.id)
        when (tx.type) {
            "EXPENSE" -> if (tx.accountId > 0) db.bankAccountDao().adjustBalance(tx.accountId, tx.amount)
            "INCOME" -> if (tx.accountId > 0) db.bankAccountDao().adjustBalance(tx.accountId, -tx.amount)
            "TRANSFER" -> {
                if (tx.accountId > 0) db.bankAccountDao().adjustBalance(tx.accountId, tx.amount)
                if (tx.toAccountId > 0) db.bankAccountDao().adjustBalance(tx.toAccountId, -tx.amount)
            }
        }
        showMessage("Transaction deleted and account balance adjusted.")
    }

    fun saveBudget(category: String, limit: Double) = viewModelScope.launch {
        val existing = budgets.value.find { it.category.equals(category, ignoreCase = true) }
        db.budgetDao().upsert(
            BudgetEntity(
                id = existing?.id ?: 0,
                category = category,
                monthlyLimit = limit,
                profileTag = preferences.value.activeProfile.takeIf { it != "All" } ?: "Personal"
            )
        )
        showMessage("Budget set for $category.")
    }

    fun deleteBudget(id: Long) = viewModelScope.launch {
        db.budgetDao().deleteById(id)
    }

    // --- CSV & PDF Import / Export ---
    fun exportCsvToUri(uri: Uri, onlyExpenses: Boolean = false) = viewModelScope.launch {
        runCatching {
            val list = if (onlyExpenses) {
                transactions.value.filter { it.type == "EXPENSE" }
            } else {
                transactions.value
            }
            val accMap = rawBankAccounts.value.associateBy { it.id }
            com.example.data.export.ExportImportManager.exportTransactionsToCsv(
                context = getApplication(),
                uri = uri,
                transactions = list,
                accountsById = accMap
            )
        }.onSuccess { count ->
            showMessage("Exported $count ${if (onlyExpenses) "expense" else "ledger"} entries to CSV.")
        }.onFailure {
            showMessage("CSV export failed: ${it.message}")
        }
    }

    fun exportPdfToUri(uri: Uri, onlyExpenses: Boolean = false) = viewModelScope.launch {
        runCatching {
            val list = if (onlyExpenses) {
                transactions.value.filter { it.type == "EXPENSE" }
            } else {
                transactions.value
            }
            val accMap = rawBankAccounts.value.associateBy { it.id }
            com.example.data.export.ExportImportManager.exportTransactionsToPdf(
                context = getApplication(),
                uri = uri,
                reportTitle = if (onlyExpenses) "Expense Statement" else "Full Ledger Statement",
                transactions = list,
                accountsById = accMap
            )
        }.onSuccess { count ->
            showMessage("Exported $count entries to PDF report.")
        }.onFailure {
            showMessage("PDF export failed: ${it.message}")
        }
    }

    // --- CSV Importer ---
    fun importCsvFromUri(
        uri: Uri,
        targetAccountId: Long,
        dateCol: Int,
        descCol: Int,
        debitCol: Int,
        creditCol: Int
    ) = viewModelScope.launch {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val text = getApplication<Application>().contentResolver
                    .openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("Could not read CSV file.")
                val existing = db.transactionDao().getAllOnce()
                val (newTxs, skipped) = FinanceCalculators.parseCsvTransactions(
                    csvText = text,
                    existing = existing,
                    targetAccountId = targetAccountId,
                    dateCol = dateCol,
                    descCol = descCol,
                    debitCol = debitCol,
                    creditCol = creditCol
                )
                if (newTxs.isNotEmpty()) {
                    db.transactionDao().upsertAll(newTxs)
                }
                newTxs.size to skipped
            }
        }
        result.onSuccess { (added, skipped) ->
            showMessage("Imported $added entries ($skipped duplicates skipped).")
        }.onFailure {
            showMessage("CSV import failed: ${it.message}")
        }
    }

    // --- Investments (FD, Bonds, Stocks, Mutual Funds, Gold, Real Estate) ---
    fun saveInvestment(investment: InvestmentEntity) = viewModelScope.launch {
        db.investmentDao().upsert(investment)
        showMessage("${investment.name} saved.")
    }

    fun deleteInvestment(id: Long) = viewModelScope.launch {
        db.investmentDao().deleteById(id)
        showMessage("Investment removed.")
    }

    suspend fun parsePortfolioStatement(
        uri: Uri,
        source: com.example.data.export.PortfolioStatementSource,
        password: String = ""
    ): com.example.data.export.PortfolioParseResult = withContext(Dispatchers.IO) {
        com.example.data.export.PortfolioStatementParser.parseFromUri(
            context = getApplication(),
            uri = uri,
            source = source,
            password = password
        )
    }

    fun importParsedInvestments(
        items: List<com.example.data.export.ParsedHoldingItem>,
        updateExisting: Boolean = true
    ) = viewModelScope.launch {
        if (items.isEmpty()) {
            showMessage("No holdings selected to import.")
            return@launch
        }
        val (added, updated) = withContext(Dispatchers.IO) {
            val prefs = preferences.value
            val profile = prefs.activeProfile.takeIf { it != "All" } ?: "Personal"
            val member = prefs.activeFamilyMember.takeIf { it != "All" } ?: "Self"
            val existingList = db.investmentDao().getAllOnce()
            var addCount = 0
            var updCount = 0

            for (item in items) {
                val matched = if (updateExisting) {
                    existingList.find { ex ->
                        ex.assetClass == item.assetClass && (
                            (item.isinOrCode.isNotBlank() && ex.tickerOrSchemeCode.equals(item.isinOrCode, ignoreCase = true)) ||
                                ex.name.equals(item.name, ignoreCase = true)
                            )
                    }
                } else null

                if (matched != null) {
                    db.investmentDao().update(
                        matched.copy(
                            name = item.name,
                            bankOrInstitutionCode = item.institutionCode,
                            bankOrInstitutionName = item.institutionName,
                            tickerOrSchemeCode = item.isinOrCode.ifBlank { matched.tickerOrSchemeCode },
                            investedAmount = if (item.investedAmount > 0.0) item.investedAmount else matched.investedAmount,
                            currentValue = if (item.currentValue > 0.0) item.currentValue else matched.currentValue,
                            units = if (item.units > 0.0) item.units else matched.units,
                            avgBuyPrice = if (item.avgBuyPrice > 0.0) item.avgBuyPrice else matched.avgBuyPrice,
                            currentUnitPrice = if (item.currentUnitPrice > 0.0) item.currentUnitPrice else matched.currentUnitPrice,
                            notes = item.folioOrNotes.ifBlank { matched.notes }
                        )
                    )
                    updCount++
                } else {
                    db.investmentDao().upsert(
                        InvestmentEntity(
                            assetClass = item.assetClass,
                            name = item.name,
                            bankOrInstitutionCode = item.institutionCode,
                            bankOrInstitutionName = item.institutionName,
                            tickerOrSchemeCode = item.isinOrCode,
                            investedAmount = item.investedAmount,
                            currentValue = item.currentValue,
                            units = item.units,
                            avgBuyPrice = item.avgBuyPrice,
                            currentUnitPrice = item.currentUnitPrice,
                            profileTag = profile,
                            familyMember = member,
                            notes = item.folioOrNotes
                        )
                    )
                    addCount++
                }
            }
            addCount to updCount
        }
        val summary = buildString {
            append("Imported ${added + updated} holdings")
            if (added > 0 && updated > 0) append(" ($added new, $updated updated)")
            else if (updated > 0) append(" ($updated updated)")
            append(".")
        }
        showMessage(summary)
    }

    fun exportSamplePortfolioCsv(uri: Uri) = viewModelScope.launch {
        runCatching {
            withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(com.example.data.export.PortfolioStatementParser.buildSampleCsvTemplate().toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Unable to open output stream.")
            }
        }.onSuccess {
            showMessage("Sample Stock, MF & NPS CSV template saved.")
        }.onFailure {
            showMessage("Could not save template: ${it.message}")
        }
    }

    fun syncMutualFundNavs() = viewModelScope.launch {
        if (!preferences.value.enableLiveApiSync) {
            showMessage("Live API Sync is disabled in Settings.")
            return@launch
        }
        val mfs = db.investmentDao().getAllOnce().filter {
            it.assetClass == "MUTUAL_FUND" && it.tickerOrSchemeCode.isNotBlank()
        }
        if (mfs.isEmpty()) {
            showMessage("Add a Mutual Fund with an AMFI scheme code (e.g. 122639) to sync NAV.")
            return@launch
        }
        _isSyncingLivePrices.value = true
        var updatedCount = 0
        for (mf in mfs) {
            LiveMarketApi.fetchMutualFundNav(mf.tickerOrSchemeCode).onSuccess { quote ->
                if (quote.nav > 0.0) {
                    val newVal = if (mf.units > 0.0) mf.units * quote.nav else mf.currentValue
                    db.investmentDao().update(
                        mf.copy(
                            currentUnitPrice = quote.nav,
                            currentValue = newVal
                        )
                    )
                    updatedCount++
                }
            }
        }
        _isSyncingLivePrices.value = false
        showMessage(if (updatedCount > 0) "Synced live AMFI NAV for $updatedCount fund(s)." else "Could not reach MFapi.in. Check internet.")
    }

    // --- Crypto Wallets & Real-Time Price Sync ---
    fun saveCryptoHolding(holding: CryptoHoldingEntity) = viewModelScope.launch {
        db.cryptoDao().upsert(holding)
        showMessage("${holding.symbol} holding saved.")
        if (preferences.value.enableLiveApiSync) {
            syncLiveCryptoPrices(silentIfEmpty = true)
        }
    }

    fun deleteCryptoHolding(id: Long) = viewModelScope.launch {
        db.cryptoDao().deleteById(id)
        showMessage("Crypto holding removed.")
    }

    fun syncLiveCryptoPrices(silentIfEmpty: Boolean = false) = viewModelScope.launch {
        if (!preferences.value.enableLiveApiSync) {
            if (!silentIfEmpty) showMessage("Live Crypto API Sync is OFF in Settings.")
            return@launch
        }
        val holdings = db.cryptoDao().getAllOnce()
        if (holdings.isEmpty()) {
            if (!silentIfEmpty) showMessage("Add a crypto holding first to track live prices.")
            return@launch
        }
        _isSyncingLivePrices.value = true
        val ids = holdings.map { it.coinId }.distinct()
        LiveMarketApi.fetchCryptoPrices(ids).onSuccess { quotes ->
            val now = System.currentTimeMillis()
            var updated = 0
            for (h in holdings) {
                val q = quotes[h.coinId.lowercase()] ?: continue
                db.cryptoDao().update(
                    h.copy(
                        currentPriceInr = q.priceInr,
                        currentPriceUsd = q.priceUsd,
                        change24hPercent = q.change24hPercent,
                        lastSyncedMillis = now
                    )
                )
                updated++
            }
            showMessage("Live crypto prices updated for $updated holding(s).")
        }.onFailure { err ->
            showMessage("Live price sync failed: ${err.message}")
        }
        _isSyncingLivePrices.value = false
    }

    // --- Salary Members (Self & Family), Salary Ledger, DA Arrears & Extra/Misc Income ---
    fun saveSalaryMember(member: SalaryMemberEntity, previousName: String? = null) = viewModelScope.launch {
        val cleanedName = member.name.trim().ifBlank { "Member" }
        val updated = member.copy(name = cleanedName)
        db.salaryMemberDao().upsert(updated)
        if (!previousName.isNullOrBlank() && previousName != cleanedName) {
            db.salaryDao().renameMember(previousName, cleanedName)
            db.daArrearDao().renameMember(previousName, cleanedName)
            db.extraIncomeDao().renameMember(previousName, cleanedName)
        }
        showMessage("$cleanedName salary profile saved.")
    }

    fun deleteSalaryMember(member: SalaryMemberEntity) = viewModelScope.launch {
        if (member.isDefaultSelf) {
            showMessage("Default Self profile cannot be deleted.")
            return@launch
        }
        db.salaryDao().deleteByMember(member.name)
        db.daArrearDao().deleteByMember(member.name)
        db.extraIncomeDao().deleteByMember(member.name)
        db.salaryMemberDao().deleteById(member.id)
        showMessage("${member.name} removed from Salary Tracker.")
    }

    fun generateSalaryPeriod(
        memberName: String,
        startYear: Int,
        startMonth: Int,
        endYear: Int,
        endMonth: Int,
        startingBasic: Double,
        daPercent: Double,
        hraPercent: Double,
        taAmount: Double,
        medicalAllowance: Double,
        incrementMonth: Int, // 1..12 (e.g. 7 for July)
        incrementPercent: Double
    ) = viewModelScope.launch {
        val existingMap = db.salaryDao().getByMemberOnce(memberName).associateBy { it.year to it.month }
        var curYear = startYear
        var curMonth = startMonth
        var runningBasic = startingBasic
        val toInsert = mutableListOf<SalaryEntryEntity>()
        var safetyCounter = 0

        while ((curYear < endYear || (curYear == endYear && curMonth <= endMonth)) && safetyCounter < 480) {
            val isStart = (curYear == startYear && curMonth == startMonth)
            if (!isStart && curMonth == incrementMonth && incrementPercent > 0.0) {
                runningBasic = (kotlin.math.round((runningBasic * (1.0 + incrementPercent / 100.0)) / 100.0) * 100.0)
            }
            val existing = existingMap[curYear to curMonth]
            if (existing == null) {
                toInsert.add(
                    SalaryEntryEntity(
                        memberName = memberName,
                        year = curYear,
                        month = curMonth,
                        basicPay = runningBasic,
                        daPercent = daPercent,
                        hraPercent = hraPercent,
                        taAmount = taAmount,
                        medicalAllowance = medicalAllowance
                    )
                )
            } else {
                runningBasic = existing.basicPay
            }

            curMonth++
            if (curMonth > 12) {
                curMonth = 1
                curYear++
            }
            safetyCounter++
        }
        if (toInsert.isNotEmpty()) {
            db.salaryDao().upsertAll(toInsert)
        }
        showMessage("Generated ${toInsert.size} salary month(s) for $memberName.")
    }

    fun saveSalaryEntry(entry: SalaryEntryEntity) = viewModelScope.launch {
        db.salaryDao().upsert(entry)
        showMessage("Salary row for ${FinanceCalculators.formatMonthYear(entry.year, entry.month)} saved.")
    }

    fun deleteSalaryEntry(id: Long) = viewModelScope.launch {
        db.salaryDao().deleteById(id)
        showMessage("Salary month deleted.")
    }

    fun bulkUpdateSalaryRates(memberName: String, fromYear: Int, fromMonth: Int, newDa: Double?, newHra: Double?) = viewModelScope.launch {
        if (newDa != null) db.salaryDao().bulkUpdateDaFrom(memberName, fromYear, fromMonth, newDa)
        if (newHra != null) db.salaryDao().bulkUpdateHraFrom(memberName, fromYear, fromMonth, newHra)
        showMessage("Updated $memberName ledger from ${FinanceCalculators.formatMonthYear(fromYear, fromMonth)} onward.")
    }

    fun saveDaArrear(arrear: DaArrearEntity) = viewModelScope.launch {
        db.daArrearDao().upsert(arrear)
        showMessage("DA Arrear record saved.")
    }

    fun deleteDaArrear(id: Long) = viewModelScope.launch {
        db.daArrearDao().deleteById(id)
        showMessage("DA Arrear removed.")
    }

    fun saveExtraIncome(item: ExtraIncomeEntity) = viewModelScope.launch {
        db.extraIncomeDao().upsert(item)
        showMessage("Extra / Misc income saved.")
    }

    fun deleteExtraIncome(id: Long) = viewModelScope.launch {
        db.extraIncomeDao().deleteById(id)
        showMessage("Extra income deleted.")
    }

    fun exportSalaryBundleCsvToUri(uri: Uri, memberName: String?) = viewModelScope.launch {
        runCatching {
            val member = memberName?.let { n -> salaryMembers.value.find { it.name == n } }
            val label = memberName ?: "All Family Combined"
            val sList = if (memberName == null) salaryEntries.value else salaryEntries.value.filter { it.memberName == memberName }
            val aList = if (memberName == null) daArrears.value else daArrears.value.filter { it.memberName == memberName }
            val eList = if (memberName == null) extraIncomes.value else extraIncomes.value.filter { it.memberName == memberName }
            com.example.data.export.ExportImportManager.exportSalaryBundleToCsv(
                context = getApplication(),
                uri = uri,
                member = member,
                memberLabel = label,
                salaries = sList,
                arrears = aList,
                extras = eList
            )
        }.onSuccess { count ->
            showMessage("Exported $count Salary, DA & Misc records with live auto-formulas to CSV.")
        }.onFailure {
            showMessage("Salary CSV export failed: ${it.message}")
        }
    }

    fun importSalaryBundleCsvFromUri(uri: Uri, memberName: String) = viewModelScope.launch {
        runCatching {
            val result = com.example.data.export.ExportImportManager.importSalaryBundleFromCsv(
                context = getApplication(),
                uri = uri,
                targetMemberName = memberName
            )
            val existingSalaries = salaryEntries.value
                .filter { it.memberName.equals(memberName, ignoreCase = true) }
                .associateBy { it.year to it.month }
            val salariesToSave = result.salaries.map { row ->
                val existing = existingSalaries[row.year to row.month]
                if (existing != null) row.copy(id = existing.id, slipImagePath = existing.slipImagePath) else row
            }
            if (salariesToSave.isNotEmpty()) {
                db.salaryDao().upsertAll(salariesToSave)
            }

            val existingArrears = daArrears.value
                .filter { it.memberName.equals(memberName, ignoreCase = true) }
                .associateBy { "${it.eventTitle.trim().lowercase()}|${it.periodLabel.trim().lowercase()}" }
            result.arrears.forEach { a ->
                val key = "${a.eventTitle.trim().lowercase()}|${a.periodLabel.trim().lowercase()}"
                val existing = existingArrears[key]
                db.daArrearDao().upsert(if (existing != null) a.copy(id = existing.id) else a)
            }

            val existingExtras = extraIncomes.value
                .filter { it.memberName.equals(memberName, ignoreCase = true) }
                .associateBy {
                    "${FinanceCalculators.dayKey(it.creditDateMillis)}|${it.amount.toLong()}|${it.description.trim().lowercase()}"
                }
            result.extras.forEach { e ->
                val key = "${FinanceCalculators.dayKey(e.creditDateMillis)}|${e.amount.toLong()}|${e.description.trim().lowercase()}"
                val existing = existingExtras[key]
                db.extraIncomeDao().upsert(if (existing != null) e.copy(id = existing.id) else e)
            }

            if (result.joiningDateMillis > 0L || result.designation.isNotBlank()) {
                val member = salaryMembers.value.find { it.name.equals(memberName, ignoreCase = true) }
                if (member != null) {
                    db.salaryMemberDao().upsert(
                        member.copy(
                            joiningDateMillis = if (member.joiningDateMillis == 0L && result.joiningDateMillis > 0L) result.joiningDateMillis else member.joiningDateMillis,
                            designation = member.designation.ifBlank { result.designation }
                        )
                    )
                }
            }
            Triple(salariesToSave.size, result.arrears.size, result.extras.size)
        }.onSuccess { (salCount, arrCount, extCount) ->
            val total = salCount + arrCount + extCount
            if (total == 0) {
                showMessage("No Salary, DA Arrear, or Extra Income rows found in selected file.")
            } else {
                val parts = buildList {
                    if (salCount > 0) add("$salCount salary month${if (salCount > 1) "s" else ""}")
                    if (arrCount > 0) add("$arrCount DA arrear${if (arrCount > 1) "s" else ""}")
                    if (extCount > 0) add("$extCount misc/extra")
                }.joinToString(", ")
                showMessage("Imported $parts for $memberName.")
            }
        }.onFailure {
            showMessage("Salary CSV import failed: ${it.message}")
        }
    }

    fun exportSalaryBundlePdfToUri(uri: Uri, memberName: String?) = viewModelScope.launch {
        runCatching {
            val member = memberName?.let { n -> salaryMembers.value.find { it.name == n } }
            val label = memberName ?: "All Family Combined"
            val sList = if (memberName == null) salaryEntries.value else salaryEntries.value.filter { it.memberName == memberName }
            val aList = if (memberName == null) daArrears.value else daArrears.value.filter { it.memberName == memberName }
            val eList = if (memberName == null) extraIncomes.value else extraIncomes.value.filter { it.memberName == memberName }
            com.example.data.export.ExportImportManager.exportSalaryBundleToPdf(
                context = getApplication(),
                uri = uri,
                member = member,
                memberLabel = label,
                salaries = sList,
                arrears = aList,
                extras = eList
            )
        }.onSuccess { count ->
            showMessage("Exported $count Salary, DA & Misc records to PDF.")
        }.onFailure {
            showMessage("Salary PDF export failed: ${it.message}")
        }
    }

    // --- Recurring Bills, EMIs & SIPs ---
    fun saveRecurringItem(item: RecurringItemEntity) = viewModelScope.launch {
        db.recurringItemDao().upsert(item)
        showMessage("${item.title} reminder saved.")
    }

    fun toggleRecurringItemActive(item: RecurringItemEntity) = viewModelScope.launch {
        db.recurringItemDao().upsert(item.copy(isActive = !item.isActive))
    }

    fun deleteRecurringItem(id: Long) = viewModelScope.launch {
        db.recurringItemDao().deleteById(id)
        showMessage("Reminder removed.")
    }

    fun logRecurringItemNow(item: RecurringItemEntity) = viewModelScope.launch {
        val txType = if (item.type == "INCOME") "INCOME" else "EXPENSE"
        val tx = TransactionEntity(
            type = txType,
            amount = item.amount,
            category = item.category,
            merchantOrNote = "${item.title} (${item.type})",
            dateMillis = System.currentTimeMillis(),
            accountId = item.accountId,
            profileTag = item.profileTag,
            familyMember = preferences.value.activeFamilyMember.takeIf { it != "All" } ?: "Self"
        )
        db.transactionDao().upsert(tx)
        if (item.accountId > 0L) {
            val delta = if (txType == "INCOME") item.amount else -item.amount
            db.bankAccountDao().adjustBalance(item.accountId, delta)
        }
        db.recurringItemDao().upsert(item.copy(lastLoggedMonthKey = FinanceCalculators.currentMonthKey()))
        showMessage("Logged ${item.title} (${FinanceCalculators.formatInr(item.amount)}) & updated balance.")
    }

    // --- Insurance Policies & Lending ---
    fun saveInsurancePolicy(policy: InsurancePolicyEntity) = viewModelScope.launch {
        db.insuranceDao().upsert(policy)
        showMessage("${policy.insurerName} policy saved to Insurance Vault.")
    }

    fun deleteInsurancePolicy(id: Long) = viewModelScope.launch {
        db.insuranceDao().deleteById(id)
        showMessage("Policy removed.")
    }

    fun saveLendingEntry(entry: LendingEntryEntity) = viewModelScope.launch {
        db.lendingDao().upsert(entry)
        showMessage("Lending record updated.")
    }

    fun deleteLendingEntry(id: Long) = viewModelScope.launch {
        db.lendingDao().deleteById(id)
    }

    // --- AES-256 Encrypted Backup & Restore ---
    fun refreshLocalSnapshots() {
        _localSnapshots.value = VaultCryptoManager.listLocalSnapshots(getApplication())
    }

    fun createLocalEncryptedSnapshot(password: String) = viewModelScope.launch {
        runCatching {
            VaultCryptoManager.saveLocalEncryptedSnapshot(getApplication(), db, password)
        }.onSuccess { info ->
            prefsRepo.recordBackupMetadata(info.sizeBytes, "Local Encrypted Snapshot")
            refreshLocalSnapshots()
            showMessage("AES-256 encrypted snapshot saved (${info.sizeBytes / 1024} KB).")
        }.onFailure {
            showMessage("Encryption failed: ${it.message}")
        }
    }

    fun exportEncryptedBackupToUri(uri: Uri, password: String) = viewModelScope.launch {
        runCatching {
            VaultCryptoManager.exportEncryptedToUri(getApplication(), db, uri, password)
        }.onSuccess { bytes ->
            prefsRepo.recordBackupMetadata(bytes, "Google Drive / External Vault")
            showMessage("AES-256 encrypted backup exported (${bytes / 1024} KB).")
        }.onFailure {
            showMessage("Backup export failed: ${it.message}")
        }
    }

    fun restoreEncryptedFromUri(uri: Uri, password: String) = viewModelScope.launch {
        runCatching {
            VaultCryptoManager.restoreFromUri(getApplication(), db, uri, password)
        }.onSuccess { count ->
            showMessage("Decrypted & restored $count records successfully.")
        }.onFailure {
            showMessage("Restore failed — verify backup password/PIN.")
        }
    }

    fun restoreFromLocalSnapshot(filePath: String, password: String) = viewModelScope.launch {
        runCatching {
            val bytes = withContext(Dispatchers.IO) { File(filePath).readBytes() }
            VaultCryptoManager.restoreFromEncryptedBytes(getApplication(), db, bytes, password)
        }.onSuccess { count ->
            showMessage("Snapshot decrypted & restored ($count records).")
        }.onFailure {
            showMessage("Decryption failed — wrong backup password/PIN.")
        }
    }

    fun deleteLocalSnapshot(filePath: String) {
        File(filePath).delete()
        refreshLocalSnapshots()
        showMessage("Snapshot deleted.")
    }
}
