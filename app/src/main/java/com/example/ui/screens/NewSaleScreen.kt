package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DealHeavenRepository
import com.example.data.db.ModelEntity
import com.example.data.db.ResellerEntity
import com.example.data.db.SaleEntity
import com.example.data.db.UserEntity
import com.example.data.security.UserRole
import com.example.data.sync.SyncManager
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.CircleBackButton
import com.example.ui.components.formatPkr
import com.example.ui.theme.BricolageFont
import com.example.ui.theme.HankenFont
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.useTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

private val STORAGE_OPTIONS = listOf("16GB", "32GB", "64GB", "128GB")
private val COURIER_OPTIONS = listOf("TCS", "Leopards", "PostEx", "M&P", "Local")
private const val DIRECT_WALK_IN = "Direct / Walk-in"

@Composable
fun NewSaleScreen(
  role: UserRole,
  onBack: () -> Unit,
  onSaveSale: (String) -> Unit,
  repository: DealHeavenRepository? = null,
  syncManager: SyncManager? = null,
  editSaleId: String? = null,
  activeUser: UserEntity? = null,
) {
  if (repository == null) {
    NewSaleScreenContent(
      role = role,
      isEdit = false,
      invoiceNo = "DHM-0042",
      models = emptyList(),
      resellers = emptyList(),
      initialSale = null,
      onBack = onBack,
      onSubmit = { _, _, _, _, _, _, _, _, _, _, _, _, _ ->
        onSaveSale("DHM-0042")
      },
    )
    return
  }

  val models by repository.observeModels().collectAsStateWithLifecycle(initialValue = emptyList())
  val resellers by repository.observeResellers().collectAsStateWithLifecycle(initialValue = emptyList())
  var initialSale by remember { mutableStateOf<SaleEntity?>(null) }
  var invoiceNo by remember { mutableStateOf("DHM-0001") }
  var didInit by remember { mutableStateOf(false) }

  LaunchedEffect(editSaleId, repository) {
    didInit = false
    if (!editSaleId.isNullOrBlank()) {
      val loaded = repository.getSaleByIdOrInvoice(editSaleId)
      initialSale = loaded
      invoiceNo =
        loaded?.invoiceNo?.takeIf { it.isNotBlank() }
          ?: loaded?.id
          ?: repository.nextDhmInvoiceNo()
    } else {
      initialSale = null
      invoiceNo = repository.nextDhmInvoiceNo()
    }
    didInit = true
  }

  val scope = rememberCoroutineScope()

  NewSaleScreenContent(
    role = role,
    isEdit = initialSale != null,
    invoiceNo = invoiceNo,
    models = models.filter { it.deleted == 0 },
    resellers = resellers.filter { it.deleted == 0 },
    initialSale = if (didInit) initialSale else null,
    initVersion = if (didInit) editSaleId ?: "new" else "loading",
    onBack = onBack,
    onSubmit = {
        modelName,
        selectedCatalogModelId,
        storage,
        enteredBuyPrice,
        enteredSalePrice,
        customerName,
        phone,
        city,
        resellerName,
        courier,
        trackingId,
        isCodPending,
        notes ->
      scope.launch {
        val saved =
          repository.saveSaleFromForm(
            editSaleId = editSaleId,
            modelName = modelName,
            selectedCatalogModelId = selectedCatalogModelId,
            storage = storage,
            enteredBuyPrice =
              if (role.canViewProfitAndCost) enteredBuyPrice.toDoubleOrNull() else null,
            enteredSalePrice = enteredSalePrice.toDoubleOrNull() ?: 0.0,
            canViewProfitAndCost = role.canViewProfitAndCost,
            customerName = customerName,
            phone = phone,
            city = city,
            resellerName = resellerName,
            courier = courier,
            trackingId = trackingId,
            isCodPending = isCodPending,
            notes = notes,
            actorId = activeUser?.id,
            actorName = activeUser?.name,
          )
        syncManager?.syncNow()
        onSaveSale(saved.id)
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewSaleScreenContent(
  role: UserRole,
  isEdit: Boolean,
  invoiceNo: String,
  models: List<ModelEntity>,
  resellers: List<ResellerEntity>,
  initialSale: SaleEntity?,
  initVersion: String = "init",
  onBack: () -> Unit,
  onSubmit: (
    modelName: String,
    selectedCatalogModelId: String?,
    storage: String,
    enteredBuyPrice: String,
    enteredSalePrice: String,
    customerName: String,
    phone: String,
    city: String,
    resellerName: String,
    courier: String,
    trackingId: String,
    isCodPending: Boolean,
    notes: String,
  ) -> Unit,
) {
  val c = useTheme().tokens
  var model by remember { mutableStateOf("") }
  var selectedCatalogModelId by remember { mutableStateOf<String?>(null) }
  var storage by remember { mutableStateOf("32GB") }
  var buyPrice by remember { mutableStateOf("") }
  var salePrice by remember { mutableStateOf("") }
  var customer by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var city by remember { mutableStateOf("") }
  var reseller by remember { mutableStateOf(DIRECT_WALK_IN) }
  var resellerMenuOpen by remember { mutableStateOf(false) }
  var courier by remember { mutableStateOf("") }
  var trackingId by remember { mutableStateOf("") }
  var isCod by remember { mutableStateOf(false) }
  var notes by remember { mutableStateOf("") }
  var showScanner by remember { mutableStateOf(false) }
  var isSaving by remember { mutableStateOf(false) }

  LaunchedEffect(initVersion, initialSale) {
    val loaded = initialSale
    if (loaded != null) {
      model = loaded.modelName.orEmpty()
      selectedCatalogModelId = null
      storage = loaded.storage?.takeIf { it.isNotBlank() } ?: "32GB"
      buyPrice =
        if (role.canViewProfitAndCost) {
          loaded.buyPrice.roundToLong().takeIf { it > 0L }?.toString().orEmpty()
        } else {
          ""
        }
      salePrice = loaded.salePrice.roundToLong().takeIf { it > 0L }?.toString().orEmpty()
      customer = loaded.customerName.orEmpty()
      phone = loaded.phone.orEmpty()
      city = loaded.city.orEmpty()
      reseller = loaded.reseller?.takeIf { it.isNotBlank() } ?: DIRECT_WALK_IN
      courier = loaded.courier.orEmpty()
      trackingId = loaded.trackingId.orEmpty()
      isCod = loaded.paymentStatus.equals("cod_pending", ignoreCase = true)
      notes = loaded.notes.orEmpty()
    }
  }

  val modelSuggestions =
    remember(model, models) {
      val trimmed = model.trim()
      val named = models.filter { !it.name.isNullOrBlank() }
      if (trimmed.isEmpty()) {
        named
          .sortedWith(
            compareByDescending<ModelEntity> { it.stock > 0 }.thenBy { it.name.orEmpty() },
          )
          .take(6)
      } else {
        named
          .filter { it.name?.contains(trimmed, ignoreCase = true) == true }
          .sortedWith(
            compareByDescending<ModelEntity> {
              it.name?.startsWith(trimmed, ignoreCase = true) == true
            }.thenBy { it.name.orEmpty() },
          )
          .take(6)
      }
    }

  val resellerChoices =
    remember(resellers) {
      val names =
        resellers
          .mapNotNull { it.name?.trim()?.takeIf { n -> n.isNotEmpty() } }
          .distinctBy { it.lowercase() }
          .sortedBy { it.lowercase() }
      listOf(DIRECT_WALK_IN) + names
    }

  Box(
    modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding().imePadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
      // Top bar
      Row(
        modifier =
          Modifier.fillMaxWidth().padding(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CircleBackButton(onClick = onBack, outlined = false)
        Text(
          text = if (isEdit) "Edit sale" else "New sale",
          color = c.text,
          fontFamily = BricolageFont,
          fontWeight = FontWeight.Bold,
          fontSize = 21.sp,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = invoiceNo,
          color = c.muted,
          fontFamily = JetBrainsMonoFont,
          fontSize = 12.sp,
          modifier = Modifier.testTag("new_sale_invoice_no"),
        )
      }

      Column(
        modifier =
          Modifier.weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Model field + suggestions from models catalog
        Column {
          FieldLabel("Model")
          SaleInputBox(
            value = model,
            onValueChange = { updated ->
              model = updated
              selectedCatalogModelId =
                models
                  .firstOrNull {
                    it.name?.trim()?.equals(updated.trim(), ignoreCase = true) == true
                  }
                  ?.id
            },
            placeholder = "Search or type model",
            borderColor = c.accentLine,
            inputTag = "new_sale_model_input",
          )
          if (modelSuggestions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              modelSuggestions.forEach { item ->
                val itemName = item.name.orEmpty()
                val isSelected = model.trim().equals(itemName.trim(), ignoreCase = true)
                Box(
                  modifier =
                    Modifier.clip(RoundedCornerShape(20.dp))
                      .background(if (isSelected) c.accentSoft else c.surface2)
                      .then(
                        if (isSelected) {
                          Modifier.border(1.dp, c.accentLine, RoundedCornerShape(20.dp))
                        } else {
                          Modifier
                        },
                      )
                      .testTag("model_suggestion_${item.id}")
                      .clickable(role = Role.Button) {
                        model = itemName
                        selectedCatalogModelId = item.id
                        if (role.canViewProfitAndCost) {
                          val suggestedBuy = NewSaleViewModel.buyPriceInputFromModel(item, role)
                          if (suggestedBuy.isNotEmpty()) {
                            buyPrice = suggestedBuy
                          }
                        }
                      }
                      .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                  Text(
                    text = itemName,
                    color = if (isSelected) c.accent else c.soft,
                    fontFamily = HankenFont,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 12.sp,
                  )
                }
              }
            }
          }
        }

        // Storage chips
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          STORAGE_OPTIONS.forEach { option ->
            val on = storage == option
            Box(
              modifier =
                Modifier.weight(1f)
                  .height(40.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(if (on) c.accentSoft else c.surface)
                  .border(1.dp, if (on) c.accentLine else c.line, RoundedCornerShape(12.dp))
                  .testTag("storage_chip_$option")
                  .clickable(role = Role.RadioButton) { storage = option },
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = option,
                color = if (on) c.accent else c.soft,
                fontFamily = HankenFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
              )
            }
          }
        }

        // Purchase & Sale (Purchase & profit strictly hidden and never computed for staff)
        if (role.canViewProfitAndCost) {
          val profit = (salePrice.toLongOrNull() ?: 0L) - (buyPrice.toLongOrNull() ?: 0L)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              FieldLabel("Purchase (Rs)")
              SaleInputBox(
                value = buyPrice,
                onValueChange = { v -> buyPrice = v.filter { it.isDigit() } },
                placeholder = "0",
                numeric = true,
                fontFamily = JetBrainsMonoFont,
                fontSizeSp = 16,
                inputTag = "new_sale_buy_input",
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              FieldLabel("Sale (Rs)")
              SaleInputBox(
                value = salePrice,
                onValueChange = { v -> salePrice = v.filter { it.isDigit() } },
                placeholder = "0",
                numeric = true,
                fontFamily = JetBrainsMonoFont,
                fontSizeSp = 16,
                inputTag = "new_sale_sale_input",
              )
            }
          }

          val profitNeg = profit < 0L
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (profitNeg) c.dueSoft else c.profitSoft)
                .border(
                  1.dp,
                  if (profitNeg) c.dueLine else c.profitLine,
                  RoundedCornerShape(14.dp),
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Profit",
              color = c.muted,
              fontFamily = HankenFont,
              fontSize = 13.sp,
            )
            Text(
              text = formatPkr(profit),
              color = if (profitNeg) c.due else c.profit,
              fontFamily = BricolageFont,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 22.sp,
              modifier = Modifier.testTag("new_sale_live_profit"),
            )
          }
        } else {
          Column(modifier = Modifier.fillMaxWidth()) {
            FieldLabel("Sale (Rs)")
            SaleInputBox(
              value = salePrice,
              onValueChange = { v -> salePrice = v.filter { it.isDigit() } },
              placeholder = "0",
              numeric = true,
              fontFamily = JetBrainsMonoFont,
              fontSizeSp = 16,
              inputTag = "new_sale_sale_input",
            )
          }
        }

        // Customer & City
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            FieldLabel("Customer")
            SaleInputBox(
              value = customer,
              onValueChange = { customer = it },
              placeholder = "Name",
              inputTag = "new_sale_customer_input",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            FieldLabel("City")
            SaleInputBox(
              value = city,
              onValueChange = { city = it },
              placeholder = "City",
              inputTag = "new_sale_city_input",
            )
          }
        }

        // Phone & Courier
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            FieldLabel("Phone")
            SaleInputBox(
              value = phone,
              onValueChange = { phone = it },
              placeholder = "03XX-XXXXXXX",
              phoneKeyboard = true,
              fontFamily = JetBrainsMonoFont,
              fontSizeSp = 14,
              inputTag = "new_sale_phone_input",
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            FieldLabel("Courier")
            SaleInputBox(
              value = courier,
              onValueChange = { courier = it },
              placeholder = "TCS / Leopards",
              inputTag = "new_sale_courier_input",
            )
          }
        }

        // Quick courier chips
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          COURIER_OPTIONS.forEach { courierName ->
            val on = courier.trim().equals(courierName, ignoreCase = true)
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(20.dp))
                  .background(if (on) c.accentSoft else c.surface2)
                  .then(
                    if (on) Modifier.border(1.dp, c.accentLine, RoundedCornerShape(20.dp))
                    else Modifier,
                  )
                  .testTag("courier_chip_$courierName")
                  .clickable(role = Role.Button) { courier = courierName }
                  .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Text(
                text = courierName,
                color = if (on) c.accent else c.soft,
                fontFamily = HankenFont,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 12.sp,
              )
            }
          }
        }

        // Reseller picker & Tracking ID + barcode scan
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(modifier = Modifier.weight(1f)) {
            Column {
              FieldLabel("Reseller")
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.surface)
                    .border(1.dp, c.line, RoundedCornerShape(14.dp))
                    .testTag("new_sale_reseller_picker")
                    .clickable(role = Role.DropdownList) { resellerMenuOpen = true }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = reseller,
                  color = c.text,
                  fontFamily = HankenFont,
                  fontSize = 14.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Icon(
                  imageVector = Icons.Rounded.KeyboardArrowDown,
                  contentDescription = null,
                  tint = c.muted,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
            DropdownMenu(
              expanded = resellerMenuOpen,
              onDismissRequest = { resellerMenuOpen = false },
            ) {
              resellerChoices.forEach { opt ->
                DropdownMenuItem(
                  text = { Text(opt, fontFamily = HankenFont) },
                  onClick = {
                    reseller = opt
                    resellerMenuOpen = false
                  },
                )
              }
            }
          }

          Column(modifier = Modifier.weight(1f)) {
            FieldLabel("Tracking ID")
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .height(48.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(c.surface)
                  .border(1.dp, c.line, RoundedCornerShape(14.dp))
                  .padding(start = 12.dp, end = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (trackingId.isEmpty()) {
                  Text(
                    text = "Scan or type",
                    color = c.muted,
                    fontFamily = HankenFont,
                    fontSize = 13.sp,
                    maxLines = 1,
                  )
                }
                BasicTextField(
                  value = trackingId,
                  onValueChange = { trackingId = it },
                  singleLine = true,
                  textStyle =
                    TextStyle(
                      color = c.text,
                      fontFamily = JetBrainsMonoFont,
                      fontSize = 13.sp,
                    ),
                  cursorBrush = SolidColor(c.accent),
                  modifier = Modifier.fillMaxWidth().testTag("new_sale_tracking_input"),
                )
              }
              Box(
                modifier =
                  Modifier.size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .testTag("new_sale_scan_barcode_button")
                    .semantics { contentDescription = "Scan barcode" }
                    .clickable(role = Role.Button) { showScanner = true },
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.QrCodeScanner,
                  contentDescription = "Scan barcode",
                  tint = c.accent,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }

        // Payment toggle
        Column {
          FieldLabel("Payment")
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(16.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf(false to "Received", true to "COD — due later").forEach { (codVal, label) ->
              val on = isCod == codVal
              Box(
                modifier =
                  Modifier.weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) c.accent else Color.Transparent)
                    .testTag(if (codVal) "new_sale_payment_cod" else "new_sale_payment_received")
                    .clickable(role = Role.RadioButton) { isCod = codVal },
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = label,
                  color = if (on) c.onAccent else c.soft,
                  fontFamily = HankenFont,
                  fontWeight = FontWeight.Bold,
                  fontSize = 14.sp,
                )
              }
            }
          }
        }

        // Notes
        Column {
          FieldLabel("Notes")
          SaleInputBox(
            value = notes,
            onValueChange = { notes = it },
            placeholder = "Charger, warranty, or delivery notes",
            inputTag = "new_sale_notes_input",
          )
        }

        Spacer(modifier = Modifier.height(12.dp))
      }

      // Sticky bottom Save button
      HorizontalDivider(color = c.line, thickness = 1.dp)
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .background(c.bg)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(54.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(c.accent)
              .testTag("save_sale_button")
              .clickable(enabled = !isSaving, role = Role.Button) {
                isSaving = true
                onSubmit(
                  model,
                  selectedCatalogModelId,
                  storage,
                  buyPrice,
                  salePrice,
                  customer,
                  phone,
                  city,
                  reseller,
                  courier,
                  trackingId,
                  isCod,
                  notes,
                )
              },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = if (isSaving) "Saving…" else "Save sale",
            color = c.onAccent,
            fontFamily = HankenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
          )
        }
      }
    }
  }

  if (showScanner) {
    BarcodeScannerDialog(
      onDismiss = { showScanner = false },
      onBarcodeScanned = { scanned ->
        showScanner = false
        trackingId = scanned
      },
    )
  }
}

@Composable
private fun FieldLabel(text: String) {
  val c = useTheme().tokens
  Text(
    text = text,
    color = c.muted,
    fontFamily = HankenFont,
    fontWeight = FontWeight.SemiBold,
    fontSize = 12.5.sp,
    modifier = Modifier.padding(bottom = 6.dp),
  )
}

@Composable
private fun SaleInputBox(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String = "",
  borderColor: Color? = null,
  numeric: Boolean = false,
  phoneKeyboard: Boolean = false,
  fontFamily: FontFamily = HankenFont,
  fontSizeSp: Int = 15,
  inputTag: String? = null,
) {
  val c = useTheme().tokens
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(48.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(c.surface)
        .border(1.dp, borderColor ?: c.line, RoundedCornerShape(14.dp))
        .padding(horizontal = 14.dp),
    contentAlignment = Alignment.CenterStart,
  ) {
    if (value.isEmpty() && placeholder.isNotEmpty()) {
      Text(
        text = placeholder,
        color = c.muted.copy(alpha = 0.7f),
        fontFamily = HankenFont,
        fontSize = fontSizeSp.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    BasicTextField(
      value = value,
      onValueChange = onValueChange,
      singleLine = true,
      keyboardOptions =
        when {
          numeric -> KeyboardOptions(keyboardType = KeyboardType.Number)
          phoneKeyboard -> KeyboardOptions(keyboardType = KeyboardType.Phone)
          else -> KeyboardOptions.Default
        },
      textStyle = TextStyle(color = c.text, fontFamily = fontFamily, fontSize = fontSizeSp.sp),
      cursorBrush = SolidColor(c.accent),
      modifier =
        if (inputTag != null) Modifier.fillMaxWidth().testTag(inputTag)
        else Modifier.fillMaxWidth(),
    )
  }
}
