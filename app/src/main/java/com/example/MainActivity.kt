package com.example

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.preferences.AppFontOption
import com.example.data.preferences.ThemeMode
import com.example.data.security.BiometricAuthHelper
import com.example.domain.FinanceCalculators
import com.example.ui.components.CleanTabStrip
import com.example.ui.components.CreatorAttributionFooter
import com.example.ui.screens.*
import com.example.ui.theme.DhanVaultTheme
import com.example.ui.viewmodel.DhanVaultViewModel
import kotlinx.coroutines.launch

private enum class MainTab(
    val labelRes: Int,
    val subtitle: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    LEDGER(R.string.tab_ledger, "All Balances, Net Worth & Analytics", Icons.Rounded.Home, Icons.Outlined.Home),
    EXPENSES(R.string.tab_expenses, "Daily / Monthly / Yearly & Bills", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    WEALTH(R.string.tab_wealth, "Banks, App Wallets, FDs & Gold", Icons.Rounded.AccountBalance, Icons.Outlined.AccountBalance),
    SALARY(R.string.tab_salary, "Self & Family Salary, DA & Misc", Icons.Rounded.Payments, Icons.Outlined.Payments),
    VAULT(R.string.tab_vault, "Insurance, Interest & EMI Tools", Icons.Rounded.HealthAndSafety, Icons.Outlined.HealthAndSafety),
    SETTINGS(R.string.tab_settings, "Currency, Themes & Drive Backup", Icons.Rounded.Tune, Icons.Outlined.Tune)
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: DhanVaultViewModel = viewModel()
            DhanVaultApp(activity = this, viewModel = viewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DhanVaultApp(activity: FragmentActivity, viewModel: DhanVaultViewModel) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val biometricAvailable = remember(activity) { BiometricAuthHelper.isBiometricAvailable(activity) }

    // Synchronize active currency immediately before composing screens
    FinanceCalculators.setCurrency(prefs.currencyCode)

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val leftDrawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val rightDrawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    val allDrawerTabs = remember(prefs.enableSalaryModule, prefs.enableInsuranceVault, prefs.enableCalculators) {
        buildList {
            add(MainTab.LEDGER)
            add(MainTab.EXPENSES)
            add(MainTab.WEALTH)
            if (prefs.enableSalaryModule) add(MainTab.SALARY)
            if (prefs.enableInsuranceVault || prefs.enableCalculators) add(MainTab.VAULT)
            add(MainTab.SETTINGS)
        }
    }
    // Keep Bottom Navigation Bar clean with max 5 primary tabs; Settings is 1-tap in Left Drawer, Top Bar & Right Drawer
    val bottomBarTabs = remember(allDrawerTabs) {
        allDrawerTabs.filter { it != MainTab.SETTINGS }.take(5)
    }

    var currentTab by remember { mutableStateOf(MainTab.LEDGER) }
    var settingsStartTab by remember { mutableIntStateOf(0) }
    var showQuickAddTx by remember { mutableStateOf(false) }

    BackHandler(enabled = leftDrawerState.isOpen || rightDrawerState.isOpen || currentTab != MainTab.LEDGER) {
        when {
            leftDrawerState.isOpen -> scope.launch { leftDrawerState.close() }
            rightDrawerState.isOpen -> scope.launch { rightDrawerState.close() }
            currentTab != MainTab.LEDGER -> currentTab = MainTab.LEDGER
        }
    }

    LaunchedEffect(allDrawerTabs) {
        if (currentTab !in allDrawerTabs) currentTab = MainTab.LEDGER
    }

    LaunchedEffect(prefs.enableQuickTools) {
        if (!prefs.enableQuickTools && rightDrawerState.isOpen) {
            rightDrawerState.close()
        }
    }

    DhanVaultTheme(
        themeMode = prefs.themeMode,
        accentColor = Color(prefs.accentColorArgb),
        fontOption = prefs.fontOption
    ) {
        if (prefs.isAppLockEnabled && !isUnlocked) {
            PinLockScreen(
                biometricAvailable = biometricAvailable,
                biometricEnabled = prefs.isBiometricEnabled,
                onBiometricUnlockClick = {
                    BiometricAuthHelper.authenticate(
                        activity = activity,
                        onSuccess = { viewModel.unlockWithBiometric() },
                        onError = { msg -> viewModel.showMessage(msg) }
                    )
                },
                onVerifyPin = { viewModel.verifyPin(it) }
            )
            return@DhanVaultTheme
        }

        // Top-Left Primary Navigation Drawer
        ModalNavigationDrawer(
            drawerState = leftDrawerState,
            gesturesEnabled = !rightDrawerState.isOpen,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.widthIn(min = 285.dp, max = 320.dp),
                    drawerContainerColor = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Brand header
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = stringResource(R.string.app_name),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2
                                        )
                                        Text(
                                            text = "Profile: ${prefs.activeProfile} • ${prefs.fontOption.displayName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Navigation",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )

                            allDrawerTabs.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationDrawerItem(
                                    label = {
                                        Column {
                                            Text(stringResource(tab.labelRes), fontWeight = FontWeight.SemiBold)
                                            Text(
                                                tab.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    selected = selected,
                                    onClick = {
                                        if (tab == MainTab.SETTINGS) settingsStartTab = 0
                                        currentTab = tab
                                        scope.launch { leftDrawerState.close() }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = null
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        CreatorAttributionFooter()
                    }
                }
            }
        ) {
            // Top-Right Quick Controls Drawer (RTL layout trick keeps standard M3 ModalNavigationDrawer smooth & crash-free)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                ModalNavigationDrawer(
                    drawerState = rightDrawerState,
                    gesturesEnabled = prefs.enableQuickTools && !leftDrawerState.isOpen,
                    drawerContent = {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            ModalDrawerSheet(
                                modifier = Modifier.widthIn(min = 285.dp, max = 320.dp),
                                drawerContainerColor = MaterialTheme.colorScheme.surface
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "Quick Controls",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            IconButton(onClick = { scope.launch { rightDrawerState.close() } }) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Close quick drawer")
                                            }
                                        }

                                        // Quick Actions
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(16.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text("Quick Actions", style = MaterialTheme.typography.labelLarge)
                                                Button(
                                                    onClick = {
                                                        currentTab = MainTab.EXPENSES
                                                        scope.launch { rightDrawerState.close() }
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Quick Log Expense")
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        settingsStartTab = 1
                                                        currentTab = MainTab.SETTINGS
                                                        scope.launch { rightDrawerState.close() }
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Google Drive Backup / Restore")
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        viewModel.syncLiveCryptoPrices()
                                                        scope.launch { rightDrawerState.close() }
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Sync Live Crypto Prices")
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("Privacy Hide (${FinanceCalculators.activeCurrencySymbol} •••••)", style = MaterialTheme.typography.bodyMedium)
                                                    Switch(
                                                        checked = prefs.isPrivacyMasked,
                                                        onCheckedChange = { viewModel.togglePrivacyMode() }
                                                    )
                                                }
                                            }
                                        }

                                        // Quick Currency Setting
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            val curOpt = FinanceCalculators.activeCurrencyOption(prefs.currencyCode)
                                            Text("Currency (${curOpt.displayLabel})", style = MaterialTheme.typography.labelLarge)
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                items(FinanceCalculators.supportedCurrencies) { opt ->
                                                    FilterChip(
                                                        selected = prefs.currencyCode.equals(opt.code, ignoreCase = true),
                                                        onClick = { viewModel.setCurrencyCode(opt.code) },
                                                        label = { Text("${opt.symbol} ${opt.code}", style = MaterialTheme.typography.labelSmall) }
                                                    )
                                                }
                                            }
                                        }

                                        // Theme Mode Tabs
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                                            CleanTabStrip(
                                                tabs = listOf("Light", "Dark", "AMOLED"),
                                                selectedIndex = ThemeMode.entries.indexOf(prefs.themeMode).coerceAtLeast(0),
                                                onSelect = { viewModel.setThemeMode(ThemeMode.entries[it]) },
                                                scrollable = false
                                            )
                                        }

                                        // Font Selector
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("Font Family", style = MaterialTheme.typography.labelLarge)
                                            AppFontOption.entries.forEach { font ->
                                                val selected = prefs.fontOption == font
                                                NavigationDrawerItem(
                                                    label = { Text(font.displayName, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                                                    selected = selected,
                                                    onClick = { viewModel.setFontOption(font) },
                                                    icon = {
                                                        Icon(
                                                            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Outlined.FontDownload,
                                                            contentDescription = null
                                                        )
                                                    },
                                                    modifier = Modifier.height(44.dp),
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                            }
                                        }

                                        // Profile Filter
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("Profile Filter", style = MaterialTheme.typography.labelLarge)
                                            CleanTabStrip(
                                                tabs = FinanceCalculators.profiles,
                                                selectedIndex = FinanceCalculators.profiles.indexOf(prefs.activeProfile).coerceAtLeast(0),
                                                onSelect = { viewModel.setActiveProfile(FinanceCalculators.profiles[it]) },
                                                scrollable = true
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                ) {
                    // Restore standard LTR for all main app screens
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val useRail = maxWidth >= 700.dp

                            Scaffold(
                                modifier = Modifier.fillMaxSize(),
                                contentWindowInsets = WindowInsets.safeDrawing,
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                topBar = {
                                    TopAppBar(
                                        navigationIcon = {
                                            IconButton(
                                                onClick = { scope.launch { leftDrawerState.open() } },
                                                modifier = Modifier.testTag("open_left_drawer_btn")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Menu,
                                                    contentDescription = stringResource(R.string.open_left_drawer_desc)
                                                )
                                            }
                                        },
                                        title = {
                                            Column {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(9.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary)
                                                    )
                                                    Text(
                                                        text = stringResource(R.string.app_name),
                                                        style = MaterialTheme.typography.titleLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    text = buildString {
                                                        append(stringResource(currentTab.labelRes))
                                                        if (prefs.activeProfile != "All") append(" • ${prefs.activeProfile}")
                                                        append(" • ${FinanceCalculators.activeCurrencyCode}")
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        },
                                        actions = {
                                            IconButton(
                                                onClick = {
                                                    settingsStartTab = 1
                                                    currentTab = MainTab.SETTINGS
                                                },
                                                modifier = Modifier.testTag("top_drive_backup_btn")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CloudUpload,
                                                    contentDescription = stringResource(R.string.backup_encrypted_desc),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(
                                                onClick = { viewModel.togglePrivacyMode() },
                                                modifier = Modifier.testTag("privacy_eye_btn")
                                            ) {
                                                Icon(
                                                    imageVector = if (prefs.isPrivacyMasked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = stringResource(R.string.privacy_toggle_desc),
                                                    tint = if (prefs.isPrivacyMasked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            if (prefs.isAppLockEnabled) {
                                                IconButton(onClick = { viewModel.lockNow() }) {
                                                    Icon(Icons.Rounded.Lock, contentDescription = "Lock vault")
                                                }
                                            }
                                            if (prefs.enableQuickTools) {
                                                IconButton(
                                                    onClick = { scope.launch { rightDrawerState.open() } },
                                                    modifier = Modifier.testTag("open_right_drawer_btn")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DashboardCustomize,
                                                        contentDescription = stringResource(R.string.open_right_drawer_desc)
                                                    )
                                                }
                                            }
                                        },
                                        colors = TopAppBarDefaults.topAppBarColors(
                                            containerColor = MaterialTheme.colorScheme.background
                                        )
                                    )
                                },
                                floatingActionButton = {
                                    if (currentTab == MainTab.LEDGER) {
                                        FloatingActionButton(
                                            onClick = { showQuickAddTx = true },
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.testTag("fab_add_tx")
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.add_transaction_desc))
                                        }
                                    }
                                },
                                bottomBar = {
                                    if (!useRail) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            NavigationBar(
                                                containerColor = MaterialTheme.colorScheme.surface,
                                                tonalElevation = 0.dp
                                            ) {
                                                bottomBarTabs.forEach { tab ->
                                                    val selected = currentTab == tab
                                                    NavigationBarItem(
                                                        selected = selected,
                                                        onClick = { currentTab = tab },
                                                        icon = {
                                                            Icon(
                                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                                contentDescription = stringResource(tab.labelRes)
                                                            )
                                                        },
                                                        label = {
                                                            Text(
                                                                text = stringResource(tab.labelRes),
                                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                                maxLines = 1
                                                            )
                                                        },
                                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            ) { innerPadding ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    if (useRail) {
                                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                            allDrawerTabs.forEach { tab ->
                                                val selected = currentTab == tab
                                                NavigationRailItem(
                                                    selected = selected,
                                                    onClick = {
                                                        if (tab == MainTab.SETTINGS) settingsStartTab = 0
                                                        currentTab = tab
                                                    },
                                                    icon = {
                                                        Icon(
                                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                            contentDescription = stringResource(tab.labelRes)
                                                        )
                                                    },
                                                    label = { Text(stringResource(tab.labelRes)) }
                                                )
                                            }
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)) {
                                            key(prefs.currencyCode) {
                                                when (currentTab) {
                                                    MainTab.LEDGER -> LedgerScreen(
                                                        viewModel = viewModel,
                                                        onOpenAddTransaction = { showQuickAddTx = true },
                                                        showAddSheetExternal = showQuickAddTx,
                                                        onDismissAddSheetExternal = { showQuickAddTx = false }
                                                    )
                                                    MainTab.EXPENSES -> ExpensesScreen(
                                                        viewModel = viewModel,
                                                        onOpenFullAddDialog = {
                                                            currentTab = MainTab.LEDGER
                                                            showQuickAddTx = true
                                                        }
                                                    )
                                                    MainTab.WEALTH -> WealthScreen(viewModel = viewModel)
                                                    MainTab.SALARY -> SalaryScreen(viewModel = viewModel)
                                                    MainTab.VAULT -> VaultScreen(viewModel = viewModel)
                                                    MainTab.SETTINGS -> SettingsScreen(
                                                        viewModel = viewModel,
                                                        initialTabIndex = settingsStartTab,
                                                        biometricAvailable = biometricAvailable
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
