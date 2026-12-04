package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.local.*
import com.example.domain.FinanceCalculators
import com.example.domain.IndianBanks
import com.example.ui.components.BankLogoBadge
import com.example.ui.components.CleanTabStrip
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.FullBoxThemedDialog
import com.example.ui.components.PortfolioStatementImportDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.*
import com.example.ui.viewmodel.DhanVaultViewModel
import java.util.concurrent.TimeUnit

private enum class WealthSection(val label: String) {
    BANKS("Banks & Wallets"),
    FD_BONDS("FDs & Bonds"),
    CRYPTO("Live Crypto"),
    STOCKS_MF("Stocks, MF & NPS"),
    GOLD_LENDING("Gold & Udhaar")
}

@Composable
fun WealthScreen(viewModel: DhanVaultViewModel) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val bankAccounts by viewModel.bankAccounts.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val investments by viewModel.investments.collectAsStateWithLifecycle()
    val cryptoHoldings by viewModel.cryptoHoldings.collectAsStateWithLifecycle()
    val lendingEntries by viewModel.lendingEntries.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingLivePrices.collectAsStateWithLifecycle()

    val masked = prefs.isPrivacyMasked
    var section by remember { mutableStateOf(WealthSection.BANKS) }
    var cryptoByWallet by remember { mutableStateOf(true) }

    var editingBank by remember { mutableStateOf<BankAccountEntity?>(null) }
    var showAddBank by remember { mutableStateOf(false) }
    var initialBankDialogType by remember { mutableStateOf("SAVINGS") }
    var passbookAccount by remember { mutableStateOf<BankAccountEntity?>(null) }
    var quickAddAccountId by remember { mutableStateOf<Long?>(null) }
    var editingPassbookTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var showBullionRateDialog by remember { mutableStateOf(false) }
    var editingInvestment by remember { mutableStateOf<InvestmentEntity?>(null) }
    var addInvestmentClass by remember { mutableStateOf<String?>(null) }
    var showPortfolioImport by remember { mutableStateOf(false) }
    var editingCrypto by remember { mutableStateOf<CryptoHoldingEntity?>(null) }
    var showAddCrypto by remember { mutableStateOf(false) }
    var showAddLending by remember { mutableStateOf(false) }

    val fdBonds = remember(investments) { investments.filter { it.assetClass == "FD" || it.assetClass == "BOND" } }
    val stocksMfs = remember(investments) {
        investments.filter {
            it.assetClass == "STOCK" ||
                it.assetClass == "MUTUAL_FUND" ||
                it.assetClass == "NPS_TIER_1" ||
                it.assetClass == "NPS_TIER_2"
        }
    }
    val goldRealEstate = remember(investments) { investments.filter { it.assetClass == "GOLD_SILVER" || it.assetClass == "REAL_ESTATE" } }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 96.dp)
    ) {
        // Wealth Hub Tabs (Clean Tab Form)
        item {
            CleanTabStrip(
                tabs = WealthSection.entries.map { it.label },
                selectedIndex = WealthSection.entries.indexOf(section).coerceAtLeast(0),
                onSelect = { section = WealthSection.entries[it] },
                scrollable = true
            )
        }

        when (section) {
            WealthSection.BANKS -> {
                val pureBankBal = bankAccounts.filter { it.accountType == "SAVINGS" || it.accountType == "CURRENT" }.sumOf { it.balance }
                val appWalletBal = bankAccounts.filter { it.accountType == "APP_WALLET" }.sumOf { it.balance }
                val cashBal = bankAccounts.filter { it.accountType == "CASH" }.sumOf { it.balance }
                val totalLiquidBal = pureBankBal + appWalletBal + cashBal
                val totalAnnualBankInterest = bankAccounts.filter { it.accountType == "SAVINGS" }.sumOf {
                    FinanceCalculators.calculateProgressiveInterest(it.balance, it.interestSlabsSpec).annualInterest
                }
                val fdInterestEarned = fdBonds.sumOf {
                    (FinanceCalculators.investmentEffectiveValue(it) - it.investedAmount).coerceAtLeast(0.0)
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("All Liquid Balances (Banks + App Wallets + Cash)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                FinanceCalculators.formatInr(totalLiquidBal, masked),
                                style = MaterialTheme.typography.headlineMedium.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiniBalanceTile("Banks", FinanceCalculators.compactInr(pureBankBal, masked), Modifier.weight(1f))
                                MiniBalanceTile("App Wallets", FinanceCalculators.compactInr(appWalletBal, masked), Modifier.weight(1f))
                                MiniBalanceTile("Cash", FinanceCalculators.compactInr(cashBal, masked), Modifier.weight(1f))
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "Interest Earned — Savings Slabs: ${FinanceCalculators.formatInr(totalAnnualBankInterest, masked)}/yr (${FinanceCalculators.formatInr(totalAnnualBankInterest / 12.0, masked)}/mo)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GainGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "FD / Bond Accrued Interest Earned: ${FinanceCalculators.formatInr(fdInterestEarned, masked)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { initialBankDialogType = "SAVINGS"; showAddBank = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Bank")
                                }
                                FilledTonalButton(
                                    onClick = { initialBankDialogType = "APP_WALLET"; showAddBank = true },
                                    modifier = Modifier.weight(1f).testTag("add_app_wallet_btn"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("App Wallet")
                                }
                            }
                        }
                    }
                }

                if (bankAccounts.isEmpty()) {
                    item {
                        EmptyVaultState(
                            icon = Icons.Rounded.AccountBalance,
                            title = "Track All Bank & App Wallet Balances",
                            subtitle = "Add SBI, HDFC, ICICI, Axis, Kotak, Suryoday SFB, Paytm Wallet, Amazon Pay, PhonePe Wallet, UPI Lite, FASTag & Cash with progressive slab interest.",
                            actionLabel = "Add Bank / Wallet",
                            onAction = { initialBankDialogType = "SAVINGS"; showAddBank = true }
                        )
                    }
                } else {
                    items(bankAccounts, key = { it.id }) { acc ->
                        BankAccountCard(
                            account = acc,
                            masked = masked,
                            onEdit = { editingBank = acc },
                            onOpenPassbook = { passbookAccount = acc }
                        )
                    }
                }
            }

            WealthSection.FD_BONDS -> {
                val totalInvested = fdBonds.sumOf { it.investedAmount }
                val totalCurrent = fdBonds.sumOf { FinanceCalculators.investmentEffectiveValue(it) }
                item {
                    WealthBannerCard(
                        title = "Fixed Deposits & Bonds",
                        primaryValue = FinanceCalculators.formatInr(totalCurrent, masked),
                        subtitle = "Principal: ${FinanceCalculators.formatInr(totalInvested, masked)} • Accrued Gain: ${FinanceCalculators.formatInr(totalCurrent - totalInvested, masked)}",
                        actionLabel = "Add FD / Bond",
                        onAction = { addInvestmentClass = "FD" }
                    )
                }
                if (fdBonds.isEmpty()) {
                    item {
                        EmptyVaultState(
                            icon = Icons.Rounded.AssuredWorkload,
                            title = "Track FDs & Bonds Where Held",
                            subtitle = "Record which bank holds each Fixed Deposit or Bond, interest rate %, compounding frequency, maturity value, and nominee.",
                            actionLabel = "Add FD / Bond",
                            onAction = { addInvestmentClass = "FD" }
                        )
                    }
                } else {
                    items(fdBonds, key = { it.id }) { inv ->
                        FdBondCard(
                            inv = inv,
                            linkedAccount = bankAccounts.find { it.id == inv.linkedBankAccountId },
                            masked = masked,
                            onEdit = { editingInvestment = inv }
                        )
                    }
                }
            }

            WealthSection.CRYPTO -> {
                val cryptoInvested = cryptoHoldings.sumOf { it.quantity * it.avgBuyPriceInr }
                val cryptoCurrent = cryptoHoldings.sumOf {
                    val p = if (it.currentPriceInr > 0) it.currentPriceInr else it.avgBuyPriceInr
                    it.quantity * p
                }
                val pnl = cryptoCurrent - cryptoInvested
                val pnlPct = if (cryptoInvested > 0) (pnl / cryptoInvested) * 100.0 else 0.0

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Crypto Portfolio (Live INR / USD)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        FinanceCalculators.formatInr(cryptoCurrent, masked),
                                        style = MaterialTheme.typography.headlineMedium.merge(TabularNumberStyle),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                StatusPill(
                                    text = "${if (pnl >= 0) "+" else ""}${"%.1f".format(pnlPct)}%",
                                    color = if (pnl >= 0) GainGreen else LossRed
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showAddCrypto = true },
                                    modifier = Modifier.weight(1f).testTag("add_crypto_btn"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Coin")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.syncLiveCryptoPrices() },
                                    enabled = !isSyncing,
                                    modifier = Modifier.weight(1f).testTag("sync_crypto_btn"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Text("Live Prices")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = cryptoByWallet, onClick = { cryptoByWallet = true }, label = { Text("By Wallet") })
                                FilterChip(selected = !cryptoByWallet, onClick = { cryptoByWallet = false }, label = { Text("By Coin") })
                            }
                        }
                    }
                }

                if (cryptoHoldings.isEmpty()) {
                    item {
                        EmptyVaultState(
                            icon = Icons.Rounded.CurrencyBitcoin,
                            title = "Real-Time Crypto Wallet Tracker",
                            subtitle = "Track MetaMask, Trust Wallet, Ledger, Binance, CoinDCX, or watch-only public addresses with live INR & USD prices and 24h changes.",
                            actionLabel = "Add Crypto Holding",
                            onAction = { showAddCrypto = true }
                        )
                    }
                } else if (cryptoByWallet) {
                    val byWallet = cryptoHoldings.groupBy { it.walletName }
                    items(byWallet.entries.toList()) { (wallet, list) ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "$wallet (${list.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            list.forEach { holding ->
                                CryptoHoldingCard(holding = holding, masked = masked, onEdit = { editingCrypto = holding })
                            }
                        }
                    }
                } else {
                    items(cryptoHoldings, key = { it.id }) { holding ->
                        CryptoHoldingCard(holding = holding, masked = masked, onEdit = { editingCrypto = holding })
                    }
                }
            }

            WealthSection.STOCKS_MF -> {
                val invested = stocksMfs.sumOf { it.investedAmount }
                val current = stocksMfs.sumOf { FinanceCalculators.investmentEffectiveValue(it) }
                val stockTotal = stocksMfs.filter { it.assetClass == "STOCK" }.sumOf { FinanceCalculators.investmentEffectiveValue(it) }
                val mfTotal = stocksMfs.filter { it.assetClass == "MUTUAL_FUND" }.sumOf { FinanceCalculators.investmentEffectiveValue(it) }
                val npsTotal = stocksMfs.filter { it.assetClass == "NPS_TIER_1" || it.assetClass == "NPS_TIER_2" }.sumOf { FinanceCalculators.investmentEffectiveValue(it) }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Stocks, Mutual Funds & NPS (Tier I & II)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                FinanceCalculators.formatInr(current, masked),
                                style = MaterialTheme.typography.headlineMedium.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Invested: ${FinanceCalculators.formatInr(invested, masked)} • P&L: ${FinanceCalculators.formatInr(current - invested, masked)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (current >= invested) GainGreen else LossRed
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiniBalanceTile("Stocks", FinanceCalculators.compactInr(stockTotal, masked), Modifier.weight(1f))
                                MiniBalanceTile("Mutual Funds", FinanceCalculators.compactInr(mfTotal, masked), Modifier.weight(1f))
                                MiniBalanceTile("NPS I & II", FinanceCalculators.compactInr(npsTotal, masked), Modifier.weight(1f))
                            }

                            // Primary Statement Importer CTA (CDSL, NSDL, MFCentral, Broker — CSV / Excel / PDF)
                            Button(
                                onClick = { showPortfolioImport = true },
                                modifier = Modifier.fillMaxWidth().testTag("import_portfolio_statement_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import CDSL / NSDL / MFCentral (CSV, Excel, PDF)", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = { addInvestmentClass = "NPS_TIER_1" },
                                    modifier = Modifier.weight(1f).testTag("add_nps_manual_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add NPS", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { addInvestmentClass = "MUTUAL_FUND" },
                                    modifier = Modifier.weight(1f).testTag("add_manual_stock_mf_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                                ) {
                                    Text("Manual", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { viewModel.syncMutualFundNavs() },
                                    enabled = !isSyncing,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("NAV", maxLines = 1)
                                }
                            }
                        }
                    }
                }
                if (stocksMfs.isEmpty()) {
                    item {
                        EmptyVaultState(
                            icon = Icons.Rounded.UploadFile,
                            title = "Import Your Portfolio Automatically",
                            subtitle = "Upload CDSL CAS, NSDL e-CAS, MFCentral, or Broker statements in CSV, Excel (.xlsx/.xls), or PDF (password supported) — or add NPS Tier I & II manually.",
                            actionLabel = "Import CSV / Excel / PDF",
                            onAction = { showPortfolioImport = true }
                        )
                    }
                } else {
                    items(stocksMfs, key = { it.id }) { inv ->
                        EquityMfCard(inv = inv, masked = masked, onEdit = { editingInvestment = inv })
                    }
                }
            }

            WealthSection.GOLD_LENDING -> {
                val goldGrams = goldRealEstate
                    .filter { it.assetClass == "GOLD_SILVER" && !it.name.contains("silver", ignoreCase = true) }
                    .sumOf { it.units }
                val silverGrams = goldRealEstate
                    .filter { it.assetClass == "GOLD_SILVER" && it.name.contains("silver", ignoreCase = true) }
                    .sumOf { it.units }
                val estimatedGoldVal = if (prefs.gold24kPer10g > 0.0 && goldGrams > 0.0) (goldGrams / 10.0) * prefs.gold24kPer10g else 0.0
                val estimatedSilverVal = if (prefs.silverPerKg > 0.0 && silverGrams > 0.0) (silverGrams / 1000.0) * prefs.silverPerKg else 0.0

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Diamond, contentDescription = null, tint = WarningAmber)
                                    Column {
                                        Text("Gold & Silver Bullion Rates", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            if (prefs.bullionUpdatedMillis > 0L)
                                                "${prefs.bullionCity} • Updated ${FinanceCalculators.formatDateDdMmYyyy(prefs.bullionUpdatedMillis)}"
                                            else "${prefs.bullionCity} • Enter your city bullion rates",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                FilledTonalButton(
                                    onClick = { showBullionRateDialog = true },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("update_bullion_rates_btn")
                                ) {
                                    Text("Update Rates", style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiniBalanceTile(
                                    "24K Gold / 10g",
                                    if (prefs.gold24kPer10g > 0.0) FinanceCalculators.formatInr(prefs.gold24kPer10g, masked) else "Not set",
                                    Modifier.weight(1f)
                                )
                                MiniBalanceTile(
                                    "22K Gold / 10g",
                                    if (prefs.gold22kPer10g > 0.0) FinanceCalculators.formatInr(prefs.gold22kPer10g, masked) else "Not set",
                                    Modifier.weight(1f)
                                )
                                MiniBalanceTile(
                                    "Silver / 1kg",
                                    if (prefs.silverPerKg > 0.0) FinanceCalculators.formatInr(prefs.silverPerKg, masked) else "Not set",
                                    Modifier.weight(1f)
                                )
                            }

                            if (estimatedGoldVal > 0.0 || estimatedSilverVal > 0.0) {
                                Surface(
                                    color = WarningAmber.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Tracked Bullion Valuation (${goldGrams.toInt()}g Au${if (silverGrams > 0) " • ${silverGrams.toInt()}g Ag" else ""})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            FinanceCalculators.formatInr(estimatedGoldVal + estimatedSilverVal, masked),
                                            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                            fontWeight = FontWeight.Bold,
                                            color = GainGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { addInvestmentClass = "GOLD_SILVER" }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Text("Add Gold / Property")
                        }
                        OutlinedButton(onClick = { showAddLending = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Text("Add Udhaar / IOU")
                        }
                    }
                }
                if (goldRealEstate.isEmpty() && lendingEntries.isEmpty()) {
                    item {
                        EmptyVaultState(
                            icon = Icons.Rounded.Diamond,
                            title = "Gold, Real Estate & Personal Lending",
                            subtitle = "Track 24K/22K Gold & Silver holdings, rental real estate, and personal money lent or borrowed with partial repayments."
                        )
                    }
                } else {
                    items(goldRealEstate, key = { it.id }) { inv ->
                        EquityMfCard(inv = inv, masked = masked, onEdit = { editingInvestment = inv })
                    }
                    items(lendingEntries, key = { "lend_${it.id}" }) { lend ->
                        LendingRowCard(
                            entry = lend,
                            masked = masked,
                            onDelete = { viewModel.deleteLendingEntry(lend.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddBank || editingBank != null) {
        AddEditBankDialog(
            existing = editingBank,
            initialAccountType = initialBankDialogType,
            defaultProfile = prefs.activeProfile.takeIf { it != "All" } ?: "Personal",
            defaultMember = prefs.activeFamilyMember.takeIf { it != "All" } ?: "Self",
            onSave = { viewModel.saveBankAccount(it); showAddBank = false; editingBank = null },
            onDelete = { viewModel.deleteBankAccount(it); editingBank = null },
            onDismiss = { showAddBank = false; editingBank = null }
        )
    }

    if (addInvestmentClass != null || editingInvestment != null) {
        AddEditInvestmentDialog(
            initialClass = editingInvestment?.assetClass ?: (addInvestmentClass ?: "FD"),
            existing = editingInvestment,
            bankAccounts = bankAccounts,
            defaultProfile = prefs.activeProfile.takeIf { it != "All" } ?: "Personal",
            defaultMember = prefs.activeFamilyMember.takeIf { it != "All" } ?: "Self",
            onSave = { viewModel.saveInvestment(it); addInvestmentClass = null; editingInvestment = null },
            onDelete = { viewModel.deleteInvestment(it); editingInvestment = null },
            onDismiss = { addInvestmentClass = null; editingInvestment = null }
        )
    }

    if (showAddCrypto || editingCrypto != null) {
        AddEditCryptoDialog(
            existing = editingCrypto,
            defaultProfile = prefs.activeProfile.takeIf { it != "All" } ?: "Personal",
            defaultMember = prefs.activeFamilyMember.takeIf { it != "All" } ?: "Self",
            onSave = { viewModel.saveCryptoHolding(it); showAddCrypto = false; editingCrypto = null },
            onDelete = { viewModel.deleteCryptoHolding(it); editingCrypto = null },
            onDismiss = { showAddCrypto = false; editingCrypto = null }
        )
    }

    if (showAddLending) {
        AddLendingDialog(
            onSave = { viewModel.saveLendingEntry(it); showAddLending = false },
            onDismiss = { showAddLending = false }
        )
    }

    if (showPortfolioImport) {
        PortfolioStatementImportDialog(
            viewModel = viewModel,
            masked = masked,
            onDismiss = { showPortfolioImport = false }
        )
    }

    passbookAccount?.let { acc ->
        val freshAcc = bankAccounts.find { it.id == acc.id } ?: acc
        AccountPassbookDialog(
            account = freshAcc,
            allTransactions = transactions,
            masked = masked,
            onAddTransactionForAccount = {
                quickAddAccountId = freshAcc.id
            },
            onEditTransaction = { tx ->
                editingPassbookTx = tx
            },
            onDismiss = { passbookAccount = null }
        )
    }

    if (quickAddAccountId != null || editingPassbookTx != null) {
        AddEditTransactionDialog(
            existing = editingPassbookTx,
            accounts = bankAccounts,
            pastTransactions = transactions.filter { it.dateMillis >= prefs.suggestionClearedAtMillis },
            enableSuggestions = prefs.enableAutoSuggestions,
            defaultProfile = prefs.activeProfile.takeIf { it != "All" } ?: "Personal",
            defaultMember = prefs.activeFamilyMember.takeIf { it != "All" } ?: "Self",
            viewModel = viewModel,
            preselectedAccountId = quickAddAccountId,
            onDismiss = {
                quickAddAccountId = null
                editingPassbookTx = null
            }
        )
    }

    if (showBullionRateDialog) {
        var city by remember { mutableStateOf(prefs.bullionCity) }
        var g24 by remember { mutableStateOf(prefs.gold24kPer10g.takeIf { it > 0 }?.toString() ?: "") }
        var g22 by remember { mutableStateOf(prefs.gold22kPer10g.takeIf { it > 0 }?.toString() ?: "") }
        var sil by remember { mutableStateOf(prefs.silverPerKg.takeIf { it > 0 }?.toString() ?: "") }

        FullBoxThemedDialog(
            title = "Update Gold & Silver Rates",
            subtitle = "Enter your local jeweller or IBJA rates for bullion valuation",
            onDismiss = { showBullionRateDialog = false },
            confirmLabel = "Save Rates",
            onConfirm = {
                viewModel.saveBullionRates(
                    city = city,
                    gold24k10g = g24.toDoubleOrNull() ?: 0.0,
                    gold22k10g = g22.toDoubleOrNull() ?: 0.0,
                    silverKg = sil.toDoubleOrNull() ?: 0.0
                )
                showBullionRateDialog = false
            }
        ) {
            Text("City", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(FinanceCalculators.bullionCities) { c ->
                    FilterChip(selected = city == c, onClick = { city = c }, label = { Text(c) })
                }
            }
            OutlinedTextField(
                value = g24,
                onValueChange = { g24 = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("24K Gold per 10g (${FinanceCalculators.activeCurrencySymbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = g22,
                onValueChange = { g22 = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("22K Gold per 10g (${FinanceCalculators.activeCurrencySymbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = sil,
                onValueChange = { sil = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("Silver per 1kg (${FinanceCalculators.activeCurrencySymbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun WealthBannerCard(
    title: String,
    primaryValue: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(primaryValue, style = MaterialTheme.typography.headlineMedium.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
                }
                Button(onClick = onAction, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(actionLabel)
                }
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/**
 * Displays the official-style Bank Logo Badge prominently ABOVE the bank account card,
 * along with balance, multi-tier progressive interest slab breakdown, effective yield %,
 * and low-yield idle surplus detector.
 */
@Composable
private fun BankAccountCard(
    account: BankAccountEntity,
    masked: Boolean,
    onEdit: () -> Unit,
    onOpenPassbook: () -> Unit
) {
    val preset = IndianBanks.findByCode(account.bankCode)
    val prog = remember(account.balance, account.interestSlabsSpec) {
        FinanceCalculators.calculateProgressiveInterest(account.balance, account.interestSlabsSpec)
    }
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Bank logo ribbon positioned prominently above the account card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            BankLogoBadge(
                bankCode = account.bankCode,
                bankName = account.bankName,
                size = 34.dp,
                showNameChip = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = onOpenPassbook,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                    modifier = Modifier.testTag("passbook_btn_${account.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.MenuBook,
                            contentDescription = "Open passbook",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "Passbook",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                StatusPill(account.familyMember, MaterialTheme.colorScheme.primary)
                if (account.accountType == "CREDIT_CARD") {
                    val util = if (account.creditLimit > 0) ((account.balance / account.creditLimit) * 100).toInt() else 0
                    StatusPill("Util $util%", if (util > 30) LossRed else GainGreen)
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth().clickable { onEdit() },
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.2.dp, Color(preset.primaryHex).copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account.accountLabel + if (account.last4Digits.isNotBlank()) " •••• ${account.last4Digits}" else "",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${account.accountType} • ${account.profileTag}" +
                                if (account.nomineeName.isNotBlank()) " • Nominee: ${account.nomineeName}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val detailMeta = buildList {
                            if (account.accountNumber.isNotBlank()) {
                                val shownAcc = if (masked && account.accountNumber.length > 4) {
                                    "••••${account.accountNumber.takeLast(4)}"
                                } else account.accountNumber
                                add("A/c: $shownAcc")
                            }
                            if (account.ifscCode.isNotBlank()) add("IFSC: ${account.ifscCode}")
                            if (account.walletMobileNumber.isNotBlank()) {
                                val shownMob = if (masked && account.walletMobileNumber.length > 4) {
                                    "••••••${account.walletMobileNumber.takeLast(4)}"
                                } else account.walletMobileNumber
                                add("Mob: $shownMob")
                            }
                            if (account.upiId.isNotBlank()) add("UPI: ${account.upiId}")
                        }
                        if (detailMeta.isNotEmpty()) {
                            Text(
                                text = detailMeta.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = FinanceCalculators.formatInr(account.balance, masked),
                            style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold
                        )
                        if (account.accountType == "SAVINGS") {
                            Text(
                                text = "Eff. ${"%.2f".format(prog.effectiveRatePercent)}% p.a.",
                                style = MaterialTheme.typography.labelSmall,
                                color = GainGreen
                            )
                        }
                    }
                }

                if (account.accountType == "SAVINGS") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Interest: ${FinanceCalculators.formatInr(prog.annualInterest, masked)}/yr • ${FinanceCalculators.formatInr(prog.monthlyInterest, masked)}/mo",
                                    style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Toggle progressive interest slabs",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Slabs: ${FinanceCalculators.formatSlabsSummary(account.interestSlabsSpec)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (expanded && prog.slabBreakdown.isNotEmpty()) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                prog.slabBreakdown.forEach { (slabLbl, amtInSlab, slabInt) ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(slabLbl, style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            "${FinanceCalculators.compactInr(amtInSlab, masked)} → +${FinanceCalculators.formatInr(slabInt, masked)}/yr",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GainGreen
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (prog.isLowYieldIdleAlert) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.TipsAndUpdates, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                            Text(
                                "Idle Cash Tip: Yield <3.5% on ₹1L+. Consider moving surplus to high-yield FD or Bond.",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarningAmber
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FdBondCard(
    inv: InvestmentEntity,
    linkedAccount: BankAccountEntity?,
    masked: Boolean,
    onEdit: () -> Unit
) {
    val (maturityVal, currentAccrued) = remember(inv) {
        FinanceCalculators.calculateMaturityValue(
            inv.investedAmount, inv.interestRate, inv.compoundingFrequency,
            inv.startDateMillis, inv.maturityDateMillis
        )
    }
    val daysToMature = if (inv.maturityDateMillis > System.currentTimeMillis()) {
        TimeUnit.MILLISECONDS.toDays(inv.maturityDateMillis - System.currentTimeMillis())
    } else 0L

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BankLogoBadge(
                bankCode = inv.bankOrInstitutionCode,
                bankName = inv.bankOrInstitutionName,
                size = 32.dp,
                showNameChip = true
            )
            StatusPill(
                text = if (inv.assetClass == "BOND") "BOND • ${inv.interestRate}%" else "FD • ${inv.interestRate}%",
                color = GoldAccent
            )
        }
        Card(
            modifier = Modifier.fillMaxWidth().clickable { onEdit() },
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(inv.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            buildString {
                                append("Held at ${inv.bankOrInstitutionName}")
                                if (linkedAccount != null) append(" (${linkedAccount.accountLabel})")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            FinanceCalculators.formatInr(currentAccrued, masked),
                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Maturity: ${FinanceCalculators.formatInr(maturityVal, masked)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GainGreen
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Start: ${FinanceCalculators.formatDateDdMmYyyy(inv.startDateMillis)} • ${inv.compoundingFrequency}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (inv.maturityDateMillis > 0L) {
                        Text(
                            "Matures ${FinanceCalculators.formatDateDdMmYyyy(inv.maturityDateMillis)} (${daysToMature}d)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (daysToMature in 1..30) WarningAmber else MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Principal: ${FinanceCalculators.compactInr(inv.investedAmount, masked)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Interest Earned: +${FinanceCalculators.formatInr((currentAccrued - inv.investedAmount).coerceAtLeast(0.0), masked)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = GainGreen
                    )
                }
                if (inv.nomineeName.isNotBlank()) {
                    Text(
                        "Nominee: ${inv.nomineeName} (${inv.nomineeRelation.ifBlank { "Registered" }}) • Holder: ${inv.familyMember}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniBalanceTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun CryptoHoldingCard(
    holding: CryptoHoldingEntity,
    masked: Boolean,
    onEdit: () -> Unit
) {
    val liveInr = if (holding.currentPriceInr > 0) holding.currentPriceInr else holding.avgBuyPriceInr
    val curVal = holding.quantity * liveInr
    val cost = holding.quantity * holding.avgBuyPriceInr
    val pnl = curVal - cost
    val changeColor = if (holding.change24hPercent >= 0) GainGreen else LossRed

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onEdit() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(VioletCrypto.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(holding.symbol.take(4), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = VioletCrypto)
                    }
                    Column {
                        Text("${holding.coinName} (${holding.symbol})", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${holding.quantity} ${holding.symbol} • ${holding.walletName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        FinanceCalculators.formatInr(curVal, masked),
                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "24h: ${if (holding.change24hPercent >= 0) "+" else ""}${"%.2f".format(holding.change24hPercent)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = changeColor
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Live: ${FinanceCalculators.formatInr(liveInr, masked)}" +
                        if (holding.currentPriceUsd > 0) " ($${"%.2f".format(holding.currentPriceUsd)})" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "P&L: ${if (pnl >= 0) "+" else ""}${FinanceCalculators.compactInr(pnl, masked)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pnl >= 0) GainGreen else LossRed
                )
            }
            if (holding.publicAddress.isNotBlank()) {
                Text(
                    "Watch-only: ${holding.publicAddress.take(12)}...${holding.publicAddress.takeLast(6)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun EquityMfCard(inv: InvestmentEntity, masked: Boolean, onEdit: () -> Unit) {
    val curVal = FinanceCalculators.investmentEffectiveValue(inv)
    val pnl = curVal - inv.investedAmount
    val pct = if (inv.investedAmount > 0) (pnl / inv.investedAmount) * 100.0 else 0.0
    val badgeLabel = when (inv.assetClass) {
        "MUTUAL_FUND" -> "MUTUAL FUND"
        "NPS_TIER_1" -> "NPS TIER I"
        "NPS_TIER_2" -> "NPS TIER II"
        "GOLD_SILVER" -> "GOLD / SILVER"
        "REAL_ESTATE" -> "REAL ESTATE"
        else -> inv.assetClass.replace('_', ' ')
    }
    val badgeColor = when (inv.assetClass) {
        "MUTUAL_FUND" -> MaterialTheme.colorScheme.primary
        "NPS_TIER_1", "NPS_TIER_2" -> GoldAccent
        "STOCK" -> VioletCrypto
        else -> MaterialTheme.colorScheme.secondary
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onEdit() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(badgeLabel, badgeColor)
                        if (inv.tickerOrSchemeCode.isNotBlank()) {
                            Text(
                                text = inv.tickerOrSchemeCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(inv.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        buildString {
                            append(inv.bankOrInstitutionName)
                            if (inv.units > 0.0) {
                                val uStr = "%.3f".format(inv.units).trimEnd('0').trimEnd('.')
                                append(" • $uStr units")
                            }
                            if (inv.investedAmount > 0.0) {
                                append(" • Inv ${FinanceCalculators.compactInr(inv.investedAmount, masked)}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(FinanceCalculators.formatInr(curVal, masked), style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
                    Text(
                        "${if (pnl >= 0) "+" else ""}${"%.1f".format(pct)}% (${FinanceCalculators.compactInr(pnl, masked)})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (pnl >= 0) GainGreen else LossRed
                    )
                }
            }
            if (inv.monthlySipAmount > 0) {
                Text(
                    text = if (inv.assetClass.startsWith("NPS_")) {
                        "Monthly NPS Contribution: ${FinanceCalculators.formatInr(inv.monthlySipAmount, masked)}"
                    } else {
                        "Monthly SIP: ${FinanceCalculators.formatInr(inv.monthlySipAmount, masked)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (inv.monthlyRentalIncome > 0) {
                Text("Rental Yield: ${FinanceCalculators.formatInr(inv.monthlyRentalIncome, masked)}/mo", style = MaterialTheme.typography.labelSmall, color = GainGreen)
            }
            if (inv.notes.isNotBlank()) {
                Text(inv.notes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun LendingRowCard(entry: LendingEntryEntity, masked: Boolean, onDelete: () -> Unit) {
    val outstanding = (entry.principalAmount - entry.repaidAmount).coerceAtLeast(0.0)
    val isLent = entry.type == "LENT"
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${entry.personName} (${if (isLent) "Lent" else "Borrowed"})", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Principal: ${FinanceCalculators.formatInr(entry.principalAmount, masked)} • Repaid: ${FinanceCalculators.formatInr(entry.repaidAmount, masked)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (entry.interestRate > 0) {
                    val unit = if (entry.isRupeesPer100Mode) "₹/₹100/mo" else "% p.a."
                    Text("Rate: ${entry.interestRate} $unit", style = MaterialTheme.typography.labelSmall, color = GoldAccent)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    FinanceCalculators.formatInr(outstanding, masked),
                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                    color = if (isLent) GainGreen else LossRed,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete lending entry", tint = LossRed)
                }
            }
        }
    }
}
