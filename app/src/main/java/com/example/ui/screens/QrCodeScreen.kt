package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.components.GoldOrnamentDivider
import com.example.ui.components.GoldenCrownEmblem
import com.example.ui.components.decodeQrFromYuv
import com.example.ui.components.generateGoldenQrBitmap
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.DeepOnyx
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureGold
import com.example.ui.theme.SubtleGoldOutline
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

@Composable
fun QrCodeScreen(
  displayName: String,
  phoneNumber: String,
  onConnectQrContact: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val safeName = displayName.ifBlank { "Royal Member" }
  val safePhone = phoneNumber.ifBlank { "+92 300 0000000" }
  val qrPayload = remember(safeName, safePhone) { "PRIMEFAMILY://$safeName|$safePhone" }
  val qrBitmap = remember(qrPayload) { generateGoldenQrBitmap(qrPayload, 640) }

  var showScannerDialog by remember { mutableStateOf(false) }
  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasCameraPermission = granted
      showScannerDialog = true
    }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(ObsidianBlack)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 20.dp)
        .testTag("qr_code_screen"),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = stringResource(R.string.qr_title),
      style =
        MaterialTheme.typography.headlineMedium.copy(
          fontFamily = CinzelFontFamily,
          color = PureGold,
          fontWeight = FontWeight.Bold,
          letterSpacing = 2.sp,
        ),
    )
    Spacer(modifier = Modifier.height(8.dp))
    GoldOrnamentDivider(lineWidth = 42.dp)
    Spacer(modifier = Modifier.height(10.dp))
    Text(
      text = stringResource(R.string.qr_subtitle),
      style = MaterialTheme.typography.bodyMedium.copy(color = ChampagneGold.copy(alpha = 0.78f)),
      textAlign = TextAlign.Center,
    )

    Spacer(modifier = Modifier.height(26.dp))

    // Luxury My QR Card with centered Golden Crown
    Column(
      modifier =
        Modifier.widthIn(max = 360.dp)
          .fillMaxWidth()
          .clip(RoundedCornerShape(28.dp))
          .background(Brush.verticalGradient(listOf(DeepOnyx, CharcoalSurface, DeepOnyx)))
          .border(1.5.dp, Brush.linearGradient(listOf(PureGold, AntiqueGold, PureGold)), RoundedCornerShape(28.dp))
          .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = safeName,
        style = MaterialTheme.typography.titleLarge.copy(color = IvoryText, fontWeight = FontWeight.Bold),
      )
      Text(
        text = safePhone,
        style = MaterialTheme.typography.labelLarge.copy(color = ChampagneGold.copy(alpha = 0.75f)),
      )

      Spacer(modifier = Modifier.height(18.dp))

      Box(
        modifier =
          Modifier.size(256.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(ObsidianBlack)
            .border(1.dp, SubtleGoldOutline, RoundedCornerShape(22.dp))
            .padding(14.dp),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          bitmap = qrBitmap.asImageBitmap(),
          contentDescription = "My Prime Family QR Code",
          modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
        )

        // Centered Golden Crown medallion inside QR
        Box(
          modifier =
            Modifier.size(64.dp)
              .clip(CircleShape)
              .background(ObsidianBlack)
              .border(2.dp, PureGold, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          GoldenCrownEmblem(size = 46.dp, showAmbientAura = false)
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = stringResource(R.string.brand_title),
        style =
          MaterialTheme.typography.labelMedium.copy(
            fontFamily = CinzelFontFamily,
            color = PureGold,
            letterSpacing = 3.sp,
          ),
      )
    }

    Spacer(modifier = Modifier.height(28.dp))

    // Golden Scan QR & Share QR Buttons
    Row(
      modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Button(
        onClick = {
          if (hasCameraPermission) {
            showScannerDialog = true
          } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
          }
        },
        colors =
          ButtonDefaults.buttonColors(
            containerColor = PureGold,
            contentColor = ObsidianBlack,
          ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.weight(1f).height(54.dp).testTag("scan_qr_button"),
      ) {
        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.qr_scan_button),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        )
      }

      Button(
        onClick = { shareGoldenQrBitmap(context, qrBitmap, safeName) },
        colors =
          ButtonDefaults.buttonColors(
            containerColor = AntiqueGold,
            contentColor = ObsidianBlack,
          ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.weight(1f).height(54.dp).testTag("share_qr_button"),
      ) {
        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.qr_share_button),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        )
      }
    }
  }

  if (showScannerDialog) {
    QrScannerModal(
      hasCameraPermission = hasCameraPermission,
      onScanned = { payload ->
        showScannerDialog = false
        onConnectQrContact(payload)
      },
      onDismiss = { showScannerDialog = false },
    )
  }
}

private fun shareGoldenQrBitmap(
  context: android.content.Context,
  bitmap: Bitmap,
  memberName: String,
) {
  try {
    val qrDir = File(context.cacheDir, "qr").apply { mkdirs() }
    val outFile = File(qrDir, "prime_family_qr.png")
    FileOutputStream(outFile).use { stream ->
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "Connect with $memberName on PRIME FAMILY.")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(Intent.createChooser(shareIntent, "Share My Golden QR"))
  } catch (e: Exception) {
    Log.e("QrCodeScreen", "Failed sharing QR bitmap", e)
  }
}

@Composable
private fun QrScannerModal(
  hasCameraPermission: Boolean,
  onScanned: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var manualCode by remember { mutableStateOf("") }
  var detectedAlready by remember { mutableStateOf(false) }
  val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

  DisposableEffect(Unit) {
    onDispose { analysisExecutor.shutdown() }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = DeepOnyx,
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Scan Family QR", color = PureGold, fontFamily = CinzelFontFamily)
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close scanner", tint = MutedGold)
        }
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (hasCameraPermission) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(ObsidianBlack)
                .border(1.5.dp, PureGold, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
          ) {
            AndroidView(
              factory = { ctx ->
                val previewView = PreviewView(ctx)
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener(
                  {
                    try {
                      val cameraProvider = cameraProviderFuture.get()
                      val preview =
                        Preview.Builder().build().also {
                          it.surfaceProvider = previewView.surfaceProvider
                        }
                      val analyzer =
                        ImageAnalysis.Builder()
                          .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                          .build()
                          .also { analysis ->
                            analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                              try {
                                val buffer = imageProxy.planes.firstOrNull()?.buffer
                                if (buffer != null && !detectedAlready) {
                                  val bytes = ByteArray(buffer.remaining())
                                  buffer.get(bytes)
                                  val decoded = decodeQrFromYuv(bytes, imageProxy.width, imageProxy.height)
                                  if (!decoded.isNullOrBlank()) {
                                    detectedAlready = true
                                    ContextCompat.getMainExecutor(ctx).execute {
                                      onScanned(decoded)
                                    }
                                  }
                                }
                              } finally {
                                imageProxy.close()
                              }
                            }
                          }
                      cameraProvider.unbindAll()
                      cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analyzer,
                      )
                    } catch (e: Exception) {
                      Log.w("QrScannerModal", "CameraX bind unavailable", e)
                    }
                  },
                  ContextCompat.getMainExecutor(ctx),
                )
                previewView
              },
              modifier = Modifier.fillMaxSize(),
            )
          }
        } else {
          Text(
            text = "Camera permission denied. Enter a member invite code below to connect.",
            style = MaterialTheme.typography.bodyMedium.copy(color = ChampagneGold),
          )
        }

        OutlinedTextField(
          value = manualCode,
          onValueChange = { manualCode = it },
          label = { Text("Or enter Prime Family Code / Name", color = MutedGold) },
          placeholder = { Text("PRIMEFAMILY://Tariq|+923001122334", color = MutedGold.copy(alpha = 0.6f)) },
          singleLine = true,
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = PureGold,
              unfocusedBorderColor = SubtleGoldOutline,
              focusedTextColor = IvoryText,
              unfocusedTextColor = IvoryText,
            ),
          modifier = Modifier.fillMaxWidth().testTag("qr_manual_code_input"),
        )
      }
    },
    confirmButton = {
      TextButton(
        enabled = manualCode.isNotBlank(),
        onClick = { onScanned(manualCode) },
      ) {
        Text("Connect", color = PureGold, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss) {
        Text("Close", color = ChampagneGold)
      }
    },
  )
}
