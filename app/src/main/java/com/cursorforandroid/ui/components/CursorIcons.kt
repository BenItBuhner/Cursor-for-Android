package com.cursorforandroid.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.dp
import com.cursorforandroid.ui.icons.ProjectIcons

/**
 * The app's line icons. All glyphs sit on the 24-unit grid and are drawn as strokes, so one set scales from the
 * 12px composer buttons to the 22px logo slot without changing weight ratios.
 *
 * Geometry comes from Lucide (ISC, see `app/licenses/ISC_Lucide.txt`), the open icon family closest to the thin,
 * round-capped line style of Cursor's own UI; the strokes are rendered at 1.75 instead of Lucide's 2 to match the
 * weight Cursor draws its 16px icons at. Four shapes are Cursor's own: [Cube] is the official filled brand mark,
 * [Stop] the composer's stop square, and the Multitask pill's loop and the composer menu's upright [Paperclip] follow the
 * web glyphs Lucide has no match for.
 */
object CursorIcons {

    private const val Weight = 1.75f

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply(block).build()

    private fun nodes(data: String) = PathParser().parsePathString(data).toNodes()

    private fun ImageVector.Builder.path(data: String, width: Float = Weight, join: StrokeJoin = StrokeJoin.Round, cap: StrokeCap = StrokeCap.Round) = addPath(
        pathData = nodes(data),
        pathFillType = PathFillType.NonZero,
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = width,
        strokeLineCap = cap,
        strokeLineJoin = join,
    )

    private fun ImageVector.Builder.circle(cx: Float, cy: Float, r: Float, width: Float = Weight) =
        path("M${cx - r} $cy a$r $r 0 1 0 ${2 * r} 0 a$r $r 0 1 0 ${-2 * r} 0", width)

    private fun ImageVector.Builder.rect(x: Float, y: Float, w: Float, h: Float, rx: Float, width: Float = Weight) = path(
        "M${x + rx} $y h${w - 2 * rx} a$rx $rx 0 0 1 $rx $rx v${h - 2 * rx} a$rx $rx 0 0 1 ${-rx} $rx h${-(w - 2 * rx)} a$rx $rx 0 0 1 ${-rx} ${-rx} v${-(h - 2 * rx)} a$rx $rx 0 0 1 $rx ${-rx} z",
        width,
    )

    private fun ImageVector.Builder.fill(data: String) = addPath(pathData = nodes(data), fill = SolidColor(Color.Black))

    /** A glyph from Cursor's own 16-unit icon set, filled as Cursor draws it. */
    private fun glyph(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name = name, defaultWidth = 16.dp, defaultHeight = 16.dp, viewportWidth = 16f, viewportHeight = 16f).apply(block).build()

    private fun ImageVector.Builder.dot(cx: Float, cy: Float, r: Float) =
        fill("M${cx - r} $cy a$r $r 0 1 0 ${2 * r} 0 a$r $r 0 1 0 ${-2 * r} 0z")

    // ------------------------------------------------------------------------------------------------------------
    // Cursor's own shapes
    // ------------------------------------------------------------------------------------------------------------

    /**
     * The Cursor cube: the official 2D mark from the brand kit (https://cursor.com/brand, cursor-brand-assets.zip →
     * General Logos/Cube/SVG/CUBE_2D_*.svg), path data verbatim. Filled, so it takes the tint like every other icon;
     * the group scales the 466.73×532.09 artwork to the 16-unit width the sidebar glyphs occupy (18.24 tall, centred).
     */
    val Cube: ImageVector by lazy {
        icon("Cube") {
            group(scaleX = 0.034281f, scaleY = 0.034281f, translationX = 4f, translationY = 2.8797f) {
                fill(
                    "M457.43,125.94L244.42,2.96c-6.84-3.95-15.28-3.95-22.12,0L9.3,125.94c-5.75,3.32-9.3,9.46-9.3,16.11v247.99" +
                        "c0,6.65,3.55,12.79,9.3,16.11l213.01,122.98c6.84,3.95,15.28,3.95,22.12,0l213.01-122.98c5.75-3.32,9.3-9.46,9.3-16.11" +
                        "v-247.99c0-6.65-3.55-12.79-9.3-16.11h-.01ZM444.05,151.99l-205.63,356.16c-1.39,2.4-5.06,1.42-5.06-1.36v-233.21" +
                        "c0-4.66-2.49-8.97-6.53-11.31L24.87,145.67c-2.4-1.39-1.42-5.06,1.36-5.06h411.26c5.84,0,9.49,6.33,6.57,11.39h-.01Z",
                )
            }
        }
    }

    /**
     * An agent at rest, as the desktop marks a link to one (its `agent` glyph): the arrowhead inside [Cube], drawn in
     * outline, its flat edge on top and the fold running from the top-left corner in to the middle and down to the
     * point. The stroke is the arrow's, not [Weight]: the glyph is drawn at text size, where the outline must stay as
     * heavy as the letters beside it.
     */
    val AgentPointer: ImageVector by lazy {
        icon("AgentPointer") { path("M1.6 3.07H22.16L11.52 20.95L11.44 9.37Z", width = 1.84f) }
    }

    /** Filled stop square for the composer's stop button. */
    val Stop: ImageVector by lazy {
        icon("Stop") { fill("M7.5 6A1.5 1.5 0 0 0 6 7.5v9A1.5 1.5 0 0 0 7.5 18h9a1.5 1.5 0 0 0 1.5-1.5v-9A1.5 1.5 0 0 0 16.5 6h-9z") }
    }

    /** Lucide `pause`: holding a Project's primary without ending its turn. */
    val Pause: ImageVector by lazy {
        icon("Pause") {
            rect(14f, 3f, 5f, 18f, 1f)
            rect(5f, 3f, 5f, 18f, 1f)
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // Git
    // ------------------------------------------------------------------------------------------------------------

    val GitBranch: ImageVector by lazy {
        icon("GitBranch") {
            path("M15 6a9 9 0 0 0-9 9V3")
            circle(18f, 6f, 3f)
            circle(6f, 18f, 3f)
        }
    }

    /** Lucide's git-fork: the Agents Window's Fork. */
    val GitFork: ImageVector by lazy {
        icon("GitFork") {
            circle(12f, 18f, 3f)
            circle(6f, 6f, 3f)
            circle(18f, 6f, 3f)
            path("M18 9v2c0 .6-.4 1-1 1H7c-.6 0-1-.4-1-1V9")
            path("M12 12v3")
        }
    }

    val GitPullRequest: ImageVector by lazy {
        icon("GitPullRequest") {
            circle(18f, 18f, 3f)
            circle(6f, 6f, 3f)
            path("M13 6h3a2 2 0 0 1 2 2v7")
            path("M6 9v12")
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // Navigation and chrome
    // ------------------------------------------------------------------------------------------------------------

    val Sidebar: ImageVector by lazy {
        icon("Sidebar") {
            rect(3f, 3f, 18f, 18f, 2f)
            path("M9 3v18")
        }
    }

    val Filter: ImageVector by lazy {
        icon("Filter") {
            path("M2 5h20")
            path("M6 12h12")
            path("M9 19h6")
        }
    }

    val Search: ImageVector by lazy {
        icon("Search") {
            circle(11f, 11f, 8f)
            path("m21 21-4.34-4.34")
        }
    }

    val More: ImageVector by lazy {
        icon("More") {
            dot(5f, 12f, 1.9f)
            dot(12f, 12f, 1.9f)
            dot(19f, 12f, 1.9f)
        }
    }

    /** Lucide `grip-vertical`, its rings filled as [More]'s are: something that can be dragged into another place. */
    val GripVertical: ImageVector by lazy {
        icon("GripVertical") {
            for (x in listOf(9f, 15f)) for (y in listOf(5f, 12f, 19f)) dot(x, y, 1.6f)
        }
    }

    val ChevronDown: ImageVector by lazy { icon("ChevronDown") { path("m6 9 6 6 6-6", 2f) } }
    val ChevronRight: ImageVector by lazy { icon("ChevronRight") { path("m9 18 6-6-6-6", 2f) } }
    val ChevronLeft: ImageVector by lazy { icon("ChevronLeft") { path("m15 18-6-6 6-6", 2f) } }

    val ArrowUp: ImageVector by lazy {
        icon("ArrowUp") {
            path("m5 12 7-7 7 7", 2.25f)
            path("M12 19V5", 2.25f)
        }
    }

    /**
     * Lucide `mic`: voice input in the composer's send slot. Drawn at three quarters about the centre, strokes kept at
     * 2: at full size its 20-unit height all but fills the disc beside the arrow's 14, and the disc reads smaller.
     */
    val Mic: ImageVector by lazy {
        icon("Mic") {
            group(scaleX = MicScale, scaleY = MicScale, pivotX = 12f, pivotY = 12f) {
                path("M12 19v3", 2f / MicScale)
                path("M19 10v2a7 7 0 0 1-14 0v-2", 2f / MicScale)
                rect(9f, 2f, 6f, 13f, 3f, 2f / MicScale)
            }
        }
    }

    private const val MicScale = 0.75f

    /** Grid units between [Mic]'s ink and either side of its box: the capsule's arc, scaled, and half its stroke. */
    const val MicInkInset = 12f - 7f * MicScale - 1f

    /** Grid units between [ChevronDown]'s ink and either side of its box: the tips at 6 and 18, less half the stroke. */
    const val ChevronInkInset = 5f

    val Plus: ImageVector by lazy {
        icon("Plus") {
            path("M5 12h14", 2f)
            path("M12 5v14", 2f)
        }
    }

    /**
     * Lucide `maximize-2`: the composer grown over the window's height, beside "+". Drawn 7/9 size about the centre,
     * so its ink spans 5..19 like [Plus]'s instead of Lucide's 3..21, and the two discs read as a matched pair.
     */
    val Expand: ImageVector by lazy {
        icon("Expand") {
            path("M14.333 5H19V9.667", 2f)
            path("M19 5L13.556 10.444", 2f)
            path("M5 19L10.444 13.556", 2f)
            path("M9.667 19H5V14.333", 2f)
        }
    }

    /** Lucide `minimize-2`: the expanded composer back to its own height, at [Expand]'s 7/9 size. */
    val Collapse: ImageVector by lazy {
        icon("Collapse") {
            path("M13.556 10.444L19 5", 2f)
            path("M18.222 10.444H13.556V5.778", 2f)
            path("M5 19L10.444 13.556", 2f)
            path("M5.778 13.556H10.444V18.222", 2f)
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            path("M18 6 6 18", 2f)
            path("m6 6 12 12", 2f)
        }
    }

    val Check: ImageVector by lazy { icon("Check") { path("M20 6 9 17l-5-5", 2f) } }

    /** Lucide `check-check` — two ticks, the mark-all-read glyph. */
    val CheckCheck: ImageVector by lazy {
        icon("CheckCheck") {
            path("M18 6 7 17l-5-5", 2f)
            path("m22 10-7.5 7.5L13 16", 2f)
        }
    }

    val Refresh: ImageVector by lazy {
        icon("Refresh") {
            path("M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8")
            path("M21 3v5h-5")
            path("M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16")
            path("M8 16H3v5")
        }
    }

    /** Lucide `rotate-ccw`: back to the default. */
    val Reset: ImageVector by lazy {
        icon("Reset") {
            path("M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8")
            path("M3 3v5h5")
        }
    }

    val ExternalLink: ImageVector by lazy {
        icon("ExternalLink") {
            path("M15 3h6v6")
            path("M10 14 21 3")
            path("M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6")
        }
    }

    val Copy: ImageVector by lazy {
        icon("Copy") {
            rect(8f, 8f, 14f, 14f, 2f)
            path("M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2")
        }
    }

    val Trash: ImageVector by lazy {
        icon("Trash") {
            path("M10 11v6")
            path("M14 11v6")
            path("M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6")
            path("M3 6h18")
            path("M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2")
        }
    }

    val Archive: ImageVector by lazy {
        icon("Archive") {
            rect(2f, 3f, 20f, 5f, 1f)
            path("M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8")
            path("M10 12h4")
        }
    }

    val Pin: ImageVector by lazy {
        icon("Pin") {
            path("M12 17v5")
            path("M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1 1 0 0 1 1 1z")
        }
    }

    val Clock: ImageVector by lazy {
        icon("Clock") {
            circle(12f, 12f, 10f)
            path("M12 6v6l4 2")
        }
    }

    val Eye: ImageVector by lazy {
        icon("Eye") {
            path("M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0")
            circle(12f, 12f, 3f)
        }
    }

    val EyeOff: ImageVector by lazy {
        icon("EyeOff") {
            path("M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.747 10.747 0 0 1-1.444 2.49")
            path("M14.084 14.158a3 3 0 0 1-4.242-4.242")
            path("M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143")
            path("m2 2 20 20")
        }
    }

    val Bell: ImageVector by lazy {
        icon("Bell") {
            path("M10.268 21a2 2 0 0 0 3.464 0")
            path("M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326")
        }
    }

    val Warning: ImageVector by lazy {
        icon("Warning") {
            path("m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3")
            path("M12 9v4")
            path("M12 17h.01", 2f)
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // Agents, tools and context
    // ------------------------------------------------------------------------------------------------------------

    /** The four-point star Cursor uses for agents. */
    val Sparkle: ImageVector by lazy {
        icon("Sparkle") {
            path("M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966l-5.558 1.051a2 2 0 0 0-1.594 1.594l-1.051 5.558a1 1 0 0 1-1.966 0l-1.051-5.558a2 2 0 0 0-1.594-1.594l-5.558-1.051a1 1 0 0 1 0-1.966l5.558-1.051a2 2 0 0 0 1.594-1.594z")
        }
    }

    /** Concentric rings: a goal the agent keeps working toward. */
    val Target: ImageVector by lazy {
        icon("Target") {
            circle(12f, 12f, 10f)
            circle(12f, 12f, 6f)
            circle(12f, 12f, 2f)
        }
    }

    val Cloud: ImageVector by lazy { icon("Cloud") { path("M17.5 19H9a7 7 0 1 1 6.71-9h1.79a4.5 4.5 0 1 1 0 9Z") } }

    /**
     * Microsoft's four-pane Windows mark, as Cursor draws it beside a Windows cloud environment
     * (`file-type-windows-filled`, `cloud-environment-platform-icon`).
     */
    val Windows: ImageVector by lazy {
        glyph("Windows") {
            fill("""M15.125 14.614c0 .178-.076.348-.209.466s-.31.175-.487.155l-6.304-.728V8.738h7zm-8.25-.252-5.446-.627c-.316-.037-.554-.304-.554-.621V8.738h6zm0-6.874h-6V3.113c0-.317.238-.584.554-.62l5.446-.63zM14.429.992c.177-.02.354.036.487.155.133.118.209.288.209.466v5.875h-7v-5.77z""")
        }
    }

    /** Tux, the Linux penguin, filled (Simple Icons' `linux`, CC0): Cursor's own set has no Linux mark. */
    val Linux: ImageVector by lazy {
        icon("Linux") {
            fill("""M12.504 0c-.155 0-.315.008-.48.021-4.226.333-3.105 4.807-3.17 6.298-.076 1.092-.3 1.953-1.05 3.02-.885 1.051-2.127 2.75-2.716 4.521-.278.832-.41 1.684-.287 2.489a.424.424 0 00-.11.135c-.26.268-.45.6-.663.839-.199.199-.485.267-.797.4-.313.136-.658.269-.864.68-.09.189-.136.394-.132.602 0 .199.027.4.055.536.058.399.116.728.04.97-.249.68-.28 1.145-.106 1.484.174.334.535.47.94.601.81.2 1.91.135 2.774.6.926.466 1.866.67 2.616.47.526-.116.97-.464 1.208-.946.587-.003 1.23-.269 2.26-.334.699-.058 1.574.267 2.577.2.025.134.063.198.114.333l.003.003c.391.778 1.113 1.132 1.884 1.071.771-.06 1.592-.536 2.257-1.306.631-.765 1.683-1.084 2.378-1.503.348-.199.629-.469.649-.853.023-.4-.2-.811-.714-1.376v-.097l-.003-.003c-.17-.2-.25-.535-.338-.926-.085-.401-.182-.786-.492-1.046h-.003c-.059-.054-.123-.067-.188-.135a.357.357 0 00-.19-.064c.431-1.278.264-2.55-.173-3.694-.533-1.41-1.465-2.638-2.175-3.483-.796-1.005-1.576-1.957-1.56-3.368.026-2.152.236-6.133-3.544-6.139zm.529 3.405h.013c.213 0 .396.062.584.198.19.135.33.332.438.533.105.259.158.459.166.724 0-.02.006-.04.006-.06v.105a.086.086 0 01-.004-.021l-.004-.024a1.807 1.807 0 01-.15.706.953.953 0 01-.213.335.71.71 0 00-.088-.042c-.104-.045-.198-.064-.284-.133a1.312 1.312 0 00-.22-.066c.05-.06.146-.133.183-.198.053-.128.082-.264.088-.402v-.02a1.21 1.21 0 00-.061-.4c-.045-.134-.101-.2-.183-.333-.084-.066-.167-.132-.267-.132h-.016c-.093 0-.176.03-.262.132a.8.8 0 00-.205.334 1.18 1.18 0 00-.09.4v.019c.002.089.008.179.02.267-.193-.067-.438-.135-.607-.202a1.635 1.635 0 01-.018-.2v-.02a1.772 1.772 0 01.15-.768c.082-.22.232-.406.43-.533a.985.985 0 01.594-.2zm-2.962.059h.036c.142 0 .27.048.399.135.146.129.264.288.344.465.09.199.14.4.153.667v.004c.007.134.006.2-.002.266v.08c-.03.007-.056.018-.083.024-.152.055-.274.135-.393.2.012-.09.013-.18.003-.267v-.015c-.012-.133-.04-.2-.082-.333a.613.613 0 00-.166-.267.248.248 0 00-.183-.064h-.021c-.071.006-.13.04-.186.132a.552.552 0 00-.12.27.944.944 0 00-.023.33v.015c.012.135.037.2.08.334.046.134.098.2.166.268.01.009.02.018.034.024-.07.057-.117.07-.176.136a.304.304 0 01-.131.068 2.62 2.62 0 01-.275-.402 1.772 1.772 0 01-.155-.667 1.759 1.759 0 01.08-.668 1.43 1.43 0 01.283-.535c.128-.133.26-.2.418-.2zm1.37 1.706c.332 0 .733.065 1.216.399.293.2.523.269 1.052.468h.003c.255.136.405.266.478.399v-.131a.571.571 0 01.016.47c-.123.31-.516.643-1.063.842v.002c-.268.135-.501.333-.775.465-.276.135-.588.292-1.012.267a1.139 1.139 0 01-.448-.067 3.566 3.566 0 01-.322-.198c-.195-.135-.363-.332-.612-.465v-.005h-.005c-.4-.246-.616-.512-.686-.71-.07-.268-.005-.47.193-.6.224-.135.38-.271.483-.336.104-.074.143-.102.176-.131h.002v-.003c.169-.202.436-.47.839-.601.139-.036.294-.065.466-.065zm2.8 2.142c.358 1.417 1.196 3.475 1.735 4.473.286.534.855 1.659 1.102 3.024.156-.005.33.018.513.064.646-1.671-.546-3.467-1.089-3.966-.22-.2-.232-.335-.123-.335.59.534 1.365 1.572 1.646 2.757.13.535.16 1.104.021 1.67.067.028.135.06.205.067 1.032.534 1.413.938 1.23 1.537v-.043c-.06-.003-.12 0-.18 0h-.016c.151-.467-.182-.825-1.065-1.224-.915-.4-1.646-.336-1.77.465-.008.043-.013.066-.018.135-.068.023-.139.053-.209.064-.43.268-.662.669-.793 1.187-.13.533-.17 1.156-.205 1.869v.003c-.02.334-.17.838-.319 1.35-1.5 1.072-3.58 1.538-5.348.334a2.645 2.645 0 00-.402-.533 1.45 1.45 0 00-.275-.333c.182 0 .338-.03.465-.067a.615.615 0 00.314-.334c.108-.267 0-.697-.345-1.163-.345-.467-.931-.995-1.788-1.521-.63-.4-.986-.87-1.15-1.396-.165-.534-.143-1.085-.015-1.645.245-1.07.873-2.11 1.274-2.763.107-.065.037.135-.408.974-.396.751-1.14 2.497-.122 3.854a8.123 8.123 0 01.647-2.876c.564-1.278 1.743-3.504 1.836-5.268.048.036.217.135.289.202.218.133.38.333.59.465.21.201.477.335.876.335.039.003.075.006.11.006.412 0 .73-.134.997-.268.29-.134.52-.334.74-.4h.005c.467-.135.835-.402 1.044-.7zm2.185 8.958c.037.6.343 1.245.882 1.377.588.134 1.434-.333 1.791-.765l.211-.01c.315-.007.577.01.847.268l.003.003c.208.199.305.53.391.876.085.4.154.78.409 1.066.486.527.645.906.636 1.14l.003-.007v.018l-.003-.012c-.015.262-.185.396-.498.595-.63.401-1.746.712-2.457 1.57-.618.737-1.37 1.14-2.036 1.191-.664.053-1.237-.2-1.574-.898l-.005-.003c-.21-.4-.12-1.025.056-1.69.176-.668.428-1.344.463-1.897.037-.714.076-1.335.195-1.814.12-.465.308-.797.641-.984l.045-.022zm-10.814.049h.01c.053 0 .105.005.157.014.376.055.706.333 1.023.752l.91 1.664.003.003c.243.533.754 1.064 1.189 1.637.434.598.77 1.131.729 1.57v.006c-.057.744-.48 1.148-1.125 1.294-.645.135-1.52.002-2.395-.464-.968-.536-2.118-.469-2.857-.602-.369-.066-.61-.2-.723-.4-.11-.2-.113-.602.123-1.23v-.004l.002-.003c.117-.334.03-.752-.027-1.118-.055-.401-.083-.71.043-.94.16-.334.396-.4.69-.533.294-.135.64-.202.915-.47h.002v-.002c.256-.268.445-.601.668-.838.19-.201.38-.336.663-.336zm7.159-9.074c-.435.201-.945.535-1.488.535-.542 0-.97-.267-1.28-.466-.154-.134-.28-.268-.373-.335-.164-.134-.144-.333-.074-.333.109.016.129.134.199.2.096.066.215.2.36.333.292.2.68.467 1.167.467.485 0 1.053-.267 1.398-.466.195-.135.445-.334.648-.467.156-.136.149-.267.279-.267.128.016.034.134-.147.332a8.097 8.097 0 01-.69.468zm-1.082-1.583V5.64c-.006-.02.013-.042.029-.05.074-.043.18-.027.26.004.063 0 .16.067.15.135-.006.049-.085.066-.135.066-.055 0-.092-.043-.141-.068-.052-.018-.146-.008-.163-.065zm-.551 0c-.02.058-.113.049-.166.066-.047.025-.086.068-.14.068-.05 0-.13-.02-.136-.068-.01-.066.088-.133.15-.133.08-.031.184-.047.259-.005.019.009.036.03.03.05v.02h.003z""")
        }
    }

    /**
     * The Apple mark, as Cursor draws it beside a macOS cloud environment (`AppleLogo`, its path on a `-1 -1 26 26`
     * view box, so it sits a little smaller than the box like the other platform marks).
     */
    val Apple: ImageVector by lazy {
        ImageVector.Builder(name = "Apple", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 26f, viewportHeight = 26f)
            .addGroup(translationX = 1f, translationY = 1f)
            .apply {
                fill("""M12.152 6.896c-.948 0-2.415-1.078-3.96-1.04-2.04.027-3.91 1.183-4.961 3.014-2.117 3.675-.546 9.103 1.519 12.09 1.013 1.454 2.208 3.09 3.792 3.039 1.52-.065 2.09-.987 3.935-.987 1.831 0 2.35.987 3.96.948 1.637-.026 2.676-1.48 3.676-2.948 1.156-1.688 1.636-3.325 1.662-3.415-.039-.013-3.182-1.221-3.22-4.857-.026-3.04 2.48-4.494 2.597-4.559-1.429-2.09-3.623-2.324-4.39-2.376-2-.156-3.675 1.09-4.61 1.09zM15.53 3.83c.843-1.012 1.4-2.427 1.245-3.83-1.207.052-2.662.805-3.532 1.818-.78.896-1.454 2.338-1.273 3.714 1.338.104 2.715-.688 3.559-1.701""")
            }
            .clearGroup()
            .build()
    }

    val Desktop: ImageVector by lazy {
        icon("Desktop") {
            rect(2f, 3f, 20f, 14f, 2f)
            path("M8 21h8")
            path("M12 17v4")
        }
    }

    val Folder: ImageVector by lazy {
        icon("Folder") { path("M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z") }
    }

    /** Folder with a branch: a repository. */
    val Repo: ImageVector by lazy {
        icon("Repo") {
            path("M18 19a5 5 0 0 1-5-5v8")
            path("M9 20H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H20a2 2 0 0 1 2 2v5")
            circle(13f, 12f, 2f)
            circle(20f, 19f, 2f)
        }
    }

    val File: ImageVector by lazy {
        icon("File") {
            path("M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z")
            path("M14 2v5a1 1 0 0 0 1 1h5")
        }
    }

    /** A page with lines: a text or document attachment. */
    val FileText: ImageVector by lazy {
        icon("FileText") {
            path("M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z")
            path("M14 2v4a2 2 0 0 0 2 2h4")
            path("M10 9H8")
            path("M16 13H8")
            path("M16 17H8")
        }
    }

    /** A page with a zip seam: an archive attachment. */
    val FileArchive: ImageVector by lazy {
        icon("FileArchive") {
            path("M10 12v-1")
            path("M10 18v-2")
            path("M10 7V6")
            path("M14 2v4a2 2 0 0 0 2 2h4")
            path("M15.5 22H18a2 2 0 0 0 2-2V7l-5-5H6a2 2 0 0 0-2 2v16a2 2 0 0 0 .274 1.01")
            circle(10f, 20f, 2f)
        }
    }

    /** A pair of notes: an audio attachment. */
    val Music: ImageVector by lazy {
        icon("Music") {
            path("M9 18V5l12-2v13")
            circle(6f, 18f, 3f)
            circle(18f, 16f, 3f)
        }
    }

    val Pencil: ImageVector by lazy {
        icon("Pencil") {
            path("M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z")
            path("m15 5 4 4")
        }
    }

    /** A new chat written and not sent, in the sidebar: Lucide's pencil-line, the pencil over the line it is writing. */
    val Draft: ImageVector by lazy {
        icon("Draft") {
            path("M13 21h8")
            path("M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z")
            path("m15 5 4 4")
        }
    }

    val Terminal: ImageVector by lazy {
        icon("Terminal") {
            path("M12 19h8")
            path("m4 17 6-6-6-6")
        }
    }

    val Globe: ImageVector by lazy {
        icon("Globe") {
            circle(12f, 12f, 10f)
            path("M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20")
            path("M2 12h20")
        }
    }

    val Layers: ImageVector by lazy {
        icon("Layers") {
            path("M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83z")
            path("M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12")
            path("M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17")
        }
    }

    val Image: ImageVector by lazy {
        icon("Image") {
            rect(3f, 3f, 18f, 18f, 2f)
            circle(9f, 9f, 2f)
            path("m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21")
        }
    }

    val ArrowDown: ImageVector by lazy {
        icon("ArrowDown") {
            path("M12 5v14", 2f)
            path("m19 12-7 7-7-7", 2f)
        }
    }

    val SignOut: ImageVector by lazy {
        icon("SignOut") {
            path("m16 17 5-5-5-5")
            path("M21 12H9")
            path("M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4")
        }
    }

    /** Lucide `play`, filled rather than stroked: it sits on a solid disc over a video poster. */
    val Play: ImageVector by lazy {
        icon("Play") {
            fill("M6 3.5a.5.5 0 0 1 .77-.42l14 8.5a.5.5 0 0 1 0 .84l-14 8.5A.5.5 0 0 1 6 20.5z")
        }
    }

    /** Lucide `fast-forward`, filled like [Play]: beside the "2×" a held finger plays a recording at. */
    val FastForward: ImageVector by lazy {
        icon("FastForward") {
            fill("M12 6a2 2 0 0 1 3.414-1.414l6 6a2 2 0 0 1 0 2.828l-6 6A2 2 0 0 1 12 18z")
            fill("M2 6a2 2 0 0 1 3.414-1.414l6 6a2 2 0 0 1 0 2.828l-6 6A2 2 0 0 1 2 18z")
        }
    }

    val Video: ImageVector by lazy {
        icon("Video") {
            path("m16 13 5.223 3.482a.5.5 0 0 0 .777-.416V7.87a.5.5 0 0 0-.752-.432L16 10.5")
            rect(2f, 6f, 14f, 12f, 2f)
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // The composer's "+" menu
    // ------------------------------------------------------------------------------------------------------------

    /** Multitask: a ring with a second loop peeling off its top right. Cursor's own glyph; Lucide has no equivalent. */
    val Multitask: ImageVector by lazy {
        icon("Multitask") {
            path("M9.5 9a5.5 5.5 0 1 0 0 11 5.5 5.5 0 1 0 0-11z")
            path("M12.3 9.7a3.7 3.7 0 1 1 6.3 2.7")
        }
    }

    /** Plan mode: Lucide `list-checks`, a checklist — the steps drafted before anything is edited. */
    val Plan: ImageVector by lazy {
        icon("Plan") {
            path("m3 17 2 2 4-4")
            path("m3 7 2 2 4-4")
            path("M13 6h8")
            path("M13 12h8")
            path("M13 18h8")
        }
    }

    /** Ask mode: Lucide `message-circle-question`, a question in a speech bubble — the agent answers, edits nothing. */
    val Ask: ImageVector by lazy {
        icon("Ask") {
            path("M7.9 20A9 9 0 1 0 4 16.1L2 22Z")
            path("M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3")
            path("M12 17h.01")
        }
    }

    /** Files: an upright paperclip as the web's row draws it (Lucide's leans 45°), so the geometry is our own. */
    val Paperclip: ImageVector by lazy {
        icon("Paperclip") {
            path("M15.5 8.5v8a3.5 3.5 0 0 1-7 0V6.5a2.5 2.5 0 0 1 5 0v9a1.5 1.5 0 0 1-3 0V8.5")
        }
    }

    /** Skills: Lucide `book-open`. */
    val Book: ImageVector by lazy {
        icon("Book") {
            path("M12 5v16")
            path("M20.001 19A2 2 0 0 0 22 17V5a2 2 0 0 0-1.999-2L16 3.002A5 5 0 0 0 12 5a5 5 0 0 0-4-2H4a2 2 0 0 0-2 2v12a2 2 0 0 0 1.999 2H8a5 5 0 0 1 4 2 5 5 0 0 1 4-2z")
        }
    }

    /** MCP servers: Lucide `plug`, turned 45° so the prongs point up-right like the web glyph. */
    val Plug: ImageVector by lazy {
        icon("Plug") {
            group(rotate = 45f, pivotX = 12f, pivotY = 12f) {
                path("M12 22v-5")
                path("M15 8V2")
                path("M17 8a1 1 0 0 1 1 1v4a4 4 0 0 1-4 4h-4a4 4 0 0 1-4-4V9a1 1 0 0 1 1-1z")
                path("M9 8V2")
            }
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // Glyphs shared with the panel (Lucide geometry)
    // ------------------------------------------------------------------------------------------------------------

    /** Lucide `zap`. */
    val Lightning: ImageVector by lazy {
        icon("Lightning") {
            path("M4 14a1 1 0 0 1-.78-1.63l9.9-10.2a.5.5 0 0 1 .86.46l-1.92 6.02A1 1 0 0 0 13 10h7a1 1 0 0 1 .78 1.63l-9.9 10.2a.5.5 0 0 1-.86-.46l1.92-6.02A1 1 0 0 0 11 14z")
        }
    }

    val Code: ImageVector by lazy {
        icon("Code") {
            path("m16 18 6-6-6-6")
            path("m8 6-6 6 6 6")
        }
    }

    val Database: ImageVector by lazy {
        icon("Database") {
            path("M3 5a9 3 0 1 0 18 0a9 3 0 1 0-18 0")
            path("M3 5v14a9 3 0 0 0 18 0V5")
            path("M3 12a9 3 0 0 0 18 0")
        }
    }

    val Shield: ImageVector by lazy {
        icon("Shield") {
            path("M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z")
        }
    }

    val Server: ImageVector by lazy {
        icon("Server") {
            rect(2f, 2f, 20f, 8f, 2f)
            rect(2f, 14f, 20f, 8f, 2f)
            path("M6 6h.01")
            path("M6 18h.01")
        }
    }

    val Link: ImageVector by lazy {
        icon("Link") {
            path("M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71")
            path("M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71")
        }
    }

    val Bug: ImageVector by lazy {
        icon("Bug") {
            path("m8 2 1.88 1.88")
            path("M14.12 3.88 16 2")
            path("M9 7.13v-1a3.003 3.003 0 1 1 6 0v1")
            path("M12 20c-3.3 0-6-2.7-6-6v-3a4 4 0 0 1 4-4h4a4 4 0 0 1 4 4v3c0 3.3-2.7 6-6 6")
            path("M12 20v-9")
            path("M6.53 9C4.6 8.8 3 7.1 3 5")
            path("M6 13H2")
            path("M3 21c0-2.1 1.7-3.9 3.8-4")
            path("M20.97 5c0 2.1-1.6 3.8-3.5 4")
            path("M22 13h-4")
            path("M17.2 17c2.1.1 3.8 1.9 3.8 4")
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // The media viewer's chrome
    // ------------------------------------------------------------------------------------------------------------

    /** Lucide `share`: the viewer's share action. */
    val Share: ImageVector by lazy {
        icon("Share") {
            path("M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8")
            path("m16 6-4-4-4 4")
            path("M12 2v13")
        }
    }

    /** Lucide `download`: saving a picture or recording to the device's gallery. */
    val Download: ImageVector by lazy {
        icon("Download") {
            path("M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4")
            path("m7 10 5 5 5-5")
            path("M12 15V3")
        }
    }

    /** Lucide `volume-2`: a recording playing with its sound. */
    val Volume: ImageVector by lazy {
        icon("Volume") {
            path("M11 5 6 9H2v6h4l5 4z")
            path("M15.54 8.46a5 5 0 0 1 0 7.07")
            path("M19.07 4.93a10 10 0 0 1 0 14.14")
        }
    }

    /** Lucide `audio-lines`: a voice chat with the agent, as distinct from [Mic]'s dictation. */
    val Waveform: ImageVector by lazy {
        icon("Waveform") {
            path("M2 10v3")
            path("M6 6v11")
            path("M10 3v18")
            path("M14 8v7")
            path("M18 5v13")
            path("M22 10v3")
        }
    }

    /** Lucide `mic-off`: a voice chat's microphone muted. */
    val MicOff: ImageVector by lazy {
        icon("MicOff") {
            path("M12 19v3")
            path("M15 9.34V5a3 3 0 0 0-5.68-1.33")
            path("M16.95 16.95A7 7 0 0 1 5 12v-2")
            path("M18.89 13.23A7 7 0 0 0 19 12v-2")
            path("M2 2l20 20")
            path("M9 9v3a3 3 0 0 0 5.12 2.12")
        }
    }

    /** Lucide `phone-off`: hanging up a voice chat. */
    val PhoneOff: ImageVector by lazy {
        icon("PhoneOff") {
            path("M10.1 13.9a14 14 0 0 0 3.732 2.668 1 1 0 0 0 1.213-.303l.355-.465A2 2 0 0 1 17 15h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2 18 18 0 0 1-12.728-5.272")
            path("M22 2 2 22")
            path("M4.76 13.582A18 18 0 0 1 2 4a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-.8 1.6l-.468.351a1 1 0 0 0-.292 1.233 14 14 0 0 0 .244.473")
        }
    }

    /** Lucide `volume-x`: the recording muted. */
    val VolumeOff: ImageVector by lazy {
        icon("VolumeOff") {
            path("M11 5 6 9H2v6h4l5 4z")
            path("m22 9-6 6")
            path("m16 9 6 6")
        }
    }

    /** Lucide `pause`, filled like [Play]: the two share the disc over a playing recording. */
    val PauseFilled: ImageVector by lazy {
        icon("PauseFilled") {
            fill("M6 4.5A1.5 1.5 0 0 1 7.5 3h2A1.5 1.5 0 0 1 11 4.5v15A1.5 1.5 0 0 1 9.5 21h-2A1.5 1.5 0 0 1 6 19.5z")
            fill("M13 4.5A1.5 1.5 0 0 1 14.5 3h2A1.5 1.5 0 0 1 18 4.5v15a1.5 1.5 0 0 1-1.5 1.5h-2A1.5 1.5 0 0 1 13 19.5z")
        }
    }

    /**
     * The glyph for a Project's icon name as the account spells it (`lightning`, `rocket`, `logo-notion`, …): the
     * whole catalog the Agents Window offers, drawn from open-licensed geometry, with the cube the desktop itself
     * falls back to for a name this build does not know. See [ProjectIcons].
     */
    fun project(iconName: String?): ImageVector = ProjectIcons.vector(iconName)

    // ------------------------------------------------------------------------------------------------------------
    // Cursor's voice-chat glyphs, from its own icon set (the Agents Window's call tray, Cursor 3.30)
    // ------------------------------------------------------------------------------------------------------------

    /** Cursor's own `waveform` glyph (16-unit grid, filled). */
    val CallWaveform: ImageVector by lazy {
        glyph("CallWaveform") {
            fill("M4.75.875c.345 0 .625.28.625.625v13c0 .345-.28.625-.625.625s-.625-.28-.625-.625v-13c0-.345.28-.625.625-.625m6.5 0c.345 0 .625.28.625.625v13c0 .345-.28.625-.625.625s-.625-.28-.625-.625v-13c0-.345.28-.625.625-.625m-3.25 3c.345 0 .625.28.625.625v7c0 .345-.28.625-.625.625s-.625-.28-.625-.625v-7c0-.345.28-.625.625-.625m-6.5 1c.345 0 .625.28.625.625v5c0 .345-.28.625-.625.625s-.625-.28-.625-.625v-5c0-.345.28-.625.625-.625m13 0c.345 0 .625.28.625.625v5c0 .345-.28.625-.625.625s-.625-.28-.625-.625v-5c0-.345.28-.625.625-.625")
        }
    }

    /** Cursor's own `mic` glyph (16-unit grid, filled). */
    val CallMic: ImageVector by lazy {
        glyph("CallMic") {
            fill("M13 5.375c.345 0 .625.28.625.625v1.5c0 .739-.145 1.47-.428 2.152-.282.683-.697 1.303-1.22 1.826-.522.522-1.142.937-1.825 1.22-.489.202-1.003.331-1.527.39V15c0 .345-.28.625-.625.625s-.625-.28-.625-.625v-1.912c-.524-.059-1.038-.188-1.527-.39-.683-.283-1.303-.698-1.826-1.22-.522-.523-.937-1.143-1.22-1.826C2.52 8.97 2.376 8.24 2.376 7.5V6c0-.345.28-.625.625-.625s.625.28.625.625v1.5c0 .574.113 1.143.333 1.674s.542 1.014.948 1.42c.407.406.89.728 1.42.948s1.1.333 1.674.333 1.143-.113 1.674-.333 1.014-.542 1.42-.948.728-.89.948-1.42.333-1.1.333-1.674V6c0-.345.28-.625.625-.625m-5-5C9.45.375 10.625 1.55 10.625 3v4.5c0 1.45-1.175 2.625-2.625 2.625S5.375 8.95 5.375 7.5V3C5.375 1.55 6.55.375 8 .375m0 1.25c-.76 0-1.375.616-1.375 1.375v4.5c0 .76.616 1.375 1.375 1.375.76 0 1.375-.616 1.375-1.375V3c0-.76-.616-1.375-1.375-1.375")
        }
    }

    /** Cursor's own `mic-slash--filled` glyph (16-unit grid, filled). */
    val CallMicSlash: ImageVector by lazy {
        glyph("CallMicSlash") {
            fill("M8 .375C9.45.375 10.625 1.55 10.625 3v4.5c0 .624-.22 1.196-.583 1.646l1.246 1.237c.315-.36.57-.767.754-1.21.192-.464.302-.957.327-1.458l.006-.215V6c0-.345.28-.625.625-.625s.625.28.625.625v1.5l-.007.276c-.032.645-.174 1.28-.42 1.876-.246.593-.592 1.138-1.02 1.614l3.314 3.29c.244.244.246.64.003.884-.243.245-.639.246-.884.003l-3.37-3.347c-.34.239-.704.442-1.089.601-.489.203-1.003.332-1.527.39V15c0 .345-.28.625-.625.625s-.625-.28-.625-.625v-1.912c-.524-.059-1.038-.188-1.527-.39-.683-.283-1.303-.698-1.826-1.22-.522-.523-.937-1.143-1.22-1.826C2.52 8.97 2.376 8.24 2.376 7.5c0-.345.28-.625.625-.625s.625.28.625.625c0 .574.113 1.143.333 1.674s.542 1.014.948 1.42.89.728 1.42.948 1.1.333 1.674.333 1.143-.113 1.674-.333c.23-.095.45-.212.66-.345L9.039 9.91c-.319.137-.67.215-1.038.215-1.45 0-2.625-1.175-2.625-2.625V6.272L.51 1.443C.266 1.2.265.804.508.56c.243-.245.639-.246.884-.003l3.983 3.955V3C5.375 1.55 6.55.375 8 .375")
        }
    }

    /** Cursor's own `cog` glyph (16-unit grid, filled). */
    val CallSettings: ImageVector by lazy {
        glyph("CallSettings") {
            fill("M8.728.452c.658.058 1.217.512 1.41 1.144l.037.137v.001l.155.738c.463.195.897.448 1.292.748l.717-.233.137-.038c.69-.159 1.413.148 1.773.77l.583 1.01c.359.623.266 1.403-.217 1.921l-.103.101-.561.503c.03.244.049.493.049.746s-.018.5-.05.743l.56.504.102.1c.483.517.58 1.297.22 1.92l-.584 1.011c-.384.665-1.18.97-1.91.734l-.001-.001-.713-.234c-.396.3-.83.554-1.294.75l-.155.737c-.15.704-.741 1.22-1.447 1.283l-.142.006H7.422c-.768 0-1.43-.538-1.59-1.288l-.156-.736c-.466-.196-.902-.448-1.3-.75l-.717.235c-.73.238-1.527-.068-1.91-.733h-.001l-.58-1.008c-.382-.665-.25-1.506.321-2.02l.56-.504c-.031-.245-.05-.494-.05-.749s.018-.506.05-.752l-.561-.504c-.57-.513-.704-1.356-.32-2.02l.58-1.006c.384-.664 1.18-.971 1.91-.734l.72.234c.397-.3.832-.554 1.297-.75l.157-.735c.16-.75.823-1.287 1.59-1.287h1.164zM7.422 1.696c-.178 0-.33.125-.368.297L6.828 3.06c-.045.213-.2.387-.404.46-.559.196-1.07.494-1.512.873-.165.141-.393.187-.6.12l-1.04-.338c-.168-.055-.352.015-.441.169L2.25 5.349c-.088.153-.057.347.074.465l.812.73c.161.146.236.365.196.58-.053.285-.082.578-.082.876 0 .297.029.59.082.875.04.214-.035.434-.196.58l-.811.729c-.131.118-.163.312-.074.465v.001l.58 1.006c.077.134.229.206.378.185l.063-.016 1.04-.338.077-.02c.185-.035.378.015.523.14.442.378.953.677 1.513.874.205.072.359.246.404.46l.225 1.064c.037.173.19.298.368.298h1.164l.064-.006c.148-.026.27-.14.302-.292l.225-1.065.022-.079c.062-.177.202-.319.382-.383.557-.196 1.068-.495 1.509-.873.165-.143.394-.187.601-.12l1.032.337h.001c.168.055.353-.015.442-.169l.583-1.01c.077-.134.063-.3-.03-.418l-.044-.048-.81-.729c-.162-.145-.236-.364-.196-.578.052-.284.08-.575.08-.87s-.028-.587-.08-.871c-.04-.214.034-.434.196-.58l.812-.728.043-.047c.093-.118.107-.285.03-.42l-.583-1.01c-.078-.133-.229-.204-.378-.183l-.064.016-1.036.337c-.207.067-.435.021-.6-.12-.441-.378-.951-.677-1.508-.873-.206-.073-.358-.248-.404-.461l-.225-1.067-.02-.062c-.048-.12-.155-.206-.282-.229l-.064-.006zm.58 3.43c1.587 0 2.875 1.287 2.875 2.875l-.015.294c-.147 1.45-1.372 2.58-2.86 2.581-1.588 0-2.875-1.288-2.875-2.875 0-1.588 1.287-2.875 2.875-2.875m0 1.25c-.898 0-1.625.728-1.625 1.625l.009.166c.083.82.775 1.459 1.616 1.459.897 0 1.624-.728 1.625-1.625s-.728-1.625-1.625-1.625")
        }
    }

    /** Cursor's own `paragraph` glyph (16-unit grid, filled). */
    val CallTranscript: ImageVector by lazy {
        glyph("CallTranscript") {
            fill("M9.5 12.875c.345 0 .625.28.625.625s-.28.625-.625.625h-8c-.345 0-.625-.28-.625-.625s.28-.625.625-.625zm5-3.667c.345 0 .625.28.625.625s-.28.625-.625.625h-13c-.345 0-.625-.28-.625-.625s.28-.625.625-.625zm-5-3.666c.345 0 .625.28.625.625s-.28.625-.625.625h-8c-.345 0-.625-.28-.625-.625s.28-.625.625-.625zm5-3.667c.345 0 .625.28.625.625s-.28.625-.625.625h-13c-.345 0-.625-.28-.625-.625s.28-.625.625-.625z")
        }
    }

    /** Cursor's own `phone-disconnect` glyph (16-unit grid, filled). */
    val CallHangUp: ImageVector by lazy {
        glyph("CallHangUp") {
            fill("M4.936 4.018c2.02-.433 4.108-.433 6.129 0l.904.193c2.132.457 3.656 2.342 3.656 4.523v2.143c0 .72-.667 1.254-1.37 1.098l-3.5-.778c-.514-.114-.88-.571-.88-1.098v-1.66c-1.219-.393-2.531-.393-3.75 0v1.66c0 .527-.366.984-.88 1.098l-3.5.778c-.703.156-1.37-.378-1.37-1.098V8.734c0-2.181 1.524-4.066 3.656-4.523zm5.867 1.221c-1.848-.395-3.758-.395-5.606 0l-.904.195c-1.556.333-2.668 1.708-2.668 3.3v1.987l3.25-.723V8c0-.255.156-.485.393-.58 1.753-.701 3.71-.701 5.464 0 .238.095.393.325.393.58v1.998l3.25.723V8.734c0-1.592-1.112-2.967-2.668-3.3z")
        }
    }

    /** Cursor's own `x` glyph (16-unit grid, filled). */
    val CallClose: ImageVector by lazy {
        glyph("CallClose") {
            fill("M12.558 2.558c.244-.244.64-.244.884 0s.244.64 0 .884L8.884 8l4.558 4.558c.244.244.244.64 0 .883-.244.244-.64.244-.884 0L8 8.884 3.443 13.44c-.244.244-.64.244-.885 0-.244-.244-.244-.64 0-.883l4.558-4.559-4.558-4.557c-.244-.244-.244-.64 0-.883.244-.244.64-.244.885 0l4.556 4.556z")
        }
    }
}
