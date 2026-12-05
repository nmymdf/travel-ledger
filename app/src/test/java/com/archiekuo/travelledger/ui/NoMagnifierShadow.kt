package com.archiekuo.travelledger.ui

import android.widget.Magnifier
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/**
 * Robolectric cannot draw the magnifier that a long-press on text shows (it crashes copying pixels), so tests that
 * long-press to select text use this one, which shows nothing. Selecting and copying work as on a phone.
 */
@Implements(Magnifier::class)
class NoMagnifierShadow {
    @Implementation fun show(sourceCenterX: Float, sourceCenterY: Float) {}
    @Implementation fun show(sourceCenterX: Float, sourceCenterY: Float, magnifierCenterX: Float, magnifierCenterY: Float) {}
    @Implementation fun dismiss() {}
    @Implementation fun update() {}
}
