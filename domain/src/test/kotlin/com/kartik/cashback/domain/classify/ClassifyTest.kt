package com.kartik.cashback.domain.classify

import com.kartik.cashback.domain.model.Categories as C
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ClassifyTest {
    private val classifier = CategoryClassifier()

    @Test fun `normalizer aliases amazon variants`() {
        assertEquals("AMAZON", MerchantNormalizer.normalize("AMAZON PAY IN G"))
        assertEquals("AMAZON", MerchantNormalizer.normalize("AMZN Mktp"))
    }

    @Test fun `normalizer strips gateway prefix and punctuation`() {
        assertEquals("SOME SHOP", MerchantNormalizer.normalize("PAYU*Some  Shop."))
    }

    @Test fun `swiggy grocery is grocery and plain swiggy is food delivery`() {
        assertEquals(C.GROCERY, classifier.classify("SWIGGY GROCERY"))
        assertEquals(C.FOOD_DELIVERY, classifier.classify("SWIGGY"))
    }

    @Test fun `user override wins`() {
        assertEquals(C.DINING, classifier.classify("AMAZON", mapOf("AMAZON" to C.DINING)))
    }

    @Test fun `unknown goes to other`() {
        assertEquals(C.OTHER, classifier.classify("RANDOM VENDOR"))
    }
}
