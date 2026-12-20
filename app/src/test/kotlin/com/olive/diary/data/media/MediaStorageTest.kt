package com.olive.diary.data.media

import android.media.ExifInterface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaStorageTest {

    @Test
    fun exifTransform_handlesAllOrientationsWithoutFlippingNormal() {
        assertTrue(exifTransformForOrientation(ExifInterface.ORIENTATION_NORMAL).isIdentity)
        assertTrue(exifTransformForOrientation(ExifInterface.ORIENTATION_UNDEFINED).isIdentity)

        val rot180 = exifTransformForOrientation(ExifInterface.ORIENTATION_ROTATE_180)
        assertFalse(rot180.isIdentity)
        assertEquals(180f, rot180.rotationDegrees, 0.01f)
        assertEquals(1f, rot180.scaleX, 0.01f)

        val rot90 = exifTransformForOrientation(ExifInterface.ORIENTATION_ROTATE_90)
        assertEquals(90f, rot90.rotationDegrees, 0.01f)

        val rot270 = exifTransformForOrientation(ExifInterface.ORIENTATION_ROTATE_270)
        assertEquals(270f, rot270.rotationDegrees, 0.01f)

        val flipH = exifTransformForOrientation(ExifInterface.ORIENTATION_FLIP_HORIZONTAL)
        assertEquals(0f, flipH.rotationDegrees, 0.01f)
        assertEquals(-1f, flipH.scaleX, 0.01f)

        val flipV = exifTransformForOrientation(ExifInterface.ORIENTATION_FLIP_VERTICAL)
        assertEquals(180f, flipV.rotationDegrees, 0.01f)
        assertEquals(-1f, flipV.scaleX, 0.01f)

        val transpose = exifTransformForOrientation(ExifInterface.ORIENTATION_TRANSPOSE)
        assertEquals(90f, transpose.rotationDegrees, 0.01f)
        assertEquals(-1f, transpose.scaleX, 0.01f)

        val transverse = exifTransformForOrientation(ExifInterface.ORIENTATION_TRANSVERSE)
        assertEquals(270f, transverse.rotationDegrees, 0.01f)
        assertEquals(-1f, transverse.scaleX, 0.01f)
    }
}
