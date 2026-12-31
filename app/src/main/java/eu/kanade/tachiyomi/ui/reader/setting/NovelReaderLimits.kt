package eu.kanade.tachiyomi.ui.reader.setting

/**
 * How far each number of the novel reader can go, in the reader and in Settings, so a value set in one place is never
 * out of range in the other. Line height, indent and spacing are in tenths.
 */
object NovelReaderLimits {
    val FONT_SIZE = 10..40
    val LINE_HEIGHT = 1..50
    val PARAGRAPH_INDENT = 0..100
    val PARAGRAPH_SPACING = 0..30
    val MARGIN_HORIZONTAL = 0..100
    val MARGIN_VERTICAL = 0..300
}
