package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.BricolageFont
import com.example.ui.theme.HankenFont
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.useTheme
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode

@Composable
fun BarcodeScannerDialog(
  title: String = "Scan tracking barcode",
  onDismiss: () -> Unit,
  onBarcodeScanned: (String) -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val c = useTheme().tokens

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED,
    )
  }
  var cameraError by remember { mutableStateOf<String?>(null) }
  var manualCode by remember { mutableStateOf("") }
  var hasDeliveredResult by remember { mutableStateOf(false) }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasCameraPermission = granted
    }

  LaunchedEffect(Unit) {
    if (!hasCameraPermission) {
      permissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 16.dp)
          .clip(RoundedCornerShape(24.dp))
          .background(c.surface)
          .border(1.dp, c.line, RoundedCornerShape(24.dp))
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = title,
          color = c.text,
          fontFamily = BricolageFont,
          fontWeight = FontWeight.Bold,
          fontSize = 18.sp,
        )
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(CircleShape)
              .background(c.surface2)
              .testTag("barcode_close_button")
              .semantics { contentDescription = "Close scanner" }
              .clickable(role = Role.Button, onClick = onDismiss),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close scanner",
            tint = c.text,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      if (hasCameraPermission && cameraError == null) {
        val barcodeScanner = remember {
          val options =
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS).build()
          BarcodeScanning.getClient(options)
        }
        val cameraController = remember {
          LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
          }
        }

        DisposableEffect(lifecycleOwner, cameraController, barcodeScanner) {
          val mainExecutor = ContextCompat.getMainExecutor(context)
          try {
            cameraController.setImageAnalysisAnalyzer(
              mainExecutor,
              MlKitAnalyzer(
                listOf(barcodeScanner),
                CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
                mainExecutor,
              ) { result ->
                if (hasDeliveredResult) return@MlKitAnalyzer
                val barcodes = result?.getValue(barcodeScanner).orEmpty()
                val raw = barcodes.firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf { s -> s.isNotEmpty() } }
                if (raw != null) {
                  hasDeliveredResult = true
                  onBarcodeScanned(raw)
                }
              },
            )
            cameraController.bindToLifecycle(lifecycleOwner)
          } catch (e: Exception) {
            cameraError = e.message ?: "Camera unavailable on this device."
          }

          onDispose {
            runCatching { cameraController.clearImageAnalysisAnalyzer() }
            runCatching { cameraController.unbind() }
            runCatching { barcodeScanner.close() }
          }
        }

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(260.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(Color.Black),
          contentAlignment = Alignment.Center,
        ) {
          AndroidView(
            factory = { ctx ->
              PreviewView(ctx).apply {
                controller = cameraController
                scaleType = PreviewView.ScaleType.FILL_CENTER
              }
            },
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier =
              Modifier.fillMaxWidth(0.78f)
                .height(110.dp)
                .border(2.dp, c.accent, RoundedCornerShape(14.dp)),
          )
        }
        Text(
          text = "Point the camera at a courier tracking barcode or QR label.",
          color = c.muted,
          fontFamily = HankenFont,
          fontSize = 12.5.sp,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth(),
        )
      } else {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .background(c.surface2)
              .padding(16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.CameraAlt,
            contentDescription = null,
            tint = c.muted,
            modifier = Modifier.size(28.dp),
          )
          Text(
            text =
              cameraError
                ?: "Camera permission is needed to scan tracking barcodes automatically.",
            color = c.soft,
            fontFamily = HankenFont,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
          )
          if (!hasCameraPermission) {
            Box(
              modifier =
                Modifier.height(44.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(c.accent)
                  .clickable(role = Role.Button) {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                  }
                  .padding(horizontal = 16.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "Allow camera",
                color = c.onAccent,
                fontFamily = HankenFont,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
              )
            }
          }
        }
      }

      // Manual tracking ID entry fallback
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.weight(1f)
              .height(48.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(c.field)
              .border(1.dp, c.line, RoundedCornerShape(14.dp))
              .padding(horizontal = 12.dp),
          contentAlignment = Alignment.CenterStart,
        ) {
          if (manualCode.isEmpty()) {
            Text(
              text = "Or type tracking ID",
              color = c.muted,
              fontFamily = HankenFont,
              fontSize = 13.5.sp,
            )
          }
          BasicTextField(
            value = manualCode,
            onValueChange = { manualCode = it },
            singleLine = true,
            textStyle =
              TextStyle(
                color = c.text,
                fontFamily = JetBrainsMonoFont,
                fontSize = 13.5.sp,
              ),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth().testTag("barcode_manual_input"),
          )
        }
        Box(
          modifier =
            Modifier.height(48.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(if (manualCode.isNotBlank()) c.accent else c.surface2)
              .testTag("barcode_use_code_button")
              .clickable(enabled = manualCode.isNotBlank(), role = Role.Button) {
                onBarcodeScanned(manualCode.trim())
              }
              .padding(horizontal = 16.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "Use",
            color = if (manualCode.isNotBlank()) c.onAccent else c.muted,
            fontFamily = HankenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
          )
        }
      }
    }
  }
}
