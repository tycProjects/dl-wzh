package com.example.model

import org.json.JSONArray
import org.json.JSONObject

object TimelineSerializer {

    fun toJson(doc: TimelineDocument): String {
        val root = JSONObject()
        root.put("aspectRatio", doc.aspectRatio.name)
        root.put("resolution", doc.resolution.name)
        root.put("fps", doc.fps.name)
        root.put("watermarkEnabled", doc.watermarkEnabled)
        root.put("watermarkText", doc.watermarkText)

        val videoArray = JSONArray()
        doc.videoClips.forEach { clip ->
            videoArray.put(JSONObject().apply {
                put("id", clip.id)
                put("uri", clip.uri)
                put("displayName", clip.displayName)
                put("isImage", clip.isImage)
                put("drawableResName", clip.drawableResName ?: JSONObject.NULL)
                put("sourceDurationMs", clip.sourceDurationMs)
                put("trimStartMs", clip.trimStartMs)
                put("trimEndMs", clip.trimEndMs)
                put("speed", clip.speed.toDouble())
                put("isReversed", clip.isReversed)
                put("isFrozen", clip.isFrozen)
                put("volume", clip.volume.toDouble())
                put("isMuted", clip.isMuted)
                put("rotationDegrees", clip.rotationDegrees.toDouble())
                put("flipHorizontal", clip.flipHorizontal)
                put("flipVertical", clip.flipVertical)
                put("scale", clip.scale.toDouble())
                put("offsetX", clip.offsetX.toDouble())
                put("offsetY", clip.offsetY.toDouble())
                put("opacity", clip.opacity.toDouble())
                put("effectType", clip.effectType.name)
                put("effectIntensity", clip.effectIntensity.toDouble())
                put("transitionIn", clip.transitionIn.name)
                put("transitionDurationMs", clip.transitionDurationMs)
                put("maskType", clip.maskType.name)
                put("maskFeather", clip.maskFeather.toDouble())

                put("colorGrading", JSONObject().apply {
                    put("filterPreset", clip.colorGrading.filterPreset.name)
                    put("filterIntensity", clip.colorGrading.filterIntensity.toDouble())
                    put("brightness", clip.colorGrading.brightness.toDouble())
                    put("contrast", clip.colorGrading.contrast.toDouble())
                    put("saturation", clip.colorGrading.saturation.toDouble())
                    put("temperature", clip.colorGrading.temperature.toDouble())
                    put("tint", clip.colorGrading.tint.toDouble())
                })

                put("chromaKey", JSONObject().apply {
                    put("enabled", clip.chromaKey.enabled)
                    put("keyColorArgb", clip.chromaKey.keyColorArgb)
                    put("sensitivity", clip.chromaKey.sensitivity.toDouble())
                    put("smoothness", clip.chromaKey.smoothness.toDouble())
                })

                val kfArray = JSONArray()
                clip.keyframes.forEach { kf ->
                    kfArray.put(JSONObject().apply {
                        put("id", kf.id)
                        put("timeOffsetMs", kf.timeOffsetMs)
                        put("posX", kf.posX.toDouble())
                        put("posY", kf.posY.toDouble())
                        put("scale", kf.scale.toDouble())
                        put("rotation", kf.rotation.toDouble())
                        put("opacity", kf.opacity.toDouble())
                    })
                }
                put("keyframes", kfArray)

                val thumbArray = JSONArray()
                clip.thumbnailPaths.forEach { thumbArray.put(it) }
                put("thumbnailPaths", thumbArray)
            })
        }
        root.put("videoClips", videoArray)

        val audioArray = JSONArray()
        doc.audioClips.forEach { clip ->
            audioArray.put(JSONObject().apply {
                put("id", clip.id)
                put("uri", clip.uri)
                put("displayName", clip.displayName)
                put("sourceDurationMs", clip.sourceDurationMs)
                put("trimStartMs", clip.trimStartMs)
                put("trimEndMs", clip.trimEndMs)
                put("timelineStartMs", clip.timelineStartMs)
                put("volume", clip.volume.toDouble())
                put("fadeInMs", clip.fadeInMs)
                put("fadeOutMs", clip.fadeOutMs)
                put("eqPreset", clip.eqPreset.name)
                put("noiseReduction", clip.noiseReduction)
                put("isVoiceover", clip.isVoiceover)
                val peaks = JSONArray()
                clip.waveformPeaks.forEach { peaks.put(it.toDouble()) }
                put("waveformPeaks", peaks)
            })
        }
        root.put("audioClips", audioArray)

        val textArray = JSONArray()
        doc.textOverlays.forEach { t ->
            textArray.put(JSONObject().apply {
                put("id", t.id)
                put("text", t.text)
                put("timelineStartMs", t.timelineStartMs)
                put("durationMs", t.durationMs)
                put("font", t.font.name)
                put("fontSizeSp", t.fontSizeSp.toDouble())
                put("colorArgb", t.colorArgb)
                put("backgroundColorArgb", t.backgroundColorArgb)
                put("hasStroke", t.hasStroke)
                put("posX", t.posX.toDouble())
                put("posY", t.posY.toDouble())
                put("scale", t.scale.toDouble())
                put("rotation", t.rotation.toDouble())
                put("animation", t.animation.name)
                put("isSubtitle", t.isSubtitle)
            })
        }
        root.put("textOverlays", textArray)

        val stickerArray = JSONArray()
        doc.stickerOverlays.forEach { s ->
            stickerArray.put(JSONObject().apply {
                put("id", s.id)
                put("symbol", s.symbol)
                put("label", s.label)
                put("timelineStartMs", s.timelineStartMs)
                put("durationMs", s.durationMs)
                put("posX", s.posX.toDouble())
                put("posY", s.posY.toDouble())
                put("scale", s.scale.toDouble())
                put("rotation", s.rotation.toDouble())
                put("animation", s.animation.name)
            })
        }
        root.put("stickerOverlays", stickerArray)

        return root.toString()
    }

    fun fromJson(raw: String): TimelineDocument {
        if (raw.isBlank()) return TimelineDocument()
        return try {
            val root = JSONObject(raw)
            val aspectRatio = enumOrDefault(root.optString("aspectRatio"), AspectRatioOption.PORTRAIT_9_16)
            val resolution = enumOrDefault(root.optString("resolution"), ExportResolution.FHD_1080P)
            val fps = enumOrDefault(root.optString("fps"), ExportFps.FPS_30)
            val watermarkEnabled = root.optBoolean("watermarkEnabled", false)
            val watermarkText = root.optString("watermarkText", "VeloCut")

            val videoClips = buildList {
                val arr = root.optJSONArray("videoClips") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val cgObj = o.optJSONObject("colorGrading")
                    val ckObj = o.optJSONObject("chromaKey")
                    val kfArr = o.optJSONArray("keyframes") ?: JSONArray()
                    val keyframes = buildList {
                        for (j in 0 until kfArr.length()) {
                            val k = kfArr.getJSONObject(j)
                            add(
                                KeyframePoint(
                                    id = k.optString("id"),
                                    timeOffsetMs = k.optLong("timeOffsetMs", 0L),
                                    posX = k.optDouble("posX", 0.0).toFloat(),
                                    posY = k.optDouble("posY", 0.0).toFloat(),
                                    scale = k.optDouble("scale", 1.0).toFloat(),
                                    rotation = k.optDouble("rotation", 0.0).toFloat(),
                                    opacity = k.optDouble("opacity", 1.0).toFloat()
                                )
                            )
                        }
                    }
                    val thumbArr = o.optJSONArray("thumbnailPaths") ?: JSONArray()
                    val thumbs = (0 until thumbArr.length()).map { thumbArr.getString(it) }
                    val drawableName = if (o.isNull("drawableResName")) null else o.optString("drawableResName")

                    add(
                        VideoClip(
                            id = o.optString("id"),
                            uri = o.optString("uri"),
                            displayName = o.optString("displayName", "Clip"),
                            isImage = o.optBoolean("isImage", false),
                            drawableResName = drawableName,
                            sourceDurationMs = o.optLong("sourceDurationMs", 5000L),
                            trimStartMs = o.optLong("trimStartMs", 0L),
                            trimEndMs = o.optLong("trimEndMs", 5000L),
                            speed = o.optDouble("speed", 1.0).toFloat(),
                            isReversed = o.optBoolean("isReversed", false),
                            isFrozen = o.optBoolean("isFrozen", false),
                            volume = o.optDouble("volume", 1.0).toFloat(),
                            isMuted = o.optBoolean("isMuted", false),
                            rotationDegrees = o.optDouble("rotationDegrees", 0.0).toFloat(),
                            flipHorizontal = o.optBoolean("flipHorizontal", false),
                            flipVertical = o.optBoolean("flipVertical", false),
                            scale = o.optDouble("scale", 1.0).toFloat(),
                            offsetX = o.optDouble("offsetX", 0.0).toFloat(),
                            offsetY = o.optDouble("offsetY", 0.0).toFloat(),
                            opacity = o.optDouble("opacity", 1.0).toFloat(),
                            colorGrading = if (cgObj != null) ColorGrading(
                                filterPreset = enumOrDefault(cgObj.optString("filterPreset"), FilterPreset.NONE),
                                filterIntensity = cgObj.optDouble("filterIntensity", 0.85).toFloat(),
                                brightness = cgObj.optDouble("brightness", 0.0).toFloat(),
                                contrast = cgObj.optDouble("contrast", 0.0).toFloat(),
                                saturation = cgObj.optDouble("saturation", 0.0).toFloat(),
                                temperature = cgObj.optDouble("temperature", 0.0).toFloat(),
                                tint = cgObj.optDouble("tint", 0.0).toFloat()
                            ) else ColorGrading(),
                            effectType = enumOrDefault(o.optString("effectType"), EffectType.NONE),
                            effectIntensity = o.optDouble("effectIntensity", 0.6).toFloat(),
                            transitionIn = enumOrDefault(o.optString("transitionIn"), TransitionType.CUT),
                            transitionDurationMs = o.optLong("transitionDurationMs", 500L),
                            maskType = enumOrDefault(o.optString("maskType"), MaskType.NONE),
                            maskFeather = o.optDouble("maskFeather", 0.2).toFloat(),
                            chromaKey = if (ckObj != null) ChromaKeyConfig(
                                enabled = ckObj.optBoolean("enabled", false),
                                keyColorArgb = ckObj.optLong("keyColorArgb", 0xFF00C853L),
                                sensitivity = ckObj.optDouble("sensitivity", 0.4).toFloat(),
                                smoothness = ckObj.optDouble("smoothness", 0.2).toFloat()
                            ) else ChromaKeyConfig(),
                            keyframes = keyframes,
                            thumbnailPaths = thumbs
                        )
                    )
                }
            }

            val audioClips = buildList {
                val arr = root.optJSONArray("audioClips") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val peaksArr = o.optJSONArray("waveformPeaks") ?: JSONArray()
                    val peaks = (0 until peaksArr.length()).map { peaksArr.getDouble(it).toFloat() }
                    add(
                        AudioClip(
                            id = o.optString("id"),
                            uri = o.optString("uri"),
                            displayName = o.optString("displayName", "Audio"),
                            sourceDurationMs = o.optLong("sourceDurationMs", 10000L),
                            trimStartMs = o.optLong("trimStartMs", 0L),
                            trimEndMs = o.optLong("trimEndMs", 10000L),
                            timelineStartMs = o.optLong("timelineStartMs", 0L),
                            volume = o.optDouble("volume", 0.85).toFloat(),
                            fadeInMs = o.optLong("fadeInMs", 300L),
                            fadeOutMs = o.optLong("fadeOutMs", 500L),
                            eqPreset = enumOrDefault(o.optString("eqPreset"), AudioEqPreset.FLAT),
                            noiseReduction = o.optBoolean("noiseReduction", false),
                            isVoiceover = o.optBoolean("isVoiceover", false),
                            waveformPeaks = peaks
                        )
                    )
                }
            }

            val textOverlays = buildList {
                val arr = root.optJSONArray("textOverlays") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        TextOverlay(
                            id = o.optString("id"),
                            text = o.optString("text", "Title"),
                            timelineStartMs = o.optLong("timelineStartMs", 0L),
                            durationMs = o.optLong("durationMs", 3500L),
                            font = enumOrDefault(o.optString("font"), TextFontOption.BEBAS_NEUE),
                            fontSizeSp = o.optDouble("fontSizeSp", 28.0).toFloat(),
                            colorArgb = o.optLong("colorArgb", 0xFFFFFFFFL),
                            backgroundColorArgb = o.optLong("backgroundColorArgb", 0x990A0D12L),
                            hasStroke = o.optBoolean("hasStroke", true),
                            posX = o.optDouble("posX", 0.5).toFloat(),
                            posY = o.optDouble("posY", 0.78).toFloat(),
                            scale = o.optDouble("scale", 1.0).toFloat(),
                            rotation = o.optDouble("rotation", 0.0).toFloat(),
                            animation = enumOrDefault(o.optString("animation"), TextAnimationType.FADE),
                            isSubtitle = o.optBoolean("isSubtitle", false)
                        )
                    )
                }
            }

            val stickerOverlays = buildList {
                val arr = root.optJSONArray("stickerOverlays") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        StickerOverlay(
                            id = o.optString("id"),
                            symbol = o.optString("symbol", "✨"),
                            label = o.optString("label", "Sparkle"),
                            timelineStartMs = o.optLong("timelineStartMs", 0L),
                            durationMs = o.optLong("durationMs", 3000L),
                            posX = o.optDouble("posX", 0.5).toFloat(),
                            posY = o.optDouble("posY", 0.35).toFloat(),
                            scale = o.optDouble("scale", 1.0).toFloat(),
                            rotation = o.optDouble("rotation", 0.0).toFloat(),
                            animation = enumOrDefault(o.optString("animation"), TextAnimationType.POP)
                        )
                    )
                }
            }

            TimelineDocument(
                aspectRatio = aspectRatio,
                resolution = resolution,
                fps = fps,
                videoClips = videoClips,
                audioClips = audioClips,
                textOverlays = textOverlays,
                stickerOverlays = stickerOverlays,
                watermarkEnabled = watermarkEnabled,
                watermarkText = watermarkText
            )
        } catch (_: Exception) {
            TimelineDocument()
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T {
        if (name.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(name) }.getOrDefault(default)
    }
}
