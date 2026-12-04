package vector2d

import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Dimension
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.Toolkit
import java.awt.event.FocusAdapter
import java.awt.event.FocusEvent
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.MouseMotionAdapter
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Rectangle2D
import javax.swing.JFrame
import javax.swing.JPanel
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.system.exitProcess
import java.awt.Color as AwtColor

private val fontCache = HashMap<Int, Font>()

private fun fontOf(size: Float): Font {
    val key = (size.coerceAtLeast(1f) * 4f).roundToInt()
    return fontCache.getOrPut(key) {
        Font(Font.SANS_SERIF, Font.PLAIN, 12).deriveFont(key / 4f)
    }
}

private fun Color.toAwt() = AwtColor(
    r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), a.coerceIn(0f, 1f)
)

class SwingRenderer(
    private val g: Graphics2D,
    private val width: Int,
    private val height: Int
) : Renderer {

    // Одни и те же фигуры используются заново каждый раз, чтобы не создавать мусор в каждом кадре.
    private val rect = Rectangle2D.Float()
    private val oval = Ellipse2D.Float()
    private val segment = Line2D.Float()

    init {
        g.setRenderingHint(
            RenderingHints.KEY_TEXT_ANTIALIASING,
            RenderingHints.VALUE_TEXT_ANTIALIAS_ON
        )
        g.setRenderingHint(
            RenderingHints.KEY_INTERPOLATION,
            RenderingHints.VALUE_INTERPOLATION_BILINEAR
        )
        // Сглаживание дорогое на больших фигурах, поэтому включаем его только там, где оно видно.
        smooth(false)
    }

    private fun smooth(on: Boolean) {
        g.setRenderingHint(
            RenderingHints.KEY_ANTIALIASING,
            if (on) RenderingHints.VALUE_ANTIALIAS_ON else RenderingHints.VALUE_ANTIALIAS_OFF
        )
    }

    override fun clear(color: Color) {
        g.color = color.toAwt()
        g.fillRect(0, 0, width, height)
    }

    override fun drawBox(
        center: Vec2,
        size: Vec2,
        rotation: Float,
        color: Color,
        filled: Boolean,
        thickness: Float
    ) {
        g.color = color.toAwt()
        rect.setRect(center.x - size.x / 2f, center.y - size.y / 2f, size.x, size.y)

        if (rotation == 0f) {
            // Без поворота сглаживание не нужно: края и так ровные.
            paint(rect, filled, thickness)
            return
        }

        val saved = g.transform
        smooth(true)
        g.rotate(Math.toRadians(rotation.toDouble()), center.x.toDouble(), center.y.toDouble())
        paint(rect, filled, thickness)
        g.transform = saved
        smooth(false)
    }

    override fun drawCircle(
        center: Vec2,
        radius: Float,
        color: Color,
        filled: Boolean,
        thickness: Float
    ) {
        g.color = color.toAwt()
        val d = radius * 2f
        oval.setFrame(center.x - radius, center.y - radius, d, d)
        smooth(true)
        paint(oval, filled, thickness)
        smooth(false)
    }

    /** Заливка или контур заданной толщины (углы острые). */
    private fun paint(shape: java.awt.Shape, filled: Boolean, thickness: Float) {
        if (filled) {
            g.fill(shape)
            return
        }
        val saved = g.stroke
        g.stroke = BasicStroke(thickness, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER)
        g.draw(shape)
        g.stroke = saved
    }

    override fun drawLine(from: Vec2, to: Vec2, color: Color, thickness: Float, rounded: Boolean) {
        val oldStroke = g.stroke
        g.color = color.toAwt()
        val cap = if (rounded) BasicStroke.CAP_ROUND else BasicStroke.CAP_BUTT
        g.stroke = BasicStroke(thickness, cap, BasicStroke.JOIN_ROUND)
        segment.setLine(from.x, from.y, to.x, to.y)
        smooth(true)
        g.draw(segment)
        smooth(false)
        g.stroke = oldStroke
    }

    override fun drawTexture(
        texture: Texture,
        center: Vec2,
        size: Vec2,
        rotation: Float,
        alpha: Float
    ) {
        val savedTransform = g.transform
        val savedComposite = g.composite
        if (alpha < 1f) g.composite = AlphaComposite.SrcOver.derive(alpha.coerceIn(0f, 1f))
        if (rotation != 0f) {
            g.rotate(Math.toRadians(rotation.toDouble()), center.x.toDouble(), center.y.toDouble())
        }
        g.drawImage(
            texture.handle as java.awt.Image,
            (center.x - size.x / 2f).roundToInt(),
            (center.y - size.y / 2f).roundToInt(),
            size.x.roundToInt(),
            size.y.roundToInt(),
            null
        )
        g.transform = savedTransform
        g.composite = savedComposite
    }

    override fun drawTexturePart(
        texture: Texture,
        srcX: Int,
        srcY: Int,
        srcW: Int,
        srcH: Int,
        center: Vec2,
        size: Vec2,
        rotation: Float,
        alpha: Float
    ) {
        val savedTransform = g.transform
        val savedComposite = g.composite
        if (alpha < 1f) g.composite = AlphaComposite.SrcOver.derive(alpha.coerceIn(0f, 1f))
        if (rotation != 0f) {
            g.rotate(Math.toRadians(rotation.toDouble()), center.x.toDouble(), center.y.toDouble())
        }
        val dx = (center.x - size.x / 2f).roundToInt()
        val dy = (center.y - size.y / 2f).roundToInt()
        g.drawImage(
            texture.handle as java.awt.Image,
            dx, dy, dx + size.x.roundToInt(), dy + size.y.roundToInt(),
            srcX, srcY, srcX + srcW, srcY + srcH,
            null
        )
        g.transform = savedTransform
        g.composite = savedComposite
    }

    override fun drawText(
        text: String,
        topLeft: Vec2,
        color: Color,
        fontSize: Float,
        align: Float
    ) {
        g.font = fontOf(fontSize)
        g.color = color.toAwt()
        val fm = g.fontMetrics
        val lines = text.split("\n")
        val blockWidth = lines.maxOf { fm.stringWidth(it) }

        lines.forEachIndexed { i, line ->
            val lineX = topLeft.x + (blockWidth - fm.stringWidth(line)) * align
            val baseline = topLeft.y + fm.ascent + i * fm.height
            g.drawString(line, lineX, baseline)
        }
    }

    override fun measureText(text: String, fontSize: Float): Vec2 {
        g.font = fontOf(fontSize)
        val fm = g.fontMetrics
        val lines = text.split("\n")
        val blockWidth = lines.maxOf { fm.stringWidth(it) }
        return Vec2(blockWidth.toFloat(), (lines.size * fm.height).toFloat())
    }
}

private fun mapKey(code: Int): Key? = when (code) {
    KeyEvent.VK_SPACE -> Key.SPACE
    KeyEvent.VK_ENTER -> Key.ENTER
    KeyEvent.VK_ESCAPE -> Key.ESCAPE
    KeyEvent.VK_TAB -> Key.TAB
    KeyEvent.VK_SHIFT -> Key.SHIFT
    KeyEvent.VK_CONTROL -> Key.CTRL
    KeyEvent.VK_BACK_SPACE -> Key.BACKSPACE
    KeyEvent.VK_UP -> Key.UP
    KeyEvent.VK_DOWN -> Key.DOWN
    KeyEvent.VK_LEFT -> Key.LEFT
    KeyEvent.VK_RIGHT -> Key.RIGHT
    KeyEvent.VK_F1 -> Key.F1
    in KeyEvent.VK_A..KeyEvent.VK_Z -> Key.valueOf(code.toChar().toString())
    in KeyEvent.VK_0..KeyEvent.VK_9 -> Key.valueOf("N" + (code - KeyEvent.VK_0))
    else -> null
}

class GamePanel(private val game: Game) : JPanel() {

    init {
        preferredSize = Dimension(game.width, game.height)
        isOpaque = true // фон закрашиваем сами, лишняя заливка не нужна
        isFocusable = true
        focusTraversalKeysEnabled = false

        addKeyListener(object : KeyAdapter() {
            override fun keyPressed(e: KeyEvent) {
                mapKey(e.keyCode)?.let { game.keyDown(it) }
            }

            override fun keyReleased(e: KeyEvent) {
                mapKey(e.keyCode)?.let { game.keyUp(it) }
            }
        })

        addMouseListener(object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) {
                requestFocusInWindow()
                if (e.button == MouseEvent.BUTTON1) game.mousePressed(gamePoint(e))
            }

            override fun mouseReleased(e: MouseEvent) {
                if (e.button == MouseEvent.BUTTON1) game.mouseReleased()
            }
        })

        addMouseMotionListener(object : MouseMotionAdapter() {
            override fun mouseMoved(e: MouseEvent) {
                game.mouseMoved(gamePoint(e))
            }

            override fun mouseDragged(e: MouseEvent) {
                game.mouseMoved(gamePoint(e))
            }
        })

        // Потеряли фокус — отпускаем все клавиши, иначе персонаж "залипнет".
        addFocusListener(object : FocusAdapter() {
            override fun focusLost(e: FocusEvent) {
                game.releaseAll()
            }
        })
    }

    private fun gamePoint(e: MouseEvent) = game.screen.toGame(vec2(e.x, e.y))

    override fun paintComponent(graphics: Graphics) {
        game.resize(width, height)
        val screen = game.screen

        val g2 = graphics.create() as Graphics2D
        g2.color = AwtColor.BLACK
        g2.fillRect(0, 0, width, height)
        g2.translate(screen.offsetX.toDouble(), screen.offsetY.toDouble())
        g2.scale(screen.scale.toDouble(), screen.scale.toDouble())
        g2.clipRect(0, 0, ceil(screen.width).toInt(), ceil(screen.height).toInt())
        game.render(SwingRenderer(g2, ceil(screen.width).toInt(), ceil(screen.height).toInt()))
        g2.dispose()
        Toolkit.getDefaultToolkit().sync()
    }
}

class SwingWindow(private val game: Game) {
    private val frame = JFrame(game.title)
    private val panel = GamePanel(game)
    private var timer: javax.swing.Timer? = null

    fun open() {
        Assets.attach(JvmPlatform(game.title, gameThread = { javax.swing.SwingUtilities.invokeLater(it) }))
        frame.defaultCloseOperation = JFrame.EXIT_ON_CLOSE
        frame.isResizable = true
        frame.add(panel)
        frame.pack()
        frame.setLocationRelativeTo(null)
        frame.isVisible = true
        panel.requestFocusInWindow()

        var last = System.nanoTime()
        timer = javax.swing.Timer(15) {
            val now = System.nanoTime()
            val dt = (now - last) / 1_000_000_000f
            last = now
            game.update(dt)
            panel.repaint()
        }.also { it.start() }
    }

    fun close() {
        timer?.stop()
        frame.dispose()
        exitProcess(0)
    }
}
