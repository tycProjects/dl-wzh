package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.SoundEffectsEngine
import com.example.model.CrosshairConfig
import com.example.model.CrosshairStyle
import com.example.model.CustomCrosshairItem
import com.example.model.SoundEffectPack
import com.example.ui.components.CheckerboardBackground
import com.example.ui.components.MiniCrosshairCanvas
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CrimsonPulse
import com.example.ui.theme.CrosshairColorPalette
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TacticalGold
import com.example.viewmodel.AimForgeViewModel
import java.io.File
import kotlin.math.roundToInt

@Composable
fun DesignStudioTab(
    config: CrosshairConfig,
    hasOverlayPermission: Boolean,
    isFreeFireInstalled: Boolean,
    viewModel: AimForgeViewModel,
    onRequestOverlayPermission: () -> Unit,
    onLaunchOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
    onMinimizeToGame: () -> Unit,
    onLaunchFreeFire: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!hasOverlayPermission) {
            item {
                PermissionAlertCard(onRequestOverlayPermission = onRequestOverlayPermission)
            }
        }

        item {
            LaunchControlCard(
                config = config,
                isFreeFireInstalled = isFreeFireInstalled,
                onLaunchOverlay = onLaunchOverlay,
                onStopOverlay = onStopOverlay,
                onMinimizeToGame = onMinimizeToGame,
                onLaunchFreeFire = onLaunchFreeFire,
                onAutoMinimizeToggle = viewModel::setAutoMinimizeOnLaunch
            )
        }

        item {
            SectionTitle(title = "เลือกรูปแบบเป้าหมาย", subtitle = "แตะเพื่อเปลี่ยนศูนย์เล็งกลางจอทันที")
            Spacer(modifier = Modifier.height(10.dp))
            val builtInStyles = remember {
                CrosshairStyle.entries.filter { it != CrosshairStyle.CUSTOM_IMAGE }
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(builtInStyles) { style ->
                    val selected = config.activeStyle == style
                    Surface(
                        color = if (selected) ElevatedCard else CarbonSurface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .width(106.dp)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) NeonCyan else BorderSubtle,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { viewModel.selectStyle(style) }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ObsidianBg),
                                contentAlignment = Alignment.Center
                            ) {
                                MiniCrosshairCanvas(
                                    style = style,
                                    colorArgb = config.colorArgb,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = style.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) NeonCyan else IceWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionTitle(title = "สีเป้าหมาย & เอฟเฟกต์", subtitle = "เลือกสีสำเร็จรูปหรือเลื่อนแถบสีอิสระ")
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(CrosshairColorPalette) { (name, argb) ->
                    val swatchColor = Color(argb)
                    val selected = config.colorArgb == argb
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewModel.setColor(argb) }
                            .padding(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) IceWhite else BorderSubtle,
                                    shape = CircleShape
                                )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) IceWhite else MutedSteel
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            val hsv = remember(config.colorArgb) {
                FloatArray(3).also { android.graphics.Color.colorToHSV(config.colorArgb.toInt(), it) }
            }
            SliderRow(
                label = "ปรับเฉดสีอิสระ (Hue)",
                valueText = "${hsv[0].roundToInt()}°",
                value = hsv[0],
                range = 0f..360f,
                accentColor = Color(config.colorArgb),
                onValueChange = { hue ->
                    val rgbInt = android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f))
                    viewModel.setColor((rgbInt.toLong() and 0xFFFFFFFFL))
                }
            )
        }

        item {
            Surface(
                color = CarbonSurface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "ปรับขนาดและรายละเอียดเป้า",
                        style = MaterialTheme.typography.titleMedium
                    )
                    SliderRow(
                        label = "ขนาดเป้า",
                        valueText = "${config.sizeDp.roundToInt()} dp",
                        value = config.sizeDp,
                        range = 16f..96f,
                        onValueChange = viewModel::setSize
                    )
                    SliderRow(
                        label = "ความหนาเส้น",
                        valueText = String.format("%.1f", config.thicknessDp),
                        value = config.thicknessDp,
                        range = 1.5f..8f,
                        onValueChange = viewModel::setThickness
                    )
                    SliderRow(
                        label = "ระยะช่องว่างกลางเป้า",
                        valueText = "${config.gapDp.roundToInt()} dp",
                        value = config.gapDp,
                        range = 0f..24f,
                        onValueChange = viewModel::setGap
                    )
                    SliderRow(
                        label = "ความโปร่งใส",
                        valueText = "${(config.opacity * 100).roundToInt()}%",
                        value = config.opacity,
                        range = 0.25f..1f,
                        onValueChange = viewModel::setOpacity
                    )

                    ToggleOptionRow(
                        title = "แสดงจุดกลางเป้า",
                        subtitle = "จุดโฟกัสขนาดเล็กตรงกลางศูนย์เล็ง",
                        checked = config.showCenterDot,
                        onCheckedChange = viewModel::setCenterDot
                    )
                    ToggleOptionRow(
                        title = "แสงเรืองนีออน (Glow)",
                        subtitle = "เพิ่มรัศมีเรืองแสงเท่ๆ รอบเป้าหมาย",
                        checked = config.showGlow,
                        onCheckedChange = viewModel::setGlow
                    )
                    ToggleOptionRow(
                        title = "ขอบเงาตัดพื้นหลัง (Outline)",
                        subtitle = "ช่วยให้มองเห็นเป้าชัดบนฉากสว่าง",
                        checked = config.showOutline,
                        onCheckedChange = viewModel::setOutline
                    )
                    ToggleOptionRow(
                        title = "แอนิเมชันชีพจร (Pulse)",
                        subtitle = "เป้าขยับหายใจนุ่มนวลแบบไฮเทค",
                        checked = config.pulseAnimation,
                        onCheckedChange = viewModel::setPulseAnimation
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Column {
                            Text(
                                text = "ปรับตำแหน่งละเอียด (X / Y)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "X: ${config.offsetX} px  •  Y: ${config.offsetY} px",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.setOffsets(config.offsetX - 2, config.offsetY) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) { Text("◀") }
                            OutlinedButton(
                                onClick = { viewModel.setOffsets(config.offsetX, config.offsetY - 2) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) { Text("▲") }
                            OutlinedButton(
                                onClick = { viewModel.setOffsets(config.offsetX, config.offsetY + 2) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) { Text("▼") }
                            OutlinedButton(
                                onClick = { viewModel.setOffsets(config.offsetX + 2, config.offsetY) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) { Text("▶") }
                            IconButton(
                                onClick = { viewModel.setOffsets(0, 0) }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "รีเซ็ตตำแหน่ง",
                                    tint = MutedSteel
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomImportTab(
    config: CrosshairConfig,
    viewModel: AimForgeViewModel,
    onPickImage: () -> Unit,
    onOpenGoogleImages: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                color = CarbonSurface,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "นำเข้าเป้าหมายจาก Google / แกลเลอรี",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "ดาวน์โหลดรูปเป้าที่ชอบจาก Google แล้วนำมาใส่ในแอป ระบบจะตรวจจับและตัดพื้นหลังออกให้อัตโนมัติ พร้อมจัดกึ่งกลางและเพิ่มเข้าลำดับเป้า",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSteel
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenGoogleImages,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("search_google_button")
                        ) {
                            Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ค้นหาจาก Google", maxLines = 1)
                        }

                        Button(
                            onClick = onPickImage,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonCyan,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("import_crosshair_button")
                        ) {
                            Icon(imageVector = Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("เลือกรูปเป้า", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }

        item {
            SectionTitle(
                title = "คลังเป้าหมายของฉัน (${config.customItems.size})",
                subtitle = "เป้าหมายที่ตัดพื้นหลังแล้ว พร้อมใช้งานทับหน้าจอ"
            )
        }

        if (config.customItems.isEmpty()) {
            item {
                Surface(
                    color = CarbonSurface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "ยังไม่มีรูปเป้าหมายที่นำเข้า",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "กด \"ค้นหาจาก Google\" เพื่อโหลดรูปเป้าที่ชอบ แล้วกด \"เลือกรูปเป้า\" เพื่อตัดพื้นหลังอัตโนมัติ",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSteel
                        )
                    }
                }
            }
        } else {
            items(config.customItems, key = { it.id }) { item ->
                CustomCrosshairRowCard(
                    item = item,
                    isSelected = config.activeStyle == CrosshairStyle.CUSTOM_IMAGE && config.activeCustomId == item.id,
                    onSelect = { viewModel.selectCustomItem(item) },
                    onAddToSequence = { viewModel.addCustomToSequence(item) },
                    onDelete = { viewModel.deleteCustomItem(item.id) }
                )
            }
        }
    }
}

@Composable
fun SoundAndSequenceTab(
    config: CrosshairConfig,
    viewModel: AimForgeViewModel,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionTitle(
                title = "เสียงเปิด-ปิดเป้าหมาย",
                subtitle = "เลือกโทนเสียงติ๊งหรือเสียงเอฟเฟกต์เวลาสลับเป้าในเกม"
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SoundEffectPack.entries.forEach { pack ->
                    val selected = config.soundPack == pack
                    Surface(
                        color = if (selected) ElevatedCard else CarbonSurface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) NeonCyan else BorderSubtle,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { viewModel.setSoundPack(pack) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = if (pack == SoundEffectPack.SILENT) {
                                    Icons.AutoMirrored.Rounded.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = null,
                                tint = if (selected) NeonCyan else MutedSteel
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pack.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) NeonCyan else IceWhite
                                )
                                Text(
                                    text = pack.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedSteel
                                )
                            }
                            if (pack != SoundEffectPack.SILENT) {
                                IconButton(
                                    onClick = {
                                        viewModel.setSoundPack(pack)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(id = R.string.cd_sound_test),
                                        tint = NeonCyan
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = CarbonSurface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    SliderRow(
                        label = "ระดับความดังเสียง",
                        valueText = "${(config.soundVolume * 100).roundToInt()}%",
                        value = config.soundVolume,
                        range = 0f..1f,
                        onValueChange = viewModel::setSoundVolume
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.testSound(SoundEffectsEngine.SoundAction.TOGGLE_ON) },
                            modifier = Modifier.weight(1f)
                        ) { Text("เสียงเปิดเป้า") }
                        OutlinedButton(
                            onClick = { viewModel.testSound(SoundEffectsEngine.SoundAction.TOGGLE_OFF) },
                            modifier = Modifier.weight(1f)
                        ) { Text("เสียงปิดเป้า") }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SliderRow(
                        label = "ขนาดปุ่มลอยในเกม",
                        valueText = "${(config.floatingButtonScale * 100).roundToInt()}%",
                        value = config.floatingButtonScale,
                        range = 0.8f..1.4f,
                        onValueChange = viewModel::setFloatingButtonScale
                    )
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ลำดับเป้าหมาย (${config.sequence.size})",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "กดปุ่ม ⏭ บนปุ่มลอยในเกมเพื่อสลับเป้าตามลำดับนี้",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSteel
                    )
                }
                Button(
                    onClick = viewModel::addCurrentToSequence,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElevatedCard,
                        contentColor = NeonCyan
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("เพิ่มเป้าปัจจุบัน")
                }
            }
        }

        itemsIndexed(config.sequence, key = { _, item -> item.id }) { index, entry ->
            val isActive = index == config.sequenceIndex
            val customPath = entry.customItemId?.let { cid ->
                config.customItems.find { it.id == cid }?.filePath
            }
            Surface(
                color = if (isActive) ElevatedCard else CarbonSurface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isActive) 1.5.dp else 1.dp,
                        color = if (isActive) NeonCyan else BorderSubtle,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { viewModel.selectSequenceEntry(index) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (isActive) NeonCyan else ElevatedSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isActive) ObsidianBg else IceWhite,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianBg),
                        contentAlignment = Alignment.Center
                    ) {
                        MiniCrosshairCanvas(
                            style = entry.style,
                            colorArgb = entry.colorArgb,
                            customItemPath = customPath,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isActive) NeonCyan else IceWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (entry.customItemId != null) "รูปเป้าหมายนำเข้า" else entry.style.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSteel
                        )
                    }

                    IconButton(
                        onClick = { viewModel.moveSequenceItem(index, -1) },
                        enabled = index > 0
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = stringResource(id = R.string.cd_move_up),
                            tint = if (index > 0) IceWhite else BorderSubtle
                        )
                    }
                    IconButton(
                        onClick = { viewModel.moveSequenceItem(index, 1) },
                        enabled = index < config.sequence.lastIndex
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = stringResource(id = R.string.cd_move_down),
                            tint = if (index < config.sequence.lastIndex) IceWhite else BorderSubtle
                        )
                    }
                    if (config.sequence.size > 1) {
                        IconButton(onClick = { viewModel.removeSequenceItem(entry.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(id = R.string.cd_delete_item),
                                tint = CrimsonPulse
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionAlertCard(onRequestOverlayPermission: () -> Unit) {
    Surface(
        color = Color(0xFF28131B),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CrimsonPulse, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "ต้องอนุญาตแสดงทับแอปอื่นก่อนใช้งานในเกม",
                style = MaterialTheme.typography.titleMedium,
                color = IceWhite
            )
            Text(
                text = "ระบบ Android ต้องได้รับอนุญาต \"แสดงทับแอปอื่น\" เพื่อให้ AimForge วาดเป้ากลางจอและปุ่มเปิด-ปิดลอยทับบน Free Fire ได้",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFE5B8C2)
            )
            Button(
                onClick = onRequestOverlayPermission,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CrimsonPulse,
                    contentColor = IceWhite
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("grant_overlay_permission_button")
            ) {
                Icon(imageVector = Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("เปิดหน้าตั้งค่าอนุญาตทันที", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LaunchControlCard(
    config: CrosshairConfig,
    isFreeFireInstalled: Boolean,
    onLaunchOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
    onMinimizeToGame: () -> Unit,
    onLaunchFreeFire: () -> Unit,
    onAutoMinimizeToggle: (Boolean) -> Unit
) {
    Surface(
        color = CarbonSurface,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (config.isServiceRunning) NeonCyan else BorderSubtle, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!config.isServiceRunning) {
                Button(
                    onClick = onLaunchOverlay,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonCyan,
                        contentColor = ObsidianBg
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("launch_overlay_button")
                ) {
                    Icon(imageVector = Icons.Rounded.PowerSettingsNew, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (config.autoMinimizeOnLaunch) {
                            "เปิดเป้าลอย & ออกจากแอปเข้าเกม"
                        } else {
                            "เปิดใช้งานเป้าลอยกลางจอ"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onStopOverlay,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonPulse,
                            contentColor = IceWhite
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("stop_overlay_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ปิดระบบเป้าลอย", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onMinimizeToGame,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(imageVector = Icons.Rounded.GpsFixed, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("พับแอปไปเกม")
                    }
                }
            }

            if (isFreeFireInstalled) {
                OutlinedButton(
                    onClick = onLaunchFreeFire,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.SportsEsports, contentDescription = null, tint = TacticalGold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("เปิดเป้าลอย & เข้า Free Fire ทันที", color = TacticalGold, fontWeight = FontWeight.SemiBold)
                }
            }

            ToggleOptionRow(
                title = "ออกจากแอปอัตโนมัติเมื่อเปิดเป้า",
                subtitle = "กดเปิดเสร็จจะพับแอปทันทีเพื่อสลับเข้า Free Fire ได้เลย",
                checked = config.autoMinimizeOnLaunch,
                onCheckedChange = onAutoMinimizeToggle
            )
        }
    }
}

@Composable
private fun CustomCrosshairRowCard(
    item: CustomCrosshairItem,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onAddToSequence: () -> Unit,
    onDelete: () -> Unit
) {
    val bmp = remember(item.filePath) {
        if (File(item.filePath).exists()) BitmapFactory.decodeFile(item.filePath) else null
    }
    Surface(
        color = if (isSelected) ElevatedCard else CarbonSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) NeonCyan else BorderSubtle,
                shape = RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable { onSelect() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                CheckerboardBackground(modifier = Modifier.fillMaxSize())
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = item.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isSelected) NeonCyan else IceWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.bgRemovalMode.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSteel
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "กำลังใช้งาน",
                    tint = NeonCyan,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            IconButton(onClick = onAddToSequence) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "เพิ่มเข้าลำดับ",
                    tint = IceWhite
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(id = R.string.cd_delete_item),
                    tint = CrimsonPulse
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = IceWhite
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MutedSteel
        )
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accentColor: Color = NeonCyan,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = IceWhite)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = accentColor
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = ElevatedSurface
            )
        )
    }
}

@Composable
private fun ToggleOptionRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = IceWhite)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MutedSteel)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = NeonCyan
            )
        )
    }
}
