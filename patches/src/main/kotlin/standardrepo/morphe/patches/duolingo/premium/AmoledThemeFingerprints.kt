package standardrepo.morphe.patches.duolingo.premium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.InstructionLocation.MatchAfterWithin
import app.morphe.patcher.literal
import com.android.tools.smali.dexlib2.Opcode
import app.morphe.patcher.opcode

internal const val AMOLED_OPAQUE = 0xff000000L
internal const val AMOLED_STOCK_PAGE = 0xff131f22L
internal const val AMOLED_STOCK_CARD = 0x202f36L
internal const val AMOLED_STOCK_BORDER = 0x37464fL
internal const val AMOLED_STOCK_INACTIVE = 0x52656dL
internal const val AMOLED_STOCK_SCRIM = 0xcc131f22L
internal const val AMOLED_DAY_PAGE = 0xfffffffdL
private const val PALETTE_WINDOW = 6

/** Dark palette table: page, card, border and inactive colors in one <clinit>. */
internal object DarkPaletteFingerprint : Fingerprint(
    name = "<clinit>",
    filters = listOf(
        literal(AMOLED_OPAQUE or AMOLED_STOCK_PAGE),
        literal(AMOLED_OPAQUE or AMOLED_STOCK_CARD, location = MatchAfterWithin(PALETTE_WINDOW)),
        literal(AMOLED_OPAQUE or AMOLED_STOCK_BORDER, location = MatchAfterWithin(PALETTE_WINDOW)),
        literal(AMOLED_OPAQUE or AMOLED_STOCK_INACTIVE, location = MatchAfterWithin(PALETTE_WINDOW)),
    ),
)

/** Scrim table: translucent page color plus card tint. */
internal object DarkScrimFingerprint : Fingerprint(
    name = "<clinit>",
    filters = listOf(
        literal(AMOLED_STOCK_SCRIM),
        literal(0x66000000L or AMOLED_STOCK_CARD, location = MatchAfterWithin(PALETTE_WINDOW)),
    ),
)

/** Runtime dark/day page choice; the day variant must stay untouched. */
internal object DarkOrLightPageFingerprint : Fingerprint(
    filters = listOf(
        literal((AMOLED_OPAQUE or AMOLED_STOCK_PAGE).toInt()),
        literal(AMOLED_DAY_PAGE.toInt(), location = MatchAfterWithin(3)),
    ),
)
