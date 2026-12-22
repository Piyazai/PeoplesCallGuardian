package com.example.callguard.ui

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.callguard.Engine
import com.example.callguard.R
import com.example.callguard.data.BlockLog
import com.example.callguard.data.ContactsLookup
import com.example.callguard.data.DataInfo
import com.example.callguard.data.DataResult
import com.example.callguard.data.DecodeResult
import com.example.callguard.data.Diagnostics
import com.example.callguard.data.LanguageStore
import com.example.callguard.data.RuleJson
import com.example.callguard.data.SettingsStore
import com.example.callguard.engine.CityRef
import com.example.callguard.engine.DataError
import com.example.callguard.engine.RuleConfig
import com.example.callguard.engine.UsCity
import com.example.callguard.service.RoleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageStore.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContent {
            CallGuardTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CallGuardScreen()
                }
            }
        }
    }
}

@Composable
private fun CallGuardScreen() {
    // 文案一律用 Activity 的 context 取：切换语言后应用 context 的资源不会跟着变。
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val store = remember(appContext) { SettingsStore(appContext) }
    val blockLog = remember(appContext) { BlockLog(appContext) }
    val scope = rememberCoroutineScope()

    var config by remember(appContext) { mutableStateOf(store.load()) }
    var language by remember(appContext) { mutableStateOf(LanguageStore.load(appContext)) }
    var roleAvailable by remember(appContext) { mutableStateOf(RoleHelper.isRoleAvailable(appContext)) }
    var roleHeld by remember(appContext) { mutableStateOf(RoleHelper.isRoleHeld(appContext)) }
    var contactsGranted by remember(appContext) { mutableStateOf(ContactsLookup.hasPermission(appContext)) }
    var logEntries by remember(appContext) { mutableStateOf(blockLog.recent()) }
    var diagnostics by remember(appContext) { mutableStateOf(Diagnostics.snapshot(appContext)) }

    var dataInfo by remember(appContext) { mutableStateOf<DataInfo?>(null) }
    var dataBusy by remember(appContext) { mutableStateOf(false) }
    var dataMessage by remember(appContext) { mutableStateOf<UiMessage?>(null) }
    var confirmReset by remember(appContext) { mutableStateOf(false) }
    var catalogTick by remember(appContext) { mutableStateOf(0) }

    var rulesBusy by remember(appContext) { mutableStateOf(false) }
    var rulesMessage by remember(appContext) { mutableStateOf<UiMessage?>(null) }
    var pendingRules by remember(appContext) { mutableStateOf<RuleConfig?>(null) }

    val updateConfig: ConfigUpdater = { transform ->
        val next = transform(config)
        config = next
        store.save(next)
    }

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { _ ->
        roleAvailable = RoleHelper.isRoleAvailable(appContext)
        roleHeld = RoleHelper.isRoleHeld(appContext)
        contactsGranted = ContactsLookup.hasPermission(appContext)
    }
    val contactsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        contactsGranted = ContactsLookup.hasPermission(appContext)
    }

    // 号段数据：导入、回滚、恢复内置
    val importDataLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            dataBusy = true
            val result = withContext(Dispatchers.IO) {
                val stream = appContext.contentResolver.openInputStream(uri)
                if (stream == null) {
                    DataResult.Failure(DataError.OPEN_FAILED)
                } else {
                    stream.use { Engine.importData(appContext, it) }
                }
            }
            dataBusy = false
            when (result) {
                is DataResult.Success -> {
                    dataInfo = result.info
                    catalogTick++
                    dataMessage = UiMessage(
                        context.getString(
                            R.string.data_import_success,
                            result.info.version,
                            result.info.indexCount
                        ),
                        false
                    )
                }
                is DataResult.Failure -> dataMessage = UiMessage(
                    dataErrorLabel(context, result.error, result.detail),
                    true
                )
            }
        }
    }

    val rollbackData: () -> Unit = {
        scope.launch {
            dataBusy = true
            val result = withContext(Dispatchers.IO) { Engine.rollbackData(appContext) }
            dataBusy = false
            when (result) {
                is DataResult.Success -> {
                    dataInfo = result.info
                    catalogTick++
                    dataMessage = UiMessage(
                        context.getString(R.string.data_rollback_success, result.info.version),
                        false
                    )
                }
                is DataResult.Failure -> dataMessage = UiMessage(
                    dataErrorLabel(context, result.error, result.detail),
                    true
                )
            }
        }
    }

    val resetData: () -> Unit = {
        scope.launch {
            dataBusy = true
            val result = withContext(Dispatchers.IO) { Engine.resetData(appContext) }
            dataBusy = false
            when (result) {
                is DataResult.Success -> {
                    dataInfo = result.info
                    catalogTick++
                    dataMessage = UiMessage(
                        context.getString(R.string.data_reset_success, result.info.version),
                        false
                    )
                }
                is DataResult.Failure -> dataMessage = UiMessage(
                    dataErrorLabel(context, result.error, result.detail),
                    true
                )
            }
        }
    }

    // 规则：导出、导入
    val exportRulesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val snapshot = config
        scope.launch {
            rulesBusy = true
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val output = appContext.contentResolver.openOutputStream(uri)
                        ?: throw IOException("openOutputStream returned null")
                    output.use { it.write(RuleJson.encode(snapshot).toByteArray(Charsets.UTF_8)) }
                }.isSuccess
            }
            rulesBusy = false
            rulesMessage = if (ok) {
                UiMessage(context.getString(R.string.rules_export_success), false)
            } else {
                UiMessage(context.getString(R.string.rules_export_failed), true)
            }
        }
    }

    val importRulesLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            rulesBusy = true
            val outcome = withContext(Dispatchers.IO) { runCatching { readRulesText(appContext, uri) } }
            val failure = outcome.exceptionOrNull()
            val text = outcome.getOrNull()
            rulesBusy = false
            if (failure != null || text == null) {
                rulesMessage = UiMessage(
                    context.getString(
                        when (failure) {
                            is RulesFileTooLarge -> R.string.rules_file_too_large
                            is RulesFileUnreadable -> R.string.rules_open_failed
                            else -> R.string.rules_read_failed
                        }
                    ),
                    true
                )
            } else {
                when (val decoded = RuleJson.decode(text)) {
                    is DecodeResult.Success -> {
                        pendingRules = decoded.config
                        rulesMessage = null
                    }
                    is DecodeResult.Failure -> rulesMessage = UiMessage(
                        context.getString(
                            R.string.rules_import_failed,
                            ruleErrorLabel(context, decoded.error, decoded.detail)
                        ),
                        true
                    )
                }
            }
        }
    }

    val applyImportedRules: (RuleConfig) -> Unit = { imported ->
        config = imported
        store.save(imported)
        rulesMessage = UiMessage(context.getString(R.string.rules_import_success), false)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, appContext) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                roleAvailable = RoleHelper.isRoleAvailable(appContext)
                roleHeld = RoleHelper.isRoleHeld(appContext)
                contactsGranted = ContactsLookup.hasPermission(appContext)
                logEntries = blockLog.recent()
                diagnostics = Diagnostics.snapshot(appContext)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var provinces by remember { mutableStateOf<List<String>>(emptyList()) }
    var cities by remember { mutableStateOf<List<CityRef>>(emptyList()) }
    var areaCodes by remember { mutableStateOf<List<String>>(emptyList()) }
    var catalogLoaded by remember { mutableStateOf(false) }
    var usStates by remember { mutableStateOf<List<String>>(emptyList()) }
    var usCities by remember { mutableStateOf<List<UsCity>>(emptyList()) }
    var usCatalogLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(appContext, catalogTick) {
        val loaded = withContext(Dispatchers.Default) {
            CatalogData(
                provinces = Engine.provinces(appContext),
                cities = Engine.cities(appContext),
                areaCodes = Engine.areaCodes(appContext),
                usStates = Engine.usStates(appContext),
                usCities = Engine.usCities(appContext),
                info = Engine.dataInfo(appContext)
            )
        }
        provinces = loaded.provinces
        cities = loaded.cities
        areaCodes = loaded.areaCodes
        usStates = loaded.usStates
        usCities = loaded.usCities
        dataInfo = loaded.info
        catalogLoaded = true
        usCatalogLoaded = true
    }

    var activePicker by remember { mutableStateOf<WhitelistDialog?>(null) }
    var activeRegionPicker by remember { mutableStateOf<RegionBlacklistDialog?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenHeader()
            StatusCard(
                roleAvailable = roleAvailable,
                roleHeld = roleHeld,
                contactsGranted = contactsGranted,
                onRequestRole = {
                    val intent = RoleHelper.requestIntent(context)
                    if (intent != null) {
                        roleLauncher.launch(intent)
                    } else {
                        roleAvailable = RoleHelper.isRoleAvailable(appContext)
                        roleHeld = RoleHelper.isRoleHeld(appContext)
                    }
                },
                onRequestContacts = {
                    contactsLauncher.launch(Manifest.permission.READ_CONTACTS)
                }
            )
            MasterSwitchCard(
                enabled = config.enabled,
                update = updateConfig
            )
            TypePolicyCard(
                config = config,
                update = updateConfig
            )
            WhitelistCard(
                config = config,
                onOpenPicker = { picker -> activePicker = picker },
                update = updateConfig
            )
            BlacklistCard(
                config = config,
                update = updateConfig
            )
            RegionBlacklistCard(
                config = config,
                onOpenPicker = { picker -> activeRegionPicker = picker }
            )
            FallbackCard(
                config = config,
                update = updateConfig
            )
            CallLogCard(
                entries = logEntries,
                onClear = {
                    blockLog.clear()
                    logEntries = blockLog.recent()
                }
            )
            DiagnosticsCard(
                snapshot = diagnostics,
                onReset = {
                    Diagnostics.reset(appContext)
                    diagnostics = Diagnostics.snapshot(appContext)
                }
            )
            DataCard(
                info = dataInfo,
                busy = dataBusy,
                message = dataMessage,
                onImport = { importDataLauncher.launch(arrayOf("*/*")) },
                onRollback = rollbackData,
                onReset = { confirmReset = true }
            )
            RulesFileCard(
                busy = rulesBusy,
                message = rulesMessage,
                onExport = { exportRulesLauncher.launch("callguard-rules.json") },
                onImport = { importRulesLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
            )
            LanguageCard(
                current = language,
                onSelect = { value ->
                    if (value != language) {
                        LanguageStore.save(appContext, value)
                        language = value
                        (context as? ComponentActivity)?.recreate()
                    }
                }
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        when (activePicker) {
            WhitelistDialog.PROVINCE -> ProvincePickerDialog(
                items = provinces,
                selected = config.whitelistProvinces,
                loaded = catalogLoaded,
                onToggle = { province ->
                    updateConfig { current ->
                        current.copy(whitelistProvinces = current.whitelistProvinces.toggled(province))
                    }
                },
                onClear = {
                    updateConfig { current -> current.copy(whitelistProvinces = emptySet()) }
                },
                onDismiss = { activePicker = null }
            )
            WhitelistDialog.CITY -> CityPickerDialog(
                items = cities,
                selected = config.whitelistCities,
                loaded = catalogLoaded,
                onToggle = { city ->
                    val key = cityKey(city)
                    updateConfig { current ->
                        current.copy(whitelistCities = current.whitelistCities.toggled(key))
                    }
                },
                onClear = {
                    updateConfig { current -> current.copy(whitelistCities = emptySet()) }
                },
                onDismiss = { activePicker = null }
            )
            WhitelistDialog.AREA_CODE -> AreaCodePickerDialog(
                items = areaCodes,
                selected = config.whitelistAreaCodes,
                loaded = catalogLoaded,
                onToggle = { code ->
                    updateConfig { current ->
                        current.copy(whitelistAreaCodes = current.whitelistAreaCodes.toggled(code))
                    }
                },
                onClear = {
                    updateConfig { current -> current.copy(whitelistAreaCodes = emptySet()) }
                },
                onDismiss = { activePicker = null }
            )
            WhitelistDialog.US_STATE -> UsStatePickerDialog(
                items = usStates,
                selected = config.whitelistUsStates,
                loaded = usCatalogLoaded,
                onToggle = { state ->
                    updateConfig { current ->
                        current.copy(whitelistUsStates = current.whitelistUsStates.toggled(state))
                    }
                },
                onClear = {
                    updateConfig { current -> current.copy(whitelistUsStates = emptySet()) }
                },
                onDismiss = { activePicker = null }
            )
            WhitelistDialog.US_CITY -> UsCityPickerDialog(
                items = usCities,
                selected = config.whitelistUsCities,
                loaded = usCatalogLoaded,
                onToggle = { city ->
                    updateConfig { current ->
                        current.copy(whitelistUsCities = current.whitelistUsCities.toggled(city.key))
                    }
                },
                onClear = {
                    updateConfig { current -> current.copy(whitelistUsCities = emptySet()) }
                },
                onDismiss = { activePicker = null }
            )
            null -> Unit
        }

        when (activeRegionPicker) {
            RegionBlacklistDialog.PROVINCE -> ProvincePickerDialog(
                items = provinces,
                selected = config.blacklistProvinces,
                loaded = catalogLoaded,
                onToggle = { province ->
                    updateConfig { current ->
                        current.copy(blacklistProvinces = current.blacklistProvinces.toggled(province))
                    }
                },
                onClear = {
                    updateConfig { current -> current.copy(blacklistProvinces = emptySet()) }
                },
                onDismiss = { activeRegionPicker = null }
            )
            RegionBlacklistDialog.CITY -> CityPickerDialog(
                items = cities,
                selected = config.blacklistCities,
                loaded = catalogLoaded,
                onToggle = { city ->
                    val key = cityKey(city)
                    updateConfig { current ->
                        current.copy(blacklistCities = current.blacklistCities.toggled(key))
                    }
                },
                onClear = {
                    updateConfig { current -> current.copy(blacklistCities = emptySet()) }
                },
                onDismiss = { activeRegionPicker = null }
            )
            RegionBlacklistDialog.US_STATE -> UsStatePickerDialog(
                items = usStates,
                selected = config.blacklistUsStates,
                loaded = usCatalogLoaded,
                onToggle = { state ->
                    updateConfig { current ->
                        current.copy(blacklistUsStates = current.blacklistUsStates.toggled(state))
                    }
                },
                onClear = {
                    updateConfig { current -> current.copy(blacklistUsStates = emptySet()) }
                },
                onDismiss = { activeRegionPicker = null }
            )
            RegionBlacklistDialog.US_CITY -> UsCityPickerDialog(
                items = usCities,
                selected = config.blacklistUsCities,
                loaded = usCatalogLoaded,
                onToggle = { city ->
                    updateConfig { current ->
                        current.copy(blacklistUsCities = current.blacklistUsCities.toggled(city.key))
                    }
                },
                onClear = {
                    updateConfig { current -> current.copy(blacklistUsCities = emptySet()) }
                },
                onDismiss = { activeRegionPicker = null }
            )
            null -> Unit
        }

        val rulesToImport = pendingRules
        if (rulesToImport != null) {
            ConfirmDialog(
                title = stringResource(R.string.rules_import_confirm_title),
                message = stringResource(R.string.rules_import_confirm_message),
                confirmLabel = stringResource(R.string.dialog_confirm),
                dismissLabel = stringResource(R.string.dialog_cancel),
                onConfirm = {
                    pendingRules = null
                    applyImportedRules(rulesToImport)
                },
                onDismiss = { pendingRules = null }
            )
        }

        if (confirmReset) {
            ConfirmDialog(
                title = stringResource(R.string.data_reset_confirm_title),
                message = stringResource(R.string.data_reset_confirm_message),
                confirmLabel = stringResource(R.string.dialog_confirm),
                dismissLabel = stringResource(R.string.dialog_cancel),
                onConfirm = {
                    confirmReset = false
                    resetData()
                },
                onDismiss = { confirmReset = false }
            )
        }
    }
}

@Composable
private fun ScreenHeader() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp)
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.ui_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.ui_privacy_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

private class RulesFileUnreadable : Exception()

private class RulesFileTooLarge : Exception()

private const val MAX_RULES_BYTES = 1024 * 1024

/** 读取规则文件；打不开或超过 1 MB 时抛异常，由调用方转成界面提示。 */
private fun readRulesText(context: Context, uri: Uri): String {
    val stream = context.contentResolver.openInputStream(uri) ?: throw RulesFileUnreadable()
    return stream.use { input ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > MAX_RULES_BYTES) throw RulesFileTooLarge()
            out.write(buffer, 0, read)
        }
        String(out.toByteArray(), Charsets.UTF_8)
    }
}

private data class CatalogData(
    val provinces: List<String>,
    val cities: List<CityRef>,
    val areaCodes: List<String>,
    val usStates: List<String>,
    val usCities: List<UsCity>,
    val info: DataInfo
)
