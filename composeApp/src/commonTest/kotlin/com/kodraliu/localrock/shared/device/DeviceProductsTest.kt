package com.kodraliu.localrock.shared.device

import com.kodraliu.localrock.shared.model.Device
import com.kodraliu.localrock.shared.model.Home
import com.kodraliu.localrock.shared.model.Product
import kotlin.test.Test
import kotlin.test.assertEquals

class DeviceProductsTest {
    @Test
    fun missing_product_metadata_does_not_break_other_robots() {
        val product = Product("p")
        val home = Home(
            1, "Home",
            devices = listOf(
                Device("one", "First", productId = "p"),
                Device("two", "Second"),
                Device("three", "Third", productId = "unknown"),
                Device("four", "Fourth", productId = "p"),
            ),
            products = listOf(product),
        )
        assertEquals(mapOf("one" to product, "four" to product), home.productsByDevice())
        assertEquals(emptyMap(), home.copy(products = emptyList()).productsByDevice())
    }
}
