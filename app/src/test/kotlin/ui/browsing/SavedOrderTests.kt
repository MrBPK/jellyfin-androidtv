package org.jellyfin.androidtv.ui.browsing

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class SavedOrderTests : FunSpec({
	val byName = listOf("Bengali", "Hindi", "Tamil", "Telugu")

	test("Nothing saved keeps the current order") {
		byName.inSavedOrder("") { it } shouldBe byName
	}

	test("Saved items come first in saved order, the rest keep their order") {
		byName.inSavedOrder("Telugu\nTamil") { it } shouldBe listOf("Telugu", "Tamil", "Bengali", "Hindi")
	}

	test("Saved items that no longer exist are ignored") {
		byName.inSavedOrder("Odia\nTelugu") { it } shouldBe listOf("Telugu", "Bengali", "Hindi", "Tamil")
	}
})
