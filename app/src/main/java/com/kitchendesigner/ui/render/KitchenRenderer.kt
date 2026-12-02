package com.kitchendesigner.ui.render

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Surface
import android.view.SurfaceView
import android.view.Choreographer
import androidx.core.content.FileProvider
import com.google.android.filament.Box
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndexBuffer
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.RenderableManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.SwapChain
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import com.google.android.filament.VertexBuffer
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.kitchendesigner.model.FinishPart
import com.kitchendesigner.model.ItemKind
import com.kitchendesigner.model.Project
import com.kitchendesigner.model.SurfaceKind
import com.kitchendesigner.model.surfaceFor
import java.io.File
import java.io.FileOutputStream
import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Per-group look for the lit material. Metal and paint values are set by hand, not measured. */
private class LitStyle(
    val kind: SurfaceKind,
    val tint: Long,
    val roughness: Float,
    val metallic: Float,
    val clearCoat: Float,
    val uvScale: Float,
)

/**
 * Filament-based renderer for the kitchen preview. It owns the engine and draws into a SurfaceView.
 * All calls must come from the main thread. Create one per screen and call [release] on dispose.
 */
class KitchenRenderer(appContext: Context) : UiHelper.RendererCallback {
    private val app = appContext.applicationContext

    /** False when the device cannot create a Filament engine (for example no GLES 3.0 or Vulkan). */
    val isSupported: Boolean

    private var engine: Engine? = null
    private var renderer: Renderer? = null
    private var scene: Scene? = null
    private var view: View? = null
    private var camera: Camera? = null
    private var cameraEntity = 0
    private var swapChain: SwapChain? = null
    private var uiHelper: UiHelper? = null
    private var surfaceView: SurfaceView? = null

    private var litMaterial: Material? = null
    private var unlitMaterial: Material? = null
    private val sampler = TextureSampler(TextureSampler.MinFilter.LINEAR, TextureSampler.MagFilter.LINEAR).apply {
        setWrapModeS(TextureSampler.WrapMode.REPEAT)
        setWrapModeT(TextureSampler.WrapMode.REPEAT)
    }

    private val textures = HashMap<SurfaceKind, Texture>()
    private val instances = ArrayList<MaterialInstance>()
    private val entities = ArrayList<Int>()
    private val vertexBuffers = ArrayList<VertexBuffer>()
    private val indexBuffers = ArrayList<IndexBuffer>()
    private val uploaded = ArrayList<Buffer>()
    private var skybox: Skybox? = null
    private var indirect: IndirectLight? = null

    private var project: Project? = null
    private var night = false
    private var walkMode = false
    private var dirty = true

    private var vw = 0
    private var vh = 0

    // Orbit camera state.
    private var orbitYaw = 0.35
    private var orbitPitch = 0.35
    private var orbitRadius = 6.0

    // Walk camera state, in metres on the floor plan.
    private var walkInit = false
    private var walkX = 2f
    private var walkZ = 2f
    private var walkYaw = PI.toFloat()
    private var walkPitch = 0f

    private var running = false
    private val choreographer: Choreographer = Choreographer.getInstance()
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            renderFrame()
            choreographer.postFrameCallback(this)
        }
    }

    init {
        var ok = false
        try {
            val eng = Engine.create()
            engine = eng
            renderer = eng.createRenderer()
            scene = eng.createScene()
            val v = eng.createView()
            v.setScene(scene)
            v.setShadowingEnabled(true)
            v.setShadowType(View.ShadowType.PCF)
            v.setPostProcessingEnabled(true)
            view = v
            cameraEntity = EntityManager.get().create()
            val cam = eng.createCamera(cameraEntity)
            camera = cam
            v.setCamera(cam)
            cam.setProjection(50.0, 1.0, 0.05, 100.0, Camera.Fov.VERTICAL)
            litMaterial = loadMaterial(eng, "materials/kitchen_lit.filamat")
            unlitMaterial = loadMaterial(eng, "materials/kitchen_unlit.filamat")
            ok = true
        } catch (t: Throwable) {
            ok = false
        }
        isSupported = ok
        if (!ok) releaseEngineAfterFailure()
    }

    private fun releaseEngineAfterFailure() {
        val eng = engine
        engine = null
        try {
            eng?.destroy()
        } catch (t: Throwable) {
            // Nothing else to free: the engine was never fully created.
        }
    }

    private fun loadMaterial(eng: Engine, path: String): Material {
        val bytes = app.assets.open(path).use { it.readBytes() }
        val buf = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        buf.put(bytes)
        buf.rewind()
        return Material.Builder().payload(buf, buf.remaining()).build(eng)
    }

    /** Set by the Compose screen. Rebuilds the scene on the next frame when the plan changes. */
    fun setProject(p: Project) {
        if (project == p) return
        project = p
        dirty = true
    }

    fun setNight(value: Boolean) {
        if (night == value) return
        night = value
        dirty = true
    }

    fun setWalkMode(value: Boolean) {
        walkMode = value
        if (value && !walkInit) {
            val p = project
            if (p != null) {
                walkX = p.roomWidthMm / 2000f
                walkZ = p.roomDepthMm * 0.85f / 1000f
            }
            walkYaw = PI.toFloat()
            walkPitch = 0f
            walkInit = true
        }
    }

    /** Attaches the renderer to a SurfaceView. The view should be a fresh one for each screen. */
    fun attach(surfaceView: SurfaceView) {
        this.surfaceView = surfaceView
        val helper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
        helper.setRenderCallback(this)
        helper.setOpaque(true)
        helper.attachTo(surfaceView)
        uiHelper = helper
    }

    /** Orbit drag in pixels. Walk mode uses [look] instead. */
    fun orbit(dx: Float, dy: Float) {
        orbitYaw -= dx * 0.01
        orbitPitch = (orbitPitch + dy * 0.01).coerceIn(0.05, 1.4)
    }

    /** Pinch zoom. Scale above 1 moves the camera closer in orbit mode. */
    fun zoom(scale: Float) {
        if (scale <= 0f) return
        orbitRadius = (orbitRadius / scale).coerceIn(1.0, 25.0)
    }

    /** Walk-mode look in pixels: dragging right turns the view to the right. */
    fun look(dx: Float, dy: Float) {
        walkYaw -= dx * 0.005f
        walkPitch = (walkPitch - dy * 0.005f).coerceIn(-1.0f, 1.0f)
    }

    /** Walk-mode movement in metres. Forward is along the view, right is across it. */
    fun move(forward: Float, right: Float) {
        val p = project ?: return
        val dx = sin(walkYaw) * forward - cos(walkYaw) * right
        val dz = cos(walkYaw) * forward + sin(walkYaw) * right
        val w = p.roomWidthMm / 1000f
        val d = p.roomDepthMm / 1000f
        walkX = (walkX + dx).coerceIn(0.3f, max(0.3f, w - 0.3f))
        walkZ = (walkZ + dz).coerceIn(0.3f, max(0.3f, d - 0.3f))
    }

    /** Copies the current view and opens the share sheet with the PNG. Result is null on failure. */
    fun captureScreenshot(onResult: (Uri?) -> Unit) {
        val sv = surfaceView
        if (sv == null || sv.width <= 0 || sv.height <= 0) {
            onResult(null)
            return
        }
        val bmp = Bitmap.createBitmap(sv.width, sv.height, Bitmap.Config.ARGB_8888)
        PixelCopy.request(sv, bmp, { result ->
            if (result != PixelCopy.SUCCESS) {
                bmp.recycle()
                onResult(null)
            } else {
                val uri = saveBitmap(bmp)
                bmp.recycle()
                onResult(uri)
            }
        }, Handler(Looper.getMainLooper()))
    }

    private fun saveBitmap(bmp: Bitmap): Uri? = try {
        val dir = File(app.cacheDir, "renders").apply { mkdirs() }
        val file = File(dir, "kitchen_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
    } catch (t: Throwable) {
        null
    }

    override fun onNativeWindowChanged(surface: Surface) {
        val eng = engine ?: return
        swapChain?.let { eng.destroySwapChain(it) }
        swapChain = eng.createSwapChain(surface)
        running = true
        choreographer.removeFrameCallback(frameCallback)
        choreographer.postFrameCallback(frameCallback)
    }

    override fun onDetachedFromSurface() {
        running = false
        choreographer.removeFrameCallback(frameCallback)
        val eng = engine
        swapChain?.let { eng?.destroySwapChain(it) }
        swapChain = null
    }

    override fun onResized(width: Int, height: Int) {
        vw = width
        vh = height
        view?.setViewport(Viewport(0, 0, width, height))
    }

    private fun renderFrame() {
        val eng = engine ?: return
        if (dirty) rebuild(eng)
        updateCamera()
        val sc = swapChain ?: return
        val r = renderer ?: return
        val v = view ?: return
        if (r.beginFrame(sc, System.nanoTime())) {
            r.render(v)
            r.endFrame()
        }
    }

    private fun updateCamera() {
        val cam = camera ?: return
        val p = project ?: return
        val w = p.roomWidthMm / 1000f
        val d = p.roomDepthMm / 1000f
        val aspect = if (vh > 0) vw.toDouble() / vh.toDouble() else 1.0
        cam.setProjection(50.0, aspect, 0.05, 100.0, Camera.Fov.VERTICAL)
        val eye: Vec3
        val target: Vec3
        if (walkMode) {
            eye = Vec3(walkX, 1.6f, walkZ)
            val dir = Vec3(
                sin(walkYaw) * cos(walkPitch), sin(walkPitch), cos(walkYaw) * cos(walkPitch),
            )
            target = eye + dir
        } else {
            target = Vec3(w / 2f, 0.9f, d / 2f)
            val offset = Vec3(
                (sin(orbitYaw) * cos(orbitPitch)).toFloat(),
                sin(orbitPitch).toFloat(),
                (cos(orbitYaw) * cos(orbitPitch)).toFloat(),
            )
            eye = target + offset * orbitRadius.toFloat()
        }
        cam.lookAt(
            doubleArrayOf(eye.x.toDouble(), eye.y.toDouble(), eye.z.toDouble()),
            doubleArrayOf(target.x.toDouble(), target.y.toDouble(), target.z.toDouble()),
            doubleArrayOf(0.0, 1.0, 0.0),
        )
    }

    /** Destroys last frame's scene objects and builds the scene for the current project and time of day. */
    private fun rebuild(eng: Engine) {
        val sc = scene ?: return
        val p = project ?: return
        dirty = false
        clearScene(eng, sc)

        val meshes = KitchenGeometry.build(p)
        for ((group, mb) in meshes.groups) {
            if (mb.indexCount == 0 || mb.vertexCount == 0) continue
            addGroup(eng, sc, group, mb, p)
        }
        addLights(eng, sc, p)
        applyEnvironment(eng, sc)
    }

    private fun clearScene(eng: Engine, sc: Scene) {
        for (e in entities) {
            sc.remove(e)
            eng.destroyEntity(e)
        }
        entities.clear()
        for (vb in vertexBuffers) eng.destroyVertexBuffer(vb)
        vertexBuffers.clear()
        for (ib in indexBuffers) eng.destroyIndexBuffer(ib)
        indexBuffers.clear()
        for (mi in instances) eng.destroyMaterialInstance(mi)
        instances.clear()
        uploaded.clear()
    }

    private fun styleFor(group: MatGroup, p: Project): LitStyle? = when (group) {
        MatGroup.CABINET -> surfaceFor(FinishPart.CABINET, p.finishes.cabinet).let {
            LitStyle(it.kind, it.colorArgb, it.roughness, 0f, it.clearCoat, 1f)
        }
        MatGroup.COUNTER -> surfaceFor(FinishPart.COUNTER, p.finishes.counter).let {
            LitStyle(it.kind, it.colorArgb, it.roughness, 0f, it.clearCoat, if (it.kind == SurfaceKind.STONE) 0.5f else 1f)
        }
        MatGroup.FLOOR -> surfaceFor(FinishPart.FLOOR, p.finishes.floor).let {
            LitStyle(it.kind, it.colorArgb, it.roughness, 0f, it.clearCoat, 1f)
        }
        MatGroup.WALL -> surfaceFor(FinishPart.WALL, p.finishes.wall).let {
            LitStyle(it.kind, it.colorArgb, it.roughness, 0f, it.clearCoat, 1f)
        }
        MatGroup.STEEL -> LitStyle(SurfaceKind.PAINT, 0xFFB8BEC4, 0.35f, 1f, 0f, 1f)
        MatGroup.BLACK -> LitStyle(SurfaceKind.PAINT, 0xFF111111, 0.12f, 0f, 1f, 1f)
        MatGroup.HANDLE -> LitStyle(SurfaceKind.PAINT, 0xFFD0D4D8, 0.25f, 1f, 0f, 1f)
        MatGroup.GLASS -> null
    }

    private fun textureFor(eng: Engine, kind: SurfaceKind): Texture {
        textures[kind]?.let { return it }
        val tex = Texture.Builder()
            .width(TEX_SIZE)
            .height(TEX_SIZE)
            .levels(1)
            .sampler(Texture.Sampler.SAMPLER_2D)
            .format(Texture.InternalFormat.SRGB8_A8)
            .build(eng)
        val pixels = surfaceTexels(kind, seed = 1 + kind.ordinal)
        tex.setImage(eng, 0, Texture.PixelBufferDescriptor(pixels, Texture.Format.RGBA, Texture.Type.UBYTE))
        textures[kind] = tex
        return tex
    }

    private fun addGroup(eng: Engine, sc: Scene, group: MatGroup, mb: MeshBuilder, p: Project) {
        val n = mb.vertexCount
        val vb = VertexBuffer.Builder()
            .bufferCount(3)
            .vertexCount(n)
            .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3)
            .attribute(VertexBuffer.VertexAttribute.TANGENTS, 1, VertexBuffer.AttributeType.FLOAT4)
            .attribute(VertexBuffer.VertexAttribute.UV0, 2, VertexBuffer.AttributeType.FLOAT2)
            .build(eng)
        val pos = floatBuffer(mb.positions, n * 3)
        val tan = floatBuffer(mb.tangents, n * 4)
        val uv = floatBuffer(mb.uvs, n * 2)
        vb.setBufferAt(eng, 0, pos)
        vb.setBufferAt(eng, 1, tan)
        vb.setBufferAt(eng, 2, uv)
        uploaded.add(pos); uploaded.add(tan); uploaded.add(uv)
        vertexBuffers.add(vb)

        val count = mb.indexCount
        val ib = IndexBuffer.Builder()
            .indexCount(count)
            .bufferType(IndexBuffer.Builder.IndexType.UINT)
            .build(eng)
        val idx = intBuffer(mb.indices, count)
        ib.setBuffer(eng, idx)
        uploaded.add(idx)
        indexBuffers.add(ib)

        val mi = materialFor(eng, group, p)
        instances.add(mi)

        val c = (mb.minP + mb.maxP) * 0.5f
        val h = (mb.maxP - mb.minP) * 0.5f + Vec3(0.01f, 0.01f, 0.01f)
        val ent = EntityManager.get().create()
        RenderableManager.Builder(1)
            .boundingBox(Box(c.x, c.y, c.z, h.x, h.y, h.z))
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, vb, ib, 0, count)
            .material(0, mi)
            .castShadows(true)
            .receiveShadows(true)
            .build(eng, ent)
        sc.addEntity(ent)
        entities.add(ent)
    }

    private fun materialFor(eng: Engine, group: MatGroup, p: Project): MaterialInstance {
        val style = styleFor(group, p)
        if (style == null) {
            val mi = unlitMaterial!!.createInstance()
            val c = linearRgb(if (night) 0xFF0A0F1A else 0xFF8FC3E8)
            mi.setParameter("tint", c[0], c[1], c[2], 1f)
            return mi
        }
        val mi = litMaterial!!.createInstance()
        mi.setParameter("baseColorMap", textureFor(eng, style.kind), sampler)
        mi.setParameter("roughness", style.roughness)
        mi.setParameter("metallic", style.metallic)
        mi.setParameter("clearCoat", style.clearCoat)
        mi.setParameter("clearCoatRoughness", 0.1f)
        mi.setParameter("uvScale", style.uvScale)
        val c = linearRgb(style.tint)
        mi.setParameter("tint", c[0], c[1], c[2], 1f)
        return mi
    }

    private fun addLights(eng: Engine, sc: Scene, p: Project) {
        val w = p.roomWidthMm / 1000f
        val d = p.roomDepthMm / 1000f
        if (!night) {
            val dir = Vec3(0.25f, -0.7f, 0.65f).normalized()
            addSun(eng, sc, dir, floatArrayOf(1.0f, 0.97f, 0.92f), 100000f)
        } else {
            val dir = Vec3(0.2f, -0.8f, 0.5f).normalized()
            addSun(eng, sc, dir, floatArrayOf(0.55f, 0.65f, 1.0f), 2500f)
            val islands = p.items.filter { it.kind == ItemKind.ISLAND }
            val centres = if (islands.isEmpty()) {
                listOf(Vec3(w / 2f, 2.1f, d / 2f))
            } else {
                islands.map { Vec3(it.centerXMm / 1000f, 2.0f, it.centerYMm / 1000f) }
            }
            for (c in centres) addPoint(eng, sc, c)
        }
    }

    private fun addSun(eng: Engine, sc: Scene, dir: Vec3, color: FloatArray, lux: Float) {
        val e = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.SUN)
            .color(color[0], color[1], color[2])
            .intensity(lux)
            .direction(dir.x, dir.y, dir.z)
            .castShadows(true)
            .sunAngularRadius(0.5f)
            .build(eng, e)
        val lm = eng.getLightManager()
        val opts = LightManager.ShadowOptions()
        opts.mapSize = 2048
        opts.shadowCascades = 1
        lm.setShadowOptions(lm.getInstance(e), opts)
        sc.addEntity(e)
        entities.add(e)
    }

    private fun addPoint(eng: Engine, sc: Scene, pos: Vec3) {
        val e = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.POINT)
            .color(1.0f, 0.85f, 0.6f)
            .intensityCandela(8000f)
            .falloff(3f)
            .position(pos.x, pos.y, pos.z)
            .build(eng, e)
        sc.addEntity(e)
        entities.add(e)
    }

    private fun applyEnvironment(eng: Engine, sc: Scene) {
        skybox?.let { eng.destroySkybox(it) }
        indirect?.let { eng.destroyIndirectLight(it) }
        val sky = if (night) floatArrayOf(0.02f, 0.03f, 0.06f, 1f) else floatArrayOf(0.53f, 0.75f, 0.92f, 1f)
        val newSkybox = Skybox.Builder().color(sky[0], sky[1], sky[2], sky[3]).build(eng)
        sc.setSkybox(newSkybox)
        skybox = newSkybox
        val ibl = if (night) {
            IndirectLight.Builder().irradiance(1, floatArrayOf(0.05f, 0.06f, 0.1f)).intensity(2000f).build(eng)
        } else {
            IndirectLight.Builder().irradiance(1, floatArrayOf(0.6f, 0.7f, 0.85f)).intensity(30000f).build(eng)
        }
        sc.setIndirectLight(ibl)
        indirect = ibl
    }

    /** Stops rendering and frees every engine object. Safe to call more than once. */
    fun release() {
        running = false
        choreographer.removeFrameCallback(frameCallback)
        uiHelper?.detach()
        uiHelper = null
        val eng = engine ?: return
        engine = null
        scene?.let { clearScene(eng, it) }
        for (t in textures.values) eng.destroyTexture(t)
        textures.clear()
        litMaterial?.let { eng.destroyMaterial(it) }
        unlitMaterial?.let { eng.destroyMaterial(it) }
        litMaterial = null
        unlitMaterial = null
        skybox?.let { eng.destroySkybox(it) }
        indirect?.let { eng.destroyIndirectLight(it) }
        skybox = null
        indirect = null
        swapChain?.let { eng.destroySwapChain(it) }
        swapChain = null
        view?.let { eng.destroyView(it) }
        scene?.let { eng.destroyScene(it) }
        renderer?.let { eng.destroyRenderer(it) }
        view = null
        scene = null
        renderer = null
        camera = null
        eng.destroy()
    }

    companion object {
        private fun floatBuffer(src: FloatArray, n: Int): FloatBuffer {
            val fb = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            fb.put(src, 0, n)
            fb.rewind()
            return fb
        }

        private fun intBuffer(src: IntArray, n: Int): IntBuffer {
            val ib = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asIntBuffer()
            ib.put(src, 0, n)
            ib.rewind()
            return ib
        }
    }
}
