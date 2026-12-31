package com.example.snow

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.example.data.SnowConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure physics & hardware-accelerated Canvas renderer for falling snowflakes
 * and a dynamically accumulating bottom snowbank.
 *
 * Shared by both the system WindowManager overlay view and the in-app live preview.
 */
class SnowSimulation(
    private val density: Float,
    private val maxFlakeCapacity: Int = 180,
    private val isPreviewMode: Boolean = false
) {
    private class Flake(
        var x: Float = 0f,
        var y: Float = 0f,
        var radius: Float = 3f,
        var depth: Float = 0.5f, // 0.25 = far, 1.0 = near
        var fallSpeed: Float = 60f,
        var swayAmp: Float = 18f,
        var swayFreq: Float = 1.2f,
        var phase: Float = 0f,
        var rotation: Float = 0f,
        var spinSpeed: Float = 0.4f,
        var isCrystal: Boolean = false,
        var alphaScale: Float = 1f,
        var isBurst: Boolean = false
    )

    private class Sparkle(
        var x: Float = 0f,
        var y: Float = 0f,
        var vx: Float = 0f,
        var vy: Float = 0f,
        var size: Float = 2f,
        var life: Float = 0f,
        var maxLife: Float = 0.6f,
        var active: Boolean = false
    )

    private val random = Random(System.nanoTime())
    private val flakes = ArrayList<Flake>(maxFlakeCapacity)
    private val sparkles = Array(72) { Sparkle() }
    private var nextSparkleIdx = 0

    private var width = 0f
    private var height = 0f
    private var config = SnowConfig()

    // Heightmap representing accumulated snow depth in pixels at evenly spaced columns
    private var heightMap = FloatArray(0)
    private var columnWidth = 1f
    private var averageDepthRatio = 0f
    private var clearSweepVelocity = 0f
    private var isClearing = false
    private var elapsed = 0f

    // Gravity/tilt wind offset in [-1, 1] provided from accelerometer when enabled
    private var externalTiltX = 0f

    // Cached reusable drawing primitives
    private val flakePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val crystalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val driftFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val driftShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val driftEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val driftPath = Path()
    private val shadowPath = Path()

    private var cachedShaderHeight = -1f
    private var cachedShaderGroundY = -1f
    private var cachedBaseColor = 0
    private var cachedShadowColor = 0

    private var depthListenerCooldown = 0f

    var onDepthChanged: ((Int) -> Unit)? = null

    fun setSize(newWidth: Float, newHeight: Float) {
        if (newWidth <= 0f || newHeight <= 0f) return
        val sizeChanged = (newWidth != width || newHeight != height)
        width = newWidth
        height = newHeight
        if (!sizeChanged && heightMap.isNotEmpty()) return

        val desiredStep = max(5f * density, if (isPreviewMode) 7f * density else 9f * density)
        val columnCount = max(24, (width / desiredStep).toInt() + 1)
        val oldMap = heightMap
        heightMap = FloatArray(columnCount)
        columnWidth = width / (columnCount - 1).coerceAtLeast(1)

        if (oldMap.isNotEmpty()) {
            // Resample existing snowbank cleanly across new orientation/size
            for (i in heightMap.indices) {
                val t = i.toFloat() / (heightMap.size - 1).coerceAtLeast(1)
                val oldIdx = (t * (oldMap.size - 1)).toInt().coerceIn(0, oldMap.lastIndex)
                heightMap[i] = oldMap[oldIdx]
            }
        } else if (isPreviewMode) {
            // Seed a delicate initial snow mound in the in-app preview so users immediately see accumulation
            val seedMax = (config.maxPileHeightDp * density) * 0.34f
            for (i in heightMap.indices) {
                val u = i.toFloat() / (heightMap.size - 1).coerceAtLeast(1)
                val hill = (0.48f + 0.32f * sin(u * PI.toFloat() * 1.6f + 0.4f) +
                    0.20f * cos(u * PI.toFloat() * 3.1f))
                heightMap[i] = (seedMax * hill).coerceAtLeast(4f * density)
            }
        }

        ensureFlakeCount(distributeVertically = flakes.isEmpty())
        cachedShaderGroundY = -1f
    }

    fun updateConfig(newConfig: SnowConfig) {
        config = newConfig
        if (width > 0f && height > 0f) {
            ensureFlakeCount(distributeVertically = false)
        }
    }

    fun setTiltX(tiltX: Float) {
        // Low-pass smooth filter
        val clamped = tiltX.coerceIn(-1f, 1f)
        externalTiltX = externalTiltX * 0.85f + clamped * 0.15f
    }

    fun triggerGust() {
        if (width <= 0f || height <= 0f) return
        val extraCount = if (isPreviewMode) 28 else 42
        repeat(extraCount) {
            if (flakes.size < maxFlakeCapacity + 45) {
                val f = createFlake(randomY = false).apply {
                    y = -random.nextFloat() * (height * 0.35f)
                    fallSpeed *= 1.35f
                    isBurst = true
                }
                flakes.add(f)
            }
        }
    }

    fun clearSnow() {
        if (heightMap.isEmpty() || width <= 0f || height <= 0f) return
        isClearing = true
        clearSweepVelocity = max(22f * density, effectiveMaxPilePx() * 2.2f)
        val groundY = effectiveGroundY()
        // Launch joyful puff of rising sparkles across the crest
        for (i in 0 until 26) {
            val col = random.nextInt(heightMap.size)
            val sx = col * columnWidth
            val sy = groundY - heightMap[col]
            spawnSparkle(
                x = sx,
                y = sy,
                vx = (random.nextFloat() - 0.5f) * 85f * density,
                vy = -(35f + random.nextFloat() * 90f) * density,
                size = (2.2f + random.nextFloat() * 3.8f) * density,
                life = 0.55f + random.nextFloat() * 0.45f
            )
        }
    }

    private fun effectiveMaxPilePx(): Float {
        val raw = config.maxPileHeightDp * density
        val maxAllowed = if (isPreviewMode) height * 0.34f else height * 0.28f
        return raw.coerceIn(14f * density, max(20f * density, maxAllowed))
    }

    private fun effectiveGroundY(): Float {
        val marginPx = if (isPreviewMode) {
            min(config.bottomMarginDp * density * 0.35f, height * 0.14f)
        } else {
            (config.bottomMarginDp * density).coerceIn(0f, height * 0.20f)
        }
        return height - marginPx
    }

    private fun targetFlakeCount(): Int {
        val base = if (isPreviewMode) 115 else maxFlakeCapacity
        return (base * (0.22f + config.intensity * 0.78f)).toInt().coerceIn(18, maxFlakeCapacity)
    }

    private fun ensureFlakeCount(distributeVertically: Boolean) {
        val target = targetFlakeCount()
        while (flakes.size < target) {
            flakes.add(createFlake(randomY = distributeVertically))
        }
        // Trim non-burst excess gradually
        var idx = flakes.lastIndex
        while (flakes.size > target && idx >= 0) {
            if (!flakes[idx].isBurst) {
                flakes.removeAt(idx)
            }
            idx--
        }
    }

    private fun createFlake(randomY: Boolean): Flake {
        val f = Flake()
        resetFlake(f, randomY)
        return f
    }

    private fun resetFlake(f: Flake, randomY: Boolean) {
        val depth = 0.25f + random.nextFloat() * 0.75f
        val sizeFactor = config.flakeSize * (if (isPreviewMode) 0.78f else 1.0f)
        f.depth = depth
        f.radius = (1.6f + depth * 4.1f) * sizeFactor * density
        f.fallSpeed = (34f + depth * 82f) * density
        f.swayAmp = (10f + depth * 28f) * density
        f.swayFreq = 0.7f + random.nextFloat() * 1.15f
        f.phase = random.nextFloat() * (2f * PI.toFloat())
        f.rotation = random.nextFloat() * (2f * PI.toFloat())
        f.spinSpeed = (random.nextFloat() - 0.5f) * 1.5f
        f.isCrystal = config.showCrystalFlakes && depth > 0.60f && random.nextFloat() < 0.42f
        f.alphaScale = 0.40f + depth * 0.60f
        f.isBurst = false

        // Spawn slightly wider horizontally so strong wind never leaves an empty edge
        val horizontalPad = width * 0.22f
        f.x = -horizontalPad + random.nextFloat() * (width + horizontalPad * 2f)
        f.y = if (randomY) {
            random.nextFloat() * height
        } else {
            -f.radius * 3f - random.nextFloat() * (if (isPreviewMode) 36f else 80f) * density
        }
    }

    fun step(deltaSeconds: Float) {
        if (width <= 0f || height <= 0f || heightMap.isEmpty()) return
        val dt = deltaSeconds.coerceIn(0.001f, 0.05f)
        elapsed += dt

        val maxPilePx = effectiveMaxPilePx()
        val groundY = effectiveGroundY()
        val windNorm = (config.windStrength + if (config.tiltWindEnabled) externalTiltX * 0.75f else 0f)
            .coerceIn(-1.4f, 1.4f)
        val windPxPerSec = windNorm * 145f * density
        val speedMult = config.fallSpeed

        // 1. Update snowflakes & handle landing accumulation
        var i = flakes.lastIndex
        val horizontalPad = width * 0.24f
        while (i >= 0) {
            val f = flakes[i]
            val sway = sin(elapsed * f.swayFreq + f.phase) * f.swayAmp * dt * 1.3f
            f.x += (windPxPerSec * (0.45f + f.depth * 0.7f)) * dt + sway
            f.y += f.fallSpeed * speedMult * dt
            f.rotation += f.spinSpeed * dt

            // Wrap horizontally so snow stays dense across the full screen width
            if (f.x < -horizontalPad) f.x = width + horizontalPad * 0.6f
            else if (f.x > width + horizontalPad) f.x = -horizontalPad * 0.6f

            // Check landing against bottom snowbank
            if (f.x in 0f..width && f.y >= groundY - maxPilePx - f.radius) {
                val col = ((f.x / columnWidth).toInt()).coerceIn(0, heightMap.lastIndex)
                val surfaceY = groundY - heightMap[col]
                if (f.y + f.radius * 0.45f >= surfaceY) {
                    if (!isClearing) {
                        depositSnow(col, f.radius, maxPilePx)
                        if (f.depth > 0.68f && random.nextFloat() < 0.28f) {
                            spawnSparkle(
                                x = f.x,
                                y = surfaceY,
                                vx = (random.nextFloat() - 0.5f) * 20f * density,
                                vy = -(10f + random.nextFloat() * 18f) * density,
                                size = (1.4f + random.nextFloat() * 1.8f) * density,
                                life = 0.35f + random.nextFloat() * 0.25f
                            )
                        }
                    }
                    if (f.isBurst && flakes.size > targetFlakeCount()) {
                        flakes.removeAt(i)
                    } else {
                        resetFlake(f, randomY = false)
                    }
                    i--
                    continue
                }
            }

            if (f.y > height + f.radius * 4f) {
                if (f.isBurst && flakes.size > targetFlakeCount()) {
                    flakes.removeAt(i)
                } else {
                    resetFlake(f, randomY = false)
                }
            }
            i--
        }

        // 2. Clear sweep animation
        if (isClearing) {
            var remaining = 0f
            for (c in heightMap.indices) {
                val v = (heightMap[c] - clearSweepVelocity * dt).coerceAtLeast(0f)
                heightMap[c] = v
                remaining += v
            }
            if (remaining <= 0.5f) {
                heightMap.fill(0f)
                isClearing = false
            }
        } else {
            // 3. Organic avalanche / angle-of-repose smoothing so drifts stay pillowy
            relaxSnowBank(dt, maxPilePx, windNorm)
        }

        // 4. Update sparkles
        for (s in sparkles) {
            if (!s.active) continue
            s.life += dt
            if (s.life >= s.maxLife) {
                s.active = false
                continue
            }
            s.x += s.vx * dt
            s.y += s.vy * dt
            s.vy += 45f * density * dt
        }

        // 5. Compute and emit depth metric sparingly
        depthListenerCooldown -= dt
        if (depthListenerCooldown <= 0f) {
            depthListenerCooldown = 0.28f
            var sum = 0f
            for (c in heightMap.indices) sum += heightMap[c]
            val avg = sum / heightMap.size.coerceAtLeast(1)
            averageDepthRatio = (avg / maxPilePx).coerceIn(0f, 1f)
            onDepthChanged?.invoke((averageDepthRatio * 100f).toInt())
        }
    }

    private fun depositSnow(centerCol: Int, flakeRadius: Float, maxPilePx: Float) {
        val currentDepth = heightMap[centerCol]
        val headroomFactor = (1f - (currentDepth / maxPilePx) * 0.65f).coerceIn(0.18f, 1f)
        // Slightly faster accumulation in preview mode so user sees drifts grow naturally right away
        val gainScale = if (isPreviewMode) 0.52f else 0.42f
        val baseAmount = max(0.7f * density, flakeRadius * gainScale) * headroomFactor

        val kernelRadius = 3
        for (offset in -kernelRadius..kernelRadius) {
            val idx = centerCol + offset
            if (idx !in heightMap.indices) continue
            val weight = when (kotlin.math.abs(offset)) {
                0 -> 0.42f
                1 -> 0.26f
                2 -> 0.12f
                else -> 0.05f
            }
            val next = heightMap[idx] + baseAmount * weight
            heightMap[idx] = min(next, maxPilePx * 1.06f)
        }
    }

    private fun relaxSnowBank(dt: Float, maxPilePx: Float, windNorm: Float) {
        val maxSlope = 2.6f * density
        val slideRate = 0.34f
        val tiltBias = if (config.tiltWindEnabled) externalTiltX * 0.6f * density else 0f

        for (c in 0 until heightMap.lastIndex) {
            val diff = heightMap[c] - heightMap[c + 1] + tiltBias
            if (diff > maxSlope) {
                val transfer = (diff - maxSlope) * slideRate
                heightMap[c] = (heightMap[c] - transfer).coerceAtLeast(0f)
                heightMap[c + 1] = min(heightMap[c + 1] + transfer, maxPilePx * 1.08f)
            } else if (diff < -maxSlope) {
                val transfer = (-diff - maxSlope) * slideRate
                heightMap[c + 1] = (heightMap[c + 1] - transfer).coerceAtLeast(0f)
                heightMap[c] = min(heightMap[c] + transfer, maxPilePx * 1.08f)
            }
        }

        // Gentle clamp & subtle compaction/auto-melt when pile nears max height
        var avg = 0f
        for (c in heightMap.indices) avg += heightMap[c]
        avg /= heightMap.size.coerceAtLeast(1)

        if (config.autoMelt && avg > maxPilePx * 0.72f) {
            val meltRate = (1.6f + config.intensity * 1.5f) * density * dt *
                ((avg / maxPilePx - 0.68f).coerceIn(0.05f, 0.45f))
            for (c in heightMap.indices) {
                heightMap[c] = (heightMap[c] - meltRate).coerceAtLeast(0f)
            }
        } else {
            // Very soft drift breeze push when strong wind blows
            if (kotlin.math.abs(windNorm) > 0.45f && random.nextFloat() < 0.25f) {
                val dir = if (windNorm > 0f) 1 else -1
                val src = random.nextInt(1, (heightMap.size - 1).coerceAtLeast(2))
                val dst = (src + dir).coerceIn(0, heightMap.lastIndex)
                val shift = min(heightMap[src] * 0.03f, 0.8f * density)
                heightMap[src] = (heightMap[src] - shift).coerceAtLeast(0f)
                heightMap[dst] = min(heightMap[dst] + shift, maxPilePx * 1.06f)
            }
        }
    }

    private fun spawnSparkle(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        size: Float,
        life: Float
    ) {
        val s = sparkles[nextSparkleIdx]
        nextSparkleIdx = (nextSparkleIdx + 1) % sparkles.size
        s.x = x
        s.y = y
        s.vx = vx
        s.vy = vy
        s.size = size
        s.life = 0f
        s.maxLife = life
        s.active = true
    }

    fun draw(canvas: Canvas) {
        if (width <= 0f || height <= 0f || heightMap.isEmpty()) return

        val opacity = config.opacity.coerceIn(0.25f, 1.0f)
        val baseColor = config.snowTint.baseColorArgb
        val shadowColor = config.snowTint.shadowColorArgb
        val highlightColor = config.snowTint.highlightColorArgb
        val groundY = effectiveGroundY()

        // 1. Draw far & mid falling flakes
        for (idx in flakes.indices) {
            val f = flakes[idx]
            if (f.depth <= 0.72f) drawFlake(canvas, f, baseColor, opacity)
        }

        // 2. Draw accumulated pillowy snowbank at the bottom
        drawSnowBank(canvas, groundY, opacity, baseColor, shadowColor, highlightColor)

        // 3. Draw foreground flakes (including detailed 6-point crystal stars)
        for (idx in flakes.indices) {
            val f = flakes[idx]
            if (f.depth > 0.72f) drawFlake(canvas, f, baseColor, opacity)
        }

        // 4. Draw landing & clear-sweep sparkles
        for (s in sparkles) {
            if (!s.active) continue
            val t = (s.life / s.maxLife).coerceIn(0f, 1f)
            val alpha = ((1f - t) * 235f * opacity).toInt().coerceIn(0, 255)
            sparklePaint.color = withAlpha(highlightColor, alpha)
            val r = s.size * (1f - t * 0.45f)
            canvas.drawCircle(s.x, s.y, r, sparklePaint)
        }
    }

    private fun drawFlake(canvas: Canvas, f: Flake, baseColor: Int, opacity: Float) {
        if (f.x < -f.radius * 3f || f.x > width + f.radius * 3f || f.y < -f.radius * 3f) return
        val alpha = (255f * f.alphaScale * opacity).toInt().coerceIn(28, 255)

        if (f.isCrystal) {
            crystalPaint.color = withAlpha(baseColor, alpha)
            crystalPaint.strokeWidth = max(1.1f * density, f.radius * 0.17f)
            canvas.save()
            canvas.translate(f.x, f.y)
            canvas.rotate(Math.toDegrees(f.rotation.toDouble()).toFloat())
            val arm = f.radius * 1.15f
            val branchPos = arm * 0.56f
            val branchLen = arm * 0.34f
            for (k in 0 until 6) {
                canvas.save()
                canvas.rotate(k * 60f)
                canvas.drawLine(0f, 0f, 0f, -arm, crystalPaint)
                canvas.drawLine(0f, -branchPos, branchLen * 0.7f, -branchPos - branchLen * 0.65f, crystalPaint)
                canvas.drawLine(0f, -branchPos, -branchLen * 0.7f, -branchPos - branchLen * 0.65f, crystalPaint)
                canvas.restore()
            }
            // Tiny glowing core
            flakePaint.color = withAlpha(baseColor, (alpha * 0.85f).toInt())
            canvas.drawCircle(0f, 0f, f.radius * 0.24f, flakePaint)
            canvas.restore()
        } else {
            // Soft outer halo for depth + crisp core
            val haloAlpha = (alpha * 0.26f).toInt()
            flakePaint.color = withAlpha(baseColor, haloAlpha)
            canvas.drawCircle(f.x, f.y, f.radius * 1.45f, flakePaint)
            flakePaint.color = withAlpha(baseColor, alpha)
            canvas.drawCircle(f.x, f.y, f.radius, flakePaint)
        }
    }

    private fun drawSnowBank(
        canvas: Canvas,
        groundY: Float,
        opacity: Float,
        baseColor: Int,
        shadowColor: Int,
        highlightColor: Int
    ) {
        var maxH = 0f
        for (h in heightMap) if (h > maxH) maxH = h
        if (maxH < 1.2f) return

        // Update cached vertical gradient shader only when geometry or tint changes
        val topRef = groundY - max(maxH, 16f * density)
        if (cachedShaderHeight != height ||
            cachedShaderGroundY != groundY ||
            cachedBaseColor != baseColor ||
            cachedShadowColor != shadowColor
        ) {
            cachedShaderHeight = height
            cachedShaderGroundY = groundY
            cachedBaseColor = baseColor
            cachedShadowColor = shadowColor
            driftFillPaint.shader = LinearGradient(
                0f, topRef, 0f, height,
                intArrayOf(
                    withAlpha(baseColor, (242f * opacity).toInt()),
                    withAlpha(shadowColor, (226f * opacity).toInt())
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        } else {
            driftFillPaint.alpha = (255f * opacity).toInt().coerceIn(60, 255)
        }

        // Smooth crest contour using midpoint quadratic Bezier segments
        driftPath.reset()
        shadowPath.reset()

        val firstY = groundY - heightMap[0]
        driftPath.moveTo(-4f, height + 4f)
        driftPath.lineTo(-4f, firstY)

        shadowPath.moveTo(-4f, height + 4f)
        val shadowOffset = 4f * density
        shadowPath.lineTo(-4f, (firstY - shadowOffset * 0.45f).coerceAtMost(height))

        for (i in 0 until heightMap.lastIndex) {
            val x0 = i * columnWidth
            val y0 = groundY - heightMap[i]
            val x1 = (i + 1) * columnWidth
            val y1 = groundY - heightMap[i + 1]
            val midX = (x0 + x1) * 0.5f
            val midY = (y0 + y1) * 0.5f
            driftPath.quadTo(x0, y0, midX, midY)

            // Secondary gentle ridge offset for 3D pillowy look
            val wave = sin(i * 0.28f + 1.1f) * 2.5f * density
            shadowPath.quadTo(x0, y0 - shadowOffset * 0.35f + wave, midX, midY - shadowOffset * 0.35f + wave)
        }

        val lastX = width + 4f
        val lastY = groundY - heightMap[heightMap.lastIndex]
        driftPath.lineTo(lastX, lastY)
        driftPath.lineTo(lastX, height + 4f)
        driftPath.close()

        shadowPath.lineTo(lastX, lastY - shadowOffset * 0.3f)
        shadowPath.lineTo(lastX, height + 4f)
        shadowPath.close()

        // 1. Soft recessed back drift ridge
        driftShadowPaint.color = withAlpha(shadowColor, (120f * opacity).toInt())
        canvas.drawPath(shadowPath, driftShadowPaint)

        // 2. Main snowbank body
        canvas.drawPath(driftPath, driftFillPaint)

        // 3. Soft sunlit frosted rim along crest
        driftEdgePaint.color = withAlpha(highlightColor, (220f * opacity).toInt())
        driftEdgePaint.strokeWidth = 2.0f * density
        driftPath.reset()
        driftPath.moveTo(0f, firstY)
        for (i in 0 until heightMap.lastIndex) {
            val x0 = i * columnWidth
            val y0 = groundY - heightMap[i]
            val x1 = (i + 1) * columnWidth
            val y1 = groundY - heightMap[i + 1]
            driftPath.quadTo(x0, y0, (x0 + x1) * 0.5f, (y0 + y1) * 0.5f)
        }
        driftPath.lineTo(width, lastY)
        canvas.drawPath(driftPath, driftEdgePaint)

        // 4. Gentle twinkling snow crystals nestled on the surface
        val shimmerCount = if (isPreviewMode) 12 else 18
        for (s in 0 until shimmerCount) {
            val phase = s * 1.93f
            val frac = ((s * 0.6180339f) % 1f)
            val col = (frac * (heightMap.size - 1)).toInt().coerceIn(0, heightMap.lastIndex)
            val depth = heightMap[col]
            if (depth < 6f * density) continue
            val pulse = (0.5f + 0.5f * sin(elapsed * 2.1f + phase))
            val alpha = (pulse * pulse * 185f * opacity).toInt()
            if (alpha < 18) continue
            val sx = col * columnWidth
            val sy = groundY - depth * (0.28f + 0.58f * ((s * 0.37f) % 1f))
            sparklePaint.color = withAlpha(highlightColor, alpha)
            canvas.drawCircle(sx, sy, (1.1f + pulse * 1.1f) * density, sparklePaint)
        }
    }

    private fun withAlpha(argb: Int, alpha: Int): Int {
        return Color.argb(
            alpha.coerceIn(0, 255),
            Color.red(argb),
            Color.green(argb),
            Color.blue(argb)
        )
    }
}
