package com.erns.alertauni

import com.erns.alertauni.screen.course.courseQr
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Test

class CourseQrTest {
    @Test fun projectedQrContainsOnlyTheManualCode() {
        val code = "A7K9P2"
        val bitmap = courseQr(code)
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
        assertEquals(code, QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text)
    }
}
