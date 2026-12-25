package eu.kanade.tachiyomi.tsuzuki.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.text.Spannable
import android.text.Spanned
import android.text.TextPaint
import android.text.style.CharacterStyle
import android.text.style.ImageSpan
import android.view.View.MeasureSpec
import android.widget.TextView
import androidx.core.content.getSystemService

internal class NovelIllustration : Drawable() {
    var image: Drawable? = null

    /** The line spacing of the text, which Android also applies to the line a picture is on. */
    var lineScale = 1f

    /** Set while the picture's box says it didn't load. */
    val failure: FailedPictureDrawable? get() = image as? FailedPictureDrawable

    private var fullWidth = 0

    /**
     * Shrinks a picture that is too wide, and lets it grow back to the width it had. While the phone is turned the text
     * is measured at widths in between, and the picture must not keep one of those.
     */
    fun shrinkInto(availableWidth: Int) {
        fullWidth = maxOf(fullWidth, bounds.width())
        fitToWidth(minOf(fullWidth, availableWidth))
    }

    fun fitToWidth(width: Int) {
        val drawable = image ?: return
        val height = if (drawable.intrinsicWidth > 0 && drawable.intrinsicHeight > 0) {
            (drawable.intrinsicHeight * (width.toFloat() / drawable.intrinsicWidth)).toInt().coerceAtLeast(1)
        } else {
            (drawable as? FailedPictureDrawable)?.heightFor(width) ?: bounds.height()
        }
        if (drawable.bounds.width() == width && drawable.bounds.height() == height &&
            bounds.width() == width && bounds.height() == height
        ) {
            return
        }
        drawable.setBounds(0, 0, width, height)
        setBounds(0, 0, width, height)
    }

    override fun draw(canvas: Canvas) {
        image?.draw(canvas)
    }

    override fun setAlpha(alpha: Int) {
        image?.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        image?.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java", ReplaceWith("PixelFormat.TRANSPARENT", "android.graphics.PixelFormat"))
    override fun getOpacity(): Int = PixelFormat.TRANSPARENT
}

/** Refit already loaded spans before TextView lays them out after a dock or window resize. */
internal class NovelIllustrationTextView(context: Context) : TextView(context) {
    private var fittedIllustrations = false

    var selectionForegroundColor: Int? = null
        set(value) {
            field = value
            updateSelectionInk(selectionStart, selectionEnd)
        }
    private var selectionInk: CharacterStyle? = null
    private var changingSelectionInk = false

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        updateSelectionInk(selStart, selEnd)
    }

    private fun updateSelectionInk(start: Int, end: Int) {
        if (changingSelectionInk) return
        val spans = text as? Spannable ?: return
        changingSelectionInk = true
        try {
            selectionInk?.let(spans::removeSpan)
            selectionInk = null
            val ink = selectionForegroundColor ?: return
            if (start < 0 || end < 0 || start == end) return
            // A separate CharacterStyle leaves the reader's TTS ForegroundColorSpans untouched.
            val span = object : CharacterStyle() {
                override fun updateDrawState(paint: TextPaint) {
                    paint.color = ink
                }
            }
            selectionInk = span
            spans.setSpan(span, minOf(start, end), maxOf(start, end), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        } finally {
            changingSelectionInk = false
        }
    }

    override fun onTextContextMenuItem(id: Int): Boolean {
        val copied = if (id == android.R.id.copy && hasSelection()) {
            text.substring(minOf(selectionStart, selectionEnd), maxOf(selectionStart, selectionEnd))
        } else {
            null
        }
        val handled = super.onTextContextMenuItem(id)
        // Android copies a picture as a placeholder character.
        if (handled && copied != null && PICTURE_CHAR in copied) {
            context.getSystemService<ClipboardManager>()
                ?.setPrimaryClip(ClipData.newPlainText(null, copied.withoutPictures()))
        }
        return handled
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val availableWidth = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        if (availableWidth > 0 && MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY) {
            val refit = fittedIllustrations ||
                usesNovelReadingColumn(resources.configuration.smallestScreenWidthDp)
            val spanned = text as? Spanned
            spanned?.getSpans(0, spanned.length, ImageSpan::class.java)?.forEach { span ->
                val picture = span.drawable as? NovelIllustration ?: return@forEach
                picture.lineScale = lineSpacingMultiplier
                if (refit || picture.failure != null) {
                    picture.fitToWidth(availableWidth)
                    if (refit) fittedIllustrations = true
                } else {
                    // The picture can be measured before the text has its margins, and would then be cut at both sides.
                    picture.shrinkInto(availableWidth)
                }
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
}
